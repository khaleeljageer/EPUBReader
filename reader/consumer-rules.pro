# Consumer R8 rules for com.jskaleel.epub. Readium ships its own consumer rules.
# Public API used by host apps.
-keep class com.jskaleel.epub.EpubReader { *; }
-keep class com.jskaleel.epub.EpubReaderConfig { *; }
-keep class com.jskaleel.epub.EpubSource { *; }
-keep class com.jskaleel.epub.EpubSource$* { *; }

# ONNX Runtime (natural Tamil voice): its native code finds these classes, constructors and fields by name over JNI,
# so R8 must not rename or remove them. The AAR's own rules only keep the telemetry classes.
-keep class ai.onnxruntime.** { *; }
