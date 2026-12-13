import test from "node:test";
import assert from "node:assert/strict";
import { createOsServer } from "../server.mjs";

async function withServer(server, run) {
  await new Promise(resolve => server.listen(0, "127.0.0.1", resolve));
  const address = server.address();
  try {
    await run(`http://127.0.0.1:${address.port}`);
  } finally {
    await new Promise((resolve, reject) => server.close(error => error ? reject(error) : resolve()));
  }
}

test("health endpoint reports service status without exposing secrets", async () => {
  const server = createOsServer({ apiKey: "test-secret", fetchImpl: fetch });
  await withServer(server, async base => {
    const response = await fetch(`${base}/health`);
    assert.equal(response.status, 200);
    assert.deepEqual(await response.json(), { status: "ok", service: "os-subtitle-gateway" });
  });
});

test("search endpoint proxies and returns normalized subtitle metadata", async () => {
  const fakeFetch = async (url, options) => {
    assert.match(String(url), /api\.opensubtitles\.com\/api\/v1\/subtitles/);
    assert.equal(options.headers["Api-Key"], "test-secret");
    return new Response(JSON.stringify({
      page: 1,
      total_pages: 1,
      total_count: 1,
      data: [{
        id: "sub-1",
        attributes: {
          subtitle_id: "sub-1",
          language: "fa",
          release: "Movie.1080p",
          download_count: 42,
          feature_details: { title: "Movie", year: 2024 },
          files: [{ file_id: 765, file_name: "movie.fa.srt" }]
        }
      }]
    }), { status: 200, headers: { "Content-Type": "application/json" } });
  };
  const server = createOsServer({ apiKey: "test-secret", fetchImpl: fakeFetch });
  await withServer(server, async base => {
    const response = await fetch(`${base}/v1/subtitles/search?query=Movie&languages=fa`);
    assert.equal(response.status, 200);
    const body = await response.json();
    assert.equal(body.results[0].fileId, 765);
    assert.equal(body.results[0].title, "Movie");
  });
});

test("download endpoint streams only provider-validated subtitle content", async () => {
  const fakeFetch = async (url, options) => {
    if (String(url).endsWith("/download")) {
      assert.equal(options.headers["Api-Key"], "test-secret");
      return new Response(JSON.stringify({
        link: "https://www.opensubtitles.com/download/file.srt",
        file_name: "movie.fa.srt"
      }), { status: 200, headers: { "Content-Type": "application/json" } });
    }
    assert.equal(String(url), "https://www.opensubtitles.com/download/file.srt");
    return new Response("1\\n00:00:01,000 --> 00:00:02,000\\nسلام", {
      status: 200,
    });
  };
  const server = createOsServer({ apiKey: "test-secret", fetchImpl: fakeFetch });
  await withServer(server, async base => {
    const response = await fetch(`${base}/v1/subtitles/download`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ file_id: 55 })
    });
    assert.equal(response.status, 200);
    assert.match(response.headers.get("content-disposition"), /movie\.fa\.srt/);
    assert.match(await response.text(), /سلام/);
  });
});


test("transcription endpoint accepts multipart audio and returns timestamped cues", async () => {
  const fakeFetch = async (url, options) => {
    assert.equal(String(url), "https://speech.example/v1/audio/transcriptions");
    assert.equal(options.headers.Authorization, "Bearer speech-secret");
    assert.equal(options.body.get("model"), "whisper-test");
    assert.equal(options.body.get("response_format"), "verbose_json");
    assert.equal(options.body.get("language"), "en");
    return new Response(JSON.stringify({
      language: "english",
      segments: [{ start: 0.4, end: 1.7, text: " Hello OS " }]
    }), { status: 200, headers: { "Content-Type": "application/json" } });
  };
  const server = createOsServer({
    apiKey: "subtitle-test",
    transcriptionApiUrl: "https://speech.example/v1/audio/transcriptions",
    transcriptionApiKey: "speech-secret",
    transcriptionModel: "whisper-test",
    fetchImpl: fakeFetch
  });
  await withServer(server, async base => {
    const form = new FormData();
    form.set("file", new Blob([Buffer.from("fake audio")], { type: "audio/mp4" }), "clip.m4a");
    const response = await fetch(`${base}/v1/transcribe`, {
      method: "POST",
      headers: { "X-OS-Language": "en" },
      body: form
    });
    assert.equal(response.status, 200);
    const payload = await response.json();
    assert.deepEqual(payload.cues, [{ start_ms: 400, end_ms: 1700, text: "Hello OS" }]);
  });
});

test("transcription endpoint rejects non-multipart requests", async () => {
  const server = createOsServer({ apiKey: "subtitle-test" });
  await withServer(server, async base => {
    const response = await fetch(`${base}/v1/transcribe`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: "{}"
    });
    assert.equal(response.status, 400);
  });
});
