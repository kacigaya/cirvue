<div align="center">

<picture><source media="(prefers-color-scheme: dark) and (max-width: 640px)" srcset="assets/readme/dark/banner-m.svg"><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/banner.svg"><source media="(max-width: 640px)" srcset="assets/readme/light/banner-m.svg"><img src="assets/readme/light/banner.svg" alt="Cirvue: A private alternative to Circle to Search" width="100%"></picture>

<a href="https://github.com/kacigaya/cirvue/releases"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/btn-download.svg"><img src="assets/readme/light/btn-download.svg" alt="Download APK"></picture></a>
<a href="docs/architecture.md"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/btn-architecture.svg"><img src="assets/readme/light/btn-architecture.svg" alt="Architecture"></picture></a>
<a href="docs/device-testing.md"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/btn-testing.svg"><img src="assets/readme/light/btn-testing.svg" alt="Device testing"></picture></a>

<picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/badge-device.svg"><img src="assets/readme/light/badge-device.svg" alt="On-device AI"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/badge-upload.svg"><img src="assets/readme/light/badge-upload.svg" alt="No image upload"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/badge-play.svg"><img src="assets/readme/light/badge-play.svg" alt="No Play services"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/badge-m3e.svg"><img src="assets/readme/light/badge-m3e.svg" alt="Material 3 Expressive"></picture>

</div>

<h2 id="features"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/h-features.svg"><img src="assets/readme/light/h-features.svg" alt="Features"></picture></h2>

<picture><source media="(prefers-color-scheme: dark) and (max-width: 640px)" srcset="assets/readme/dark/features-m.svg"><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/features.svg"><source media="(max-width: 640px)" srcset="assets/readme/light/features-m.svg"><img src="assets/readme/light/features.svg" alt="Features: circle to search, read text, name objects, camera and gallery, review first, and no image upload" width="100%"></picture>

<details>
<summary><b>All features</b></summary>

- Hold the power button to open Cirvue over any app. Cirvue becomes your digital assistant.
- Select what you want to search: draw a circle, drag a box, or tap a line of text.
- Search from a photo: use the camera or pick an image from your gallery.
- Copy text from the screen: pick the Text tool, tap or drag over lines, then Copy or Search. Copied text stays on your phone.
- Text recognition on the device with PP-OCRv6 (50 languages).
- Object recognition on the device when the selection has little text. Gemma 4 E2B names products, brands, places, and plants. SmolVLM2 is the small option.
- A result panel shows what Cirvue recognized. It says "Could be" when no text in the image confirms the name.
- Open the DuckDuckGo web, image, or shopping results.
- Product codes: Cirvue reads the digits under a barcode and searches for the code.
- Search by image: share the selected part with an app that you pick.
- Review: edit the query before the search opens. Cirvue always asks first when the query looks private.
- Up to three suggestions from the text in your selection.
- Material 3 Expressive with Material You colors, rounded icons, and the [Allo](https://allo.joshpuckett.me/) typeface (SIL Open Font License 1.1).

</details>

<h2 id="install"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/h-install.svg"><img src="assets/readme/light/h-install.svg" alt="Install"></picture></h2>

Download the APK from the [newest release](https://github.com/kacigaya/cirvue/releases), then open it on your phone. Early releases are pre-releases.

- Android 10 (API 29) or later.
- 64-bit ARM device (`arm64-v8a`).
- 8 GB of memory for the Full visual pack.

<h2 id="models"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/h-models.svg"><img src="assets/readme/light/h-models.svg" alt="Models"></picture></h2>

Cirvue does not include models in the APK. Download them from the home screen. Each file comes from a pinned revision, and Cirvue checks its SHA-256 before use.

| Pack | Model | Size | License |
|---|---|---|---|
| Text recognition | [PP-OCRv6 small](https://huggingface.co/PaddlePaddle/PP-OCRv6_small_rec_onnx) | 31 MB | Apache-2.0 |
| Visual recognition · Lite | [SmolVLM2-500M Q8_0](https://huggingface.co/ggml-org/SmolVLM2-500M-Video-Instruct-GGUF) | 546 MB | Apache-2.0 |
| Visual recognition · Full | [Gemma 4 E2B Q4_0](https://huggingface.co/ggml-org/gemma-4-E2B-it-GGUF) | 3.4 GB | Apache-2.0 |

Install one visual pack. Full gives better names and needs a phone with 8 GB of memory. Cirvue uses Full when both packs are installed. Without models, you type the query yourself.

<h2 id="privacy"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/h-privacy.svg"><img src="assets/readme/light/h-privacy.svg" alt="Privacy"></picture></h2>

- No account, no analytics, no ads, no telemetry.
- No Google Play services, Accessibility Service, root, or hidden APIs.
- Cirvue uploads no image. Only the text query goes to DuckDuckGo.
- An image leaves Cirvue only when you tap "Search by image" and pick an app in the Android share sheet. That app then follows its own privacy policy.
- A query with an email address, a long number, or a long text from your screen waits for you. You see it before it leaves the device.
- Screenshots and photos stay in memory. Cirvue drops them when the screen closes.
- Apps that block screenshots (`FLAG_SECURE`) stay blocked.
- Search opens in your browser through Custom Tabs. Cirvue adds no tracking parameters.

The app sends requests to these services:

| Service | Use | Data sent |
|---|---|---|
| [Hugging Face](https://huggingface.co/) | Model downloads | Requests for the model files |
| [DuckDuckGo](https://duckduckgo.com/) | Search | The text query |

<h2 id="build"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/h-build.svg"><img src="assets/readme/light/h-build.svg" alt="Build"></picture></h2>

Requirements: JDK 21, the Android SDK (compile SDK 37), and NDK `29.0.14206865`.

llama.cpp and [kit](https://github.com/kacigaya/kit) (the shared UI components) are Git submodules. Clone with submodules:

```sh
git clone --recursive https://github.com/kacigaya/cirvue.git
```

In an existing clone, run `git submodule update --init --recursive`.

kit is built from source with its own `local.properties`. Copy `local.properties` into `kit/`, or set `ANDROID_HOME`.

```sh
./gradlew :app:assembleDebug
./gradlew testDebugUnitTest
./gradlew :app:lintDebug
```

The debug APK is in `app/build/outputs/apk/debug/`.

<details>
<summary><b>Documentation</b></summary>

- [Architecture](docs/architecture.md): flow, modules, query generation, and limits.
- [Device testing](docs/device-testing.md): run Cirvue in an Android container.

</details>

<h2 id="limits"><picture><source media="(prefers-color-scheme: dark)" srcset="assets/readme/dark/h-limits.svg"><img src="assets/readme/light/h-limits.svg" alt="Limits"></picture></h2>

- 64-bit ARM only.
- Strongly rotated text reads less well.
- Tap selects the text line under your finger. Without text, it selects a square around the tap point.
- A recognized name can be wrong. Check it before you buy.
- Cirvue cannot find similar products or copies of an image by itself. Use "Search by image" for that.
- Cirvue reads the digits of a product code, not the bars. It reads no QR codes.

The README images use the [Google Sans Flex](https://github.com/google/fonts/tree/main/ofl/googlesansflex) typeface, under the SIL Open Font License 1.1.

Cirvue is free software under the [GNU General Public License v3.0 or later](LICENSE).
