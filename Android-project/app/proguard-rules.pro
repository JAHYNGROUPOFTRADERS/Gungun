# ProGuard rules for Gungun

# Extension packages are loaded at runtime with DexClassLoader and link against
# the Echo common API and Gungun's extension interface by name. Keep that API
# surface unobfuscated so installed extensions keep working in release builds.
-keep class dev.brahmkshatriya.echo.** { *; }
-keep interface com.gungun.music.extension.** { *; }
-keep class com.gungun.music.extension.** { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod
