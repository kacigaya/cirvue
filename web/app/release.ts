export const REPO = "kacigaya/cirvue";

export type Asset = { name: string; size: number; browser_download_url: string };
export type Release = {
  tag_name: string;
  html_url: string;
  published_at: string | null;
  draft: boolean;
  prerelease: boolean;
  assets: Asset[];
};

export type Downloads = {
  tag: string;
  notesUrl: string;
  publishedAt: string | null;
  prerelease: boolean;
  apk: { url: string; size: number };
  checksumsUrl: string | null;
};

const APK = /^cirvue-.+\.apk$/;

export function pickDownloads(releases: Release[]): Downloads {
  const release = releases.find((r) => !r.draft);
  if (!release) throw new Error("No published release found");
  const apks = release.assets.filter((a) => APK.test(a.name));
  const apk = apks.find((a) => !a.name.includes("-debug")) ?? apks[0];
  if (!apk) throw new Error(`${release.tag_name} has no APK`);
  return {
    tag: release.tag_name,
    notesUrl: release.html_url,
    publishedAt: release.published_at,
    prerelease: release.prerelease,
    apk: { url: apk.browser_download_url, size: apk.size },
    checksumsUrl: release.assets.find((a) => a.name === "SHA256SUMS.txt")?.browser_download_url ?? null,
  };
}

export async function latestDownloads(token?: string): Promise<Downloads> {
  const headers: Record<string, string> = token ? { Authorization: `Bearer ${token}` } : {};
  const res = await fetch(`https://api.github.com/repos/${REPO}/releases?per_page=10`, { headers });
  if (!res.ok) throw new Error(`GitHub releases request failed: ${res.status}`);
  return pickDownloads((await res.json()) as Release[]);
}
