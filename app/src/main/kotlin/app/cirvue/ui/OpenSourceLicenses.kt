package app.cirvue.ui

import androidx.annotation.RawRes
import app.cirvue.R
import app.kit.ui.LicenseEntry
import app.kit.ui.LicenseGroup

/** One license kind: its [name], a [short] name for summaries, its text in res/raw, and the components under it. */
class License(val name: String, val short: String, @RawRes val text: Int, val entries: List<LicenseEntry>) {
    val group get() = LicenseGroup(name, entries)
}

/**
 * Every runtime component, from `./gradlew :app:dependencies --configuration releaseRuntimeClasspath`
 * (licenses from each POM), plus the llama.cpp code the app compiles, the downloadable models, and the font.
 * Update it when a runtime dependency changes.
 */
val OpenSourceLicenses = listOf(
    License(
        "Apache License 2.0", "Apache 2.0", R.raw.license_apache_2_0,
        listOf(
            LicenseEntry("Jetpack Compose and Material 3", "BOM 2026.12.00"),
            LicenseEntry("AndroidX Activity", "1.13.0"),
            LicenseEntry("AndroidX Annotation", "1.10.0"),
            LicenseEntry("AndroidX Arch Core", "2.2.0"),
            LicenseEntry("AndroidX Autofill", "1.0.0"),
            LicenseEntry("AndroidX Browser", "1.10.0"),
            LicenseEntry("CameraX", "1.7.0"),
            LicenseEntry("AndroidX Collection", "1.6.0"),
            LicenseEntry("AndroidX Concurrent", "1.1.0"),
            LicenseEntry("AndroidX Core", "1.19.1"),
            LicenseEntry("AndroidX CustomView PoolingContainer", "1.0.0"),
            LicenseEntry("AndroidX Emoji2", "1.7.0"),
            LicenseEntry("AndroidX ExifInterface", "1.4.2"),
            LicenseEntry("AndroidX Graphics", "1.1.0 · 1.0.1"),
            LicenseEntry("AndroidX Interpolator", "1.0.0"),
            LicenseEntry("AndroidX Lifecycle", "2.11.0"),
            LicenseEntry("Navigation 3", "1.2.2"),
            LicenseEntry("AndroidX NavigationEvent", "1.1.1"),
            LicenseEntry("AndroidX ProfileInstaller", "1.4.0"),
            LicenseEntry("AndroidX SavedState", "1.5.0"),
            LicenseEntry("AndroidX Startup", "1.1.1"),
            LicenseEntry("AndroidX Tracing", "1.3.0"),
            LicenseEntry("AndroidX VersionedParcelable", "1.1.1"),
            LicenseEntry("AndroidX Window", "1.5.0"),
            LicenseEntry("AutoValue Annotations", "1.6.3"),
            LicenseEntry("Dagger", "2.59"),
            LicenseEntry("Error Prone Annotations", "2.26.1"),
            LicenseEntry("FindBugs JSR 305", "3.0.2"),
            LicenseEntry("Guava", "33.2.1"),
            LicenseEntry("Jakarta Inject", "2.0.1"),
            LicenseEntry("javax.inject", "1"),
            LicenseEntry("JetBrains Java Annotations", "23.0.0"),
            LicenseEntry("JSpecify", "1.0.0"),
            LicenseEntry("Kotlin standard library", "2.5.0"),
            LicenseEntry("Kotlin coroutines", "1.11.0"),
            LicenseEntry("kotlinx atomicfu", "0.28.0"),
            LicenseEntry("kotlinx.serialization", "1.7.3"),
            LicenseEntry("PP-OCRv6 small", "ONNX"),
            LicenseEntry("SmolVLM2-500M", "Q8_0 GGUF"),
            LicenseEntry("Gemma 4 E2B", "Q4_0 GGUF"),
        ),
    ),
    License(
        "MIT License", "MIT", R.raw.license_mit,
        listOf(
            LicenseEntry("llama.cpp", "v0.9.0"),
            LicenseEntry("ONNX Runtime", "1.28.0"),
            LicenseEntry("Checker Framework Qualifiers", "3.42.0"),
            LicenseEntry("stb_image", "2.30"),
            LicenseEntry("rotate-bits", "llama.cpp v0.9.0"),
        ),
    ),
    License(
        "MIT No Attribution", "MIT-0", R.raw.license_mit_0,
        listOf(LicenseEntry("miniaudio", "0.11.26")),
    ),
    License(
        "BSD 3-Clause License", "BSD 3-Clause", R.raw.license_bsd_3_clause,
        listOf(LicenseEntry("CameraX Core", "1.7.0")),
    ),
    License(
        "SIL Open Font License 1.1", "OFL 1.1", R.raw.license_ofl_1_1,
        listOf(LicenseEntry("Allo", "1.204")),
    ),
    License(
        "Public domain", "Public domain", R.raw.license_public_domain,
        listOf(LicenseEntry("SHA-256 by Igor Pavlov", "2010-06-11")),
    ),
)

/** Splits a license file into paragraphs at blank lines and joins each paragraph's wrapped lines. */
fun licenseParagraphs(text: String): List<String> =
    text.split(Regex("""\n\s*\n""")).map { it.lines().joinToString(" ") { line -> line.trim() }.trim() }.filter { it.isNotEmpty() }
