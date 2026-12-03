package io.github.dickofn.otpaste.settings

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

object AppLocale {
    /** Applies the picker's choice (null = follow the phone). The UI calls this after saving the tag. */
    fun apply(tag: String?) {
        AppCompatDelegate.setApplicationLocales(
            if (tag == null) LocaleListCompat.getEmptyLocaleList()
            else LocaleListCompat.forLanguageTags(tag),
        )
    }

    /**
     * Context for strings built outside an activity (the SMS receiver). Android 13+ applies the
     * per-app language itself, so the context is returned as is. Below that, a receiver in a cold
     * process does not get the per-app locale, so the saved tag is applied by hand.
     */
    fun wrap(context: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return context
        val tag = Prefs(context).languageTag ?: return context
        val config = Configuration(context.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        return context.createConfigurationContext(config)
    }
}
