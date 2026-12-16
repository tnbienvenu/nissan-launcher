package com.optimum.nissanlauncher

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import android.graphics.Outline
import android.view.ViewOutlineProvider
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/**
 * Carte de l'accueil : OpenStreetMap via osmdroid (gratuit, sans clé ni compte de facturation).
 * Position en direct, recentrage, rendu nuit. Aucun itinéraire ici : le guidage s'ouvre dans
 * Google Maps ou Waze (Destinations, en-tête de la carte).
 *
 * États affichés (bandeau, la carte reste utilisable) : localisation non autorisée > hors connexion > GPS indisponible.
 * Si la carte ne peut pas être créée : raccourci explicite « Ouvrir Google Maps » (jamais de fausse carte).
 * Attribution « © OpenStreetMap contributors » toujours visible (licence ODbL).
 */
class MapCard(private val activity: Activity, private val night: Boolean, private val onOpenMaps: () -> Unit) {

    companion object {
        const val REQ_LOCATION = 51
        private const val KEY_LAT = "map_lat"
        private const val KEY_LNG = "map_lng"
        private const val KEY_ZOOM = "map_zoom"
        private const val KEY_ASKED = "location_asked"
        private const val GPS_TIMEOUT_MS = 45_000L
        private const val FIX_MAX_AGE_MS = 2 * 60_000L
        private const val ZOOM_CITY = Osm.ZOOM_CITY
        private const val ZOOM_STREET = Osm.ZOOM_STREET
        private val DEFAULT_CENTER = GeoPoint(Weather.LATITUDE, Weather.LONGITUDE) // Abidjan, avant la première position
    }

    private val prefs = activity.getSharedPreferences("launcher", Activity.MODE_PRIVATE)
    private val handler = Handler(Looper.getMainLooper())
    private val container: FrameLayout = activity.findViewById(R.id.mapContainer)
    private val fallback: View = activity.findViewById(R.id.mapFallback)
    private val banner: View = activity.findViewById(R.id.mapBanner)
    private val bannerIcon: ImageView = activity.findViewById(R.id.mapBannerIcon)
    private val bannerText: TextView = activity.findViewById(R.id.mapBannerText)
    private val bannerSub: TextView = activity.findViewById(R.id.mapBannerSub)
    private val bannerAction: View = activity.findViewById(R.id.mapBannerAction)
    private val controls: View = activity.findViewById(R.id.mapControls)

    private var mapView: MapView? = null
    private var me: Marker? = null
    private var online = true
    private var startedAt = 0L
    private var centeredOnce = false

    /** Dernière position connue (utilisée aussi pour « Position actuelle » de Domicile/Bureau). */
    var lastFix: Location? = null
        private set

    val available: Boolean get() = mapView != null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            lastFix = location
            showMe(location)
            if (!centeredOnce) {
                centeredOnce = true
                mapView?.controller?.animateTo(GeoPoint(location.latitude, location.longitude), ZOOM_STREET, 800L)
            }
            renderBanner()
        }
        // Méthodes déclarées explicitement : obligatoires avant Android 11 (sinon AbstractMethodError)
        @Deprecated("API < 29") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) = renderBanner()
        override fun onProviderDisabled(provider: String) = renderBanner()
    }

    private val gpsCheck = object : Runnable {
        override fun run() {
            renderBanner()
            handler.postDelayed(this, 10_000L)
        }
    }

    // ------------------------------------------------------------------ cycle de vie

    fun onCreate(@Suppress("UNUSED_PARAMETER") savedState: Bundle?) {
        fallback.setOnClickListener { onOpenMaps() }
        activity.findViewById<View>(R.id.btnRecenter).setOnClickListener { recenter() }
        activity.findViewById<View>(R.id.btnTraffic)?.visibility = View.GONE   // pas de trafic sur OpenStreetMap
        activity.findViewById<View>(R.id.btnMapFull)?.setOnClickListener { openFullscreen() }
        bannerAction.setOnClickListener { requestLocation(fromUser = true) }
        try {
            val view = Osm.newMapView(activity, night, activity.resources.getDimensionPixelSize(R.dimen.map_header_h) + 2)
            val lat = prefs.getFloat(KEY_LAT, Float.NaN)
            val lng = prefs.getFloat(KEY_LNG, Float.NaN)
            view.controller.setZoom(prefs.getFloat(KEY_ZOOM, ZOOM_CITY.toFloat()).toDouble())
            view.controller.setCenter(if (lat.isNaN() || lng.isNaN()) DEFAULT_CENTER else GeoPoint(lat.toDouble(), lng.toDouble()))
            container.addView(view, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            roundCorners()
            mapView = view
        } catch (e: Throwable) {
            mapView = null
            showFallback(activity.getString(R.string.maps_unavailable))
        }
    }

    fun onStart() {}

    fun onResume() {
        mapView?.onResume()
        if (!available) return
        startedAt = System.currentTimeMillis()
        if (hasPermission()) startLocation() else if (!prefs.getBoolean(KEY_ASKED, false)) requestLocation(fromUser = false)
        lastFix?.let { showMe(it) }
        handler.removeCallbacks(gpsCheck)
        handler.post(gpsCheck)
    }

    fun onPause() {
        mapView?.let { view ->
            val c = view.mapCenter
            prefs.edit().putFloat(KEY_LAT, c.latitude.toFloat()).putFloat(KEY_LNG, c.longitude.toFloat())
                .putFloat(KEY_ZOOM, view.zoomLevelDouble.toFloat()).apply()
            view.onPause()
        }
        handler.removeCallbacks(gpsCheck)
        stopLocation()
    }

    fun onStop() {}
    fun onDestroy() {
        mapView?.onDetach()
        mapView = null
    }
    fun onLowMemory() {}

    fun onSaveInstanceState(@Suppress("UNUSED_PARAMETER") out: Bundle) {
        // centre et zoom sont mémorisés dans les préférences (onPause)
    }

    fun setOnline(value: Boolean) {
        online = value
        renderBanner()
    }

    fun onPermissionsResult() {
        if (hasPermission()) startLocation()
        renderBanner()
    }

    // ------------------------------------------------------------------ carte

    /** La carte épouse les coins arrondis de la carte « verre ». */
    private fun roundCorners() {
        val r = activity.resources.getDimension(R.dimen.corner_l)
        container.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, r)
            }
        }
        container.clipToOutline = true
    }

    private fun showFallback(reason: String) {
        fallback.visibility = View.VISIBLE
        activity.findViewById<TextView>(R.id.mapFallbackReason).text = reason
        controls.visibility = View.GONE
        banner.visibility = View.GONE
    }

    /** Point bleu « vous êtes ici ». */
    private fun showMe(location: Location) {
        val view = mapView ?: return
        val marker = me ?: Osm.myMarker(activity, view).also { me = it }
        marker.position = GeoPoint(location.latitude, location.longitude)
        view.invalidate()
    }

    /** Carte plein écran (même carte, mêmes réglages), ouverte sur la vue en cours. */
    private fun openFullscreen() {
        val view = mapView ?: return
        val c = view.mapCenter
        activity.startActivity(
            Intent(activity, MapFullscreenActivity::class.java)
                .putExtra(MapFullscreenActivity.EXTRA_LAT, c.latitude)
                .putExtra(MapFullscreenActivity.EXTRA_LNG, c.longitude)
                .putExtra(MapFullscreenActivity.EXTRA_ZOOM, view.zoomLevelDouble)
        )
    }

    private fun recenter() {
        val fix = lastFix
        if (fix == null) {
            android.widget.Toast.makeText(activity, R.string.maps_position_unknown, android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        mapView?.controller?.animateTo(GeoPoint(fix.latitude, fix.longitude), ZOOM_STREET, 600L)
    }

    // ------------------------------------------------------------------ position

    private fun hasPermission(): Boolean =
        activity.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            activity.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun requestLocation(fromUser: Boolean) {
        val permanentlyDenied = prefs.getBoolean(KEY_ASKED, false) &&
            !activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
        if (fromUser && permanentlyDenied) {
            // Refus définitif : seule la fiche de l'application permet de l'autoriser
            try {
                activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + activity.packageName)))
            } catch (e: Exception) {
                // réglage introuvable
            }
            return
        }
        prefs.edit().putBoolean(KEY_ASKED, true).apply()
        activity.requestPermissions(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), REQ_LOCATION
        )
    }

    @SuppressLint("MissingPermission")
    private fun startLocation() {
        if (!hasPermission()) return
        val lm = activity.getSystemService(Activity.LOCATION_SERVICE) as? LocationManager ?: return
        for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            try {
                if (provider in lm.allProviders) {
                    lm.getLastKnownLocation(provider)?.let { loc ->
                        if (lastFix == null || loc.time > lastFix!!.time) lastFix = loc
                    }
                    lastFix?.let { showMe(it) }
                    lm.requestLocationUpdates(provider, 5_000L, 5f, locationListener, Looper.getMainLooper())
                }
            } catch (e: Exception) {
                // fournisseur absent ou refusé
            }
        }
    }

    private fun stopLocation() {
        val lm = activity.getSystemService(Activity.LOCATION_SERVICE) as? LocationManager ?: return
        try {
            lm.removeUpdates(locationListener)
        } catch (e: Exception) {
            // ignoré
        }
    }

    private fun gpsAvailable(): Boolean {
        val lm = activity.getSystemService(Activity.LOCATION_SERVICE) as? LocationManager ?: return false
        val enabled = try {
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) || lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        } catch (e: Exception) {
            false
        }
        if (!enabled) return false
        val fresh = lastFix?.let { System.currentTimeMillis() - it.time < FIX_MAX_AGE_MS } == true
        // Pas de verdict pendant les premières secondes : le GPS peut mettre du temps à répondre.
        return fresh || System.currentTimeMillis() - startedAt < GPS_TIMEOUT_MS
    }

    private fun renderBanner() {
        if (!available) return
        val state = when {
            !hasPermission() -> Triple(R.drawable.ic_ck_locate, R.string.location_denied, 0)
            !online -> Triple(R.drawable.ic_ck_cloudoff, R.string.offline, R.string.offline_sub)
            !gpsAvailable() -> Triple(R.drawable.ic_ck_gpsoff, R.string.gps_unavailable, R.string.gps_unavailable_sub)
            else -> null
        }
        if (state == null) {
            banner.visibility = View.GONE
            return
        }
        bannerIcon.setImageResource(state.first)
        bannerText.setText(state.second)
        if (state.third != 0) bannerSub.setText(state.third) else bannerSub.text = ""
        // sous-titre masqué au palier compact (place insuffisante)
        bannerSub.visibility = if (state.third != 0 && activity.resources.getBoolean(R.bool.show_progress)) View.VISIBLE else View.GONE
        bannerAction.visibility = if (!hasPermission()) View.VISIBLE else View.GONE
        banner.visibility = View.VISIBLE
    }
}
