# Ebook Reader — phased build plan

Source of truth: `CLAUDE.md` (spec) + the design export in `~/Downloads/Ebook Reader UI-project`
(7 artboards at 390 × 844: Main, Appearance, Contents, Search, Selection, Note, Listen).

Each phase ends with `./gradlew assembleDebug testDebugUnitTest lint ktlintCheck` green, ready to commit, and a
manual check on a device with the two bundled Tamil EPUBs (`app/src/main/assets/*.epub`) plus one English EPUB.
Don't start the next phase while the build or tests fail.

---

## Starting point (as found on 2026-11-29)

- `:app`: Compose shell with Hilt, two "Open Book" buttons and nothing wired up. Namespace `com.example.sampleepub`.
- `:reader`: the earlier Compose implementation (`com.jskaleel.reader`, phases 1–8) has been **deleted in the
  working tree** and replaced by an untracked copy of the **Readium test app** (`com.jskaleel.epub`, about 8.9k lines:
  View/Fragment based, LCP/DRM, catalog, XML layouts). That doesn't match CLAUDE.md (Compose, feature modules, no DRM).
- The four Tamil fonts are already in `reader/src/main/assets/fonts/`.
- Version catalog: Readium **3.1.2** (latest on Maven Central is **3.4.0**), `readium-lcp` in the bundle, Retrofit/OkHttp
  listed, minSdk 26 (CLAUDE.md says 24), compileSdk 37.

**Approach:** build the reader as one reusable library module (`:reader`, `com.jskaleel.epub`) with `:app` as a sample host. Use the Readium test-app copy only as reference code
(navigator fragment hosting, `MediaService`, TTS view model, search paging) and delete it from the build in Phase 0.

---

## Phase 0: Project foundation

**Goal:** an empty multi-module project that builds, with the toolchain and conventions in place.

- Create the modules from CLAUDE.md §4: `core:designsystem`, `core:data`, `core:reader`, `feature:library`,
  `feature:reader`, `feature:appearance`, `feature:contents`, `feature:search`, `feature:notes`, `feature:listen`.
- Add convention plugins in `build-logic/` (android-library, compose, hilt, room) so module build files stay short
  and have no hard-coded versions.
- Version catalog: Readium → 3.4.0; remove `readium-lcp`, Retrofit, OkHttp, Coil network (v1 is offline only);
  add Turbine, Robolectric, ktlint, detekt, Media3 `session`/`common`, Inter.
- Settle minSdk (24 per the spec, or keep 26; see Decisions).
- Remove the old `:reader` module. Move the four fonts to `core/designsystem` (`res/font/`) and to the reader assets
  (`assets/fonts/`). Add `assets/licenses/` with the OFL/GPL texts.
- App: single activity, edge-to-edge, `NavHost` with empty destinations, Hilt `Application`.
- Auto Backup rules that include the Room DB and DataStore.

**Exit:** `assembleDebug`, `ktlintCheck` and `detekt` pass; the app launches to an empty Library screen.

## Phase 1: Design system (`core:designsystem`)

- `ReadingTheme` enum (Paper, Sepia, Mint, Dusk, Night) with every colour from §5.1, accent and accent tint,
  selection colour, plus `toColorScheme()`.
- `HighlightColor` (Yellow/Green/Blue/Pink): swatch, light fill, dark fill and name (§5.2); search-hit colour.
- Typography: Inter UI + Hind Madurai for Tamil, tokens `titleMedium`, `bookTitle`, `body`, `label`, `caption`,
  `overline`, `bookExcerpt`. `BookFont` enum for the 4 fonts (asset path + `FontFamily`).
- Spacing, radius, elevation and motion tokens (320 ms page turn, 200 ms TTS fade, the "remove animations" check).
- Shared components: `SettingStepper` (hold-to-repeat 400/120 ms, value rounded to the step, disabled ends,
  live-region announcements, content descriptions), `SettingGroup`, `ThemeSwatch`, `FontChip`, `ColorDot`,
  `PillButton`, `ReaderIconButton` (48 dp target).
- A `@PreviewParameter` provider that renders every component in all 5 themes.

**Tests:** stepper rounding and clamping, contrast ≥ 4.5:1 for each theme's text and muted text (unit test computing
the WCAG ratio).

## Phase 2: Data layer (`core:data`)

- Room: `Book`, `Bookmark`, `Highlight`, `RecentSearch` (§7), `bookId` indexed, exported schema, type converters.
  DAOs return `Flow`.
- Repositories: `LibraryRepository`, `BookmarkRepository`, `HighlightRepository` (note ⇒ Notes tab),
  `RecentSearchRepository` (keeps the last 10 per book), `PositionRepository`.
- DataStore `ReaderSettingsRepository`: `ReaderSettings` with defaults from §6.2 and Tamil defaults from §11
  (line height 1.8, minimum 1.6, no negative letter spacing), TTS speed/pitch/voice per language.
- App-level models (`BookLocation` wraps the locator JSON) so no Readium types leak out of `core:reader`.

**Tests:** in-memory Room DAO tests (Robolectric), repository tests with Turbine, settings defaults and clamping.

## Phase 3: Reader core (`core:reader`)

- `PublicationOpener`: AssetRetriever + PublicationOpener (streamer), errors mapped to app errors so a malformed EPUB
  never crashes.
- `ReaderSettingsMapper` → `EpubPreferences`: theme colours, `fontFamily` (the 4 declared fonts), `fontSize` ratio
  (18 sp = 1.0), `lineHeight`, `letterSpacing` factor, `pageMargins` factor, `textAlign`, `publisherStyles = false`
  when needed, hyphenation off for Tamil. Check each conversion against the Readium 3.4 docs.
- `EpubNavigatorFactory` with `FontFamilyDeclaration`s for the 4 asset fonts, an Android-side `servedAssets` config,
  and content insets (84/64 dp).
- `ReaderEngine` facade: `currentLocation: Flow<BookLocation>`, `go(location)`, `goForward/Backward(animated)`,
  `submit(settings)`, positions/progression, `tableOfContents`, decorations API (groups `highlights`, `search`, `tts`),
  selection listener.
- Stub hosting via `AndroidFragment` so the next phase can drop it into Compose.

**Tests:** `ReaderSettingsMapper` (every unit conversion and edge value); opening a bundled sample EPUB in a
Robolectric or instrumented test.

## Phase 4: Reader screen + minimal library (features 2, 4)

- Minimal Library: list of the bundled sample EPUBs plus already-imported books, so there's something to open.
- `ReaderScreen`: full-bleed navigator, top bar (Back · title/author · Contents · Search · Bookmark · "Aa"), bottom
  bar (position slider · "Chapter N · Page x of y" · Listen pill), page counter, bookmark ribbon.
- Gestures: horizontal swipe (Readium paginated), tap zones 28/44/28 % mirrored for RTL, kept clear of
  `systemGestures` insets, bars show/hide with immersive mode, volume-key paging (setting), no animation when
  animations are off, keep TalkBack users' bars visible.
- Bookmark toggle on the current locator (filled accent icon, switching content descriptions).
- Position: save debounced on page change and in `onStop`, restore on open; update `Book.progression`.
- System-bar icon contrast from the theme; predictive back.

**Tests:** tap-zone logic (LTR/RTL, edge insets), ViewModel bookmark toggle with fakes. **Feature check:** 2 and 4 (toggle/ribbon).

## Phase 5: Appearance sheet (features 8–13)

- `ModalBottomSheet` without a scrim, max ~600 dp, scrollable; header Appearance · Reset · Done.
- Background swatches, font chips ("தமிழ்" in each font), steppers (size 14–28, line 1.2–2.2, letter −0.5–2.0,
  margins 12–56), alignment `SingleChoiceSegmentedButtonRow`.
- Live apply: `submitPreferences` on each change, debounced ~60 ms while a button is held; tapping the page closes the
  sheet without turning it; Reset restores the defaults (Tamil-aware).
- Previews in all 5 themes.

**Exit:** each change repaints the page behind the sheet in < 150 ms and survives a restart.

## Phase 6: Selection bar, highlights and notes (features 3, 5)

- Custom `SelectableNavigatorFragment.Listener` / action-mode replacement: a dark floating bar (#1F1F1F, 16 dp,
  pointer) placed above or below the selection, with 4 colour dots · Note · Copy · Speak · Search.
- Save `Highlight` (locator with text before/highlight/after) and render it through the `highlights` decoration group;
  tap an existing highlight → the same bar with the colour ringed + Delete + Edit note.
- `NoteEditorSheet` (scrim 38 %): quote box, note field, colour swatches, "Also bookmark this page"; a note always has
  a highlight; note marker after highlights that have notes.
- Speak and Search are stubs that hook into Phases 8 and 9.

**Tests:** highlight repository create/update/delete, note ⇒ highlight invariant.

## Phase 7: Contents screen (features 1, 3, 4, 5)

- Header (cover 52 × 76, title, "Author · N chapters", "Reading Chapter N", Close).
- 4 tabs with counts: Contents (nested TOC, indented 16 dp per level, current chapter tinted, page numbers from
  positions), Bookmarks (swipe/long-press delete + Undo), Notes (tap = go, long-press = edit/delete),
  Highlights (colour filter chips + empty state).
- Footer: "Go to page…" dialog, "Export notes" → Markdown via the share sheet.
- Two-pane list-detail at ≥ 840 dp.

**Tests:** export formatter, TOC flattening/indent levels, current-chapter detection.

## Phase 8: Search (feature 6)

- Search field (keyboard up), scope chips (Whole book / This chapter / Notes & highlights / Match whole word),
  "N results in M chapters", results grouped by chapter with the term marked + "Page n".
- Readium `SearchService` through Paging 3, 300 ms debounce, cancel on query change; the Notes & highlights scope
  queries Room. NFC normalisation, case and diacritics ignored.
- Tap a result → go to it + temporary `search` decoration, cleared when leaving the page. Recent searches (last 10).
- Wire the selection bar's Search action.

**Tests:** normaliser (Tamil NFC, diacritics), whole-word filter, recent-search trimming.

## Phase 9: Listen / TTS (feature 7)

- `TtsNavigator` + `AndroidTtsEngine` in a Media3 `MediaSessionService`: notification, lock-screen controls,
  audio focus, pause when headphones are unplugged (becoming-noisy).
- `ListenScreen`: read-along text with the current sentence tinted (200 ms fade), auto-scroll to ~⅓ down,
  tap a sentence to jump, Highlight checkbox; `tts` decoration mirrored in the Reader.
- Player sheet: progress + "Sentence x of y · Page x of y" + Reset, transport, Speed/Pitch steppers,
  voice grid (filtered to the book locale, not-installed voices excluded, Online first, "Voice 1…n",
  High quality, offline handling). Switching voice while playing restarts the **same** sentence.
- No-voice state with a button to the system TTS settings; settings remembered per language.
- When playback stops, the Reader goes to the last spoken page. Wire the selection bar's Speak action.

**Tests:** voice sorting/labelling/filtering, speed/pitch stepping, the restart-on-change logic with a fake engine.

## Phase 10: Library and import

- Grid/list sorted by last opened: cover, title, author, progress bar.
- SAF picker (`application/epub+zip`) with persistable permission; `ACTION_VIEW`/`SEND` intent filters;
  metadata and cover extraction; duplicate detection by stable id; error screen for malformed files.

## Phase 11: Hardening and definition of done

- Accessibility pass: TalkBack reaches every control, content descriptions, selected/toggle semantics, 48 dp targets,
  font scale in the chrome.
- Tablets/foldables (680 dp reading column, Contents two-pane), landscape, 360–600 dp widths.
- Performance: cold open of a 5 MB EPUB < 1.5 s, no dropped frames while swiping (Macrobenchmark/baseline profile),
  settings repaint < 150 ms.
- Keep-screen-awake timeout, strings externalised (ready for `values-ta`), Compose UI tests for each screen,
  visual comparison against the canvas in all 5 themes.
- Run the §15 checklist on an Android 10+ device with a Tamil and an English EPUB.

---

## Feature → phase map

| # | Feature | Phase |
|---|---------|-------|
| 1 | Table of contents | 7 |
| 2 | Swipe page turning | 4 |
| 3 | Notes | 6, 7 |
| 4 | Bookmarks | 4, 7 |
| 5 | Highlights | 6, 7 |
| 6 | Search | 8 |
| 7 | Text-to-speech | 9 |
| 8–13 | Font, size, padding, alignment, spacing, theme | 3 (mapping), 5 (UI) |

## Decisions (settled 2026-11-29)

1. The deleted `com.jskaleel.reader` code stays gone. The untracked Readium test-app copy now lives in
   `reference/readium-testapp/` (git-ignored, outside the build), kept only as reference code.
2. **minSdk 24.**
3. **Library packages:** `com.jskaleel.epub.*` (for example `com.jskaleel.epub.core.reader`,
   `com.jskaleel.epub.feature.search`). The app keeps `com.example.sampleepub`.
4. The two bundled Tamil EPUBs stay in `app/src/main/assets/` as debug samples until import lands in Phase 10.
5. (Confirmed 2026-11-30) The bottom bar and Contents header show the **chapter title** instead of "Chapter N"
   (numbering by TOC position counts prefaces and doesn't match the book's own numbers).
6. (Confirmed 2026-11-30) **Tamil search keeps vowel signs**: diacritics are ignored except for Tamil, where vowel
   signs are letters ("கல்" must not match "கால்").
7. (Confirmed 2026-11-30) **Text selection uses ReadiumCSS's default light blue**; Readium's colour settings have no
   alpha, so the spec's translucent accent can't be expressed.
8. (2026-11-30) **Turning a page hides the bars** (swipe, edge tap, volume key), as in most reading apps; a centre
   tap shows them again. Jumps (slider, Contents, Search, read-aloud) keep them, and TalkBack keeps them visible.

## Status

- **Phase 0: done** (revised 2026-11-29: single library module). Build, unit tests, lint and ktlint pass; on an
  Android 14 phone the sample app opens `EpubReaderActivity` from the library via `EpubReader.open(...)`.
  - **Architecture:** `:reader` is the whole ebook reader (namespace `com.jskaleel.epub`), usable from any Hilt app.
    Public API only: `EpubReader`, `EpubReaderConfig`, `EpubSource` (`FromUri` / `FromAsset` / `FromFile`); Kotlin
    explicit API mode enforces it. What CLAUDE.md called `core/*` and `feature/*` modules are internal packages
    (`designsystem`, `model`, `data`, `engine`, `feature.*`); see CLAUDE.md §4.
  - Resources are prefixed `epub_`; assets live under `assets/epub_reader/` (fonts + OFL licences).
  - Toolchain: AGP 9.5.3 (built-in Kotlin), Kotlin 2.4.21 (Readium 3.4.0 is built with 2.4.20), KSP 2.3.14,
    Hilt 2.60.1, Compose BOM 2026.11.01 (needs compileSdk 37.1), Gradle 9.6 with a 4 GB heap (Robolectric's
    165 MB runtime jar failed to transform with 2 GB).
  - Convention plugins in `build-logic/`: `epub.android.application`, `epub.android.library`,
    `epub.android.compose`, `epub.android.room`, `epub.hilt`.
  - ktlint only (`ktlintCheck`); detekt is left out for now because 1.23.x doesn't support Kotlin 2.4.
- **Phase 1: done.** Design system in `com.jskaleel.epub.designsystem` + models in `com.jskaleel.epub.model`:
  reading themes and `toColorScheme()`, highlight colours, Inter (bundled, OFL) + Hind Madurai typography tokens,
  spacing/radius/size/motion tokens, `SettingStepper`/`SettingGroup` (hold-to-repeat, no float drift, TalkBack
  descriptions and live region), `ThemeSwatch`, `FontChip`, `HighlightColorDot`, `IconSegmentedControl`,
  `AccentPillButton`, `ReaderIconButton`/`ReaderIconToggleButton`, `SheetHandle`, and a catalog preview in all 5
  themes. Tests: stepper maths, contrast ≥ 4.5:1 on page/sheet/chip in every theme, Robolectric stepper UI test.
  Followed the canvas where it differs from CLAUDE.md: theme swatches show "அ", and alignment is an icon segmented
  control styled like the canvas (48 dp touch targets) rather than Material's segmented buttons.
- **Phase 2: done.** `com.jskaleel.epub.data`: Room `epub_reader.db` (book, bookmark, highlight, recent_search;
  `bookId` indexed with cascade delete, schema exported to `reader/schemas/`), repositories (`LibraryRepository`
  incl. position saving, `BookmarkRepository` and `HighlightRepository` with delete-returns-item for Undo,
  `RecentSearchRepository` keeping the last 10 per book), and the DataStore-backed `ReaderSettingsRepository`
  (`epub_reader_settings`, clamped values, corrupt-file fallback, TTS settings per language). Hilt modules install
  into the host's `SingletonComponent`; the reader's DataStore is qualified so it can't clash with the host's.
  Schema additions to §7: `progression` on bookmark/highlight (reading-order sorting) and `text` on highlight (lists
  and "Notes & highlights" search). Tamil limits live in `ReaderSettings.effectiveFor(language)` / `Ranges`.
- **Phase 3: done.** `com.jskaleel.epub.engine`: `BookOpener` (source → Readium asset → publication, EPUB-only,
  errors mapped to `OpenBookError` instead of crashing, cover saved, book recorded), `BookSourceResolver` (assets
  copied once to cache; content/file URIs), `OpenedBook` (TOC flattened to `TocEntry`), `ReaderSettingsMapper`,
  navigator configuration (4 font-family declarations served from `assets/epub_reader/fonts`, page gutter pinned
  to 20 px), `EpubNavigatorHost` (Readium fragment inside Compose; settings applied live via `submitPreferences`)
  with a restore-safe `ReaderFragmentFactory`; `EpubReaderActivity` is now a `FragmentActivity`.
  Unit conversions verified against Readium 3.4's bytecode and bundled ReadiumCSS (documented in the mapper):
  font size = sp/18, letter spacing = 2 × sp / fontSizeSp (Readium halves it into rem; rem follows the font size),
  margins = dp / 20. Publisher styles are switched off once line height, letter spacing or alignment differ from
  the defaults, and always for Tamil.
  **Found on device:** both sample Tamil EPUBs declare `en`. `LanguageDetector` now treats a book as Tamil (or
  another Indic language) when its title/author/TOC text is mostly in that script, so Tamil typography and voices
  apply. Verified on the phone: Tamil text in the chosen font with line height 1.8, justified, 24 dp margins; the
  font override also wins over a Google-Docs export's inline span fonts (checked via computed styles).
  Tests: mapper conversions, language detection, BookOpener with a real Tamil EPUB plus missing, garbage and
  truncated files.
  Open notes: justified Tamil without hyphenation leaves wide gaps on some lines (per spec; revisit with real
  books); ReadiumCSS keeps publisher heading colours (check contrast in dark themes in Phase 11).
- **Phase 4: done.** Reader screen (`feature.reader`): top bar (back, title/author, contents, search, bookmark
  toggle, "Aa"), bottom bar (position slider over Readium positions, "Chapter N · Page x of y", Listen pill), page
  counter (pages in the current chapter, from Readium's pagination listener), bookmark ribbon. Tap zones 28/44/28 %
  (mirrored for RTL), swipe paging from Readium, centre tap hides the bars and goes immersive, bars stay visible
  with TalkBack, volume-key paging when the setting is on, keep-screen-on for N minutes after the last interaction,
  system-bar icon contrast from the reading theme, page insets that don't change when bars hide (no re-pagination).
  Position saved 500 ms after each page change and again in `onStop`; restored on open (verified after a
  force-stop). `ReaderSession` (activity-retained) owns the open book and is shared by every screen in the reader
  activity; other screens can ask the Reader to jump via `requestLocation`.
  Bookmark matching uses the page's progression span inside the chapter (`PageMatcher`), so a bookmark still shows
  on the right page after the text reflows.
  Not yet wired (buttons present, no destination): Contents (Phase 7), Search (Phase 8), Aa (Phase 5), Listen
  (Phase 9). The volume-key setting has no UI toggle in the design; it is stored in `ReaderSettings` for a later
  settings entry point.
  Tests: tap zones (LTR/RTL/edge cases), page matching.
- **Phase 5: done.** Appearance sheet (`feature.appearance`): ModalBottomSheet without scrim (page stays visible;
  tapping the page closes the sheet without turning it), header Appearance · Reset · Done, theme swatches, font
  chips, the four steppers in one group (Tamil ranges: line height ≥ 1.6, letter spacing ≥ 0), alignment control.
  Changes show in the sheet at once and are written after 60 ms, so hold-to-repeat collapses into one write per
  pause and the page repaints live (verified on device: theme and font size update behind the sheet). The reader
  bars step aside while the sheet is open. Reset restores the §6.2 defaults and keeps other preferences.
  Fixes found on device: the sheet's tonal elevation greyed the sheet colour (now 0, exact theme colours), and the
  3-button nav-bar scrim stayed white in tinted themes (contrast enforcement off in the reader).
  `ReaderSession` is now an interface (`DefaultReaderSession` bound in `ActivityRetainedComponent`) so screen
  ViewModels can be tested with `FakeReaderSession`. Tests: AppearanceViewModel (immediate UI, debounced save,
  repeats collapse, Tamil limits, reset).
- **Phase 6: done.** Selection, highlights and notes (`feature.notes`, `engine.decoration`):
  - Readium's selection action mode is taken over with an empty menu, so no Android menu appears; the reader's own
    dark selection bar (4 colour dots · Note · Copy · Speak · Search; + Delete and "Edit note" on a tapped
    highlight) sits above the selection with a pointer, or below it when there's no room. Handles are tinted with the
    accent (window theme `colorAccent`).
  - Highlights and note markers are Readium decorations with our own templates: per-line fills in the exact §5.2
    colours and a chat-bubble icon after the last line of a highlight that has a note.
  - Note editor sheet (38 % scrim): quote box with chapter · page, note field, colour, "Also bookmark this page".
  - Verified on device: select → highlight, tap highlight → recolour/edit note/delete, note marker, bookmark ribbon.
  - Found on device and fixed: ReadiumCSS forces `background-color: transparent !important` on every element when a
    custom page colour is set (fills now use inline `!important`); EPUB pages are XHTML, so inline SVG needs its
    namespace; Readium's CSS `Color.Hex` rejects alpha (crash), so the selection colour stays ReadiumCSS's default
    light blue instead of the spec's translucent accent.
  - Selection bar sizing: 4 dots + 5 actions don't fit 360–384 dp phones at 48 dp, so the bar spans the page (as in
    the design), dots are 36 dp wide × 44 dp tall (the design's size) and actions share the rest, with labels that
    shrink to 7 sp when tight.
  - Speak (Phase 9) and Search (Phase 8) in the bar call `onSpeakFrom` / `onSearchText`, wired in those phases.
  Tests: AnnotationViewModel (highlight, recolour, delete, note + bookmark, cancel, selection clearing), bar
  placement, decoration mapping and CSS colours.
- **Phase 7: done.** Contents screen (`feature.contents`): header (cover, title, author · N chapters, current
  chapter in accent, close), four tabs with counts, TOC (section headers, nesting indent, current-chapter dot and
  tint, page numbers from Readium positions, opens scrolled to the current chapter), Bookmarks (swipe left or
  long-press to delete, Undo snackbar), Notes (long-press menu: edit note in the note sheet, or delete), Highlights
  (colour filter pills with names + empty state), "Go to page…" dialog and "Export notes" (Markdown via the share
  sheet). Verified on device: TOC jump, current chapter, swipe delete + Undo, Back closes Contents.
  Decisions:
  - Contents is a full-screen layer over the Reader (not a navigation destination), so Readium's fragment stays
    alive and the book isn't reloaded and re-paginated on return. Search and Listen will follow the same pattern.
  - "Chapter N" is shown as the current TOC entry's title ("2. அன்பு · Page 15 of 86", "Reading: 2. அன்பு"),
    falling back to the number when untitled: numbering by TOC position counts prefaces and doesn't match books' own
    chapter numbers.
  - The ≥ 840 dp two-pane layout moves to Phase 11 with the rest of the tablet work.
  Found on device and fixed: a saved swipe-to-dismiss state made an undone bookmark delete itself again.
  Tests: ContentsViewModel (TOC pages/headers, notes & colour filter, delete + undo, go to page, edit note),
  NotesExporter.
- **Phase 8: done.** Search (`feature.search`, `engine.BookSearch`): back + rounded field (keyboard up on open,
  clear button), scope chips (Whole book / This chapter / Notes & highlights) and a "Match whole word" toggle,
  "N results in M chapters", results grouped under chapter headings with the term marked (yellow 0.55, semibold)
  and "Page n", recent searches (last 10) when the field is empty. Readium's `StringSearchService` is paged lazily
  (30 results, more as the list nears its end), debounced 300 ms and cancelled when the query changes. "Notes &
  highlights" searches Room (quotes and note text). Queries are NFC-normalised; case is ignored; diacritics are
  ignored except in Tamil, where vowel signs are letters ("கல்" must not match "கால்"). Tapping a result jumps there
  and marks the hit with a temporary "search" decoration that clears once the reader leaves that page. The
  selection bar's Search opens Search with the selected text. Search is a layer over the Reader like Contents.
  Verified on device with a Tamil word from the selection bar: result, jump, mark, mark cleared after leaving.
  Found on device and fixed: the search field's initial empty text overwrote a query passed in from the selection
  bar. Tests: TextMatcher (case, diacritics, Tamil vowel signs, NFC, whole word), SearchViewModel (debounce + NFC,
  lazy paging, chapter scope, notes & highlights scope, opening a result).
- **Phase 9: done.** Listen / read aloud (`feature.listen`, `engine.tts`):
  - `TtsController` (Hilt singleton behind the `ReadAloud` interface) runs Readium's `AndroidTtsNavigator`;
    `ReaderMediaService` (Media3 `MediaSessionService`, `foregroundServiceType="mediaPlayback"`) publishes its
    player, so playback continues with the screen off and shows the media notification and lock-screen controls.
    Readium's session adapter handles audio focus and headphone unplug ("becoming noisy").
  - Voices come from Android `TextToSpeech` directly (`VoiceCatalog`): filtered to the book language, voices with
    `KEY_FEATURE_NOT_INSTALLED` dropped, Online first then Offline, numbered "Voice 1…n", "High quality" for
    quality ≥ HIGH, online voices disabled with "Needs internet" while offline. No voice → "Install voice data" and
    "Open text-to-speech settings".
  - Listen screen (layer over the Reader): header with Highlight toggle, read-along chapter text (Readium Content
    API + the same sentence tokenizer as the TTS), spoken sentence tinted with a 200 ms fade, tap a sentence to jump;
    player sheet with progress + "Sentence x of y · Page x of y" + Reset, transport, Speed/Pitch steppers, voice grid.
    Voice/speed/pitch changes restart the current sentence so they're heard at once; settings saved per language.
  - Reader: the spoken sentence is marked with a "tts" decoration, the Reader follows it page by page while playing,
    and goes to the last spoken page when reading stops. Speak in the selection bar starts reading at the selection.
    Closing the reader stops reading that book before its publication is closed.
  - Library manifest adds FOREGROUND_SERVICE(_MEDIA_PLAYBACK), POST_NOTIFICATIONS (asked once on Listen, Android 13+),
    ACCESS_NETWORK_STATE and a TTS-service `<queries>` entry.
  Verified on device with Google's Tamil voices: playback, sentence progress, voice switch mid-sentence (same
  sentence restarts), media session PLAYING, Reader mark, clean stop on closing the reader.
  Found on device and fixed: read-along sentences rendered as blue underlined links (default link style).
  Open note: read-along auto-scroll is per paragraph; a very long paragraph can push the spoken sentence below the
  visible area (polish in Phase 11).
  Tests: ListenViewModel (voice order/numbering/offline, start settings, voice switch restarts + saves, clamping
  and reset, sentence matching, missing voice), speed formatting.
- **Phase 10: done.** Library and import, split between the library and the host app:
  - Public API (`com.jskaleel.epub`): `EpubLibrary` (Hilt-injectable, or `EpubReader.library(context)`) with
    `books` (most recently opened first, title/author/cover/language/progress), `import(uri)` (keeps persistable
    read access when offered, reads metadata and cover, the same book imported twice stays one entry) and
    `delete(bookId)`; `EpubBook.toConfig()` reopens a book where the reader left off; `EpubImportResult`/
    `EpubImportError` instead of exceptions.
  - Sample app: library list (cover, title, author, progress bar), sample books (including the
    `november_2026.epub` you added), Import via the document picker (`application/epub+zip`), long-press to remove,
    and EPUBs opened from file managers (VIEW) or shared (SEND) are imported and opened.
  Verified on device: library list, picker import → opens in the reader, no duplicate for the same book, a damaged
  file and an unreadable `file://` VIEW both show a message instead of crashing.
  Tests: DefaultEpubLibrary (import + metadata, duplicate import, failures, source round-trip, delete).
- **Phase 11: done, except what needs other hardware** (all measurements: Galaxy A13 / Exynos 850, Android 14,
  release build installed the way users get it: baseline profile + background dexopt).
  - Earlier: reader typography always applied (publisherStyles off); wide tables kept in the column; book hidden
    from TalkBack behind full-screen layers; Contents side panel at >= 840 dp; read-along scrolls to the line.
  - Cold open (§12, < 1.5 s): the reader reports "fully drawn" on the first page (logcat / Macrobenchmark).
    | Build | First page after tapping a book |
    |-------|------------|
    | No R8, no warm-up | 1.9–2.4 s |
    | + WebView warm-up, R8, `EpubReader.prewarm` | 1.13–1.66 s |
    | + baseline profile | **1.18–1.32 s** |
    Left inside Readium: 0.9 s+ loading and laying out the chapter in the WebView.
  - Baseline profile: `:baselineprofile` drives the sample app (open, turn pages, Appearance, Contents, Search);
    `:reader` ships the result filtered to `com.jskaleel.epub.**` (`reader/src/main/generated/baselineProfiles`).
    Regenerate with `./gradlew :reader:generateBaselineProfile` (Android 13+ device; add
    `-Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true` to keep the sample app's data).
  - Page turns (20 swipes): janky frames 5.1% → 3.5%, slow UI-thread frames 34 → 1. The ~1 late frame left per
    turn is GPU time drawing the WebView (Readium), not our code.
  - Settings repaint (§12, < 150 ms): Appearance edits now reach the page through the session at once instead of
    after the debounce + DataStore write. Stepper tap → repainted page 250–360 ms → 185–300 ms (median ~205 ms).
    **Still over target on this phone**: the rest is Readium re-laying out the chapter (font size changes the
    whole column layout). Worth re-measuring on a mid-range device before doing more.
  - Compose UI tests (Robolectric, 390 × 844 dp) for Reader, Appearance, Contents, Search, Listen, note editor
    and selection bar: 38 tests.
  - Found on device and fixed:
    - Tablet Contents panel: Readium didn't re-lay out when the page narrowed (text cut off between two columns).
      Now pushes the new width to Readium and returns to the reading position.
    - Media keys (headset/Bluetooth) were swallowed by the WebView while the reader was open; now go to the
      read-aloud session.
    - Chapter name showed the chapter's last section ("Recursion" on the introduction) when the TOC lists
      sections inside one file; now the chapter heading.
  - Checked on device: tablet width (909 dp) reader column and side panel; TalkBack on → hidden bars come back;
    read-along highlight and scroll; all 5 themes on Reader, Appearance sheet, Contents and Search (Night);
    a mixed Tamil/English book (`dsa.epub`, language "ta, en").
  - English EPUB (White Nights, 2026-11-30): opens, pages, Contents, case-insensitive search (84 results in
    4 chapters), English voices in Listen. Found and fixed: Listen started at the top of the chapter file instead
    of the page on screen.
  - Not possible here: §15 run on an Android 10 device (only the Android 14 A13 is available); pixel-level
    comparison with the canvas (themes were checked by eye against the tokens instead).
- **Phase-plan adjustments for the library shape:**
  - "Module" in the phases below means the matching package inside `:reader`.
  - Phase 3 handles `EpubSource.FromAsset` by copying the asset to the library's cache before Readium opens it.
  - Phase 10 (library list and import): the book list and file picker belong to the host app. The library exposes
    what a host needs (recent books with progress, import a URI) on the public API, and the sample app uses it.
