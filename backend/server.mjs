import { createServer } from "node:http";
import { translateSubtitleBatch } from "./src/translation.mjs";
import { transcribeAudio } from "./src/transcription.mjs";
import { downloadSubtitle, ProviderError, searchSubtitles } from "./src/opensubtitles.mjs";

const PORT = Number(process.env.PORT ?? 8787);
const API_KEY = process.env.OPENSUBTITLES_API_KEY;
const API_TOKEN = process.env.OPENSUBTITLES_BEARER_TOKEN ?? "";
const ALLOWED_ORIGINS = new Set((process.env.ALLOWED_ORIGINS ?? "").split(",").map(value => value.trim()).filter(Boolean));
const WINDOW_MS = 10 * 60 * 1000;
const MAX_REQUESTS = 40;
const requestWindows = new Map();

function clientAllowed(request, response) {
  const origin = request.headers.origin;
  if (origin && ALLOWED_ORIGINS.has(origin)) response.setHeader("Access-Control-Allow-Origin", origin);
  response.setHeader("Vary", "Origin");
  response.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
  response.setHeader("Access-Control-Allow-Headers", "Content-Type");
  response.setHeader("X-Content-Type-Options", "nosniff");
  response.setHeader("Cache-Control", "no-store");

  if (request.method === "OPTIONS") {
    response.writeHead(204).end();
    return false;
  }
  if (origin && ALLOWED_ORIGINS.size > 0 && !ALLOWED_ORIGINS.has(origin)) {
    sendJson(response, 403, { error: "Origin is not allowed" });
    return false;
  }
  return true;
}

function rateLimited(request, response) {
  const key = request.socket.remoteAddress ?? "unknown";
  const now = Date.now();
  if (requestWindows.size > 5000) {
    for (const [ip, window] of requestWindows) {
      if (now - window.startedAt >= WINDOW_MS) requestWindows.delete(ip);
    }
  }
  const current = requestWindows.get(key);
  if (!current || now - current.startedAt >= WINDOW_MS) {
    requestWindows.set(key, { startedAt: now, count: 1 });
    return false;
  }
  current.count += 1;
  if (current.count <= MAX_REQUESTS) return false;
  response.setHeader("Retry-After", String(Math.ceil((WINDOW_MS - (now - current.startedAt)) / 1000)));
  sendJson(response, 429, { error: "Too many requests; try again later" });
  return true;
}

function sendJson(response, status, value) {
  response.writeHead(status, { "Content-Type": "application/json; charset=utf-8" });
  response.end(JSON.stringify(value));
}

async function readJson(request) {
  let body = "";
  for await (const chunk of request) {
    body += chunk;
    if (body.length > 256 * 1024) throw new ProviderError("Request body is too large", 413);
  }
  try {
    return JSON.parse(body || "{}");
  } catch {
    throw new ProviderError("Invalid JSON body", 400);
  }
}

export function createOsServer({ apiKey = API_KEY, fetchImpl = fetch, translationApiUrl = process.env.TRANSLATION_API_URL, translationApiKey = process.env.TRANSLATION_API_KEY ?? "", transcriptionApiUrl = process.env.TRANSCRIPTION_API_URL, transcriptionApiKey = process.env.TRANSCRIPTION_API_KEY ?? "", transcriptionModel = process.env.TRANSCRIPTION_MODEL ?? "whisper-1" } = {}) {
  return createServer(async (request, response) => {
    try {
      if (!clientAllowed(request, response)) return;
      if (request.method === "GET" && request.url === "/health") {
        sendJson(response, 200, { status: "ok", service: "os-subtitle-gateway" });
        return;
      }
      if (rateLimited(request, response)) return;

      const url = new URL(request.url, "http://localhost");
      if (request.method === "GET" && url.pathname === "/v1/subtitles/search") {
        const result = await searchSubtitles({
          query: url.searchParams.get("query"),
          languages: url.searchParams.get("languages"),
          season_number: url.searchParams.get("season_number") ?? undefined,
          episode_number: url.searchParams.get("episode_number") ?? undefined,
          page: url.searchParams.get("page") ?? "1"
        }, apiKey, fetchImpl, process.env.OPENSUBTITLES_BEARER_TOKEN ?? "");
        sendJson(response, 200, result);
        return;
      }
      if (request.method === "POST" && url.pathname === "/v1/translate") {
        const body = await readJson(request);
        const result = await translateSubtitleBatch(body, {
          apiUrl: translationApiUrl,
          apiKey: translationApiKey,
          fetchImpl
        });
        sendJson(response, 200, result);
        return;
      }
      if (request.method === "POST" && url.pathname === "/v1/transcribe") {
        const contentType = request.headers["content-type"] ?? "";
        if (!contentType.toLowerCase().startsWith("multipart/form-data")) {
          throw new ProviderError("Expected multipart audio upload", 400);
        }
        const chunks = [];
        let total = 0;
        for await (const chunk of request) {
          total += chunk.length;
          if (total > 21 * 1024 * 1024) throw new ProviderError("Audio upload exceeds 20 MB", 413);
          chunks.push(chunk);
        }
        const languageTag = String(request.headers["x-os-language"] ?? "");
        const result = await transcribeAudio(Buffer.concat(chunks), contentType, {
          apiUrl: transcriptionApiUrl,
          apiKey: transcriptionApiKey,
          model: transcriptionModel,
          languageTag,
          fetchImpl
        });
        sendJson(response, 200, result);
        return;
      }
      if (request.method === "POST" && url.pathname === "/v1/subtitles/download") {
        const body = await readJson(request);
        const result = await downloadSubtitle(body.file_id, apiKey, fetchImpl, process.env.OPENSUBTITLES_BEARER_TOKEN ?? "");
        response.writeHead(200, {
          "Content-Type": "application/x-subrip; charset=utf-8",
          "Content-Disposition": `attachment; filename="${result.fileName}"`,
          "Content-Length": result.bytes.byteLength,
          "X-Content-Type-Options": "nosniff",
          "Cache-Control": "no-store"
        });
        response.end(Buffer.from(result.bytes));
        return;
      }
      sendJson(response, 404, { error: "Not found" });
    } catch (error) {
      const status = error instanceof ProviderError ? error.status : 500;
      if (status >= 500) console.error("OS gateway request failed:", error.message);
      if (!response.headersSent) sendJson(response, status, {
        error: status === 500 ? "Internal server error" : error.message
      });
      else response.destroy();
    }
  });
}

if (process.argv[1] && new URL(import.meta.url).pathname === process.argv[1]) {
  if (!API_KEY) {
    console.error("OPENSUBTITLES_API_KEY is required. Configure it as a server environment secret.");
    process.exit(1);
  }
  const server = createOsServer();
  server.listen(PORT, "0.0.0.0", () => console.log(`OS subtitle gateway listening on ${PORT}`));
}
