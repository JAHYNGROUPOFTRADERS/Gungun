# ProGuard / R8 rules for Gungun Music (com.gungun.music)
# Uses proguard-android-optimize.txt; keep only reflection/dynamic-loading boundaries.

# Keep line numbers & normalized source file names for crash reporting stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Generic signatures & annotations required by Retrofit, Gson, Coroutines, and Room
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

# ------------------------------------------------------------------
# Echo extension API & Gungun dynamic extension contract
# Extensions (.eapk/.apk) are loaded at runtime via DexClassLoader and
# link against these interfaces and model classes on the host classpath.
# ------------------------------------------------------------------
-keep interface com.gungun.music.extension.GungunMusicExtension { *; }
-keep class com.gungun.music.domain.model.** { *; }
-keep class dev.brahmkshatriya.echo.common.** { *; }

# Keep EchoAdapter's SharedPreferencesEchoSettings if referenced via interface
-keep class com.gungun.music.data.extension.EchoExtensionAdapter$SharedPreferencesEchoSettings { *; }

# ------------------------------------------------------------------
# Room database entities & generated implementations
# ------------------------------------------------------------------
-keep @androidx.room.Entity class * { *; }
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn androidx.room.paging.**

# ------------------------------------------------------------------
# Retrofit & Gson
# ------------------------------------------------------------------
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.bouncycastle.**

# ------------------------------------------------------------------
# OkHttp / Kotlin / Coroutines
# ------------------------------------------------------------------
-keepclassmembers class kotlinx.coroutines.internal.MainDispatcherFactory { *; }
-keepclassmembers class kotlinx.coroutines.CoroutineExceptionHandler { *; }

# ------------------------------------------------------------------
# Media3 / ExoPlayer
# ------------------------------------------------------------------
-keepclassmembers class com.gungun.music.player.GungunPlaybackService {
    public <init>();
}

# ------------------------------------------------------------------
# Crash report DTOs (serialized via org.json, no reflection needed)
# ------------------------------------------------------------------
-keep class com.gungun.music.crash.CrashReportPayload { *; }
