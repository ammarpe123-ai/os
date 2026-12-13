import test from "node:test";
import assert from "node:assert/strict";
import { downloadSubtitle, normalizeSearchResults, searchSubtitles } from "../src/opensubtitles.mjs";

test("normalizes provider results and skips entries without downloadable files", () => {
  const result = normalizeSearchResults({
    page: 2,
    total_pages: 4,
    total_count: 70,
    data: [
      {
        id: "77",
        attributes: {
          subtitle_id: "77",
          language: "fa",
          download_count: 120,
          release: "Movie.2024.1080p",
          from_trusted: true,
          feature_details: { title: "Movie", year: 2024 },
          files: [{ file_id: 1234, file_name: "movie.fa.cd1.srt", cd_number: 1 }, { file_id: 1235, file_name: "movie.fa.cd2.srt", cd_number: 2 }]
        }
      },
      { id: "bad", attributes: { language: "en", files: [] } }
    ]
  });
  assert.equal(result.page, 2);
  assert.equal(result.totalCount, 70);
  assert.equal(result.results.length, 2);
  assert.equal(result.results[0].fileId, 1234);
  assert.equal(result.results[0].language, "fa");
  assert.equal(result.results[0].trustedUploader, true);
  assert.equal(result.results[0].cdNumber, 1);
  assert.equal(result.results[1].fileId, 1235);
  assert.equal(result.results[1].cdNumber, 2);
});

test("search validates query and paired episode fields before network access", async () => {
  let called = false;
  const fakeFetch = async () => { called = true; throw new Error("should not be called"); };
  await assert.rejects(() => searchSubtitles({ query: "x", languages: "en" }, "key", fakeFetch), /2–180/);
  await assert.rejects(() => searchSubtitles({
    query: "series", languages: "en", season_number: "1"
  }, "key", fakeFetch), /supplied together/);
  assert.equal(called, false);
});

test("search sends validated parameters and maps API response", async () => {
  let requested;
  const fakeFetch = async (url, options) => {
    requested = { url: String(url), options };
    return new Response(JSON.stringify({ data: [], page: 1, total_pages: 1, total_count: 0 }), {
      status: 200, headers: { "Content-Type": "application/json" }
    });
  };
  const result = await searchSubtitles({ query: "The Movie", languages: "en,fa", page: "2" }, "secret", fakeFetch);
  assert.equal(result.results.length, 0);
  assert.equal(new URL(requested.url).searchParams.get("query"), "the movie");
  assert.equal(requested.options.headers["Api-Key"], "secret");
  assert.equal(requested.options.headers["User-Agent"], "OS-Player/0.1.0");
});

test("canonicalizes regional subtitle language tags", async () => {
  let requestedUrl = "";
  const fakeFetch = async url => {
    requestedUrl = String(url);
    return new Response(JSON.stringify({ data: [] }), { status: 200 });
  };
  await searchSubtitles({ query: "series", languages: "pt-br,en" }, "key", fakeFetch);
  assert.equal(new URL(requestedUrl).searchParams.get("languages"), "en,pt-BR");
});

test("download refuses unsafe provider URLs", async () => {
  const fakeFetch = async (url) => {
    if (String(url).endsWith("/download")) {
      return new Response(JSON.stringify({ link: "https://attacker.example/file.srt", file_name: "x.srt" }), { status: 200 });
    }
    throw new Error("unsafe URL must not be fetched");
  };
  await assert.rejects(() => downloadSubtitle(10, "secret", fakeFetch), /invalid download link/);
});

test("download validates every redirect target", async () => {
  let fileFetches = 0;
  const fakeFetch = async (url) => {
    if (String(url).endsWith("/download")) {
      return new Response(JSON.stringify({ link: "https://www.opensubtitles.com/download/start.srt", file_name: "start.srt" }), { status: 200 });
    }
    fileFetches += 1;
    return new Response(null, { status: 302, headers: { Location: "https://evil.example/payload" } });
  };
  await assert.rejects(() => downloadSubtitle(10, "secret", fakeFetch), /unsafe download address/);
  assert.equal(fileFetches, 1);
});

test("download enforces declared size limit before reading content", async () => {
  const fakeFetch = async (url) => {
    if (String(url).endsWith("/download")) {
      return new Response(JSON.stringify({ link: "https://www.opensubtitles.com/download/large.srt", file_name: "large.srt" }), { status: 200 });
    }
    return new Response("x", { status: 200, headers: { "Content-Length": String(10 * 1024 * 1024 + 1) } });
  };
  await assert.rejects(() => downloadSubtitle(10, "secret", fakeFetch), /10 MB limit/);
});

test("download validates file id", async () => {
  await assert.rejects(() => downloadSubtitle("0", "secret"), /Invalid file_id/);
});
