package com.optimum.nissanlauncher

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

/**
 * Carte OpenStreetMap en plein écran : déplacement, zoom à deux doigts, recentrage sur la position réelle.
 * Le guidage reste confié à Google Maps ou Waze (bouton « Naviguer »).
 */
class MapFullscreenActivity : Activity() {

    companion object {
        const val EXTRA_LAT = "lat"
        const val EXTRA_LNG = "lng"
        const val EXTRA_ZOOM = "zoom"
    }

    private var mapView: MapView? = null
    private var me: Marker? = null
    private var lastFix: Location? = null

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) = show(location)
        // Méthodes déclarées explicitement : obligatoires avant Android 11
        @Deprecated("API < 29") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_map_full)
        findViewById<View>(R.id.btnMapClose).setOnClickListener { finish() }
        findViewById<View>(R.id.btnMapRecenter).setOnClickListener { recenter() }
        findViewById<View>(R.id.btnMapNavigate).setOnClickListener {
            try {
                val pkg = if (Destinations(this).navApp() == Destinations.APP_WAZE) "com.waze" else "com.google.android.apps.maps"
                packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
                    ?: Toast.makeText(this, R.string.dest_no_app, Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, R.string.dest_no_app, Toast.LENGTH_SHORT).show()
            }
        }
        val night = ThemeManager.isNight(this)
        try {
            val view = Osm.newMapView(this, night, (88 * resources.displayMetrics.density).toInt())
            view.controller.setZoom(intent.getDoubleExtra(EXTRA_ZOOM, Osm.ZOOM_CITY))
            view.controller.setCenter(
                GeoPoint(intent.getDoubleExtra(EXTRA_LAT, Weather.LATITUDE), intent.getDoubleExtra(EXTRA_LNG, Weather.LONGITUDE))
            )
            findViewById<FrameLayout>(R.id.mapFullContainer).addView(
                view, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
            )
            mapView = view
        } catch (e: Throwable) {
            Toast.makeText(this, R.string.maps_unavailable, Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        mapView?.onResume()
        startLocation()
    }

    override fun onPause() {
        mapView?.onPause()
        try {
            (getSystemService(LOCATION_SERVICE) as? LocationManager)?.removeUpdates(listener)
        } catch (e: Exception) {
            // ignoré
        }
        super.onPause()
    }

    override fun onDestroy() {
        mapView?.onDetach()
        mapView = null
        super.onDestroy()
    }

    private fun hasPermission(): Boolean =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun startLocation() {
        if (!hasPermission()) return
        val lm = getSystemService(LOCATION_SERVICE) as? LocationManager ?: return
        for (provider in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) {
            try {
                if (provider in lm.allProviders) {
                    lm.getLastKnownLocation(provider)?.let { loc ->
                        if (lastFix == null || loc.time > lastFix!!.time) show(loc)
                    }
                    lm.requestLocationUpdates(provider, 3_000L, 3f, listener, Looper.getMainLooper())
                }
            } catch (e: Exception) {
                // fournisseur absent ou refusé
            }
        }
    }

    private fun show(location: Location) {
        lastFix = location
        val view = mapView ?: return
        val marker = me ?: Osm.myMarker(this, view).also { me = it }
        marker.position = GeoPoint(location.latitude, location.longitude)
        view.invalidate()
    }

    private fun recenter() {
        val fix = lastFix
        if (fix == null) {
            Toast.makeText(this, R.string.maps_position_unknown, Toast.LENGTH_SHORT).show()
            return
        }
        mapView?.controller?.animateTo(GeoPoint(fix.latitude, fix.longitude), Osm.ZOOM_STREET, 600L)
    }
}
