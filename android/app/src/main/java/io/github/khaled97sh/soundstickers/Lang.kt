package io.github.khaled97sh.soundstickers

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import java.util.Locale

/** The app language: Arabic unless the user picked English. Saved on the phone, no account. */
object Lang {
    const val AR = "ar"
    const val EN = "en"
    private const val PREFS = "settings"
    private const val KEY = "lang"

    /** Null until the user has chosen on first launch. */
    fun saved(ctx: Context): String? = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)

    fun current(ctx: Context): String = saved(ctx) ?: AR

    fun set(ctx: Context, lang: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, lang).apply()
    }

    /** Makes every string and the layout direction follow the chosen language. */
    fun wrap(base: Context): Context {
        val locale = Locale(current(base))
        Locale.setDefault(locale)
        val cfg = Configuration(base.resources.configuration)
        cfg.setLocale(locale)
        cfg.setLayoutDirection(locale)
        return base.createConfigurationContext(cfg)
    }

    fun activity(ctx: Context): Activity? {
        var c = ctx
        while (c is ContextWrapper) { if (c is Activity) return c; c = c.baseContext }
        return null
    }
}
