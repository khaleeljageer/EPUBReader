# `:reader` — a minimal EPUB reader library for Android

A self-contained, production-grade EPUB reader you can drop into any Hilt-based Android app.
Built on the Readium Kotlin Toolkit 3.1.2, with a minimal Compose UI matching the
FreeTamilEbooks reader mockup (terracotta accent, Tamil chrome labels, four reading themes).

It replaces a heavy Readium-test-app-derived module with a clean Clean-Architecture + MVI
library: ~66 Kotlin files, no LCP/DRM, no audiobook service, no import pipeline — just an
excellent reflowable-EPUB reading experience.

For the internal design (layers, patterns, SOLID mapping, phase history), see
[`ARCHITECTURE.md`](ARCHITECTURE.md).

## Features

Reading: paginated navigator, exact-position resume, progress in the top bar.
Immersive mode: center-tap hides/shows chrome **and** the system bars together; edge taps turn
pages. Display: four themes (light/sepia/dark/black), font family incl. a Tamil face and a
dyslexia-friendly face, font size, line spacing, text alignment, margins — all applied live —
plus an in-reader brightness slider. Navigation: table of contents, full-text search
(snippets + count + tap-to-jump). Annotation: text-selection → four-color highlights, notes,
copy; a குறிப்புகள் (Marks) sheet with highlights / notes / bookmarks tabs. Read-aloud (வாசி):
play/pause, 0.5–2.5× speed, page-follow. Everything is per-book and gated by `ReaderFeatures`.

## Requirements

1. **Your `Application` is a Hilt app** (`@HiltAndroidApp`). The module contributes its bindings
   into `SingletonComponent`; it does not bootstrap Hilt itself.
2. **Core-library desugaring** is enabled in `:app` (Readium requires it):
   ```kotlin
   compileOptions { isCoreLibraryDesugaringEnabled = true }
   dependencies { coreLibraryDesugaring(libs.desugar.jdk.libs) }
   ```
3. **Three test-only catalog entries** (see `catalog-additions-phase0.toml`) if you run the
   module's tests: `kotlinx-coroutines-test`, `androidx-room-testing`, `robolectric`.
4. `compileSdk = 36` is held via catalog pins + a `resolutionStrategy.force` in this module's
   `build.gradle.kts` (core-ktx 1.17.0, lifecycle 2.9.4 / -compose).

Add the module to `settings.gradle.kts` and depend on it from `:app`:
```kotlin
// settings.gradle.kts
include(":reader")
// app/build.gradle.kts
implementation(project(":reader"))
```

## Integration (one call)

Launch the reader with the provided `ActivityResultContract`:

```kotlin
private val readerLauncher = registerForActivityResult(EpubReaderContract()) { result ->
    when (result) {
        is EpubReaderResult.Closed ->
            // result.lastLocatorJson is the final position — update your shelf's progress, etc.
            updateProgress(result.bookId, result.lastLocatorJson)
        EpubReaderResult.Cancelled -> Unit
    }
}

fun openBook(uri: Uri) {
    readerLauncher.launch(
        EpubReaderInput(
            bookId = "tirukkural",          // your stable id; scopes persistence
            uri = uri,                       // a content:// or file:// Uri (see asset note)
            config = EpubReaderConfig(
                startTheme = ReaderTheme.SEPIA,
                fontFamily = ReaderFontFamily.ORIGINAL,
                features = ReaderFeatures(tts = true, highlights = true),
            ),
        ),
    )
}
```

### Opening a bundled asset

Readium can't read `asset://` paths directly. If your EPUB ships in `assets/`, copy it to a
cache file first — the module gives you a one-liner:

```kotlin
val uri = EpubAssetCacheCopier.copyAssetToCache(
    context = context,
    assetPath = "books/tirukkural.epub",
    cacheFileName = "tirukkural",
)
readerLauncher.launch(EpubReaderInput(bookId = "tirukkural", uri = uri))
```

`content://` and `file://` Uris (e.g. from the Storage Access Framework or your own download
folder) work directly — no copy needed.

## Configuration reference

`EpubReaderConfig` — `accent` (ARGB Long, default terracotta `0xFFC75B39`), `startTheme`,
`displayStyle`, `fontFamily`, `fontSizePt` (15–30), `lineHeight`, `textAlign`, `margin`,
`features`, `servedAssetGlobs`. Every field has a sensible default; override only what you need.

`ReaderFeatures` — per-launch flags for `search`, `toc`, `bookmarks`, `highlights`, `notes`,
`tts`, `brightness`, `immersive`. All default to `true`.

## Persistence

Room-backed by default (`reader_db`), scoped by the `bookId` you pass in — reading position,
bookmarks, highlights/notes, and per-book display preferences all persist automatically. The
schema is exported to `schemas/` for reviewable migrations. To swap persistence (e.g. a
sync-backed store), reimplement the four repository interfaces and change the `@Binds` in
`di/RepositoryModule.kt` — nothing in `domain/` or `presentation/` changes.

## Tamil / custom fonts

Drop `.ttf`/`.otf` files into `src/main/assets/fonts/` (see that folder's `README.md` for the
expected filenames and OFL licensing). Baloo Thambi 2 (Tamil) and OpenDyslexic are pre-wired;
missing files degrade gracefully to a system face. To add another family, extend
`ReaderFontDeclarations.addBundledFontFamilies()` and `ReaderPreferenceMapper.toReadiumFontFamily()`.

## Tests

```
./gradlew :reader:testDebugUnitTest
```
Covers the preference mapper (both directions), the bookmark/highlight/preferences use cases,
the atomic bookmark-toggle DAO (Robolectric + real in-memory SQLite), and the MVI reducer.

## On-device verification checklist

This module was authored without a live Android build in the loop, so a handful of Readium
integration points are structurally faithful but unverified. In rough order of risk, confirm on
a real device/emulator first:

1. **TTS** (`AndroidTtsController`) — the most version-sensitive Readium surface; see its
   header. Nothing outside that file + its factory depends on the TTS API.
2. **Text selection + decorations** (`NavigatorFragmentHost`, `EpubNavigatorControllerImpl`) —
   `selectionActionModeCallback`, `decorationTemplates`, `addDecorationListener`.
3. **Passive tap zones** (`TapZoneOverlay`) — verify link taps still work through the overlay.
4. **Navigator page-turn signatures** (`EpubNavigatorControllerImpl`) — `go/goForward/goBackward`.
5. **SavedStateHandle extras** (`ReaderViewModel`) — relies on the default factory seeding from
   the launch Intent; always launch via `EpubReaderContract`.

Each is flagged in-code at its call site with what to check.
