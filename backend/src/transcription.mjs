import { ProviderError } from "./opensubtitles.mjs";

const MAX_AUDIO_BYTES = 20 * 1024 * 1024;
const MAX_TRANSCRIPT_SEGMENTS = 12000;
const AUDIO_TYPES = new Set([
  "audio/mpeg", "audio/mp3", "audio/mp4", "audio/m4a", "audio/aac",
  "audio/wav", "audio/x-wav", "audio/ogg", "audio/webm", "audio/flac",
  "video/mp4", "application/octet-stream"
]);

function readMultipartFile(buffer, contentType) {
  const match = /^multipart\/form-data\s*;\s*boundary=(?:"([^"]+)"|([^;]+))/i.exec(contentType ?? "");
  const boundary = (match?.[1] ?? match?.[2] ?? "").trim();
  if (!boundary || boundary.length > 200) throw new ProviderError("Expected multipart audio upload", 400);
  const marker = Buffer.from("--" + boundary);
  let cursor = buffer.indexOf(marker);
  while (cursor >= 0) {
    const headerStart = cursor + marker.length + 2;
    const headerEnd = buffer.indexOf("\r\n\r\n", headerStart);
    if (headerEnd < 0) break;
    const headers = buffer.subarray(headerStart, headerEnd).toString("utf8");
    const next = buffer.indexOf(Buffer.concat([Buffer.from("\r\n"), marker]), headerEnd + 4);
    if (next < 0) break;
    const disposition = /content-disposition:\s*form-data;\s*name="([^"]+)"(?:;\s*filename="([^"]*)")?/i.exec(headers);
    if (disposition?.[1] === "file" && disposition[2]) {
      const type = /content-type:\s*([^\r\n]+)/i.exec(headers)?.[1]?.trim().toLowerCase() ?? "application/octet-stream";
      const bytes = buffer.subarray(headerEnd + 4, next);
      if (!bytes.length || bytes.length > MAX_AUDIO_BYTES) throw new ProviderError("Audio file must be between 1 byte and 20 MB", 413);
      if (!AUDIO_TYPES.has(type)) throw new ProviderError("Unsupported audio media type", 415);
      const filename = disposition[2].replace(/[\\/\r\n\0]/g, "_").slice(0, 120) || "audio.bin";
      return { bytes, type, filename };
    }
    cursor = buffer.indexOf(marker, next + 2);
  }
  throw new ProviderError("Audio file field is missing", 400);
}

function safeEndpoint(value) {
  let endpoint;
  try { endpoint = new URL(value); } catch { throw new ProviderError("Speech recognition provider URL is not configured", 503); }
  if (endpoint.protocol !== "https:" || !endpoint.hostname || endpoint.username || endpoint.password) {
    throw new ProviderError("Speech recognition provider must use HTTPS", 503);
  }
  return endpoint;
}

function normalizeSegments(payload) {
  const segments = payload?.segments;
  if (!Array.isArray(segments) || segments.length < 1 || segments.length > MAX_TRANSCRIPT_SEGMENTS) {
    throw new ProviderError("Provider did not return timestamped speech segments", 502);
  }
  const cues = segments.map((segment, index) => {
    const start = Number(segment?.start);
    const end = Number(segment?.end);
    const text = typeof segment?.text === "string" ? segment.text.trim() : "";
    if (!Number.isFinite(start) || !Number.isFinite(end) || start < 0 || end <= start ||
        end > 24 * 60 * 60 || !text || text.length > 8000) {
      throw new ProviderError(`Invalid speech segment at index ${index}`, 502);
    }
    return { start_ms: Math.round(start * 1000), end_ms: Math.round(end * 1000), text };
  });
  return cues;
}

export async function transcribeAudio(buffer, contentType, {
  apiUrl = process.env.TRANSCRIPTION_API_URL,
  apiKey = process.env.TRANSCRIPTION_API_KEY ?? "",
  model = process.env.TRANSCRIPTION_MODEL ?? "whisper-1",
  languageTag = "",
  fetchImpl = fetch
} = {}) {
  // The HTTP body includes multipart headers and boundaries in addition to
  // the audio bytes. The actual file is independently capped in readMultipartFile.
  const maxMultipartBytes = MAX_AUDIO_BYTES + 1024 * 1024;
  if (!Buffer.isBuffer(buffer) || buffer.length < 1 || buffer.length > maxMultipartBytes) {
    throw new ProviderError("Audio upload envelope exceeds the 21 MB request limit", 413);
  }
  const file = readMultipartFile(buffer, contentType);
  const endpoint = safeEndpoint(apiUrl);
  const form = new FormData();
  form.set("file", new Blob([file.bytes], { type: file.type }), file.filename);
  form.set("model", model);
  form.set("response_format", "verbose_json");
  form.append("timestamp_granularities[]", "segment");
  if (languageTag && /^[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*$/.test(languageTag)) form.set("language", languageTag);
  let response;
  try {
    response = await fetchImpl(endpoint, {
      method: "POST",
      headers: { ...(apiKey ? { Authorization: "Bearer " + apiKey } : {}) },
      body: form,
      signal: AbortSignal.timeout(180000),
      redirect: "error"
    });
  } catch {
    throw new ProviderError("Speech recognition provider is temporarily unreachable", 503);
  }
  if (response.status === 429) throw new ProviderError("Speech recognition provider rate limit reached", 429);
  if (!response.ok) throw new ProviderError(`Speech recognition provider returned HTTP ${response.status}`, 502);
  let payload;
  try { payload = await response.json(); } catch { throw new ProviderError("Speech recognition provider returned invalid JSON", 502); }
  return { language: String(payload?.language ?? ""), cues: normalizeSegments(payload) };
}
