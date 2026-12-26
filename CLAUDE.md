# CLAUDE.md — Ebook Reader for Android

This file tells Claude Code how to build the Android version of the Ebook Reader design. Read it fully before writing code. When something here conflicts with your own defaults, follow this file.

---

## 1. Project overview

A native Android ebook reader for EPUB books (PDF is phase 2). The reading experience is the product: clean pages, fast page turns and reading settings that apply instantly.

**Must-have features (all 13 are required for v1):**

| # | Feature | Where it lives |
|---|---------|----------------|
| 1 | Table of contents | Contents screen → "Contents" tab |
| 2 | Horizontal swipe page turning | Reader screen |
| 3 | Notes | Text-selection bar → Add Note sheet; Contents → "Notes" tab |
| 4 | Bookmarks | Reader top bar toggle + ribbon; Contents → "Bookmarks" tab |
| 5 | Text highlights (4 colours) | Text-selection bar; Contents → "Highlights" tab |
| 6 | Search in book | Search screen |
| 7 | Text-to-speech (read aloud) | Listen screen |
| 8 | Font change | Appearance sheet |
| 9 | Font size | Appearance sheet |
| 10 | Padding (page margins) | Appearance sheet |
| 11 | Text alignment | Appearance sheet |
| 12 | Line spacing and letter spacing | Appearance sheet |
| 13 | Background / reading theme | Appearance sheet |

---

## 2. Design source of truth

The approved design is a canvas with seven phone screens drawn at **390 × 844**:
https://claude.ai/artifact/G71ESVoq9nA8xRZNniq2V9

| Artboard | Android destination | Notes |
|----------|---------------------|-------|
| `Main` — Reader | `ReaderScreen` | Interactive prototype: swipe, tap zones, bookmark toggle |
| `Appearance` | `AppearanceSheet` (ModalBottomSheet over the Reader) | Every change applies live to the page behind it |
| `Contents` | `ContentsScreen` (full screen, 4 tabs) | TOC, Bookmarks, Notes, Highlights |
| `Search` | `SearchScreen` | Results grouped by chapter |
| `Selection` | Text-selection action bar (custom ActionMode / popup) | Shown over the Reader |
| `Note` | `NoteEditorSheet` (ModalBottomSheet) | Opened from the selection bar |
| `Listen` | `ListenScreen` (or expanded player over the Reader) | Read-along with the current sentence highlighted |

**Units:** 1 design px = **1 dp** for sizes and spacing, and **1 sp** for text. The design frame is 390 dp wide. Layouts must stay fluid from **360 dp to 600 dp+** (tablets: centre the reading column at max ~680 dp and give the Contents screen a two-pane layout).

**Sample content:** the canvas uses a Tamil article as the book text (4 pages), with `[Book title]` and `[Author]` as placeholders. Page numbers, dates, sample notes and the voice names on the canvas are placeholders. Never hard-code them; all of it comes from the book and the database.

---

## 3. Tech stack

- **Language:** Kotlin (latest stable), coroutines and Flow.
- **UI:** Jetpack Compose + Material 3. Compose for all chrome (bars, sheets, lists). Use the Readium navigator for rendering book content, hosted in Compose through `AndroidView` / `AndroidFragment`.
- **Ebook engine:** **Readium Kotlin Toolkit 3.x** (3.4.0 or newer; check Maven Central for the current version). Group ID `org.readium.kotlin-toolkit`. Modules: `readium-shared`, `readium-streamer`, `readium-navigator`, `readium-navigator-media-tts`; `readium-adapter-pdfium` is for phase 2. Readium provides EPUB pagination, user preferences, the Decoration API (highlights, search hits, TTS marker), content search and a TTS navigator built on Android's TextToSpeech. **Do not write your own EPUB renderer.**
- **Architecture:** single-activity, MVVM / unidirectional data flow (`ViewModel` + `StateFlow<UiState>`), Navigation Compose.
- **DI:** Hilt.
- **Persistence:** Room (annotations, bookmarks, library, positions) + DataStore Preferences (reader settings).
- **Background audio:** Media3 `MediaSessionService` so TTS keeps playing with the screen off and shows a media notification.
- **Min SDK 24, target/compile SDK: latest stable.** Edge-to-edge enabled.
- **Testing:** JUnit5/JUnit4 + Turbine for flows, Compose UI tests, Robolectric where useful.

---

## 4. Module and package layout

The reader is a **reusable Android library**: `:reader`, namespace `com.jskaleel.epub`, that any Hilt app can add
(`io.github.khaleeljageer:epub-reader`). `:reader-tamil-voice-onnx` (`io.github.khaleeljageer:epub-reader-tamil-voice-onnx`)
is the reader plus the natural Tamil voice: the model and ONNX Runtime, no code. `:reader` must work without it.
`:app` is only a sample host app.

```
app/                         – sample host app (com.example.sampleepub): opens books through the public API
reader/                      – the library (com.jskaleel.epub)
  EpubReader, EpubReaderConfig, EpubSource   – the ONLY public API (Kotlin explicit API mode is on)
  ui/                        – EpubReaderActivity (@AndroidEntryPoint) hosting the internal NavHost
  designsystem/              – ReaderTheme tokens, colours, type, shapes, icons, shared components
  model/                     – app-level models (BookLocation, Highlight, ReaderSettings…)
  data/                      – Room DB, DAOs, repositories, DataStore
  engine/                    – Readium wrapper: open publication, navigator factory, preferences mapping, decorations, search, TTS
  feature/reader/            – ReaderScreen, top/bottom bars, selection bar, gestures
  feature/appearance/        – AppearanceSheet
  feature/contents/          – ContentsScreen (TOC / Bookmarks / Notes / Highlights)
  feature/search/            – SearchScreen
  feature/notes/             – NoteEditorSheet
  feature/listen/            – ListenScreen, TTS service, media session
reader-tamil-voice-onnx/     – the natural Tamil voice (model, lexicon, ONNX Runtime); depends on :reader
build-logic/                 – Gradle convention plugins (epub.android.library, epub.android.compose, epub.hilt, epub.android.room…)
```

Library rules:
- Everything except the public API is `internal`. Keep the Readium types inside `engine/`; the UI works with
  `model/` types so the engine can be swapped later.
- Host apps must use Hilt (`@HiltAndroidApp`); the library brings its own Hilt modules.
- All resources use the `epub_` prefix (`resourcePrefix`), and assets live under `assets/epub_reader/`
  (fonts in `assets/epub_reader/fonts/`, licences in `assets/epub_reader/licenses/`).
- Room database and DataStore file names start with `epub_reader` so they can't clash with the host's. Host apps
  should include them in their backup rules (the sample app shows how).

## 5. Design tokens

Put these in the library's `designsystem` package. Book text colours come from the active **reading theme**, not from Material dynamic colour. Dynamic colour is off in the reader.

### 5.1 Reading themes (feature 13)

| Theme | Page bg | Text | Muted text | Divider | Chip / control bg | Sheet bg | Dark? |
|-------|---------|------|-----------|---------|-------------------|----------|-------|
| Paper | `#FFFFFF` | `#1F1F1F` | `#666666` | `#E3E3E3` | `#F1F1F1` | `#FFFFFF` | no |
| Sepia | `#F5EDDC` | `#3A2E20` | `#6E5B45` | `#E2D4B8` | `#EADDC3` | `#FBF6EA` | no |
| Mint | `#E4EEE0` | `#22301F` | `#4E5F48` | `#CBDAC4` | `#D4E3CD` | `#EEF5EB` | no |
| Dusk | `#2A2C31` | `#DADBDD` | `#A6A9B0` | `#41444B` | `#373A41` | `#33363C` | yes |
| Night | `#000000` | `#C4C4C4` | `#949494` | `#2A2A2A` | `#1E1E1E` | `#141414` | yes |

Accent: light themes `#2457C5`, dark themes `#9DB8FF`.
Accent tint (selected chips, Listen pill, active TTS sentence): light `rgba(36,87,197,0.10–0.16)`, dark `rgba(157,184,255,0.16)`.
Text selection: `rgba(36,87,197,0.22)`; handles in solid accent.

The theme drives **everything** in the reader: page, top/bottom bars, sheets, status- and navigation-bar icon contrast (`WindowInsetsControllerCompat.isAppearanceLightStatusBars = !theme.dark`).

### 5.2 Highlight colours (feature 5)

| Colour | Swatch (UI dot) | Fill on light theme | Fill on dark theme |
|--------|-----------------|---------------------|--------------------|
| Yellow | `#F5C400` | `rgba(255,208,0,0.42)` | `rgba(255,208,0,0.28)` |
| Green | `#5CB85F` | `rgba(76,175,80,0.28)` | `rgba(90,190,100,0.30)` |
| Blue | `#4A90E8` | `rgba(36,120,230,0.22)` | `rgba(74,144,232,0.30)` |
| Pink | `#E8689A` | `rgba(233,84,140,0.24)` | `rgba(232,104,154,0.30)` |

Search hits use yellow at `0.55` alpha with semibold text.

### 5.3 Typography

- **UI font:** Inter (400/500/600). Bundle it as a downloadable font or in `res/font`.
- **Book fonts (feature 8) — use ONLY these six, no others:**

| Picker label | File (bundle as-is) | Notes |
|--------------|---------------------|-------|
| **Hind Madurai** (default) | `hind_madurai.ttf` | Default reading font |
| Korkai | `korkai.ttf` | |
| Mukta Malar | `mukta_malar.ttf` | |
| Noto Sans Tamil | `noto_sans_tamil.ttf` | |
| Noto Serif Tamil | `noto_serif_tamil.ttf` | |
| Tiro Tamil | `tiro_tamil.ttf` | |

  Put the six files in `reader/src/main/assets/epub_reader/fonts/` (for Readium, which renders the book in a WebView and needs them as served assets) **and** in `reader/src/main/res/font/` as `epub_*.ttf` (for the Compose font chips). Register them with Readium as font-family declarations. Each chip in the picker shows the sample word "தமிழ்" in its own font plus the font name. Check that each file's licence allows bundling (OFL / GPL-with-font-exception) and keep the licence texts in `assets/epub_reader/licenses/`.
- **UI font for Tamil strings:** Hind Madurai (Inter stays for Latin text and numbers).

| Token | Size / line height | Weight | Use |
|-------|--------------------|--------|-----|
| `titleMedium` | 17 sp / 22 | 600 | Sheet titles ("Appearance", "Add note") |
| `bookTitle` | 15 sp / 20 | 600 | Top-bar book title |
| `body` | 14–15 sp / 1.45 | 400 | List rows, notes |
| `label` | 13 sp | 500 | Setting labels, chips |
| `caption` | 12 sp | 400–500 | Page counter, metadata |
| `overline` | 12 sp, +1–1.5 sp tracking, UPPERCASE | 600 | "CHAPTER 1", "VOLUME I" |
| Book excerpt in lists | Hind Madurai 16 sp / 1.6–1.7 | 400 | Bookmarks, notes, highlights, search results |

### 5.4 Spacing, shape, elevation, motion

- Spacing scale: 4, 6, 8, 10, 12, 14, 16, 18, 20, 24, 28 dp. Screen side padding **20 dp**; reader top-bar padding 4 dp.
- Radii: chips/controls 12 dp, pills 18–22 dp (fully rounded), bottom sheets 20 dp top corners, selection bar 16 dp, small quote boxes 12 dp.
- Touch targets **≥ 44 dp**; prefer 48 dp on Android (Material minimum).
- Sheet shadow: Material 3 tonal elevation level 3 or `0 -8 32 rgba(0,0,0,0.18)` equivalent.
- Page-turn animation: 320 ms, easing `cubic-bezier(.2,.8,.2,1)` (≈ `FastOutSlowInEasing`). TTS sentence highlight fade: 200 ms. Respect "Remove animations" (`Settings.Global.ANIMATOR_DURATION_SCALE == 0`) by turning pages without animation.

### 5.5 Icons

Use Material Symbols (Rounded, weight 400, 24 dp) or matching stroke icons. Back, toc/list, search, bookmark (outline/filled), "Aa" as a text button, headphones, close, play/pause, skip previous/next, note (chat bubble), copy, volume (speak), format_align_left/justify/center/right. No emoji.

---

## 6. Screens and behaviour

### 6.1 Reader (`ReaderScreen`) — features 2, 4

**Layout (top to bottom, overlays on a full-bleed page):**
- **Page:** Readium EPUB navigator, paginated, one column on phones. Content insets: top 84 dp, bottom 64 dp, horizontal = the user's margin setting (default 24 dp). Page counter centred 22 dp from the bottom ("1 of 3" on the canvas; in the app show the page within the chapter or the book position, from Readium positions).
- **Top bar (56 dp, page bg, 1 dp bottom divider):** Back (to library) · title + author (ellipsised) · Contents · Search · Bookmark toggle · "Aa" (Appearance).
- **Bottom bar:** position slider (scrubs through the book) · "Chapter N · Page x of y" · **Listen** pill (accent tint background, accent text, headphones icon).
- **Bookmark ribbon:** a 22 × 34 dp accent ribbon at the top right (28 dp from the edge) when the current page is bookmarked.

**Gestures:**
- Horizontal swipe turns pages (Readium paginated navigator). The page follows the finger. Releasing past ~60 dp or with a fling commits the turn; otherwise it snaps back. Rubber-band at the first and last page.
- Tap zones: left 28 % = previous page, right 28 % = next page, centre = show/hide the top and bottom bars. Mirror the zones for RTL books.
- Volume keys turn pages (setting, default off).
- With bars hidden, go immersive (hide the system bars with `WindowInsetsControllerCompat`, swipe from the edge to reveal).
- **System back gesture conflict:** keep page-swipe detection away from the system gesture insets (`WindowInsets.systemGestures`) so the edge back swipe still works.
- Long-press selects text → selection bar (6.5).
- With the Appearance sheet open, tapping the page closes the sheet; it does not turn the page.

**Bookmark toggle:** adds or removes a bookmark at the current page's Locator. The icon is filled in accent colour when the page is bookmarked, and its content description switches between "Bookmark this page" and "Remove bookmark".

**Position:** save the current Locator on every page change (debounced) and restore it on open.

### 6.2 Appearance sheet (`AppearanceSheet`) — features 8–13

A `ModalBottomSheet` with **no scrim**, max height ~600 dp, scrollable, so the page stays visible and updates live. Header: "Appearance" · **Reset** (muted) · **Done** (accent).

Controls, in this order:

| Control | Type | Range / options | Default |
|---------|------|-----------------|---------|
| Background | 5 circular swatches (44 dp) labelled underneath, each showing "Aa" in that theme's colours; the selected one has an accent ring | Paper, Sepia, Mint, Dusk, Night | Paper |
| Font | Horizontal row of chips (≥96 × 68 dp), "தமிழ்" in the font + name; selected = accent border + tint | The 6 fonts in 5.3 | Hind Madurai |
| Font size | Stepper: label · − · value · + | 14–28 sp, step 1 | 18 |
| Line spacing | Stepper (value with 1 decimal) | 1.2–2.2, step 0.1 | 1.8 |
| Letter spacing | Stepper (value with 1 decimal) | −0.5 to 2.0 sp, step 0.1 | 0 |
| Page margins (padding) | Stepper | 12–56 dp, step 4 | 24 |
| Alignment | 4-segment control with icons | Left, Justify, Centre, Right | Justify |

**Stepper component (`SettingStepper`)** — no sliders in this sheet. The four steppers sit together in one rounded group (chip bg, 16 dp radius, 14 dp horizontal padding). Each row is ≥ 56 dp: label on the left (14 sp, 500, fills the space), then a round **−** button (44–48 dp circle, accent-tint fill, accent icon), the value (56 dp wide, centred, 15 sp semibold, tabular figures), and a round **+** button. At the minimum the − button is disabled (40 % opacity), and at the maximum the + button is. Holding a button repeats the step every ~120 ms after a 400 ms delay. Round values to the step to avoid float drift (e.g. 1.6000000001). Each button has a content description ("Decrease line spacing" / "Increase line spacing"), and value changes are announced to TalkBack (`liveRegion = Polite`).

Implementation:
- Keep a single `ReaderSettings` data class in DataStore; the sheet edits it through the ViewModel.
- Map it to Readium `EpubPreferences` (`theme` or custom `backgroundColor`/`textColor`, `fontFamily`, `fontSize`, `lineHeight`, `letterSpacing`, `pageMargins`, `textAlign`). **Set `publisherStyles = false`** whenever the user changes line height, letter spacing or alignment, otherwise Readium ignores them. Convert units in one mapper (`ReaderSettingsMapper`), unit-tested: Readium's `fontSize` is a ratio (18 sp ≈ 1.0 at the 18 sp base), and `pageMargins` and `letterSpacing` are factors. Check each conversion against the Readium API docs; don't guess.
- Apply changes live with `navigator.submitPreferences(...)` on every stepper tap, debounced to about 60 ms while a button is held down.
- Settings are global by default. A per-book override ("Use for this book only") can come later.
- Reset restores the defaults in the table above.

### 6.3 Contents (`ContentsScreen`) — features 1, 3, 4, 5

Full screen. **Header:** cover thumbnail (52 × 76 dp, 4 dp radius) · title (Hind Madurai 20 sp, 600) · "Author · N chapters" · "Reading Chapter N" (accent) · Close (X), which returns to the Reader.

**Tabs** (4 equal columns, 48 dp, accent underline on the selected tab, counts in the labels): Contents · Bookmarks n · Notes n · Highlights n.

- **Contents:** `publication.tableOfContents`, with nested levels indented 16 dp per level and section headers (e.g. "VOLUME I"). Row 52 dp: current-chapter dot + title (Hind Madurai 16 sp) + page number on the right. The current chapter row has an accent-tint background and semibold title. Tapping a row goes to that link.
- **Bookmarks:** ribbon icon · "Chapter · Page · relative date" · excerpt (≤ 2 lines, Hind Madurai 16 sp). Tap = go there; swipe left or long-press = delete, with an Undo snackbar.
- **Notes:** location + date · highlighted quote (in its highlight colour) · note text with a note icon. Tap = go there; long-press = edit or delete.
- **Highlights:** colour filter chips (All, Yellow, Green, Blue, Pink) · location · quote shown in its colour. Empty state: "No highlights in this colour yet."
- **Footer:** "Export notes" (filled, accent, full width). There is no "Go to page…": page numbers change with font size, line spacing and margins, so a page number isn't a stable target (use the TOC or the Reader's position slider). Export writes Markdown/plain text of the highlights and notes for the book and opens the Android share sheet.

### 6.4 Search (`SearchScreen`) — feature 6

- Top: Back + rounded search field (44 dp, chip bg, search icon, clear button). Opens with the keyboard up.
- Scope/option chips: **Whole book** (default) · This chapter · Notes & highlights · Match whole word.
- Summary row: "N results in M chapters".
- Results grouped under chapter overlines. Each result: a snippet with the term marked (Hind Madurai 16 sp) + "Page n". Tapping goes to the Locator and decorates the hit in the Reader (a temporary "search" decoration group, cleared when the user leaves the page).
- Use Readium's `SearchService` (`publication.search(query)`), page through results lazily, cancel the previous search when the query changes (debounce 300 ms). "Notes & highlights" scope queries Room instead.
- Keep the last 10 searches per book as "Recent searches" chips.
- Matching must ignore diacritics and case; for Tamil, normalise to Unicode NFC.

### 6.5 Text-selection bar — features 3, 5

When the user selects text in the Reader, replace the default action mode with a custom dark floating bar (`#1F1F1F`, 16 dp radius, 64 dp tall, with a pointer toward the selection). It is placed above the selection, or below it when there's no room.

Contents, left to right: 4 highlight colour dots (24 dp, selected = white ring) · divider · **Note** · **Copy** · **Search** (opens Search with the selection as the query) · **Dictionary** (6.8, only for a word or a phrase of up to three words). Icons have small 10 sp labels.

- With Dictionary shown on a narrow phone, the actions don't fit beside the dots: the dots then get their own row above them (104 dp tall).
- Tapping a colour saves a `Highlight` (Locator with text before, highlight and after) and shows it through the Decoration API "highlights" group.
- Tapping an existing highlight opens the same bar, with the current colour ringed plus **Delete** and **Edit note**.
- Selection handles are drawn by the WebView; tint them in accent if the platform allows.

### 6.6 Note editor (`NoteEditorSheet`) — feature 3

`ModalBottomSheet` **with** a scrim (~38 % black). Header: Cancel · "Add note" · **Save** (accent). Body:
- Quote box: "Chapter · Page" + passage in its highlight colour (chip bg, 12 dp radius).
- "Your note" label + multi-line text field (5 rows, 12 dp radius, accent focus colour).
- "Highlight colour" with 4 swatches.
- Checkbox: "Also bookmark this page".

Save creates or updates the Highlight with its note; a note always has a highlight behind it. Show a note marker (a small chat-bubble icon in accent) after any highlight that has a note.

### 6.7 Listen (`ListenScreen`) — feature 7

**Layout:** header (Back · "LISTENING" overline + book title · **Highlight** checkbox) · read-along text area · bottom player sheet (~488 dp, sheet bg, 20 dp top radius). **There is no sleep timer.**

- **Read-along:** the sentence being spoken has an accent-tint background (3 dp radius, 200 ms fade). The text auto-scrolls so the current sentence sits about a third of the way down. Tapping any sentence jumps playback there. The header's Highlight checkbox turns the sentence highlight on or off.
- **Player, top to bottom:**
  1. Progress bar + "Sentence x of y · Page x of y" on the left and a **Reset** text button (refresh icon) on the right, which restores speed 1×, pitch 1.0 and the first voice.
  2. Transport: Previous sentence · **Play/Pause** (64 dp accent circle) · Next sentence.
  3. **Speed** and **Pitch** as two `SettingStepper` rows (6.2) in one rounded group:

     | Setting | Range | Step | Default | Display |
     |---------|-------|------|---------|---------|
     | Speed | 0.5× – 2.0× | 0.25 | 1× | `1×`, `1.25×` … |
     | Pitch | 0.5 – 2.0 | 0.1 | 1.0 | `1.0` |

  4. **Voice:** label "Voice" with the current voice on the right ("Tamil (India) · Voice 3 (Offline)"), then a 2-column grid of voice cards (52 dp tall, 14 dp radius). Each card shows the voice name and "High quality · Online/Offline". The selected card has a 2 dp accent border, accent tint and a check mark. It's a radio group (`selectableGroup` / `Role.RadioButton`).
- **Tapping a voice switches to it immediately.** If audio is playing, stop the current utterance and restart the **same sentence** in the new voice, so the change is heard at once. If paused, just select it; the next play uses it.

Implementation:
- Use Readium `TtsNavigator` / `AndroidTtsEngine`; show the current utterance with a "tts" decoration group in the Reader and mirror it in the Listen text. Apply speed and pitch through the engine's preferences (Android `TextToSpeech.setSpeechRate` / `setPitch`). Apply changes from the next utterance, or restart the current one if the user changed them mid-sentence.
- **Voice list:** `TextToSpeech.getVoices()` filtered to the book's locale (`ta-IN` for Tamil), excluding voices with `KEY_FEATURE_NOT_INSTALLED`. Label each one "Online" when `isNetworkConnectionRequired` is true and "Offline" otherwise. Mark it "High quality" when `quality >= Voice.QUALITY_HIGH`. Sort Online first, then Offline, and number them "Voice 1…n" (the engine's raw names such as `ta-in-x-…-network` are not user-friendly). When offline, disable Online voices and show "Needs internet".
- Run playback in a Media3 `MediaLibraryService` with a media notification and lock-screen controls (play/pause, previous/next sentence, back 5 sentences, next chapter). When the host binds an `EpubListeningCatalog`, cars (Android Auto) can browse its books and start one without the reader screen (`EpubReader.listen`, reader 1.2.0).
- Follow audio focus rules: pause when another app takes focus or headphones are unplugged.
- If no voice exists for the book's language, show a clear message with a button that opens the system TTS settings (`com.android.settings.TTS_SETTINGS`).
- Remember speed, pitch and voice per language in DataStore.
- When playback stops, the Reader goes to the last spoken page.

### 6.8 Dictionary (`DictionarySheet`)

`ModalBottomSheet` with the Note editor's scrim, opened from the selection bar. The word as the title, then a loader until the meaning arrives, then the meanings grouped by subject (general first), any lexicon article in a chip-coloured box, and the source. "No meaning found" and a failure with "Try again" are separate states.

- Source: Sorkuvai, `https://sorkuvai.tn.gov.in/api?q={word}` (`data/dictionary/`). It rejects punctuation, so `dictionaryTerm()` strips it, and it only knows headwords: inflected Tamil forms (வீட்டிற்கு) are usually not found.

---

## 7. Data model (Room)

```kotlin
@Entity data class Book(
  @PrimaryKey val id: String,          // stable hash of file / identifier
  val title: String, val author: String?,
  val uri: String,                     // SAF persisted URI
  val coverPath: String?,
  val language: String?,               // BCP-47 from metadata, e.g. "ta", "en"
  val lastLocatorJson: String?,        // Readium Locator JSON
  val progression: Double,             // 0.0–1.0 for the library
  val addedAt: Long, val openedAt: Long?
)

@Entity data class Bookmark(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val bookId: String, val locatorJson: String,
  val chapterTitle: String?, val excerpt: String,
  val createdAt: Long
)

@Entity data class Highlight(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val bookId: String, val locatorJson: String,   // includes text before/highlight/after
  val color: HighlightColor,                     // YELLOW, GREEN, BLUE, PINK
  val note: String?,                             // non-null ⇒ appears in Notes tab
  val chapterTitle: String?,
  val createdAt: Long, val updatedAt: Long
)

@Entity data class RecentSearch(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val bookId: String, val query: String, val searchedAt: Long
)
```

`ReaderSettings` (DataStore): `theme, fontId, fontSizeSp, lineHeight, letterSpacingSp, marginDp, align, volumeKeysTurnPages, ttsSpeed, ttsPitch, ttsVoiceIdByLanguage`.

Index `bookId` on every annotation table. All DAO reads return `Flow`.

---

## 8. Accessibility (required, not optional)

- Every icon-only button has a `contentDescription` (use the canvas labels: "Table of contents", "Search in book", "Bookmark this page" / "Remove bookmark", "Appearance settings", "Previous sentence", etc.).
- Toggle and selected states are announced (`Modifier.semantics { selected = … }` / `toggleableState`).
- Text contrast ≥ 4.5:1 in every theme; the muted colours in 5.1 were chosen to pass. Keep them.
- Support system font scale for UI chrome; book text size is set by the reader setting.
- TalkBack: page content stays readable through Readium's accessibility support. Bars must be reachable even when hidden: when TalkBack is on, keep them visible.
- Never rely on colour alone: highlight chips also carry their colour name.
- Minimum touch target 48 dp.

---

## 9. Android adaptation notes (design → platform)

- The canvas draws no status bar. On Android, go edge-to-edge and pad the top bar with `WindowInsets.statusBars`, and the bottom bar and sheets with `navigationBars` + `ime`.
- The canvas's Back chevrons map to **Navigation Compose** back; also handle predictive back on Android 14+.
- Bottom sheets → Material 3 `ModalBottomSheet` (Appearance: `scrimColor = Transparent`).
- The canvas's chips → `FilterChip`; segmented alignment → `SingleChoiceSegmentedButtonRow`; − / + steppers → a custom `SettingStepper` composable built from two `FilledTonalIconButton`s and a value `Text` (6.2). The only slider in the app is the Reader's bottom-bar position slider.
- Override the Material colour scheme from the active reading theme (`MaterialTheme(colorScheme = readingTheme.toColorScheme())`) so standard components pick up the right colours.
- Tablets / foldables: Reader keeps one column, max width ~680 dp, centred. Contents uses list-detail (TOC on the left, the page on the right) at ≥ 840 dp.
- Landscape on phones: one column; two-page spread is a later option.
- Keep the screen awake while reading (setting, default 5 minutes after last interaction).

---

## 10. Library and import (minimum for v1)

A simple grid/list of imported books (cover, title, author, progress bar), sorted by last opened. Import with the Storage Access Framework document picker (`application/epub+zip`), take persistable URI permission, and parse metadata and cover with the Readium streamer. Also open EPUBs from file managers and share intents.

---

## 11. Tamil and Indian-language support

- Fonts: only the six Tamil fonts in 5.3 (Hind Madurai, Korkai, Mukta Malar, Noto Sans Tamil, Noto Serif Tamil, Tiro Tamil). The default is Hind Madurai.
- Tamil script needs more vertical room: when the book language is `ta`, the default line height is **1.8** (minimum 1.6) and letter spacing defaults to 0. Don't apply negative letter spacing to Tamil; it breaks conjuncts.
- TTS: use `ta-IN` voices when the book language is Tamil. Google's speech engine provides Tamil voices, but they may need downloading; show the "Install voice data" path from 6.7.
- Search: normalise both query and text to NFC before matching.
- Test with Tamil EPUBs early (pagination, justification, hyphenation off for Tamil).

---

## 12. Non-functional requirements

- Cold-open a 5 MB EPUB to its first page in < 1.5 s on a mid-range device; a page turn is one frame of input latency, with no dropped frames during the swipe.
- Settings changes repaint in < 150 ms.
- Works fully offline, except the dictionary (6.8): the only network call, made only when the user taps it. No analytics.
- No data loss: annotations are written to Room immediately; positions are saved debounced and again in `onStop`.
- Protect against malformed EPUBs: show an error screen, never crash.
- Backup: include the Room DB and DataStore in Android Auto Backup.

---

## 13. Out of scope for v1 (phase 2)

- PDF reading (via `readium-adapter-pdfium`) and **scanned PDFs**, which need OCR before TTS or search can work.
- Cloud sync of annotations across devices.
- DRM (Readium LCP), OPDS catalogues, two-page spreads, translations.

---

## 14. Working conventions for Claude Code

- Build: `./gradlew assembleDebug` · Unit tests: `./gradlew testDebugUnitTest` · UI tests: `./gradlew connectedDebugAndroidTest` · Lint: `./gradlew lint ktlintCheck` (add ktlint/detekt in the first commit).
- Use version catalogs (`gradle/libs.versions.toml`); no hard-coded dependency versions in module build files.
- Compose: stateless composables that take `UiState` + lambdas; previews for every screen in all 5 reading themes (`@PreviewParameter`).
- Strings in `strings.xml` (English first; keep text externalised so a Tamil translation `values-ta` can be added).
- Put every design value in the `designsystem` package tokens. No magic numbers in feature code.
- Write unit tests for `ReaderSettingsMapper`, the repositories and the tap-zone/gesture logic.
- Build in this order: designsystem → data → reader core (open book + paginate) → Reader screen → Appearance → selection/highlights/notes → Contents → Search → Listen → Library polish.
- After each step, run the build and tests. Don't move on while they fail.

## 15. Definition of done (v1)

All 13 features work on a physical device running Android 10+ with an English and a Tamil EPUB. Settings, annotations and reading position survive an app restart. TalkBack can reach every control. Every screen matches the canvas spacing and colours in all five themes.
