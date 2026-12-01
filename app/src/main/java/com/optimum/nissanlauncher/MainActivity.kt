package com.optimum.nissanlauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val FAVORITE_SLOTS = 6
        private const val FAVORITE_COLUMNS = 3
        private const val WEATHER_REFRESH_MS = 30L * 60 * 1000
        private const val KEY_INIT = "init_done"
        private const val KEY_LAST_MEDIA = "last_media_pkg"
        private fun favKey(slot: Int) = "fav_$slot"

        /** Applications proposées par défaut au premier lancement (si installées). */
        private val DEFAULT_FAVORITES = listOf(
            "com.google.android.apps.maps",
            "com.waze",
            "org.videolan.vlc",
            "com.google.android.youtube",
            "com.spotify.music",
            "com.android.chrome"
        )
    }

    private lateinit var prefs: SharedPreferences
    private val handler = Handler(Looper.getMainLooper())

    // Vues
    private lateinit var weatherIcon: TextView
    private lateinit var weatherText: TextView
    private lateinit var mediaArt: ImageView
    private lateinit var mediaTitle: TextView
    private lateinit var mediaArtist: TextView
    private lateinit var mediaSource: TextView
    private lateinit var btnPlay: ImageButton
    private lateinit var favGrid: LinearLayout

    // Média
    private var sessionManager: MediaSessionManager? = null
    private var controller: MediaController? = null
    private var lastWeatherUpdate = 0L

    private val sessionsListener =
        MediaSessionManager.OnActiveSessionsChangedListener { list -> selectController(list) }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = renderMedia()
        override fun onPlaybackStateChanged(state: PlaybackState?) = renderMedia()
        override fun onSessionDestroyed() {
            controller?.unregisterCallback(this)
            controller = null
            renderMedia()
        }
    }

    private val weatherTicker = object : Runnable {
        override fun run() {
            loadWeather()
            handler.postDelayed(this, WEATHER_REFRESH_MS)
        }
    }

    // ---------------------------------------------------------------- cycle de vie

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = getSharedPreferences("launcher", MODE_PRIVATE)

        weatherIcon = findViewById(R.id.weatherIcon)
        weatherText = findViewById(R.id.weatherText)
        mediaArt = findViewById(R.id.mediaArt)
        mediaTitle = findViewById(R.id.mediaTitle)
        mediaArtist = findViewById(R.id.mediaArtist)
        mediaSource = findViewById(R.id.mediaSource)
        btnPlay = findViewById(R.id.btnPlay)
        favGrid = findViewById(R.id.favGrid)

        findViewById<View>(R.id.btnApps).setOnClickListener {
            startActivity(Intent(this, AppDrawerActivity::class.java))
        }
        findViewById<View>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }

        findViewById<View>(R.id.btnPrev).setOnClickListener {
            controller?.transportControls?.skipToPrevious()
        }
        findViewById<View>(R.id.btnNext).setOnClickListener {
            controller?.transportControls?.skipToNext()
        }
        btnPlay.setOnClickListener { togglePlayPause() }
        findViewById<View>(R.id.mediaCard).setOnClickListener { onMediaCardClick() }

        initDefaultFavorites()
    }

    override fun onResume() {
        super.onResume()
        hideStatusBar()
        buildFavorites()
        connectMedia()
        handler.removeCallbacks(weatherTicker)
        if (System.currentTimeMillis() - lastWeatherUpdate > WEATHER_REFRESH_MS) {
            handler.post(weatherTicker)
        } else {
            handler.postDelayed(weatherTicker, WEATHER_REFRESH_MS)
        }
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(weatherTicker)
        disconnectMedia()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusBar()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
    }

    @Deprecated("Launcher : le bouton retour ne quitte pas l'écran d'accueil")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        // Écran d'accueil : on reste ici.
    }

    @Suppress("DEPRECATION")
    private fun hideStatusBar() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    }

    // ---------------------------------------------------------------- favoris

    private fun initDefaultFavorites() {
        if (prefs.getBoolean(KEY_INIT, false)) return
        val editor = prefs.edit()
        val chosen = mutableListOf<String>()

        // En premier : les apps dont le nom contient « Nissan » (ex. Nissan Média)
        Apps.list(this)
            .filter { it.label.contains("nissan", ignoreCase = true) }
            .forEach { chosen.add(it.packageName) }

        DEFAULT_FAVORITES
            .filter { Apps.isInstalled(this, it) && it !in chosen }
            .forEach { chosen.add(it) }

        chosen.take(FAVORITE_SLOTS).forEachIndexed { slot, pkg ->
            editor.putString(favKey(slot), pkg)
        }
        editor.putBoolean(KEY_INIT, true).apply()
    }

    private fun buildFavorites() {
        favGrid.removeAllViews()
        val rows = (FAVORITE_SLOTS + FAVORITE_COLUMNS - 1) / FAVORITE_COLUMNS
        val margin = resources.getDimensionPixelSize(R.dimen.tile_margin)

        for (row in 0 until rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
                )
            }
            for (col in 0 until FAVORITE_COLUMNS) {
                val slot = row * FAVORITE_COLUMNS + col
                if (slot >= FAVORITE_SLOTS) break
                val tile = layoutInflater.inflate(R.layout.item_favorite, rowLayout, false)
                tile.layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f
                ).apply { setMargins(margin, margin, margin, margin) }
                bindFavorite(tile, slot)
                rowLayout.addView(tile)
            }
            favGrid.addView(rowLayout)
        }
    }

    private fun bindFavorite(tile: View, slot: Int) {
        val icon = tile.findViewById<ImageView>(R.id.favIcon)
        val label = tile.findViewById<TextView>(R.id.favLabel)
        val pkg = prefs.getString(favKey(slot), null)
        val entry = pkg?.let { Apps.info(this, it) }

        if (entry != null) {
            icon.setImageDrawable(entry.icon)
            label.text = entry.label
            tile.alpha = 1f
            tile.setOnClickListener {
                if (!Apps.launch(this, entry.packageName)) toast(getString(R.string.launch_failed))
            }
        } else {
            icon.setImageResource(R.drawable.ic_add)
            label.setText(R.string.add_shortcut)
            tile.alpha = 0.6f
            tile.setOnClickListener { pickFavorite(slot) }
        }
        tile.setOnLongClickListener {
            pickFavorite(slot)
            true
        }
    }

    private fun pickFavorite(slot: Int) {
        val apps = Apps.list(this)
        val labels = (listOf<CharSequence>(getString(R.string.clear_shortcut)) +
            apps.map { it.label }).toTypedArray()

        AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(getString(R.string.choose_shortcut, slot + 1))
            .setItems(labels) { _, which ->
                val editor = prefs.edit()
                if (which == 0) editor.remove(favKey(slot))
                else editor.putString(favKey(slot), apps[which - 1].packageName)
                editor.apply()
                buildFavorites()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // ---------------------------------------------------------------- musique

    private fun hasNotificationAccess(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        return enabled?.contains(packageName) == true
    }

    private fun connectMedia() {
        if (!hasNotificationAccess()) {
            controller = null
            renderMedia()
            return
        }
        val manager = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
        sessionManager = manager
        val component = ComponentName(this, MediaListenerService::class.java)
        try {
            manager.addOnActiveSessionsChangedListener(sessionsListener, component)
            selectController(manager.getActiveSessions(component))
        } catch (e: SecurityException) {
            controller = null
            renderMedia()
        }
    }

    private fun disconnectMedia() {
        try {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (e: Exception) {
            // ignoré
        }
        controller?.unregisterCallback(mediaCallback)
        controller = null
    }

    /** Garde la session en lecture en priorité, sinon la plus récente. */
    private fun selectController(list: List<MediaController>?) {
        val chosen = list?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: list?.firstOrNull()

        if (chosen?.sessionToken != controller?.sessionToken) {
            controller?.unregisterCallback(mediaCallback)
            controller = chosen
            chosen?.registerCallback(mediaCallback, handler)
        }
        chosen?.packageName?.let { prefs.edit().putString(KEY_LAST_MEDIA, it).apply() }
        handler.post { renderMedia() }
    }

    private fun renderMedia() {
        val c = controller
        if (c == null) {
            mediaArt.setImageResource(R.drawable.ic_music)
            btnPlay.setImageResource(R.drawable.ic_play)
            mediaSource.text = ""
            if (hasNotificationAccess()) {
                mediaTitle.setText(R.string.media_idle_title)
                mediaArtist.setText(R.string.media_idle_subtitle)
            } else {
                mediaTitle.setText(R.string.media_access_title)
                mediaArtist.setText(R.string.media_access_subtitle)
            }
            return
        }

        val md = c.metadata
        mediaTitle.text = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: getString(R.string.media_unknown)
        mediaArtist.text = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?: ""
        val art = md?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        if (art != null) mediaArt.setImageBitmap(art) else mediaArt.setImageResource(R.drawable.ic_music)
        mediaSource.text = Apps.info(this, c.packageName)?.label ?: ""

        val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        btnPlay.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
    }

    private fun togglePlayPause() {
        val c = controller
        if (c == null) {
            openLastMediaApp()
            return
        }
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
            c.transportControls.pause()
        } else {
            c.transportControls.play()
        }
    }

    private fun onMediaCardClick() {
        if (!hasNotificationAccess()) {
            try {
                startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
            } catch (e: Exception) {
                toast(getString(R.string.access_settings_missing))
            }
            return
        }
        val c = controller
        if (c != null) {
            Apps.launch(this, c.packageName)
        } else {
            openLastMediaApp()
        }
    }

    private fun openLastMediaApp() {
        val pkg = prefs.getString(KEY_LAST_MEDIA, null)
        if (pkg == null || !Apps.launch(this, pkg)) {
            startActivity(Intent(this, AppDrawerActivity::class.java))
        }
    }

    // ---------------------------------------------------------------- météo

    private fun loadWeather() {
        Thread {
            try {
                val r = Weather.fetch()
                lastWeatherUpdate = System.currentTimeMillis()
                handler.post {
                    weatherIcon.text = r.icon
                    weatherText.text = getString(R.string.weather_format, r.temperature, r.label)
                }
            } catch (e: Exception) {
                handler.post {
                    if (lastWeatherUpdate == 0L) weatherText.setText(R.string.weather_unavailable)
                }
            }
        }.start()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
