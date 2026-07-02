# Rules shipped to any app that consumes :reader.

# --- Readium ---
# Readium relies on reflection for parsers/services; keep its runtime surface.
-keep class org.readium.** { *; }
-dontwarn org.readium.**

# --- kotlinx.serialization (EpubPreferences persistence) ---
-keepclassmembers class **$$serializer { *; }
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- Room ---
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn androidx.room.paging.**
