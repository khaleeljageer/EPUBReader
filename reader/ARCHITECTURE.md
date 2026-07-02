# `:reader` — Architecture

A self-contained, production-grade minimal EPUB reader, integrable as a library into any
Hilt-based Android app. Built on the Readium Kotlin Toolkit 3.1.2.

## Layers (Clean Architecture)

```
presentation/   Compose UI · ReaderViewModel (MVI) · ReaderState / Intent / Effect
      │  intents ↓            ↑ state
domain/         UseCases · repository interfaces · NavigatorController / TtsController
      │                        ↑ implemented by
data/           Room stores · Readium services · navigator + TTS controller impls · mappers
```

- **domain** depends on nothing Android-UI. It may reference Readium *shared* model types
  (`Locator`, `Publication`) because those are genuinely the reader's domain vocabulary; it
  never references the navigator `Fragment` or Android views.
- **presentation** talks to domain only through use cases and the controller interfaces.
- **data** implements the domain interfaces and owns Room, Readium's opening/parsing services,
  and the Readium TTS engine.
- **One deliberate exception:** `presentation/ui/NavigatorFragmentHost.kt` — the Compose↔Fragment
  interop composable — imports `EpubNavigatorFragment` and `EpubNavigatorFactory` directly.
  Committing a Fragment into a `FragmentManager` from Compose has no interface-based escape
  hatch; the composable's entire job is to build the concrete fragment, then immediately wrap
  it in `data/navigator/EpubNavigatorControllerImpl` and hand out only the
  `NavigatorController` interface. Everything above that function — the Phase 3 ViewModel,
  every use case, all of domain — never sees the fragment.

## Patterns

- **MVI** in presentation — one immutable `ReaderState`, discrete `ReaderIntent`s, one-shot
  `ReaderEffect`s. Fits a reader's many small actions (page-turn, toggle-chrome, change-font).
- **Repository** in data — Room-backed by default, swappable.
- **Bridge** for the navigator — the ViewModel holds a `NavigatorController` interface; the
  Compose host owns the actual `EpubNavigatorFragment` and implements the interface. The
  ViewModel never references a Fragment (no lifecycle leak, fully unit-testable).

## SOLID

| | Applied as |
|---|---|
| SRP | One use case per action; the ViewModel only reduces intents to state. |
| OCP | New feature = new use case + intent + `ReaderFeatures` flag; existing code untouched. |
| LSP | `RoomReaderStore` and `InMemoryReaderStore` are interchangeable behind the store ifaces. |
| ISP | Storage is split into `ReadingPositionStore`, `BookmarkStore`, `HighlightStore`, `PreferencesStore`. |
| DIP | Use cases depend on interfaces (`NavigatorController`, `TtsController`, repositories, dispatchers), all Hilt-injected. |

## Host requirements

1. The host `Application` is annotated `@HiltAndroidApp`.
2. The host adds the three test-only catalog entries (see `catalog-additions-phase0.toml`)
   and enables `isCoreLibraryDesugaringEnabled` in `:app` (already required by Readium).
3. `compileSdk = 36` is held via catalog pins + a `resolutionStrategy.force` safety net in
   this module's `build.gradle.kts` — as of Phase 3 this also pins
   `androidx.lifecycle:lifecycle-runtime-compose:2.9.4` directly (no catalog alias exists for
   it yet; needed for `collectAsStateWithLifecycle` in `EpubReaderActivity`).
4. `EpubReaderActivity` must be launched via `EpubReaderContract` (`registerForActivityResult`),
   not by hand-building an `Intent` — `ReaderViewModel` relies on `ComponentActivity`'s default
   `ViewModelProvider.Factory` seeding `SavedStateHandle` from `activity.intent?.extras`
   (true since AndroidX Activity 1.7+; the catalog pins 1.11.0). This is the one piece of
   Phase 3 not verified against a live build in this environment — flagged in
   `ReaderViewModel.kt`'s header comment as the first thing to check on-device.

The module contributes its Hilt bindings into `SingletonComponent`; no `@HiltAndroidApp`
lives in the library.

## Delivery roadmap (phased)

- **Phase 0 — foundation (delivered):** build config, DI qualifiers + `DispatchersModule`,
  public `EpubReaderConfig` API, ProGuard, manifest, catalog delta.
- **Phase 1 — domain + data (delivered):** models, split repository interfaces, Room DB
  (entities, DAOs, migrations), Room-backed + in-memory repositories, `ReaderPreferenceMapper`,
  Hilt database + repository modules.
- **Phase 1.5 — atomic bookmark toggle (delivered):** `BookmarkDao.toggle()` wraps the
  check-and-write in a single `@Transaction`; `BookmarkRepository.toggleBookmark()` replaces
  the two-call race in `ToggleBookmarkUseCase`. Applied to both the Room and in-memory (mutex
  guarded) implementations.
- **Phase 2 — publication + navigator bridge (delivered):** `ReadiumServices`,
  `PublicationRepository`/`PublicationRepositoryImpl` (Uri → Asset → Publication, mapped to
  `OpenPublicationResult`), `EpubAssetCacheCopier` (host utility for the asset:// constraint),
  `NavigatorController` domain interface, `EpubNavigatorControllerImpl` (callback→coroutine
  bridge for go/goForward/goBackward), and `NavigatorFragmentHost` (the Compose↔Fragment
  interop composable that constructs and publishes the controller).
- **Phase 3 — MVI ViewModel (delivered):** `ReaderState`/`ReaderIntent`/`ReaderEffect`,
  `ReaderViewModel` (`@HiltViewModel`) wired to every Phase 1/2 use case plus
  `NavigatorController`, `EpubReaderInput`/`EpubReaderResult`/`EpubReaderContract`, and
  `EpubReaderActivity` — a real, functional (if chrome-less) reading screen: loading, error +
  retry, and a full-screen `NavigatorFragmentHost` once the publication opens. Phase 4 adds
  chrome on top without changing this screen's structure.
- **Phase 4 — chrome + immersive (delivered):** `ReaderTopBar` (back, title/chapter, bookmark
  toggle), `ReaderBottomToolbar` (all 4 mockup icons rendered now — TOC/Marks/TTS shown
  disabled rather than as dead buttons until Phases 5-7 wire them, so the layout never shifts
  later), `DisplaySheet` (theme, font family, font size, line-height, text-align, margin,
  brightness — all live via the pipeline wired in Phases 1-3), `TapZoneOverlay` (passive,
  non-consuming 3-zone tap detection — see its file header for why non-consuming matters), and
  `ImmersiveSystemBarsEffect`/`BrightnessOverrideEffect` (window-level side-effects driven
  purely off `ReaderState`). Page-turns are driven explicitly through
  `NavigatorController.goForward/goBackward` (new `ReaderIntent.GoForward`/`GoBackward`)
  rather than relying on any built-in navigator tap behavior.
- **Phase 5 — navigation (delivered):** `TocSheet` (flattened, depth-indented table of
  contents, built once from `Publication.tableOfContents()` on load) and `SearchSheet`
  (debounced query → `Publication.search()`, incremental `SearchIterator` paging capped at 500
  results, snippet + running count, tap-to-jump). Both reuse `NavigatorController.go(locator)`
  to jump. The previously-disabled TOC toolbar icon and top-bar search icon are now wired.
  Bookmark *navigation* (jumping to a saved bookmark from a list) is deliberately deferred to
  Phase 6's Marks sheet, which is where the mockup's bookmark list actually lives — flagged
  here since the original roadmap line for this phase read "TOC, search, bookmarks" and this
  is a scoping clarification, not a dropped feature.
- **Phase 6 — annotation (delivered):** selection→highlight via the navigator's selection
  action menu (`HighlightSelectionActionModeCallback`) → `currentSelection()` → `HighlightPopover`
  (4 color swatches + note + copy, plus remove when editing an existing highlight); decoration
  rendering through `NavigatorController.applyHighlightDecorations()` (reapplied on every
  highlights-set change and on navigator-ready); tap-an-existing-highlight via a
  `DecorableNavigator.Listener`; `NoteEditorSheet`; and `MarksSheet` (tabbed
  highlights/notes/bookmarks — where bookmark browsing/jump/delete lands, as flagged in Phase 5).
  Recolor-in-place uses a dedicated `RecolorHighlightUseCase`. The குறிப்புகள் toolbar icon and
  top-bar search icon are now both live; only வாசி (TTS) remains disabled. Copy routes through a
  `ReaderEffect.CopyToClipboard` handled by the Activity (which has `Context`).
- **Phase 7 — TTS + Tamil typography (delivered):** `TtsController` + `TtsControllerFactory`
  domain interfaces, `AndroidTtsController`/`AndroidTtsControllerFactory` wrapping Readium's
  TTS navigator (heavily caveated — least-verified file in the module), `TtsBar` (play/pause +
  0.5–2.5× speed), page-follow (the spoken passage drives `NavigatorController.go`), and the
  வாசி toolbar icon. Typography: `addBundledFontFamilies()` registers "Baloo Thambi 2" (Tamil)
  and "OpenDyslexic" via `addFontFamilyDeclaration`, served through a `fonts/.*` glob;
  `assets/fonts/README.md` documents the drop-in filenames + OFL licensing; the Display sheet's
  Dyslexic font option (omitted in Phase 4) is now live. All four toolbar items are wired.
- **Phase 8 — tests + README (delivered):** unit tests for `ReaderPreferenceMapper` (both
  directions incl. BLACK→DARK+bg and font-size clamping), the bookmark/highlight/preferences
  use cases (against the in-memory repositories as fakes), the atomic bookmark-toggle DAO
  (Robolectric + real in-memory SQLite), and the MVI reducer (`ReaderViewModelTest`, Robolectric,
  exercising the failure-open path + chrome/sheet/brightness/marks/display/retry intents via
  hand-written fakes for the publication repo, navigator, and TTS factory). Top-level `README.md`
  with one-call integration, the asset-copy path, config reference, and an on-device
  verification checklist ranking the unverified Readium integration points by risk.

The module is feature-complete against the mockup. Remaining work is on-device verification of
the flagged Readium integration points (README §"On-device verification checklist") and dropping
in the bundled Tamil/dyslexic font files.
