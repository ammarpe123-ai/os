# OS Subtitle Gateway

A small Node.js 20+ service that keeps the OpenSubtitles consumer API key on the server and exposes a narrow API to the OS Android client.

## Endpoints

- `GET /health` — health check.
- `GET /v1/subtitles/search?query=...&languages=en,fa` — searches subtitle releases. Optional episode filters: `season_number` and `episode_number` (must be supplied together); optional `page` (1–5).
- `POST /v1/subtitles/download` — JSON body `{"file_id":12345}`; returns UTF-8 SRT as an attachment.
- `POST /v1/translate` — accepts `{ "source_language":"en", "target_language":"fa", "cues":[{"start_ms":0,"end_ms":1200,"text":"Hello"}] }`; returns translated cue text with original start/end times.
- `POST /v1/transcribe` — accepts a multipart `file` audio upload (max 20 MB) and optional `X-OS-Language`; returns timestamped `cues` from an OpenAI-compatible `verbose_json` speech provider.

Search responses are normalized and contain only the metadata needed by the player. Machine-translated results are excluded by default; AI-translated results may appear and are marked in the result metadata.

## Run locally

1. Install Node.js 20 or newer.
2. Copy `.env.example` to your deployment environment and set `OPENSUBTITLES_API_KEY`. For translation, also set `TRANSLATION_API_URL` to a trusted LibreTranslate-compatible HTTPS `/translate` endpoint and optionally `TRANSLATION_API_KEY`. For speech recognition, set `TRANSCRIPTION_API_URL` to an OpenAI-compatible HTTPS `/v1/audio/transcriptions` endpoint and configure `TRANSCRIPTION_API_KEY` and `TRANSCRIPTION_MODEL`.
3. Run `npm test` and then `npm start`.

The service uses Node's built-in HTTP server and `fetch`; there are no runtime npm dependencies.

## Security and operations

- OpenSubtitles and translation provider credentials are read only from server environment variables and are never part of the Android package or Git history.
- Translation provider URLs are server configuration only and must use HTTPS. The gateway validates each cue, caps a batch at 20 cues / 8,000 characters, and uses at most three concurrent upstream requests. The client preserves cue timing and rejects incomplete or altered results.
- Translation and speech recognition calls are subject to the configured provider costs, rate limits, privacy terms and language support; the gateway does not bundle models or provide a free quota.
- Speech uploads are limited to 20 MB and 180 seconds upstream timeout. The gateway requires timestamped `segments` in the provider response and rejects plain-text-only results rather than inventing cue timings. Provider keys remain server-only.
- Search text, language codes, page numbers, season/episode pairs, file IDs, download URLs, and downloaded file sizes are validated.
- Downloads are restricted to HTTPS URLs on the `opensubtitles.com` domain family; redirects are checked individually.
- Downloaded subtitle files are capped at 10 MB.
- Basic in-memory per-IP rate limiting is enabled. It resets on restart and is not a replacement for an edge/WAF rate limit; configure a hosting-provider or CDN rate limit before public production use.
- CORS is disabled unless explicit browser origins are supplied through `ALLOWED_ORIGINS`. CORS is not an authentication mechanism and does not protect native mobile endpoints.
- Do not expose this service publicly until edge rate limiting and operational monitoring are configured. Never commit real provider credentials.

## Current integration status

The gateway implementation and automated tests are in the repository. It is not deployed. The Android app includes translation and speech-to-subtitle interfaces/clients, but end-to-end use requires a deployed HTTPS gateway and the corresponding provider URL/key environment variables. OpenSubtitles search additionally requires `OPENSUBTITLES_API_KEY`. The Android speech workflow accepts audio files and can extract the first audio track from a selected video into a temporary M4A file before upload: AAC is remuxed without re-encoding, while other codecs are decoded with Android MediaCodec and encoded to AAC-LC when the device has a compatible decoder. The current pipeline supports mono/stereo PCM output and enforces a 20 MB output cap; encrypted tracks and unsupported device codecs are rejected. This extraction runs locally on Android; the backend receives only the extracted audio payload. Real-device codec and long-file validation is still required.
