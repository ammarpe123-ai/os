import { ProviderError } from "./opensubtitles.mjs";

const MAX_CUES = 20;
const MAX_CHARACTERS = 8000;
const MAX_CUE_CHARACTERS = 4000;

function validateTranslationConfig(apiUrl) {
  let url;
  try { url = new URL(apiUrl); } catch { throw new ProviderError("Translation provider URL is not configured", 503); }
  if (url.protocol !== "https:" || !url.hostname || url.username || url.password) {
    throw new ProviderError("Translation provider must use a valid HTTPS URL", 503);
  }
  return url;
}

function validateRequest(input) {
  const languagePattern = /^[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*$/;
  const sourceLanguage = String(input?.source_language ?? "").trim();
  const targetLanguage = String(input?.target_language ?? "").trim();
  if (!languagePattern.test(sourceLanguage) || !languagePattern.test(targetLanguage) ||
      sourceLanguage.toLowerCase() === targetLanguage.toLowerCase()) {
    throw new ProviderError("Invalid source or target language", 400);
  }
  if (!Array.isArray(input?.cues) || input.cues.length < 1 || input.cues.length > MAX_CUES) {
    throw new ProviderError("A translation batch must contain 1–20 cues", 400);
  }
  let totalCharacters = 0;
  const cues = input.cues.map((cue, index) => {
    const startMs = Number(cue?.start_ms);
    const endMs = Number(cue?.end_ms);
    const text = typeof cue?.text === "string" ? cue.text : "";
    if (!Number.isSafeInteger(startMs) || !Number.isSafeInteger(endMs) ||
        startMs < 0 || endMs <= startMs || !text.trim() || text.length > MAX_CUE_CHARACTERS) {
      throw new ProviderError(`Invalid subtitle cue at index ${index}`, 400);
    }
    totalCharacters += text.length;
    return { startMs, endMs, text };
  });
  if (totalCharacters > MAX_CHARACTERS) throw new ProviderError("Translation batch exceeds 8000 characters", 413);
  return { sourceLanguage, targetLanguage, cues };
}

async function translateOne(text, sourceLanguage, targetLanguage, apiUrl, apiKey, fetchImpl) {
  const body = { q: text, source: sourceLanguage, target: targetLanguage, format: "text" };
  if (apiKey) body.api_key = apiKey;
  let response;
  try {
    response = await fetchImpl(apiUrl, {
      method: "POST",
      headers: { "Content-Type": "application/json", Accept: "application/json" },
      body: JSON.stringify(body),
      signal: AbortSignal.timeout(20000)
    });
  } catch {
    throw new ProviderError("Translation provider is temporarily unreachable", 503);
  }
  if (response.status === 429) throw new ProviderError("Translation provider rate limit reached", 429);
  if (!response.ok) throw new ProviderError(`Translation provider returned HTTP ${response.status}`, 502);
  let payload;
  try { payload = await response.json(); } catch { throw new ProviderError("Translation provider returned invalid JSON", 502); }
  const translatedText = payload?.translatedText;
  if (typeof translatedText !== "string" || !translatedText.trim() || translatedText.length > 12000) {
    throw new ProviderError("Translation provider returned an empty or invalid translation", 502);
  }
  return translatedText;
}

export async function translateSubtitleBatch(input, {
  apiUrl = process.env.TRANSLATION_API_URL,
  apiKey = process.env.TRANSLATION_API_KEY ?? "",
  fetchImpl = fetch
} = {}) {
  const { sourceLanguage, targetLanguage, cues } = validateRequest(input);
  const endpoint = validateTranslationConfig(apiUrl);
  const output = new Array(cues.length);
  let cursor = 0;
  const worker = async () => {
    while (true) {
      const index = cursor++;
      if (index >= cues.length) return;
      const translatedText = await translateOne(
        cues[index].text, sourceLanguage, targetLanguage, endpoint.toString(), apiKey, fetchImpl
      );
      output[index] = {
        start_ms: cues[index].startMs,
        end_ms: cues[index].endMs,
        text: translatedText
      };
    }
  };
  await Promise.all(Array.from({ length: Math.min(3, cues.length) }, worker));
  return { source_language: sourceLanguage, target_language: targetLanguage, cues: output };
}
