# Bundled fonts

Drop the font files here. The navigator registers these family names (see
`presentation/ui/ReaderFontDeclarations.kt`) and serves this folder to its WebView via the
`fonts/.*` asset glob. Until the files are present, the corresponding `@font-face` simply
fails to load and the reader falls back to a system typeface — nothing crashes.

Expected filenames:

| Family in Display sheet | File(s) this expects                                   |
|-------------------------|--------------------------------------------------------|
| (default Tamil face)    | `BalooThambi2-Regular.ttf`, `BalooThambi2-Medium.ttf`  |
| Dyslexic                | `OpenDyslexic-Regular.otf`                             |

Sources & licenses:
- **Baloo Thambi 2** — Google Fonts, SIL Open Font License 1.1. The mockup's Tamil face.
- **OpenDyslexic** — opendyslexic.org, SIL Open Font License 1.1.

Both licenses permit bundling in an app. Keep each font's `OFL.txt` alongside the files (or in
your app's open-source-licenses screen) to satisfy the attribution clause.

To register a different or additional family, add another `addFontFamilyDeclaration(...)` block
in `ReaderFontDeclarations.kt` and a matching branch in `ReaderPreferenceMapper`'s
`toReadiumFontFamily()`.
