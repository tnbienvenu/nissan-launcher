package com.optimum.nissanlauncher

import android.app.Activity
import android.content.Context
import java.util.Calendar

/**
 * Les 6 identités graphiques (v1.4) : chacune a sa mise en page, sa tuile de favori,
 * son nombre de colonnes et deux styles (jour / nuit).
 *
 * Préférences (fichier « launcher ») :
 *  - theme     : clé du thème (inchangée depuis la v1.2)
 *  - day_night : "auto" (défaut, jour de 6 h 30 à 18 h 30), "jour" ou "nuit"
 */
object ThemeManager {

    data class LauncherTheme(
        val key: String,
        val labelRes: Int,
        val layoutRes: Int,
        val itemRes: Int,
        val columnsRes: Int,
        val dayStyle: Int,
        val nightStyle: Int,
        /** true : les icônes automatiques sont les PNG NTG ; false : les pictogrammes du thème. */
        val usesNtgIcons: Boolean
    )

    val THEMES = listOf(
        LauncherTheme("ntg_chrome", R.string.theme_ntg_chrome, R.layout.activity_main_ntg, R.layout.item_fav_ntg,
            R.integer.cols_ntg, R.style.Theme_Nissan_Ntg_Jour, R.style.Theme_Nissan_Ntg_Nuit, true),
        LauncherTheme("mbux_sapphire", R.string.theme_mbux_sapphire, R.layout.activity_main_mbux, R.layout.item_fav_mbux,
            R.integer.cols_mbux, R.style.Theme_Nissan_Mbux_Jour, R.style.Theme_Nissan_Mbux_Nuit, false),
        LauncherTheme("obsidian", R.string.theme_obsidian, R.layout.activity_main_obsidian, R.layout.item_fav_obsidian,
            R.integer.cols_obsidian, R.style.Theme_Nissan_Obsidian_Jour, R.style.Theme_Nissan_Obsidian_Nuit, false),
        LauncherTheme("glacier", R.string.theme_glacier, R.layout.activity_main_glacier, R.layout.item_fav_glacier,
            R.integer.cols_glacier, R.style.Theme_Nissan_Glacier_Jour, R.style.Theme_Nissan_Glacier_Nuit, false),
        LauncherTheme("ios_glass", R.string.theme_ios_glass, R.layout.activity_main_ios, R.layout.item_fav_ios,
            R.integer.cols_ios, R.style.Theme_Nissan_Ios_Jour, R.style.Theme_Nissan_Ios_Nuit, false),
        LauncherTheme("samsung_aurora", R.string.theme_samsung_aurora, R.layout.activity_main_aurora, R.layout.item_fav_aurora,
            R.integer.cols_aurora, R.style.Theme_Nissan_Aurora_Jour, R.style.Theme_Nissan_Aurora_Nuit, false)
    )

    const val MODE_AUTO = "auto"
    const val MODE_DAY = "jour"
    const val MODE_NIGHT = "nuit"
    val MODES = listOf(MODE_AUTO, MODE_DAY, MODE_NIGHT)

    private const val KEY_THEME = "theme"
    private const val KEY_DAY_NIGHT = "day_night"
    private const val DAY_START_MIN = 6 * 60 + 30   // 06:30
    private const val DAY_END_MIN = 18 * 60 + 30    // 18:30

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    fun current(ctx: Context): LauncherTheme {
        val key = prefs(ctx).getString(KEY_THEME, null)
        return THEMES.firstOrNull { it.key == key } ?: THEMES[0]
    }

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

    /** Style à appliquer maintenant (thème + jour/nuit). */
    fun styleFor(ctx: Context): Int = current(ctx).let { if (isNight(ctx)) it.nightStyle else it.dayStyle }

    /** À appeler AVANT super.onCreate() / setContentView(). Renvoie le style appliqué. */
    fun apply(activity: Activity): Int = styleFor(activity).also { activity.setTheme(it) }

    fun set(ctx: Context, key: String) {
        prefs(ctx).edit().putString(KEY_THEME, key).apply()
    }

    fun reset(ctx: Context) {
        prefs(ctx).edit().remove(KEY_THEME).apply()
    }
}
