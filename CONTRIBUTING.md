# Contributing

Use the [issue tracker](https://github.com/kacigaya/cirvue/issues) for bugs and feature requests. Use [SECURITY.md](SECURITY.md) for security problems. Do not put screenshots of private content, credentials, or signing keys in issues, logs, or test fixtures.

## Set up

1. Install JDK 21 and the Android SDK with platform 37.2, NDK `29.0.14206865`, and CMake.
2. Clone with `git clone --recursive`, or run `git submodule update --init --recursive`. llama.cpp is a submodule at `vlm/src/main/cpp/llama.cpp`, and kit at `kit`.
3. Set `sdk.dir` in an untracked `local.properties` file, and copy it into `kit/`. Or set `ANDROID_HOME`.
4. Read [the architecture](docs/architecture.md).
5. Run `./gradlew :app:assembleDebug`.

Use the Gradle wrapper (`./gradlew`). `gradle/wrapper/gradle-wrapper.properties` sets the Gradle version. `gradle/libs.versions.toml` sets the AGP, Kotlin, NDK, and library versions. Only `arm64-v8a` is built.

## Make a change

1. Keep the change focused. Discuss large features and new dependencies in an issue first.
2. Follow the privacy rules in [AGENTS.md](AGENTS.md). Add no new path for an image to leave the phone, and do not write images to storage.
3. Add focused tests for changed behavior. Tests do not use the network.
4. Update the README, the docs, and the `## Unreleased` section of [CHANGELOG.md](CHANGELOG.md) when behavior changes.
5. Use Conventional Commits for commit messages.

## Verify and submit

1. Run `./gradlew testDebugUnitTest lintDebug assembleDebug`.
2. If you change OCR code, run the device test in `ocr/src/androidTest` on an arm64 device. Stage the OCR models on the device first, and pass their folder as the `modelDir` instrumentation argument. See [device testing](docs/device-testing.md).
3. Open a pull request with the problem, the resulting behavior, and the checks you ran. State any check that you could not run.

Do not commit `local.properties`, signing keys, passwords, models, or unrelated changes.

Contributions use the project's [GPL-3.0-or-later license](LICENSE). Keep the license notices of bundled fonts.
