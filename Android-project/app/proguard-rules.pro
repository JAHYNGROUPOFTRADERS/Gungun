# ProGuard rules for Stealth

# Extension packages are loaded at runtime with DexClassLoader and link against
# the Echo common API and Stealth's extension interface by name. Keep that API
# surface unobfuscated so installed extensions keep working in release builds.
-keep class dev.brahmkshatriya.echo.** { *; }
-keep interface com.gungun.music.extension.** { *; }
-keep class com.gungun.music.extension.** { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod

# Remove debug/verbose logging from release builds (privacy: perf logs include track titles)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
