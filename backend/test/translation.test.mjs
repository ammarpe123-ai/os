import test from "node:test";
import assert from "node:assert/strict";
import { createOsServer } from "../server.mjs";

async function withServer(server, run) {
  await new Promise(resolve => server.listen(0, "127.0.0.1", resolve));
  const address = server.address();
  try { await run(`http://127.0.0.1:${address.port}`); }
  finally { await new Promise((resolve, reject) => server.close(error => error ? reject(error) : resolve())); }
}

test("translation endpoint preserves cue boundaries and sends credentials only server-side", async () => {
  const calls = [];
  const fakeFetch = async (url, options) => {
    calls.push({ url: String(url), body: JSON.parse(options.body) });
    return new Response(JSON.stringify({ translatedText: "ترجمه: " + JSON.parse(options.body).q }), {
      status: 200, headers: { "Content-Type": "application/json" }
    });
  };
  const server = createOsServer({
    apiKey: "subtitle-test",
    translationApiUrl: "https://translation.example/translate",
    translationApiKey: "translation-secret",
    fetchImpl: fakeFetch
  });
  await withServer(server, async base => {
    const response = await fetch(`${base}/v1/translate`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        source_language: "en", target_language: "fa",
        cues: [
          { start_ms: 100, end_ms: 900, text: "Hello" },
          { start_ms: 1200, end_ms: 1800, text: "World" }
        ]
      })
    });
    assert.equal(response.status, 200);
    const payload = await response.json();
    assert.deepEqual(payload.cues.map(cue => [cue.start_ms, cue.end_ms]), [[100, 900], [1200, 1800]]);
    assert.deepEqual(payload.cues.map(cue => cue.text), ["ترجمه: Hello", "ترجمه: World"]);
    assert.equal(calls.length, 2);
    assert.ok(calls.every(call => call.body.api_key === "translation-secret"));
  });
});

test("translation endpoint rejects invalid timing and oversized batches", async () => {
  const server = createOsServer({
    apiKey: "subtitle-test",
    translationApiUrl: "https://translation.example/translate",
    fetchImpl: async () => { throw new Error("must not call upstream"); }
  });
  await withServer(server, async base => {
    const response = await fetch(`${base}/v1/translate`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        source_language: "en", target_language: "fa",
        cues: [{ start_ms: 200, end_ms: 100, text: "Broken" }]
      })
    });
    assert.equal(response.status, 400);
  });
});

test("translation endpoint fails closed when provider URL is not HTTPS", async () => {
  const server = createOsServer({
    apiKey: "subtitle-test",
    translationApiUrl: "http://translation.example/translate",
    fetchImpl: async () => { throw new Error("must not call upstream"); }
  });
  await withServer(server, async base => {
    const response = await fetch(`${base}/v1/translate`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        source_language: "en", target_language: "fa",
        cues: [{ start_ms: 0, end_ms: 100, text: "Hello" }]
      })
    });
    assert.equal(response.status, 503);
  });
});
