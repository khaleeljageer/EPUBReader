# `:reader` — a minimal, reusable EPUB reader module

A production-oriented rewrite of the heavy `:epub` module. It keeps the one thing Readium
actually does for you — reflowable EPUB rendering via `EpubNavigatorFragment` — and wraps it in a
small Compose UI that matches the FTE mockup. Everything that made `:epub` heavy is gone.

## What changed vs the old `:epub` module

The old module is the Readium **test-app**, package-renamed. This module drops all of it:

| Cut | Why |
|---|---|
| `readium-lcp` + LCP dialogs / content protections | FTE books are open; DRM isn't needed |
| `media3` bundle + `MediaService*` | only needed for the audiobook player |
| Room (`AppDatabase`, DAOs, `BookRepository`) | the library no longer owns storage — the host does, via `EpubReaderStore` |
| `CoverStorage`, `PublicationRetriever`, import flow | catalog/import is the app's concern, not the reader's |
| `paging`, `SearchPagingSource`, search `Fragment`/adapter | search is a few coroutine calls + a Compose list |
| XML layouts, `BottomSheetDialogFragment`s, `OutlineFragment`s | replaced by Compose chrome + `ModalBottomSheet` |

Net dependency surface: `readium-shared`, `readium-streamer`, `readium-navigator` (+ optional
`readium-navigator-media-tts`), AndroidX, Compose. That's it.

## Architecture (one screen, three layers)

```
api/      EpubReaderConfig, EpubReaderContract, EpubReaderActivity   ← public front door
ui/       EpubReaderScreen + chrome (top bar, toolbar, sheets)       ← the mockup, in Compose
          NavigatorFragmentHost                                      ← Compose↔Fragment bridge
engine/   ReadiumServices, EpubOpener, EpubReaderViewModel,
          ReaderPreferenceMapper, ReaderUiState                      ← Readium lives only here
store/    EpubReaderStore (+ InMemory default)                       ← persistence seam, host-owned
```

Key idea: **Readium types never reach the UI** except `Locator`/`Decoration`, which the navigator
genuinely needs. The chrome renders plain data (`TocEntry`, `SearchResult`, `StoredHighlight`).

### Why a Fragment is still in here

Readium 3.1.2 ships **no Compose EPUB navigator**. `EpubNavigatorFragment` is a WebView-paginated
renderer and is the only supported way to display a reflowable EPUB. `NavigatorFragmentHost`
commits it into a `FrameLayout` inside `AndroidView` and overlays the Compose chrome on top. This
is the standard, supported integration — not a workaround to be removed later.

## Integrating into an app (the whole thing)

**1. Settings + module**

```kotlin
// settings.gradle.kts
include(":reader")
```

**2. Provide storage once** (Application.onCreate). Use the in-memory default to start, then swap
for a Room-backed `EpubReaderStore`:

```kotlin
EpubReaderEntryPoint.storeProvider = { ctx -> RoomReaderStore(ctx) } // or InMemoryReaderStore()
```

**3. Launch the reader from anywhere**

```kotlin
val open = registerForActivityResult(EpubReaderContract()) { /* reader closed */ }

open.launch(
    EpubReaderInput(
        bookId = book.id,
        uri = book.fileUri,                       // content:// or file://
        config = EpubReaderConfig(                // all optional; FTE defaults shown
            accent = 0xFFC75B39,
            startTheme = ReaderTheme.LIGHT,
            features = ReaderFeatures(tts = false) // trim capabilities per app
        )
    )
)
```

That's the entire integration. No DI required (Hilt optional — see below).

### Prefer your own back stack / Compose graph?

Skip the Activity and host the screen directly:

```kotlin
val vm: EpubReaderViewModel = viewModel {
    EpubReaderViewModel(app, bookId, uri, config, store)
}
EpubReaderScreen(vm = vm, onBack = navController::popBackStack)
```

The host **must** be a `FragmentActivity` (it is — `ComponentActivity`'s subclass) because the
navigator commits through `supportFragmentManager`.

## The display-settings → Readium mapping

`ReaderPreferenceMapper` is the single source of truth and is unit-testable in isolation:

| Mockup control (காட்சி) | `EpubPreferences` field |
|---|---|
| தீம் light/sepia/dark/black | `theme` (black = dark + `backgroundColor` black) |
| எழுத்து அளவு 15–30 | `fontSize` (pt/16 ≈ multiplier) |
| எழுத்துரு | `fontFamily` |
| வரி இடைவெளி | `lineHeight` |
| சீரமைப்பு | `textAlign` |
| ஓரம் | `pageMargins` (0.5–2.0) |

## Persistence

`EpubReaderStore` is the only contract. A Room implementation is ~3 entities (highlight, bookmark,
locator) + a DAO mapping the data classes in `store/`. Locators are stored as
`Locator.toJSON().toString()` so your DB never imports Readium types.

**Persisting preferences** (optional): serialize the active `EpubPreferences` with Readium's
built-in serializer and stash it via `store.savePreferencesJson`:

```kotlin
val json = EpubPreferences.toJsonString(vm.currentEpubPreferences()) // kotlinx.serialization
```

## What's wired vs. what to finish on-device

This module is a complete, coherent skeleton that compiles against Readium 3.1.2. Three pieces are
intentionally left as clearly-marked hooks because they need a real device/WebView to verify:

1. **Selection → highlight popover.** Wire `EpubNavigatorFragment`'s selection (`currentSelection()`
   / `selectionActionModeCallback` in `Configuration`) to call `vm.addHighlight(...)`. The store,
   decorations, and the popover colors (`HighlightSwatches`) are all in place.
2. **TTS (`வாசி`).** Add `readium-navigator-media-tts`, build a `TtsNavigatorFactory(publication)`,
   and drive the `TtsBar` from its state. The toolbar button calls `onTts` — point it there.
3. **Brightness slider.** Drive `window.attributes.screenBrightness` from the display sheet.

Everything else — opening, pagination, resume-position, TOC, search, bookmarks, theming, the four
sheets, the Compose↔Fragment bridge — is implemented.

## Hilt (optional)

If the app uses Hilt, provide `EpubReaderStore` and an `AssistedFactory` for the ViewModel instead
of `EpubReaderEntryPoint`. The module has no Hilt dependency so it stays usable from any app.
