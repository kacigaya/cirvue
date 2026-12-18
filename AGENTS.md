# Cirvue

Privacy-first Android alternative to Circle to Search. Kotlin, Jetpack Compose, Material 3 Expressive. Read `docs/architecture.md` before you change code.

## Rules

- No Google Play services, accounts, analytics, ads, or telemetry.
- Never upload images. Cirvue sends only the generated text query, and only to DuckDuckGo. The one exception is "Search by image": the user opens the Android share sheet and picks the app that gets the selected crop. Add no other path for an image to leave the app.
- Do not store screenshots or photos on disk. Keep them in memory and drop them when the screen closes.
- No Accessibility Service, root, Shizuku, or hidden APIs. Respect `FLAG_SECURE` (a null screenshot).
- Ask before you add a dependency.
- If a runtime dependency changes, update `OpenSourceLicenses` in `app/src/main/kotlin/app/cirvue/ui/OpenSourceLicenses.kt` and its texts in `app/src/main/res/raw`. Check the list against `./gradlew :app:dependencies --configuration releaseRuntimeClasspath`. Take each license from the dependency POM or the upstream LICENSE file.
- UI and UX design decisions belong to the maintainer. Follow `docs/architecture.md` § UI.

## Toolchain

- JDK 21, Gradle 9.9.4 wrapper, AGP 9.5.3 (built-in Kotlin 2.5.0), Compose BOM 2026.12.00, compileSdk 37.2, minSdk 29, targetSdk 37.
- NDK `29.0.14206865`. Only `arm64-v8a` is built.
- Clone with `git clone --recursive`, or run `git submodule update --init --recursive`.
- kit is a Git submodule at `kit/` (https://github.com/kacigaya/kit), included with `includeBuild`. It needs its own `local.properties` (copy the app's) or `ANDROID_HOME`. Update it with `git submodule update --remote kit`.

### Host-specific setup (this aarch64 Linux host only)

The NDK and SDK CMake ship x86_64 binaries only. On this host:

- The NDK `toolchains/llvm/prebuilt/linux-x86_64/bin` tools are replaced with Ubuntu LLVM 20 (`clang-20`, `lld-20`). `clang-21` is a shell wrapper that adds the NDK sysroot and a resource directory at `~/android-sdk/ndk-host-shim/resource`. The original binaries are in `bin.x86_64/`.
- `local.properties` sets `cmake.dir=/usr` (Ubuntu CMake 3.28 and `ninja-build`).
- `~/.gradle/gradle.properties` points `aapt2` to a native arm64 build.

Do not commit host-specific paths.

## Commands

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug   # full local gate, same as CI
./gradlew :app:assembleDebug          # build the APK
./gradlew testDebugUnitTest           # JVM unit tests, all modules
./gradlew :app:lintDebug              # Android lint
```

## Layout

- `app/`: `:app` module. Assistant session, camera, selection overlay, recognition pipeline, search, settings, model downloads.
- `ocr/`: `:ocr` module. PP-OCRv6 (small) text detection and recognition on ONNX Runtime. Pure Kotlin pre- and post-processing, no OpenCV.
- `kit/`: kit submodule. Shared Compose components (`app.kit:ui`). The app uses `AboutScreen`, `LicensesScreen`, and `LicenseTextScreen`, and keeps its own theme.
- `vlm/`: `:vlm` module. SmolVLM2-500M (Lite) and Gemma 4 E2B (Full) on llama.cpp (`libmtmd`) through JNI. llama.cpp is a Git submodule at `vlm/src/main/cpp/llama.cpp`, pinned to `v0.9.0`.
- `site/`: download website.
- `docs/`: architecture and device testing.
- `assets/`: logo and README images.

## Architecture

See `docs/architecture.md` for the flow, modules, vision packs, query generation, and limits. `CirvueApp` holds the app-wide objects (`Settings`, `ModelStore`, `Recognizer`) without a DI framework.

## Testing

Use the redroid container `android` (Android 15, arm64, no camera; renamed from velin-android, image tag `android:hardened`). ADB on 127.0.0.1:5555 is firewall-restricted to root and ubuntu; other local users get connection refused. See `docs/device-testing.md`.

```sh
export QEMU_LD_PREFIX=$HOME/android-sdk/x86_64-root
adb connect 127.0.0.1:5555
adb -s 127.0.0.1:5555 install -r app/build/outputs/apk/debug/app-debug.apk
```

Test models are in `~/cirvue-models` (`ocr/det.onnx`, `ocr/rec.onnx`, `ocr/rec.yml`, `vlm/model.gguf`, `vlm/mmproj.gguf`, `vlm-full/model.gguf`, `vlm-full/mmproj.gguf`).

## Releases

1. Raise `versionCode` and set `versionName` in `app/build.gradle.kts`.
2. Move the `## Unreleased` entries in `CHANGELOG.md` to a `## X.Y.Z` section.
3. Push the tag `vX.Y.Z`.

`.github/workflows/release.yml` checks that the tag matches `versionName` and that `CHANGELOG.md` has the section. It runs tests and lint, signs the APK from the `CIRVUE_KEYSTORE_BASE64`, `CIRVUE_KEYSTORE_PASSWORD`, `CIRVUE_KEY_ALIAS`, and `CIRVUE_KEY_PASSWORD` secrets, and runs `apksigner verify`. It publishes `cirvue-X.Y.Z.apk` and `SHA256SUMS.txt`, then deploys the website again. `v0.*` tags become pre-releases.

## Website

`site/` is a Next.js static export for GitHub Pages, built with Node 22+ and npm. See `site/README.md` and `site/AGENTS.md`.

```sh
cd site && npm ci && npm test && npm run typecheck && NEXT_PUBLIC_BASE_PATH=/cirvue npm run build
```

## Git

- Small, logical commits in Conventional Commits format.
- No agent, AI, or co-author attribution anywhere.
