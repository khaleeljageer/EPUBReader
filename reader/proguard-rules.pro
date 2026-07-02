# Module-internal release rules. Consumer-facing keeps live in consumer-rules.pro.

# Hilt / Dagger generated code is handled by the Hilt Gradle plugin; no manual keeps needed.

# Keep @Parcelize CREATOR fields for config transported through the Intent.
-keepclassmembers class com.jskaleel.reader.api.** implements android.os.Parcelable {
    public static final ** CREATOR;
}

# Keep enum valueOf/values used by config deserialization.
-keepclassmembers enum com.jskaleel.reader.api.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
