const API_BASE = "https://api.opensubtitles.com/api/v1";
const USER_AGENT = "OS-Player/0.1.0";
const MAX_DOWNLOAD_BYTES = 10 * 1024 * 1024;

export class ProviderError extends Error {
  constructor(message, status = 502) {
    super(message);
    this.name = "ProviderError";
    this.status = status;
  }
}

function providerHeaders(apiKey, json = false, bearerToken = "") {
  return {
    "Api-Key": apiKey,
    "User-Agent": USER_AGENT,
    ...(bearerToken ? { Authorization: "Bearer " + bearerToken } : {}),
    Accept: json ? "application/json" : "*/*",
    ...(json ? { "Content-Type": "application/json" } : {})
  };
}

function positiveInteger(value, name, allowZero = false) {
  const number = Number(value);
  if (!Number.isSafeInteger(number) || number < (allowZero ? 0 : 1)) {
    throw new ProviderError(`Invalid ${name}`, 400);
  }
  return number;
}

export function normalizeSearchResults(payload) {
  const rows = Array.isArray(payload?.data) ? payload.data : [];
  const results = [];
  for (const row of rows) {
    const attributes = row?.attributes ?? {};
    const files = Array.isArray(attributes.files) ? attributes.files : [];
    const feature = attributes.feature_details ?? {};
    for (const file of files) {
      const fileId = Number(file?.file_id);
      if (!Number.isSafeInteger(fileId) || fileId < 1) continue;
      results.push({
        id: String(attributes.subtitle_id ?? row.id ?? fileId) + "-" + fileId,
        fileId,
        fileName: String(file.file_name ?? "subtitle"),
        cdNumber: Number.isInteger(file.cd_number) ? file.cd_number : null,
        language: String(attributes.language ?? ""),
        release: String(attributes.release ?? ""),
        title: String(feature.title ?? feature.parent_title ?? ""),
        year: Number.isInteger(feature.year) ? feature.year : null,
        season: Number.isInteger(feature.season_number) ? feature.season_number : null,
        episode: Number.isInteger(feature.episode_number) ? feature.episode_number : null,
        downloads: Number.isFinite(attributes.download_count) ? attributes.download_count : 0,
        rating: Number.isFinite(attributes.ratings) ? attributes.ratings : null,
        hearingImpaired: Boolean(attributes.hearing_impaired),
        trustedUploader: Boolean(attributes.from_trusted),
        machineTranslated: Boolean(attributes.machine_translated),
        aiTranslated: Boolean(attributes.ai_translated),
        fps: Number.isFinite(attributes.fps) && attributes.fps > 0 ? attributes.fps : null,
        movieHashMatch: Boolean(attributes.moviehash_match)
      });
    }
  }
  return {
    page: Number.isInteger(payload?.page) ? payload.page : 1,
    totalPages: Number.isInteger(payload?.total_pages) ? payload.total_pages : 1,
    totalCount: Number.isInteger(payload?.total_count) ? payload.total_count : results.length,
    results
  };
}

export async function searchSubtitles(params, apiKey, fetchImpl = fetch, bearerToken = "") {
  const query = String(params.query ?? "").trim().toLowerCase();
  const rawLanguages = String(params.languages ?? "").trim();
  const languageParts = rawLanguages.split(",").map(value => value.trim());
  const validLanguages = languageParts.length > 0 && languageParts.every(value =>
    /^[a-zA-Z]{2}(?:-[a-zA-Z]{2})?$/.test(value)
  );
  const languages = validLanguages
    ? languageParts.map(value => {
        const [language, region] = value.split("-");
        return region ? language.toLowerCase() + "-" + region.toUpperCase() : language.toLowerCase();
      }).sort((a, b) => a.localeCompare(b)).join(",")
    : "";
  if (query.length < 2 || query.length > 180) throw new ProviderError("Search text must be 2–180 characters", 400);
  if (!validLanguages || !languages) {
    throw new ProviderError("Use valid comma-separated language codes, e.g. en,fa", 400);
  }

  const page = Math.min(5, Math.max(1, Number(params.page) || 1));
  const upstream = new URL(`${API_BASE}/subtitles`);
  const queryParams = {
    ai_translated: "include",
    languages,
    machine_translated: "exclude",
    page: String(page),
    query,
    type: "all"
  };
  if (params.season_number !== undefined && params.season_number !== "") {
    queryParams.season_number = String(positiveInteger(params.season_number, "season_number", true));
  }
  if (params.episode_number !== undefined && params.episode_number !== "") {
    queryParams.episode_number = String(positiveInteger(params.episode_number, "episode_number"));
  }
  if ((queryParams.season_number && !queryParams.episode_number) ||
      (!queryParams.season_number && queryParams.episode_number)) {
    throw new ProviderError("Season and episode must be supplied together", 400);
  }
  for (const key of Object.keys(queryParams).sort()) upstream.searchParams.set(key, queryParams[key]);

  let response;
  try {
    response = await fetchImpl(upstream, {
      headers: providerHeaders(apiKey, false, bearerToken),
      signal: AbortSignal.timeout(12000)
    });
  } catch {
    throw new ProviderError("Subtitle provider is temporarily unreachable", 503);
  }
  if (!response.ok) {
    if (response.status === 429) throw new ProviderError("Subtitle provider rate limit reached; try again later", 429);
    if (response.status === 401 || response.status === 403) throw new ProviderError("Subtitle provider credentials are not configured correctly", 503);
    throw new ProviderError(`Subtitle provider returned HTTP ${response.status}`, 502);
  }
  let payload;
  try {
    payload = await response.json();
  } catch {
    throw new ProviderError("Subtitle provider returned an invalid response", 502);
  }
  return normalizeSearchResults(payload);
}

function isAllowedDownloadUrl(value) {
  try {
    const url = new URL(value);
    return url.protocol === "https:" &&
      (url.hostname === "opensubtitles.com" || url.hostname.endsWith(".opensubtitles.com"));
  } catch {
    return false;
  }
}

async function fetchDownload(url, fetchImpl) {
  let current = url;
  for (let attempt = 0; attempt < 4; attempt += 1) {
    if (!isAllowedDownloadUrl(current)) throw new ProviderError("Provider returned an unsafe download address", 502);
    const response = await fetchImpl(current, {
      headers: { "User-Agent": USER_AGENT, Accept: "*/*" },
      redirect: "manual",
      signal: AbortSignal.timeout(15000)
    });
    if ([301, 302, 303, 307, 308].includes(response.status)) {
      const location = response.headers.get("location");
      if (!location) throw new ProviderError("Invalid download redirect", 502);
      current = new URL(location, current).toString();
      continue;
    }
    if (!response.ok) throw new ProviderError(`Subtitle download returned HTTP ${response.status}`, 502);
    const declaredLength = Number(response.headers.get("content-length") ?? 0);
    if (declaredLength > MAX_DOWNLOAD_BYTES) throw new ProviderError("Subtitle file exceeds the 10 MB limit", 413);
    if (!response.body) throw new ProviderError("Downloaded subtitle has no content", 502);
    const reader = response.body.getReader();
    const chunks = [];
    let totalBytes = 0;
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      totalBytes += value.byteLength;
      if (totalBytes > MAX_DOWNLOAD_BYTES) {
        await reader.cancel();
        throw new ProviderError("Subtitle file exceeds the 10 MB limit", 413);
      }
      chunks.push(value);
    }
    if (totalBytes === 0) throw new ProviderError("Downloaded subtitle is empty", 502);
    const bytes = new Uint8Array(totalBytes);
    let offset = 0;
    for (const chunk of chunks) {
      bytes.set(chunk, offset);
      offset += chunk.byteLength;
    }
    return bytes;
  }
  throw new ProviderError("Too many download redirects", 502);
}

export async function downloadSubtitle(fileIdValue, apiKey, fetchImpl = fetch, bearerToken = "") {
  const fileId = positiveInteger(fileIdValue, "file_id");
  let response;
  try {
    response = await fetchImpl(`${API_BASE}/download`, {
      method: "POST",
      headers: providerHeaders(apiKey, true, bearerToken),
      body: JSON.stringify({ file_id: fileId, sub_format: "srt" }),
      signal: AbortSignal.timeout(12000)
    });
  } catch {
    throw new ProviderError("Subtitle provider is temporarily unreachable", 503);
  }
  if (response.status === 429) throw new ProviderError("Daily subtitle download quota reached", 429);
  if (!response.ok) throw new ProviderError(`Subtitle provider returned HTTP ${response.status}`, 502);
  let payload;
  try {
    payload = await response.json();
  } catch {
    throw new ProviderError("Subtitle provider returned an invalid download response", 502);
  }
  if (!payload?.link || !isAllowedDownloadUrl(payload.link)) {
    throw new ProviderError("Subtitle provider returned an invalid download link", 502);
  }
  let bytes;
  try {
    bytes = await fetchDownload(payload.link, fetchImpl);
  } catch (error) {
    if (error instanceof ProviderError) throw error;
    throw new ProviderError("Could not retrieve the subtitle file", 503);
  }
  const safeName = String(payload.file_name ?? `subtitle-${fileId}.srt`)
    .replace(/[^a-zA-Z0-9._ -]/g, "_")
    .slice(0, 120);
  return { bytes, fileName: safeName.endsWith(".srt") ? safeName : `${safeName}.srt` };
}
