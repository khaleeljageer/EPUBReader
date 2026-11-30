# Consumer R8 rules for com.jskaleel.epub. Readium ships its own consumer rules.
# Public API used by host apps.
-keep class com.jskaleel.epub.EpubReader { *; }
-keep class com.jskaleel.epub.EpubReaderConfig { *; }
-keep class com.jskaleel.epub.EpubSource { *; }
-keep class com.jskaleel.epub.EpubSource$* { *; }
