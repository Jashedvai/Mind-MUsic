import test from "node:test";
import assert from "node:assert/strict";
import { parseIsoDurationMs } from "../src/services/providerHelpers";
import { TtlCache } from "../src/cache/ttlCache";
import { youtubeSearchQuerySchema } from "../src/validation/schemas";

test("parseIsoDurationMs parses standard ISO-8601 durations", () => {
  assert.equal(parseIsoDurationMs("PT3M42S"), 222000);
  assert.equal(parseIsoDurationMs("PT1H2M5S"), 3725000);
  assert.equal(parseIsoDurationMs("INVALID"), 0);
});

test("TtlCache stores and expires entries cleanly", async () => {
  const cache = new TtlCache<string>(20, 5);
  cache.set("k1", "val1");
  assert.equal(cache.get("k1"), "val1");
  await new Promise((r) => setTimeout(r, 35));
  assert.equal(cache.get("k1"), null);
});

test("youtubeSearchQuerySchema validates and defaults region to BD", () => {
  const parsed = youtubeSearchQuerySchema.parse({ q: "lofi" });
  assert.equal(parsed.region, "BD");
  assert.equal(parsed.lang, "en");
});
