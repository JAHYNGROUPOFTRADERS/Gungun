package com.gungun.music.ui.localization

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

enum class AppLanguage(val tag: String, val nativeLabel: String) {
    SYSTEM("", "System"),
    ENGLISH("en", "English"),
    HINDI("hi", "हिन्दी");

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag == tag } ?: SYSTEM
    }
}

/**
 * Returns a [Context] configured with the selected [language] locale without
 * restarting the Activity or losing playback/navigation state.
 */
fun Context.withAppLanguage(language: AppLanguage): Context {
    if (language == AppLanguage.SYSTEM) return this
    val locale = Locale.forLanguageTag(language.tag)
    val config = Configuration(resources.configuration)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        val locales = LocaleList(locale)
        config.setLocales(locales)
    } else {
        @Suppress("DEPRECATION")
        config.setLocale(locale)
    }
    val localized = createConfigurationContext(config)
    return object : ContextWrapper(localized) {
        override fun getApplicationContext(): Context = this@withAppLanguage.applicationContext
    }
}
