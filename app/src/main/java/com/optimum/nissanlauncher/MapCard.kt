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
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.view.ViewOutlineProvider
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File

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
        private const val ZOOM_CITY = 12.0
        private const val ZOOM_STREET = 16.0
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
        bannerAction.setOnClickListener { requestLocation(fromUser = true) }
        try {
            configure()
            val view = MapView(activity)
            view.setTileSource(TileSourceFactory.MAPNIK)
            view.setMultiTouchControls(true)
            view.zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            view.setTilesScaledToDpi(true)           // libellés lisibles sur l'écran 8 pouces
            view.setMinZoomLevel(3.0)
            view.setMaxZoomLevel(19.0)
            view.setBackgroundColor(if (night) 0xFF1B2536.toInt() else 0xFFE8EEF5.toInt())
            if (night) view.overlayManager.tilesOverlay.setColorFilter(nightFilter())
            view.overlayManager.tilesOverlay.setLoadingBackgroundColor(if (night) 0xFF1B2536.toInt() else 0xFFE8EEF5.toInt())
            view.overlayManager.tilesOverlay.setLoadingLineColor(Color.TRANSPARENT)
            view.overlays.add(CopyrightOverlay(activity).apply {
                setTextColor(if (night) 0xFFC9D4E3.toInt() else 0xFF3A4A60.toInt())
                setTextSize(11)
            })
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

    /** osmdroid : identifiant de l'application (règles d'usage des tuiles OSM) et cache privé, sans permission de stockage. */
    private fun configure() {
        val cfg = Configuration.getInstance()
        cfg.load(activity, activity.getSharedPreferences("osmdroid", Activity.MODE_PRIVATE))
        val version = try {
            @Suppress("DEPRECATION")
            activity.packageManager.getPackageInfo(activity.packageName, 0).versionName
        } catch (e: Exception) {
            null
        }
        cfg.userAgentValue = activity.packageName + "/" + (version ?: "2")
        val base = File(activity.cacheDir, "osmdroid")
        cfg.osmdroidBasePath = base
        cfg.osmdroidTileCache = File(base, "tiles")
        cfg.tileFileSystemCacheMaxBytes = 120L * 1024 * 1024
        cfg.tileFileSystemCacheTrimBytes = 90L * 1024 * 1024
    }

    /** Rendu nuit : tuiles inversées puis teintées bleu nuit (lisible sans éblouir). */
    private fun nightFilter(): ColorMatrixColorFilter {
        val invert = ColorMatrix(floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        ))
        val desat = ColorMatrix().apply { setSaturation(0.35f) }
        val tint = ColorMatrix().apply { setScale(0.78f, 0.86f, 1.0f, 1f) }
        invert.postConcat(desat)
        invert.postConcat(tint)
        return ColorMatrixColorFilter(invert)
    }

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
        val marker = me ?: Marker(view).also { m ->
            val d = activity.resources.displayMetrics.density
            m.icon = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF1A73E8.toInt())
                setStroke((3 * d).toInt(), Color.WHITE)
                setSize((22 * d).toInt(), (22 * d).toInt())
            }
            m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            m.setInfoWindow(null)
            m.setOnMarkerClickListener { _, _ -> true }
            m.title = activity.getString(R.string.maps_you_are_here)
            view.overlays.add(m)
            me = m
        }
        marker.position = GeoPoint(location.latitude, location.longitude)
        view.invalidate()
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
