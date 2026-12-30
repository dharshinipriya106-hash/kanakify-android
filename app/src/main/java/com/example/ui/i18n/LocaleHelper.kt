package com.example.ui.i18n

import android.content.Context
import android.content.res.Configuration
import com.example.domain.AppLanguage
import java.util.Locale

/**
 * Produces a locale-wrapped Context for English (en-IN) or Tamil (ta-IN) resource lookups
 * without restarting the Activity or losing any in-memory/Room state.
 */
object LocaleHelper {
    fun localeFor(language: AppLanguage): Locale = when (language) {
        AppLanguage.TAMIL -> Locale("ta", "IN")
        AppLanguage.ENGLISH -> Locale("en", "IN")
    }

    fun speechTagFor(language: AppLanguage): String = when (language) {
        AppLanguage.TAMIL -> "ta-IN"
        AppLanguage.ENGLISH -> "en-IN"
    }

    fun localizedContext(base: Context, language: AppLanguage): Context {
        val locale = localeFor(language)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        return base.createConfigurationContext(config)
    }

    fun localizedContext(base: Context, languageCode: String?): Context {
        val lang = AppLanguage.entries.firstOrNull { it.code == languageCode } ?: AppLanguage.ENGLISH
        return localizedContext(base, lang)
    }
}
