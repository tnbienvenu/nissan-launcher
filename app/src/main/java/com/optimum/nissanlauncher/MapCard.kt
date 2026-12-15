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
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions

/**
 * Carte Google de l'accueil (Maps SDK for Android) : position, recentrage, trafic, style nuit.
 * Aucun itinéraire ni guidage ici : le guidage s'ouvre dans Google Maps ou Waze (Destinations).
 *
 * États affichés (bandeau, la carte reste utilisable) : localisation non autorisée > hors connexion > GPS indisponible.
 * Sans clé Maps ou sans services Google Play : raccourci explicite « Ouvrir Google Maps » (jamais de fausse carte).
 */
class MapCard(private val activity: Activity, private val night: Boolean, private val onOpenMaps: () -> Unit) {

    companion object {
        const val REQ_LOCATION = 51
        private const val KEY_STATE = "map_state"
        private const val KEY_TRAFFIC = "map_traffic"
        private const val KEY_ASKED = "location_asked"
        private const val GPS_TIMEOUT_MS = 45_000L
        private const val FIX_MAX_AGE_MS = 2 * 60_000L
        private val DEFAULT_CENTER = LatLng(Weather.LATITUDE, Weather.LONGITUDE) // Abidjan, avant la première position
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
    private val btnTraffic: View? = activity.findViewById(R.id.btnTraffic)

    private var mapView: MapView? = null
    private var map: GoogleMap? = null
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
            if (!centeredOnce) {
                centeredOnce = true
                map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(location.latitude, location.longitude), 15f))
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

    fun onCreate(savedState: Bundle?) {
        fallback.setOnClickListener { onOpenMaps() }
        activity.findViewById<View>(R.id.btnRecenter).setOnClickListener { recenter() }
        btnTraffic?.setOnClickListener { toggleTraffic() }
        bannerAction.setOnClickListener { requestLocation(fromUser = true) }

        val reason = unavailableReason()
        if (reason != null) {
            showFallback(reason)
            return
        }
        try {
            val options = GoogleMapOptions()
                .camera(CameraPosition.fromLatLngZoom(DEFAULT_CENTER, 12f))
                .compassEnabled(true)
                .mapToolbarEnabled(false)
                .zoomControlsEnabled(false)
            val view = MapView(activity, options)
            view.onCreate(savedState?.getBundle(KEY_STATE))
            container.addView(view, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            mapView = view
            view.getMapAsync { m -> onMapReady(m) }
        } catch (e: Throwable) {
            mapView = null
            showFallback(activity.getString(R.string.maps_no_play))
        }
    }

    fun onStart() = mapView?.onStart()

    fun onResume() {
        mapView?.onResume()
        if (!available) return
        startedAt = System.currentTimeMillis()
        if (hasPermission()) startLocation() else if (!prefs.getBoolean(KEY_ASKED, false)) requestLocation(fromUser = false)
        handler.removeCallbacks(gpsCheck)
        handler.post(gpsCheck)
    }

    fun onPause() {
        mapView?.onPause()
        handler.removeCallbacks(gpsCheck)
        stopLocation()
    }

    fun onStop() = mapView?.onStop()
    fun onDestroy() = mapView?.onDestroy()
    fun onLowMemory() = mapView?.onLowMemory()

    fun onSaveInstanceState(out: Bundle) {
        val view = mapView ?: return
        val state = Bundle()
        view.onSaveInstanceState(state)
        out.putBundle(KEY_STATE, state)
    }

    fun setOnline(value: Boolean) {
        online = value
        renderBanner()
    }

    fun onPermissionsResult() {
        if (hasPermission()) {
            enableMyLocation()
            startLocation()
        }
        renderBanner()
    }

    // ------------------------------------------------------------------ carte

    private fun unavailableReason(): String? {
        val key = try {
            activity.packageManager.getApplicationInfo(activity.packageName, PackageManager.GET_META_DATA)
                .metaData?.getString("com.google.android.geo.API_KEY")
        } catch (e: Exception) {
            null
        }
        if (key.isNullOrBlank()) return activity.getString(R.string.maps_no_key)
        val play = try {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(activity)
        } catch (e: Throwable) {
            ConnectionResult.SERVICE_MISSING
        }
        return if (play == ConnectionResult.SUCCESS) null else activity.getString(R.string.maps_no_play)
    }

    private fun showFallback(reason: String) {
        fallback.visibility = View.VISIBLE
        activity.findViewById<TextView>(R.id.mapFallbackReason).text = reason
        controls.visibility = View.GONE
        banner.visibility = View.GONE
    }

    private fun onMapReady(m: GoogleMap) {
        map = m
        m.uiSettings.isMyLocationButtonEnabled = false   // bouton « recentrer » du launcher (64 dp)
        m.uiSettings.isZoomControlsEnabled = false
        m.uiSettings.isMapToolbarEnabled = false
        m.isTrafficEnabled = prefs.getBoolean(KEY_TRAFFIC, true)
        updateTrafficButton()
        if (night) {
            try {
                m.setMapStyle(MapStyleOptions.loadRawResourceStyle(activity, R.raw.map_night))
            } catch (e: Exception) {
                // style par défaut si le fichier est illisible
            }
        }
        // Marges : bandeau de titre en haut, boutons à droite ; le logo et l'attribution Google restent visibles.
        val res = activity.resources
        m.setPadding(0, res.getDimensionPixelSize(R.dimen.map_header_h), 0, res.getDimensionPixelSize(R.dimen.map_pad_bottom))
        enableMyLocation()
        lastFix?.let { m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(it.latitude, it.longitude), 15f)) }
    }

    @SuppressLint("MissingPermission")
    private fun enableMyLocation() {
        val m = map ?: return
        if (hasPermission()) {
            try {
                m.isMyLocationEnabled = true
            } catch (e: SecurityException) {
                // permission retirée entre-temps
            }
        }
    }

    private fun recenter() {
        val fix = lastFix
        if (fix == null) {
            android.widget.Toast.makeText(activity, R.string.maps_position_unknown, android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        map?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(fix.latitude, fix.longitude), 15f))
    }

    private fun toggleTraffic() {
        val m = map ?: return
        m.isTrafficEnabled = !m.isTrafficEnabled
        prefs.edit().putBoolean(KEY_TRAFFIC, m.isTrafficEnabled).apply()
        updateTrafficButton()
    }

    private fun updateTrafficButton() {
        btnTraffic?.alpha = if (map?.isTrafficEnabled != false) 1f else 0.55f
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
