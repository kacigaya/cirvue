# Cirvue website

The Next.js site published at <https://kacigaya.github.io/cirvue/>. It is a single-page
static export built with npm and deployed to GitHub Pages.

## Local development

```bash
cd site
npm install
npm run dev
```

Open <http://localhost:3000>. The local server uses no base path by default.

## Project layout

- `app/` holds the single page, its components, the global CSS, and the GitHub release lookup.
- `app/globals.css` defines the app's fallback Material 3 tokens from `ui/theme/Theme.kt` as CSS custom properties, light and dark.
- `app/release.ts` turns the GitHub releases API into the download card data. The card refetches on the client.
- `public/` holds files copied into the static export: `.nojekyll` and the generated logo.

## Checks and static export

Run the same checks GitHub Actions runs:

```bash
npm ci
npm test
npm run typecheck
NEXT_PUBLIC_BASE_PATH=/cirvue npm run build
```

The build writes the static site to `out/`. Set `NEXT_PUBLIC_BASE_PATH` when serving the
export below a subpath. GitHub Pages uses `/cirvue`; a root-hosted deployment can leave it
unset.

`public/logo.svg` is generated from `assets/logo.svg` by the `predev`/`prebuild` scripts and
is gitignored.

## Deployment

The [Pages workflow](../.github/workflows/pages.yml) builds and deploys the site after a
push to `main`, or when started manually. Repository Pages settings must use GitHub Actions
as the source. Do not commit `out/`, `.next/`, or `public/logo.svg`; they are generated
and ignored.
