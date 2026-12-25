# Epub Reader for Android

An EPUB reader library for Android (Readium + Jetpack Compose) with Tamil support, and a sample host app.

| Module | What it is |
|--------|------------|
| `:reader` | The library, `com.jskaleel.epub:reader`. Public API: `EpubReader`, `EpubReaderConfig`, `EpubSource`, `EpubLibrary` |
| `:app` | Sample host app (`com.example.sampleepub`) |
| `tts-models/` | The natural Tamil voice model that gets bundled into the library (see below) |

## Using the library

The host app must use Hilt (`@HiltAndroidApp` on its `Application`).

```kotlin
dependencies {
    implementation("com.jskaleel.epub:reader:1.3.0") // from mavenLocal()
}
```

```kotlin
EpubReader.open(context, EpubReaderConfig(EpubSource.FromUri(uri)))
```

### Dictionary (1.3.0)

Selecting a word (or a phrase of up to three words) offers **Dictionary**, which shows its meaning from
[Sorkuvai](https://sorkuvai.tn.gov.in), Tamil → English and English → Tamil. It needs internet, so the library now
declares the `INTERNET` permission. Only the selected word is sent, and only when the user taps Dictionary; mention it
in your app's privacy policy.

### Books without a title (1.2.1)

Some EPUBs have no `dc:title`. Pass the name to show instead, such as the name of the file the user picked:
`library.import(uri, title = "…")` or `EpubReaderConfig(source, title = "…")`. The book's own title always wins.
Without one, the reader keeps the title it stored for that book before, and otherwise uses the file name without
`.epub`. Host apps that store books under generated names (a hash, say) should pass it at import.

### Listening without the reader screen (1.2.0)

`EpubReader.listen(context, config)` reads a book aloud from where the reader left off, with the voice and speed
saved for its language, without opening the reader. It returns null when reading started, or a `ListenProblem`.

To list books in **Android Auto**, bind an `EpubListeningCatalog` with Hilt and declare the app as a car media app:

```kotlin
@Module
@InstallIn(SingletonComponent::class)
abstract class AutoModule {
    @Binds abstract fun bindCatalog(impl: MyCatalog): EpubListeningCatalog
}
```

```xml
<!-- AndroidManifest.xml, inside <application> -->
<meta-data android:name="com.google.android.gms.car.application" android:resource="@xml/automotive_app_desc" />
<!-- res/xml/automotive_app_desc.xml -->
<automotiveApp><uses name="media" /></automotiveApp>
```

The catalogue gives the browse tree (at most 4 top-level folders), search, and the book for an id. Cover URIs must be
`content://` from a provider with `android:grantUriPermissions="true"`: the reader grants the car read access. Car
buttons: previous/next sentence, back about 30 s (5 sentences) and next chapter. Pressing play with nothing loaded
resumes the last book. Without a catalogue, nothing changes: the media service only backs the notification.

The car button labels are the `epub_listen_back` and `epub_listen_next_chapter` strings; a host can translate them
by defining the same names in its own `values-xx` folders.

If the library is published with natural voices, also keep the model uncompressed in the host app:

```kotlin
android {
    androidResources { noCompress += "onnx" }
}
```

## Publishing to mavenLocal

```sh
./gradlew :reader:publishToMavenLocal
```

This publishes `com.jskaleel.epub:reader:<version>` (AAR, sources jar and POM) to `~/.m2/repository/com/jskaleel/epub/reader/`.
A host app picks it up by adding `mavenLocal()` to its repositories:

```kotlin
// settings.gradle.kts of the host app
dependencyResolutionManagement {
    repositories {
        mavenLocal()
        google()
        mavenCentral()
    }
}
```

### Publish parameters

Every parameter has a default in `gradle.properties`. Change it there, or override it for one run with `-P<name>=<value>`
(a `-P` value wins over `gradle.properties`).

| Parameter | What it sets | Values | Default |
|-----------|--------------|--------|---------|
| `epubReaderVersion` | The published version | Any Maven version, e.g. `1.1.0`, `1.2.0-alpha01` | `1.1.0-alpha` |
| `epubReader.naturalVoices` | The natural Tamil voices bundled into the AAR | `female`, `male`, `female,male`, or `none` | `female,male` |
| `epubReader.naturalVoiceModelDir` | The model folder to bundle (`config.json` + `onnx/`), relative to the root project | Any model variant folder | `tts-models/indic-tiny-tts-tamil` |

The group (`com.jskaleel.epub`) and artifact id (`reader`) are fixed.

Examples:

```sh
# Defaults from gradle.properties
./gradlew :reader:publishToMavenLocal

# Another version
./gradlew :reader:publishToMavenLocal -PepubReaderVersion=1.2.0

# Natural voices
./gradlew :reader:publishToMavenLocal -PepubReader.naturalVoices=female,male # both voices
./gradlew :reader:publishToMavenLocal -PepubReader.naturalVoices=female      # Natural · Female only
./gradlew :reader:publishToMavenLocal -PepubReader.naturalVoices=male        # Natural · Male only
./gradlew :reader:publishToMavenLocal -PepubReader.naturalVoices=none        # system voices only

# Another model variant: a folder you made with tools/indic-tts/quantize.py (this name is only an example)
./gradlew :reader:publishToMavenLocal -PepubReader.naturalVoiceModelDir=tts-models/indic-tiny-tts-tamil-int8

# Combined: a lightweight build without natural voices, under its own version
./gradlew :reader:publishToMavenLocal -PepubReaderVersion=1.1.0-lite -PepubReader.naturalVoices=none

# Combined: female voice only, from another model folder, under its own version
./gradlew :reader:publishToMavenLocal \
    -PepubReaderVersion=1.1.0-female \
    -PepubReader.naturalVoices=female \
    -PepubReader.naturalVoiceModelDir=tts-models/indic-tiny-tts-tamil-int8
```

Publishing the same version again overwrites it in `~/.m2`. To keep several builds side by side (e.g. with and without
voices), give each its own version, as in the combined examples. After republishing a version a host app already
resolved, rebuild the host with `--refresh-dependencies` so Gradle doesn't reuse its cached copy.

### Choosing the natural voices to ship

Decide this **before publishing**: the voices are bundled into the AAR.

What each choice ships:

| Choice | Model in AAR | ONNX Runtime dependency | Voices on the Listen screen |
|--------|-------------:|-------------------------|-----------------------------|
| `female,male` | 50 MB | yes (26–45 MB native code per ABI) | System voices + Natural · Female, Natural · Male |
| `female` or `male` | 50 MB | yes | System voices + that one natural voice |
| `none` | — | no (not in the POM) | System voices only |

- Both voices live in the **same** three ONNX graphs, so shipping one voice is no smaller than shipping two. Only
  `none` reduces the size.
- The bundled `config.json` lists only the chosen voices. A user who had picked a voice that isn't shipped falls back
  to the first available voice.
- To change the size/quality trade-off, point `epubReader.naturalVoiceModelDir` at another model variant (fp32,
  int8 vocoder, int8 all graphs). See [`tools/indic-tts/README.md`](tools/indic-tts/README.md).
- An unknown voice name fails the build. Publishing fails if voices are chosen but the model folder is missing; other
  builds only print a warning and bundle nothing.

To check what was bundled without publishing:

```sh
./gradlew :reader:assembleRelease -PepubReader.naturalVoices=female
unzip -l reader/build/outputs/aar/reader-release.aar | grep epub_reader/tts
```

## Building and testing

```sh
./gradlew assembleDebug          # build
./gradlew testDebugUnitTest      # unit tests
./gradlew lint ktlintCheck       # lint
```

Design, architecture and conventions are in [`CLAUDE.md`](CLAUDE.md). The natural voice engine, benchmarks and model
setup are in [`tools/indic-tts/README.md`](tools/indic-tts/README.md).
