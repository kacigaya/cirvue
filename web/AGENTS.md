# Cirvue website

Single-page Next.js 16 static export (`output: "export"`) in `app/`. It uses the app's fallback
Material 3 color scheme (`ui/theme/Theme.kt`) as CSS custom properties in `app/globals.css`, with the Google Sans Flex variable font bundled in
`app/fonts/`. `app/release.ts` reads the GitHub releases API at build time and
`app/release.test.ts` tests it with `node --test`. `public/logo.svg` is generated from
`assets/logo.svg` by the `predev`/`prebuild` scripts.

<!-- BEGIN:nextjs-agent-rules -->

# This is NOT the Next.js you know

This version has breaking changes — APIs, conventions, and file structure may all differ from your training data. Read the relevant guide in `node_modules/next/dist/docs/` (resolved from this file's directory; in monorepos the `next` package may not be visible from the repo root) before writing any code. Heed deprecation notices.

This block is written and re-added by `next dev` — verify at `node_modules/next/dist/server/lib/generate-agent-files.js`. Removing it from a diff only re-creates the uncommitted change; committing it with your work keeps the tree clean.

<!-- END:nextjs-agent-rules -->
