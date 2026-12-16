package com.optimum.nissanlauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.text.InputType
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.Toast
import java.util.Locale

/**
 * Domicile et Bureau : adresses saisies par l'utilisateur, conservées UNIQUEMENT sur l'appareil
 * (préférences dest_home, dest_work). Aucune adresse par défaut, aucun service payant :
 * le guidage s'ouvre dans Google Maps (google.navigation:) ou Waze (waze://), au choix (nav_app).
 */
class Destinations(private val activity: Activity) {

    companion object {
        const val HOME = "dest_home"
        const val WORK = "dest_work"
        const val KEY_APP = "nav_app"
        const val APP_MAPS = "maps"
        const val APP_WAZE = "waze"
        private const val MAPS_PKG = "com.google.android.apps.maps"
        private const val WAZE_PKG = "com.waze"
        private const val COORDS_PREFIX = "geo:"
    }

    private val prefs = activity.getSharedPreferences("launcher", Activity.MODE_PRIVATE)

    fun get(key: String): String? = prefs.getString(key, null)?.takeIf { it.isNotBlank() }

    fun navApp(): String = if (prefs.getString(KEY_APP, APP_MAPS) == APP_WAZE) APP_WAZE else APP_MAPS

    fun setNavApp(app: String) = prefs.edit().putString(KEY_APP, app).apply()

    /** Texte affiché : l'adresse saisie, ou « Position enregistrée » pour des coordonnées. */
    fun describe(key: String): String? =
        get(key)?.let { if (it.startsWith(COORDS_PREFIX)) activity.getString(R.string.dest_saved_position) else it }

    /** Lance le guidage. Renvoie false si aucune application de guidage n'est disponible. */
    fun navigate(key: String): Boolean {
        val dest = get(key) ?: return false
        val coords = dest.removePrefix(COORDS_PREFIX).takeIf { dest.startsWith(COORDS_PREFIX) }
        val preferWaze = navApp() == APP_WAZE
        val order = if (preferWaze) listOf(APP_WAZE, APP_MAPS) else listOf(APP_MAPS, APP_WAZE)
        for (app in order) {
            val intent = when (app) {
                APP_WAZE -> Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse(if (coords != null) "waze://?ll=$coords&navigate=yes" else "waze://?q=${Uri.encode(dest)}&navigate=yes")
                ).setPackage(WAZE_PKG)
                else -> Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=${Uri.encode(coords ?: dest)}"))
                    .setPackage(MAPS_PKG)
            }
            if (intent.resolveActivity(activity.packageManager) != null) {
                activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            }
        }
        return false
    }

    /** Saisie de l'adresse (ou position actuelle). [onChanged] est appelé après enregistrement. */
    fun edit(key: String, currentPosition: Location?, onChanged: () -> Unit) {
        val density = activity.resources.displayMetrics.density
        val input = EditText(activity).apply {
            setText(get(key)?.takeIf { !it.startsWith(COORDS_PREFIX) }.orEmpty())
            hint = activity.getString(R.string.dest_dialog_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setSingleLine(true)
            textSize = 20f
            minHeight = (64 * density).toInt()
            setSelection(text.length)
            // Paysage : pas de saisie plein écran, la boîte de dialogue reste visible au-dessus du clavier
            imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI or android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        }
        val pad = (20 * density).toInt()
        val box = FrameLayout(activity).apply {
            setPadding(pad, pad / 2, pad, 0)
            addView(input)
        }
        val builder = AlertDialog.Builder(activity, R.style.LauncherDialog)
            .setTitle(if (key == HOME) R.string.dest_home else R.string.dest_work)
            .setView(box)
            .setPositiveButton(R.string.ok) { _, _ ->
                val text = input.text.toString().trim().take(200)
                if (text.isEmpty()) prefs.edit().remove(key).apply() else prefs.edit().putString(key, text).apply()
                onChanged()
            }
            .setNegativeButton(R.string.dest_clear) { _, _ ->
                prefs.edit().remove(key).apply()
                onChanged()
            }
        if (currentPosition != null) {
            builder.setNeutralButton(R.string.dest_use_position) { _, _ ->
                val value = String.format(Locale.US, "%s%.6f,%.6f", COORDS_PREFIX, currentPosition.latitude, currentPosition.longitude)
                prefs.edit().putString(key, value).apply()
                Toast.makeText(activity, R.string.dest_saved_position, Toast.LENGTH_SHORT).show()
                onChanged()
            }
        }
        builder.show().window?.setSoftInputMode(
            android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        )
    }

    fun chooseNavApp(onChanged: () -> Unit) {
        val apps = listOf(APP_MAPS to R.string.nav_app_maps, APP_WAZE to R.string.nav_app_waze)
        val current = apps.indexOfFirst { it.first == navApp() }
        AlertDialog.Builder(activity, R.style.LauncherDialog)
            .setTitle(R.string.nav_app_title)
            .setSingleChoiceItems(apps.map { activity.getString(it.second) as CharSequence }.toTypedArray(), current) { d, which ->
                setNavApp(apps[which].first)
                d.dismiss()
                onChanged()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
}
