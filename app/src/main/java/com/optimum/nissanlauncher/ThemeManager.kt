package com.optimum.nissanlauncher

import android.app.Activity
import android.content.Context
import java.util.Calendar

/**
 * Glacier Smart Cockpit (v2.0) : une seule interface, en mode jour et nuit.
 *
 * Préférences (fichier « launcher ») :
 *  - day_night : "auto" (défaut, jour de 6 h 30 à 18 h 30), "jour" ou "nuit"
 *  - theme     : choix des six anciens thèmes (v1.2 à v1.4). IGNORÉ mais conservé tel quel,
 *                pour permettre un retour à la v1.4 sans perte.
 *  - glass_alpha : transparence des panneaux (255 standard, 190, 130)
 */
object ThemeManager {

    const val MODE_AUTO = "auto"
    const val MODE_DAY = "jour"
    const val MODE_NIGHT = "nuit"
    val MODES = listOf(MODE_AUTO, MODE_DAY, MODE_NIGHT)

    val GLASS_LEVELS = listOf(255 to R.string.transparency_standard, 190 to R.string.transparency_more,
        130 to R.string.transparency_max)

    private const val KEY_DAY_NIGHT = "day_night"
    private const val KEY_GLASS = "glass_alpha"
    private const val DAY_START_MIN = 6 * 60 + 30   // 06:30
    private const val DAY_END_MIN = 18 * 60 + 30    // 18:30

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    fun dayNightMode(ctx: Context): String =
        prefs(ctx).getString(KEY_DAY_NIGHT, null)?.takeIf { it in MODES } ?: MODE_AUTO

    fun setDayNightMode(ctx: Context, mode: String) {
        prefs(ctx).edit().putString(KEY_DAY_NIGHT, mode).apply()
    }

    fun modeLabelRes(mode: String): Int = when (mode) {
        MODE_DAY -> R.string.day_night_day
        MODE_NIGHT -> R.string.day_night_night
        else -> R.string.day_night_auto
    }

    fun isNight(ctx: Context): Boolean = when (dayNightMode(ctx)) {
        MODE_DAY -> false
        MODE_NIGHT -> true
        else -> {
            val now = Calendar.getInstance()
            val minutes = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
            minutes < DAY_START_MIN || minutes >= DAY_END_MIN
        }
    }

    /** Style à appliquer maintenant (jour ou nuit). */
    fun styleFor(ctx: Context): Int = if (isNight(ctx)) R.style.Theme_Cockpit_Nuit else R.style.Theme_Cockpit_Jour

    /** À appeler AVANT super.onCreate() / setContentView(). Renvoie le style appliqué. */
    fun apply(activity: Activity): Int = styleFor(activity).also { activity.setTheme(it) }

    fun glassAlpha(ctx: Context): Int =
        prefs(ctx).getInt(KEY_GLASS, 255).takeIf { v -> GLASS_LEVELS.any { it.first == v } } ?: 255

    fun setGlassAlpha(ctx: Context, alpha: Int) {
        prefs(ctx).edit().putInt(KEY_GLASS, alpha).apply()
    }
}
