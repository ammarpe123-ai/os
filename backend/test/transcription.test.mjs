import test from "node:test";
import assert from "node:assert/strict";
import { transcribeAudio } from "../src/transcription.mjs";

function multipart(fields, boundary) {
  const chunks = [];
  for (const [name, value, filename, type] of fields) {
    chunks.push(Buffer.from(`--${boundary}\r\nContent-Disposition: form-data; name="${name}"${filename ? `; filename="${filename}"` : ""}\r\n${filename ? `Content-Type: ${type}\r\n` : ""}\r\n`));
    chunks.push(Buffer.isBuffer(value) ? value : Buffer.from(String(value)));
    chunks.push(Buffer.from("\r\n"));
  }
  chunks.push(Buffer.from(`--${boundary}--\r\n`));
  return Buffer.concat(chunks);
}

const boundary = "os-test-boundary-987";

test("transcription returns timestamped segments and keeps provider key server-side", async () => {
  const body = multipart([
    ["file", Buffer.from("fake-audio-data"), "clip.m4a", "audio/mp4"]
  ], boundary);
  let upstream;
  const result = await transcribeAudio(body, `multipart/form-data; boundary=${boundary}`, {
    apiUrl: "https://speech.example/v1/audio/transcriptions",
    apiKey: "speech-secret",
    languageTag: "en",
    fetchImpl: async (url, options) => {
      upstream = { url: String(url), headers: options.headers, form: options.body };
      return new Response(JSON.stringify({
        language: "english",
        segments: [
          { start: 0.25, end: 1.4, text: " Hello " },
          { start: 1.6, end: 2.3, text: "World" }
        ]
      }), { status: 200, headers: { "Content-Type": "application/json" } });
    }
  });
  assert.equal(upstream.headers.Authorization, "Bearer speech-secret");
  assert.equal(upstream.form.get("model"), "whisper-1");
  assert.equal(upstream.form.get("response_format"), "verbose_json");
  assert.equal(upstream.form.get("language"), "en");
  assert.deepEqual(result.cues, [
    { start_ms: 250, end_ms: 1400, text: "Hello" },
    { start_ms: 1600, end_ms: 2300, text: "World" }
  ]);
});

test("transcription rejects non-HTTPS providers and invalid timestamps", async () => {
  const body = multipart([["file", Buffer.from("audio"), "clip.wav", "audio/wav"]], boundary);
  await assert.rejects(
    transcribeAudio(body, `multipart/form-data; boundary=${boundary}`, {
      apiUrl: "http://speech.example/transcribe",
      fetchImpl: async () => { throw new Error("must not call"); }
    }),
    error => error.status === 503
  );
  await assert.rejects(
    transcribeAudio(body, `multipart/form-data; boundary=${boundary}`, {
      apiUrl: "https://speech.example/transcribe",
      fetchImpl: async () => new Response(JSON.stringify({
        segments: [{ start: 2, end: 1, text: "invalid" }]
      }), { status: 200 })
    }),
    error => error.status === 502
  );
});

test("transcription rejects missing file and unsupported media types", async () => {
  const noFile = multipart([["language", "en"]], boundary);
  await assert.rejects(
    transcribeAudio(noFile, `multipart/form-data; boundary=${boundary}`, {
      apiUrl: "https://speech.example/transcribe"
    }),
    error => error.status === 400
  );
  const badType = multipart([["file", Buffer.from("data"), "bad.txt", "text/plain"]], boundary);
  await assert.rejects(
    transcribeAudio(badType, `multipart/form-data; boundary=${boundary}`, {
      apiUrl: "https://speech.example/transcribe"
    }),
    error => error.status === 415
  );
});


test("accepts a maximum-size 20 MB audio file with multipart overhead", async () => {
  const maxAudio = Buffer.alloc(20 * 1024 * 1024, 1);
  const body = multipart([["file", maxAudio, "large.m4a", "audio/mp4"]], boundary);
  assert.ok(body.length > 20 * 1024 * 1024);
  assert.ok(body.length < 21 * 1024 * 1024);
  const result = await transcribeAudio(body, `multipart/form-data; boundary=${boundary}`, {
    apiUrl: "https://speech.example/v1/audio/transcriptions",
    fetchImpl: async () => new Response(JSON.stringify({
      segments: [{ start: 0, end: 1, text: "ok" }]
    }), { status: 200 })
  });
  assert.equal(result.cues.length, 1);
});
