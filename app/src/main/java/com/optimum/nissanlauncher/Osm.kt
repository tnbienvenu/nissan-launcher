package com.optimum.nissanlauncher

import android.content.Context
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.GradientDrawable
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File

/**
 * Réglages communs de la carte OpenStreetMap (osmdroid) : carte de l'accueil et carte plein écran.
 * Gratuit, sans clé : tuiles « standard » d'openstreetmap.org, attribution obligatoire (ODbL).
 */
object Osm {

    const val ZOOM_CITY = 12.0
    const val ZOOM_STREET = 16.0
    private const val BG_DAY = 0xFFE8EEF5.toInt()
    private const val BG_NIGHT = 0xFF1B2536.toInt()

    /** Identifiant de l'application (règles d'usage des tuiles OSM) et cache privé, sans permission de stockage. */
    fun configure(ctx: Context) {
        val cfg = Configuration.getInstance()
        cfg.load(ctx, ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
        val version = try {
            @Suppress("DEPRECATION")
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
        } catch (e: Exception) {
            null
        }
        cfg.userAgentValue = ctx.packageName + "/" + (version ?: "2")
        val base = File(ctx.cacheDir, "osmdroid")
        cfg.osmdroidBasePath = base
        cfg.osmdroidTileCache = File(base, "tiles")
        cfg.tileFileSystemCacheMaxBytes = 120L * 1024 * 1024
        cfg.tileFileSystemCacheTrimBytes = 90L * 1024 * 1024
    }

    /**
     * Crée la vue carte. [attributionTop] : marge haute de l'attribution dessinée sur la carte (en haut à gauche),
     * ou null quand l'écran l'affiche lui-même (en-tête de la carte d'accueil).
     */
    fun newMapView(ctx: Context, night: Boolean, attributionTop: Int?): MapView {
        configure(ctx)
        val view = MapView(ctx)
        view.setTileSource(TileSourceFactory.MAPNIK)
        view.setMultiTouchControls(true)
        view.zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        view.setTilesScaledToDpi(true)            // libellés lisibles sur l'écran 8 pouces
        view.setMinZoomLevel(3.0)
        view.setMaxZoomLevel(19.0)
        val bg = if (night) BG_NIGHT else BG_DAY
        view.setBackgroundColor(bg)
        val tiles = view.overlayManager.tilesOverlay
        if (night) tiles.setColorFilter(nightFilter())
        tiles.setLoadingBackgroundColor(bg)
        tiles.setLoadingLineColor(Color.TRANSPARENT)
        val d = ctx.resources.displayMetrics.density
        if (attributionTop != null) view.overlays.add(CopyrightOverlay(ctx).apply {
            setTextColor(if (night) 0xFFC9D4E3.toInt() else 0xFF3A4A60.toInt())
            setTextSize(11)
            setAlignBottom(false)
            setAlignRight(false)
            setOffset((10 * d).toInt(), attributionTop)
        })
        return view
    }

    /** Rendu nuit : tuiles inversées puis teintées bleu nuit (lisible sans éblouir). */
    fun nightFilter(): ColorMatrixColorFilter {
        val m = ColorMatrix(floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        ))
        m.postConcat(ColorMatrix().apply { setSaturation(0.35f) })
        m.postConcat(ColorMatrix().apply { setScale(0.78f, 0.86f, 1.0f, 1f) })
        return ColorMatrixColorFilter(m)
    }

    /** Point bleu « vous êtes ici » (créé une fois, puis déplacé). */
    fun myMarker(ctx: Context, view: MapView): Marker {
        val d = ctx.resources.displayMetrics.density
        val m = Marker(view)
        m.icon = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFF1A73E8.toInt())
            setStroke((3 * d).toInt(), Color.WHITE)
            setSize((22 * d).toInt(), (22 * d).toInt())
        }
        m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        m.setInfoWindow(null)
        m.setOnMarkerClickListener { _, _ -> true }
        m.title = ctx.getString(R.string.maps_you_are_here)
        view.overlays.add(m)
        return m
    }

    fun point(lat: Double, lng: Double) = GeoPoint(lat, lng)
}
