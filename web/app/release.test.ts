import assert from "node:assert/strict";
import { test } from "node:test";
import { pickDownloads, type Asset, type Release } from "./release.ts";

const asset = (name: string): Asset => ({ name, size: 1, browser_download_url: `https://example.org/${name}` });
const release = (tag: string, names: string[], draft = false): Release => ({
  tag_name: tag,
  html_url: `https://example.org/${tag}`,
  published_at: "2026-11-30T10:00:00Z",
  draft,
  prerelease: true,
  assets: names.map(asset),
});

test("picks the newest published release and its APK", () => {
  const d = pickDownloads([
    release("v0.2.0", ["cirvue-0.2.0.apk"], true),
    release("v0.1.0-alpha.4", ["cirvue-0.1.0-alpha.4.apk", "SHA256SUMS.txt"]),
  ]);
  assert.equal(d.tag, "v0.1.0-alpha.4");
  assert.equal(d.apk.url, "https://example.org/cirvue-0.1.0-alpha.4.apk");
  assert.equal(d.checksumsUrl, "https://example.org/SHA256SUMS.txt");
  assert.equal(d.prerelease, true);
});

test("prefers the release APK over the debug APK and reports missing checksums", () => {
  const d = pickDownloads([release("v1.0.0", ["cirvue-1.0.0-debug.apk", "cirvue-1.0.0.apk"])]);
  assert.equal(d.apk.url, "https://example.org/cirvue-1.0.0.apk");
  assert.equal(d.checksumsUrl, null);
});

test("falls back to the debug APK when the release has no other APK", () => {
  const d = pickDownloads([release("v0.1.0", ["cirvue-0.1.0-debug.apk"])]);
  assert.equal(d.apk.url, "https://example.org/cirvue-0.1.0-debug.apk");
});

test("fails the build when no APK exists", () => {
  assert.throws(() => pickDownloads([release("v0.1.0", ["SHA256SUMS.txt"])]), /no APK/);
  assert.throws(() => pickDownloads([]), /No published release/);
});
