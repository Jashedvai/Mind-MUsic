import { z } from "zod";

export const youtubeSearchQuerySchema = z.object({
  q: z.string().trim().min(1).max(120),
  category: z.string().trim().default("SONGS"),
  region: z.string().trim().regex(/^[A-Z]{2}$/).default("BD"),
  lang: z.string().trim().min(2).max(5).default("en"),
  pageToken: z.string().trim().max(64).optional(),
});

export const youtubeVideosQuerySchema = z.object({
  ids: z.string().trim().min(11).max(600),
});

export const youtubeRecommendationsQuerySchema = z.object({
  region: z.string().trim().regex(/^[A-Z]{2}$/).default("BD"),
  seed: z.string().trim().max(100).optional(),
});

export const appleSearchQuerySchema = z.object({
  q: z.string().trim().min(1).max(120),
  storefront: z.string().trim().min(2).max(4).default("us"),
});
