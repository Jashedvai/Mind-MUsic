import express from "express";
import helmet from "helmet";
import rateLimit from "express-rate-limit";
import { TtlCache } from "./cache/ttlCache";
import {
  appleSearchQuerySchema,
  youtubeRecommendationsQuerySchema,
  youtubeSearchQuerySchema,
  youtubeVideosQuerySchema,
} from "./validation/schemas";
import {
  getAppleDeveloperToken,
  isAppleMusicConfigured,
  parseIsoDurationMs,
} from "./services/providerHelpers";

const app = express();
app.use(helmet());
app.use(express.json({ limit: "32kb" }));

const limiter = rateLimit({
  windowMs: 60 * 1000,
  max: 60,
  standardHeaders: true,
  legacyHeaders: false,
});
app.use("/api/", limiter);

const cache = new TtlCache<unknown>(5 * 60 * 1000);

app.get("/health", (_req, res) => {
  res.json({
    ok: true,
    youtubeConfigured: Boolean(process.env.YOUTUBE_API_KEY),
    appleConfigured: isAppleMusicConfigured(),
  });
});

app.get("/api/v1/youtube/search", async (req, res) => {
  const apiKey = process.env.YOUTUBE_API_KEY;
  if (!apiKey) {
    return res.status(503).json({ error: "YOUTUBE_API_KEY is not configured on backend." });
  }
  const parsed = youtubeSearchQuerySchema.safeParse(req.query);
  if (!parsed.success) {
    return res.status(400).json({ error: "Invalid search parameters", details: parsed.error.flatten() });
  }

  const { q, category, region, lang, pageToken } = parsed.data;
  const cacheKey = `yt_search:${q}:${category}:${region}:${lang}:${pageToken ?? ""}`;
  const cached = cache.get(cacheKey);
  if (cached) {
    return res.json({ ...(cached as object), cached: true });
  }

  try {
    const searchUrl = new URL("https://www.googleapis.com/youtube/v3/search");
    searchUrl.searchParams.set("part", "snippet");
    searchUrl.searchParams.set("q", q);
    searchUrl.searchParams.set("type", "video");
    searchUrl.searchParams.set("videoCategoryId", "10");
    searchUrl.searchParams.set("videoEmbeddable", "true");
    searchUrl.searchParams.set("regionCode", region);
    searchUrl.searchParams.set("relevanceLanguage", lang);
    searchUrl.searchParams.set("maxResults", "20");
    if (pageToken) searchUrl.searchParams.set("pageToken", pageToken);
    searchUrl.searchParams.set("key", apiKey);

    const ytRes = await fetch(searchUrl, { signal: AbortSignal.timeout(10000) });
    if (!ytRes.ok) {
      return res.status(ytRes.status).json({ error: `YouTube API returned HTTP ${ytRes.status}` });
    }
    const ytJson = (await ytRes.json()) as any;
    const videoIds: string[] = Array.from(
      new Set((ytJson.items ?? []).map((i: any) => i?.id?.videoId).filter(Boolean))
    );

    let detailsMap = new Map<string, any>();
    if (videoIds.length > 0) {
      const vidUrl = new URL("https://www.googleapis.com/youtube/v3/videos");
      vidUrl.searchParams.set("part", "snippet,contentDetails,status");
      vidUrl.searchParams.set("id", videoIds.join(","));
      vidUrl.searchParams.set("key", apiKey);
      const vidRes = await fetch(vidUrl, { signal: AbortSignal.timeout(10000) });
      if (vidRes.ok) {
        const vidJson = (await vidRes.json()) as any;
        for (const v of vidJson.items ?? []) {
          detailsMap.set(v.id, v);
        }
      }
    }

    const items = videoIds.map((vid) => {
      const detail = detailsMap.get(vid);
      const snippet = detail?.snippet ?? ytJson.items?.find((x: any) => x?.id?.videoId === vid)?.snippet;
      return {
        providerId: "youtube",
        providerContentId: vid,
        title: snippet?.title ?? "Untitled",
        artist: snippet?.channelTitle ?? "YouTube",
        album: "YouTube Discovery",
        artworkUri: snippet?.thumbnails?.high?.url ?? snippet?.thumbnails?.medium?.url ?? null,
        durationMs: parseIsoDurationMs(detail?.contentDetails?.duration),
        embeddable: detail?.status?.embeddable ?? true,
        contentKind: category,
      };
    });

    const payload = { items, nextPageToken: ytJson.nextPageToken ?? null, cached: false };
    cache.set(cacheKey, payload);
    return res.json(payload);
  } catch {
    return res.status(502).json({ error: "Upstream YouTube request failed" });
  }
});

app.get("/api/v1/youtube/videos", async (req, res) => {
  const apiKey = process.env.YOUTUBE_API_KEY;
  if (!apiKey) return res.status(503).json({ error: "YOUTUBE_API_KEY not configured" });
  const parsed = youtubeVideosQuerySchema.safeParse(req.query);
  if (!parsed.success) return res.status(400).json({ error: "Invalid video IDs" });

  const url = new URL("https://www.googleapis.com/youtube/v3/videos");
  url.searchParams.set("part", "snippet,contentDetails,status");
  url.searchParams.set("id", parsed.data.ids);
  url.searchParams.set("key", apiKey);
  const ytRes = await fetch(url, { signal: AbortSignal.timeout(10000) });
  const json = await ytRes.json();
  return res.status(ytRes.status).json(json);
});

app.get("/api/v1/youtube/recommendations", async (req, res) => {
  const apiKey = process.env.YOUTUBE_API_KEY;
  if (!apiKey) return res.status(503).json({ error: "YOUTUBE_API_KEY not configured" });
  const parsed = youtubeRecommendationsQuerySchema.safeParse(req.query);
  if (!parsed.success) return res.status(400).json({ error: "Invalid recommendation params" });

  const { region } = parsed.data;
  const cacheKey = `yt_rec:${region}`;
  const cached = cache.get(cacheKey);
  if (cached) return res.json({ ...(cached as object), cached: true });

  const url = new URL("https://www.googleapis.com/youtube/v3/videos");
  url.searchParams.set("part", "snippet,contentDetails,status");
  url.searchParams.set("chart", "mostPopular");
  url.searchParams.set("videoCategoryId", "10");
  url.searchParams.set("regionCode", region);
  url.searchParams.set("maxResults", "15");
  url.searchParams.set("key", apiKey);

  const ytRes = await fetch(url, { signal: AbortSignal.timeout(10000) });
  if (!ytRes.ok) return res.status(ytRes.status).json({ error: "YouTube chart request failed" });
  const ytJson = (await ytRes.json()) as any;
  const items = (ytJson.items ?? []).map((v: any) => ({
    providerId: "youtube",
    providerContentId: v.id,
    title: v.snippet?.title ?? "Untitled",
    artist: v.snippet?.channelTitle ?? "YouTube",
    album: `Popular in ${region}`,
    artworkUri: v.snippet?.thumbnails?.high?.url ?? null,
    durationMs: parseIsoDurationMs(v.contentDetails?.duration),
    embeddable: v.status?.embeddable ?? true,
    contentKind: "Trending Music",
  }));

  const payload = { items, nextPageToken: null, cached: false };
  cache.set(cacheKey, payload);
  return res.json(payload);
});

app.get("/api/v1/apple/developer-token", (_req, res) => {
  const storefront = process.env.APPLE_STOREFRONT ?? "us";
  if (!isAppleMusicConfigured()) {
    return res.json({
      configured: false,
      storefront,
      message: "Apple MusicKit Team ID, Key ID, and ES256 private key are not configured on backend.",
    });
  }
  return res.json({
    configured: true,
    storefront,
    message: "Apple MusicKit developer token active.",
  });
});

app.get("/api/v1/apple/search", async (req, res) => {
  const devToken = getAppleDeveloperToken();
  if (!devToken) {
    return res.status(503).json({ error: "Apple MusicKit credentials are not configured on backend." });
  }
  const parsed = appleSearchQuerySchema.safeParse(req.query);
  if (!parsed.success) return res.status(400).json({ error: "Invalid query" });

  const { q, storefront } = parsed.data;
  const appleUrl = new URL(`https://api.music.apple.com/v1/catalog/${storefront}/search`);
  appleUrl.searchParams.set("term", q);
  appleUrl.searchParams.set("types", "songs");
  appleUrl.searchParams.set("limit", "15");

  const appleRes = await fetch(appleUrl, {
    headers: { Authorization: `Bearer ${devToken}` },
    signal: AbortSignal.timeout(10000),
  });
  if (!appleRes.ok) {
    return res.status(appleRes.status).json({ error: `Apple Music API returned HTTP ${appleRes.status}` });
  }
  const json = (await appleRes.json()) as any;
  const songs = json?.results?.songs?.data ?? [];
  const items = songs.map((s: any) => ({
    providerId: "apple_music",
    providerContentId: s.id,
    title: s.attributes?.name ?? "Unknown",
    artist: s.attributes?.artistName ?? "Unknown",
    album: s.attributes?.albumName ?? "",
    artworkUri: s.attributes?.artwork?.url?.replace("{w}x{h}", "400x400") ?? null,
    durationMs: s.attributes?.durationInMillis ?? 0,
    embeddable: true,
    contentKind: "Licensed Catalog",
  }));
  return res.json({ items, nextPageToken: null, cached: false });
});

const port = Number(process.env.PORT ?? 8080);
if (require.main === module) {
  app.listen(port, () => {
    console.log(`MIND MUSIC backend listening on port ${port}`);
  });
}

export { app };
