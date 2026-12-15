package com.optimum.nissanlauncher

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.util.TypedValue
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability

/**
 * Paramètres → Diagnostic : capacités réelles du boîtier (lecture seule).
 * Une capture de cet écran suffit pour vérifier la compatibilité sur l'AI Box.
 */
class DiagnosticActivity : Activity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(MainActivity.frenchContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        val text = TextView(this).apply {
            setTextColor(color(R.attr.nlText))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setLineSpacing(0f, 1.15f)
            text = report().joinToString("\n") { (k, v) -> "$k : $v" }
            setTextIsSelectable(true)
        }
        val title = TextView(this).apply {
            setText(R.string.diag_title)
            setTextColor(color(R.attr.nlText))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
            setPadding(0, 0, 0, (10 * d).toInt())
        }
        val close = TextView(this).apply {
            setText(R.string.close)
            setTextColor(color(R.attr.nlOnAccentFill))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            gravity = Gravity.CENTER
            minHeight = (64 * d).toInt()
            minWidth = (160 * d).toInt()
            setBackgroundResource(R.drawable.ck_chip_accent)
            setOnClickListener { finish() }
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.ck_glass)
            val p = (18 * d).toInt()
            setPadding(p, p, p, p)
            addView(title)
            addView(text)
            addView(close, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = (14 * d).toInt() })
        }
        setContentView(ScrollView(this).apply {
            val p = (12 * d).toInt()
            setPadding(p, p, p, p)
            addView(card)
        })
    }

    private fun color(attr: Int): Int {
        val tv = TypedValue()
        theme.resolveAttribute(attr, tv, true)
        return tv.data
    }

    private fun version(pkg: String): String = try {
        @Suppress("DEPRECATION")
        packageManager.getPackageInfo(pkg, 0).versionName ?: "installé"
    } catch (e: PackageManager.NameNotFoundException) {
        "absent"
    }

    private fun yes(b: Boolean) = if (b) "oui" else "non"

    private fun report(): List<Pair<String, String>> {
        val dm = resources.displayMetrics
        val cfg = resources.configuration
        val play = try {
            val code = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this)
            if (code == ConnectionResult.SUCCESS) "disponibles (${version("com.google.android.gms")})"
            else "indisponibles (code $code)"
        } catch (e: Throwable) {
            "indisponibles"
        }
        val key = try {
            packageManager.getApplicationInfo(packageName, PackageManager.GET_META_DATA)
                .metaData?.getString("com.google.android.geo.API_KEY").isNullOrBlank().not()
        } catch (e: Exception) {
            false
        }
        val lm = getSystemService(LOCATION_SERVICE) as? LocationManager
        val gpsHw = packageManager.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)
        val gpsOn = try { lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true } catch (e: Exception) { false }
        val netLoc = try { lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true } catch (e: Exception) { false }
        val perm = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val assistant = Intent(Intent.ACTION_VOICE_COMMAND).resolveActivity(packageManager) != null ||
            Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).resolveActivity(packageManager) != null
        val dialer = Intent(Intent.ACTION_DIAL).resolveActivity(packageManager) != null
        val notif = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(packageName) == true
        val tier = when {
            cfg.screenHeightDp >= 540 -> "grand"
            cfg.screenHeightDp >= 400 -> "moyen"
            else -> "compact"
        }
        return listOf(
            "Nissan Launcher" to version(packageName),
            "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "Appareil" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "Écran" to "${dm.widthPixels}×${dm.heightPixels} px · ${dm.densityDpi} dpi · ${cfg.screenWidthDp}×${cfg.screenHeightDp} dp utiles · palier $tier",
            "Services Google Play" to play,
            "Clé Maps configurée" to yes(key),
            "Google Maps" to version("com.google.android.apps.maps"),
            "Waze" to version("com.waze"),
            "Récepteur GPS" to yes(gpsHw),
            "GPS activé" to yes(gpsOn),
            "Localisation réseau" to yes(netLoc),
            "Permission de localisation" to yes(perm),
            "Assistant vocal disponible" to yes(assistant),
            "Application téléphone" to yes(dialer),
            "Accès aux notifications (musique)" to yes(notif),
        )
    }
}
