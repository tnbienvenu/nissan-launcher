package com.optimum.nissanlauncher

import android.app.Activity
import android.content.Context

/** Les 6 thèmes de la collection Premium : choix persistant, appliqué au démarrage des écrans. */
object ThemeManager {

    data class LauncherTheme(val key: String, val labelRes: Int, val styleRes: Int)

    val THEMES = listOf(
        LauncherTheme("ntg_chrome", R.string.theme_ntg_chrome, R.style.Theme_Nissan_NtgChrome),
        LauncherTheme("mbux_sapphire", R.string.theme_mbux_sapphire, R.style.Theme_Nissan_MbuxSapphire),
        LauncherTheme("obsidian", R.string.theme_obsidian, R.style.Theme_Nissan_Obsidian),
        LauncherTheme("glacier", R.string.theme_glacier, R.style.Theme_Nissan_Glacier),
        LauncherTheme("ios_glass", R.string.theme_ios_glass, R.style.Theme_Nissan_IosGlass),
        LauncherTheme("samsung_aurora", R.string.theme_samsung_aurora, R.style.Theme_Nissan_SamsungAurora)
    )

    private const val KEY_THEME = "theme"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    fun current(ctx: Context): LauncherTheme {
        val key = prefs(ctx).getString(KEY_THEME, null)
        return THEMES.firstOrNull { it.key == key } ?: THEMES[0]
    }

    /** À appeler AVANT super.onCreate() / setContentView(). */
    fun apply(activity: Activity) = activity.setTheme(current(activity).styleRes)

    fun set(ctx: Context, key: String) {
        prefs(ctx).edit().putString(KEY_THEME, key).apply()
    }

    fun reset(ctx: Context) {
        prefs(ctx).edit().remove(KEY_THEME).apply()
    }
}
