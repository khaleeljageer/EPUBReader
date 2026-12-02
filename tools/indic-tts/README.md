# Natural Tamil voice (indic-tiny-tts) — feasibility

Branch `indic-tts`. Model: [sulabhkatiyar/indic-tiny-tts-tamil](https://huggingface.co/sulabhkatiyar/indic-tiny-tts-tamil)
(Matcha-style acoustic model + Vocos vocoder, 22.5 M params, 24 kHz, two voices: female/male; three ONNX graphs, 91 MB fp32).

## What was built

`reader/src/main/java/com/jskaleel/epub/engine/tts/indic/`

| File | Role |
|------|------|
| `TamilTextFrontend` | Kotlin port of the model's text normaliser for Tamil: NFC, numbers (lakh/crore, fused thousands), decimals, `%`, `₹`, dates, symbols read as words (`&`, `+`, `@`, `20x1`), punctuation map, vocabulary fit, chunking |
| `TamilLatinReader` | Port of the reference Latin reader (`textnorm.latin`, translit-1.2) for Tamil: English words in Tamil text are read in Tamil script from the frozen lexicon (`assets/epub_reader/tts/latin_ta.tsv`, 13 k words), acronyms spelled, URLs/e-mails read, rule-based fallback for other words |
| `IndicTtsModel` | ONNX Runtime pipeline: text encoder → durations/length regulation → 4 Euler steps of the flow decoder → Vocos → `Istft` |
| `Istft` | Inverse STFT (radix-2 FFT, Hann, centre padding); the vocoder graph outputs a spectrum |
| `IndicTtsEngine` | Readium `TtsEngine`: streaming `AudioTrack`, sentence prefetch, gapless joins |
| `IndicTtsEngineProvider` | Readium `TtsEngineProvider` + `IndicTtsModelStore` (model folder, loads once) |

`TtsController` picks the engine from the voice id (`indic:female` / `indic:male`); the Listen screen shows
**Natural · Female / Male** after the system voices when the book is Tamil and the model is installed. Everything else
(sentence highlight in the page, read-along, media notification, lock screen, speed, pitch, voice switch) is Readium's
TTS navigator, unchanged.

## Bundling the model in the library (choose before publishing)

The `:reader` AAR bundles the model from `tts-models/` (tracked in git). Two properties in `gradle.properties` (or `-P` on
the command line) choose what ships:

| Property | Values | Default |
|----------|--------|---------|
| `epubReader.naturalVoices` | `female`, `male`, `female,male`, or `none` | `female,male` |
| `epubReader.naturalVoiceModelDir` | model folder (config.json + onnx/), relative to the root project | `tts-models/indic-tiny-tts-tamil` |

```sh
./gradlew :reader:publishToMavenLocal                                   # both voices
./gradlew :reader:publishToMavenLocal -PepubReader.naturalVoices=female # Natural · Female only
./gradlew :reader:publishToMavenLocal -PepubReader.naturalVoices=none   # no model, no ONNX Runtime
```

- Both voices are speaker ids in the **same three graphs**, so shipping one voice is no smaller than shipping two. The
  bundled `config.json` lists only the chosen voices, and the Listen screen shows only those.
- `none` leaves the model out and makes `onnxruntime-android` `compileOnly`, so it isn't in the published POM. This
  saves 50 MB of assets plus 26–45 MB of native code per ABI. The reader then offers only the system voices.
- Size and quality come from the model folder: point `naturalVoiceModelDir` at another variant from `quantize.py`
  (see "Size options" below).
- Publishing fails if voices are chosen but the folder is missing. Other builds print a warning and bundle nothing.
- Host apps should add `androidResources { noCompress += "onnx" }` (the sample app does). Compressed models still work,
  but the first copy is slower, and the model is copied again after each app update.

On first Listen with a natural voice, `IndicTtsModelStore` copies the files into `noBackupFilesDir` (ONNX Runtime
needs a file path). It copies them again when a bundled file's size changes. A host app can override the bundled
model by putting its own folder at `assets/epub_reader/tts/indic-tiny-tts-tamil/`. Release builds of the sample are
ARM-only (`armeabi-v7a`, `arm64-v8a`). The reader keeps all `ai.onnxruntime` classes from R8
(`reader/consumer-rules.pro`) because its JNI code looks them up by name.

The shipped setup is the **int8 vocoder** (`quantize_dynamic`, QInt8 weights; 54 → 13.7 MB) with an fp32 text
encoder and flow decoder: 50 MB in all.

```sh
git clone https://huggingface.co/sulabhkatiyar/indic-tiny-tts-tamil   # needs git-lfs
mkdir -p tts-models/indic-tiny-tts-tamil
cp -r indic-tiny-tts-tamil/config.json indic-tiny-tts-tamil/onnx tts-models/indic-tiny-tts-tamil/
# replace the vocoder with its int8 version
python -c "from onnxruntime.quantization import quantize_dynamic, QuantType; quantize_dynamic('indic-tiny-tts-tamil/onnx/vocoder.onnx', 'tts-models/indic-tiny-tts-tamil/onnx/vocoder.onnx', weight_type=QuantType.QInt8)"
```

## Side-loading the model (debug builds only, without bundling)

`run-as` only works on debuggable builds.

```sh
git clone https://huggingface.co/sulabhkatiyar/indic-tiny-tts-tamil   # needs git-lfs; only config.json + onnx/ are used
T=/data/local/tmp/indic-tiny-tts-tamil; P=com.example.sampleepub; D=no_backup/epub_reader/tts/indic-tiny-tts-tamil
adb shell mkdir -p $T/onnx && adb push indic-tiny-tts-tamil/config.json $T/ && adb push indic-tiny-tts-tamil/onnx/*.onnx $T/onnx/
adb shell chmod -R a+rX $T
adb shell run-as $P mkdir -p $D/onnx && adb shell run-as $P cp $T/config.json $D/
for g in text_encoder flow_decoder vocoder; do adb shell run-as $P cp $T/onnx/$g.onnx $D/onnx/; done
```

(`adb push` into `Android/data/<app>/files` does not work: on Samsung the app can't read files pushed there by the shell.)

## Results (Galaxy A13, Exynos 850, 8 × Cortex-A55, **32-bit userspace**, Android 14)

On-device benchmark (`IndicTtsDeviceBenchmark`, 34 s of Tamil speech, compute ÷ audio duration):

| Threads | Flow steps | RTF |
|--------:|-----------:|----:|
| 2 | 4 | 1.11 |
| 4 | 4 | 0.62 |
| **6** | **4** | **0.50** |
| 6 | 2 | 0.37 |
| 8 | 4 | 0.78 |

The default thread count is `cores − 2` in the range 2–6. Model load takes 1.4–2.0 s.

Reading a normal (one file per chapter) Tamil EPUB in the app, at 6 threads and 4 steps:
- Listen → first audio after about 6.7 s (1.8 s model load + 1.5 s first sentence).
- After that, 12 of 13 sentences were prefetched and started 2–9 ms after Readium asked; 2 underruns in about 95 s.
- Pause/resume 4 ms, next sentence 2 ms, voice or speed change 2.5 s (the sentence is re-synthesised), switching to and
  from Google TTS works.
- A whole-book single-XHTML EPUB (converted .docx, 1,639 sentences) needs about 18–25 s before reading starts. That
  time goes to Readium parsing the resource, for Google TTS as well.

Desktop (Ryzen 9 9900X, 1 thread): RTF 0.028.

Correctness:
- The Kotlin pipeline equals the Python ONNX runtime with the same noise: SNR 100 dB and 224 dB (`IndicTtsModelParityTest`).
- Cardinals match the reference frontend for 2,461 / 2,461 numbers.
- Whole sentences: 99.9 % of 1,500 sentences from the bundled Tamil books are identical (`TamilTextFrontendTest`),
  including all 65 sentences with English words in them (95.5 % before the Latin reader, when English words were
  skipped). The rule fallback and letter names match the reference for 3,020 words (`latin_rules.tsv`).

Size options (log-spectrogram distance against fp32; for scale, two fp32 runs with different noise differ by 4.6 dB):

| Variant | Size | Phone RTF | Δ |
|---------|-----:|----------:|--:|
| fp32 (shipped config) | 91 MB | 0.50–0.54 | — |
| int8 vocoder only | 50 MB | 0.50 | 2.4 dB |
| int8 all graphs | 24 MB | 0.70 (slower on 32-bit ARM) | 6.4 dB |
| fp32, 2 flow steps | 91 MB | 0.37 | 3.0 dB |

## Open items before shipping

1. **Model delivery**: bundled in the reader AAR for now (`epubReader.naturalVoices`) (50 MB with the int8 vocoder, plus 50 MB once it's copied
   out on first use). For Play, use Play Asset Delivery or a download on first use.
2. **APK size**: `onnxruntime-android` adds 26 MB (armeabi-v7a) / 36 MB (arm64) of native code per ABI. Use ABI splits
   or app bundles, or a minimal ORT build with only these graphs' operators.
3. **Telemetry**: ORT 1.32's AAR adds `INTERNET` and a telemetry `ContentProvider`. The reader removes the provider. Host
   apps that are offline should also remove `INTERNET` (the sample app does).
4. **Licences**: acoustic weights CC-BY-4.0 (attribute the model and the AI4Bharat Rasa dataset), Vocos MIT, frontend
   and runtime code MIT (the Kotlin port derives from it). Put the notices in `assets/epub_reader/licenses/`.
5. **Latin text**: done (`TamilLatinReader`). English words are spoken with the Tamil voice's accent, from the
   lexicon; words outside it use the approximate rule fallback. Lexicon licences (IndicXlit MIT, CMUdict BSD-style) are
   in `assets/epub_reader/licenses/indic-tts-translit-NOTICE.txt`.
6. **Highlight timing**: Readium moves the highlight when a sentence is requested. With prefetch the request happens
   ≤150 ms before the previous sentence ends, so the highlight stays in step. The model's per-character durations
   could also drive word-level highlighting (`onRange`).
7. **Pitch** is applied through `AudioTrack` playback parameters (time-stretch), not by the model.

## Reproducing

- `python goldens.py <model> <out> <tamil epubs…>` regenerates `reader/src/test/resources/indic_tts/`.
- `python latin_rules.py <model> reader/src/test/resources/indic_tts/latin_rules.tsv /usr/share/dict/words` regenerates
  the Latin rule goldens.
- `latin_ta.tsv` is the model's `indic_tiny_tts/textnorm/_translit/lexicon/ta.tsv.gz` (a Git LFS file), unzipped.
- `python parity.py <model> <out>`, then
  `./gradlew :reader:testDebugUnitTest --tests '*IndicTtsModelParityTest*' -Pindic.model.dir=<model> -Pindic.parity.dir=<out>`.
- `python quantize.py <model> <out>` writes the int8 variants.
- The device benchmark needs the model in the **test** app (`com.jskaleel.epub.test`, same `run-as` steps). Run
  `adb shell am instrument -w -e class com.jskaleel.epub.engine.tts.indic.IndicTtsDeviceBenchmark [-e threads 4,6] [-e steps 4,2] [-e model <folder>] com.jskaleel.epub.test/androidx.test.runner.AndroidJUnitRunner`
  and read the results from logcat tag `IndicTtsBench`.
