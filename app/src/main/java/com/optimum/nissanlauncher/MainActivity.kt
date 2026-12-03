package com.optimum.nissanlauncher

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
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
import android.os.SystemClock
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.GridView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.LinearLayout
import android.widget.TextClock
import android.widget.TextView
import android.widget.Toast
import android.graphics.drawable.Drawable
import java.util.Locale

class MainActivity : Activity() {

    companion object {
        private const val FAVORITE_SLOTS = 6
        private const val PROGRESS_TICK_MS = 1000L
        private const val THEME_CHECK_MS = 60L * 1000
        private const val WEATHER_REFRESH_MS = 30L * 60 * 1000
        private const val KEY_INIT = "init_done"
        private const val KEY_LAST_MEDIA = "last_media_pkg"
        private const val REQ_IMPORT_ICON = 41
        private const val STATE_PENDING_SLOT = "pending_icon_slot"
        private fun favKey(slot: Int) = "fav_$slot"

        /** Favoris de démonstration (1re installation, si installés) ; Nissan Média passe en tête. */
        private val DEFAULT_FAVORITES = listOf(
            "com.google.android.apps.maps",
            "com.waze",
            "org.videolan.vlc",
            "com.google.android.youtube",
            "com.android.chrome"
        )

        /** L'application est affichée en français (date, jours, mois), quelle que soit la langue de l'AI Box. */
        fun frenchContext(base: Context): Context {
            val locale = Locale.FRANCE
            Locale.setDefault(locale)
            val config = Configuration(base.resources.configuration)
            config.setLocale(locale)
            return base.createConfigurationContext(config)
        }

        private fun formatTime(ms: Long): String {
            val total = (ms / 1000).coerceAtLeast(0)
            val h = total / 3600
            val m = (total % 3600) / 60
            val sec = total % 60
            return if (h > 0) String.format(Locale.FRANCE, "%d:%02d:%02d", h, m, sec)
            else String.format(Locale.FRANCE, "%d:%02d", m, sec)
        }
    }

    private lateinit var prefs: SharedPreferences
    private lateinit var store: FavoriteStore
    private val handler = Handler(Looper.getMainLooper())

    /** Emplacement en attente d'une image du sélecteur de fichiers (-1 = aucun). */
    private var pendingIconSlot = -1

    // Vues
    private lateinit var weatherIcon: TextView
    private lateinit var weatherText: TextView
    private lateinit var mediaArt: ImageView
    private lateinit var mediaTitle: TextView
    private lateinit var mediaArtist: TextView
    private lateinit var mediaSource: TextView
    private lateinit var btnPlay: ImageButton
    private lateinit var favGrid: LinearLayout
    private var mediaProgress: ProgressBar? = null
    private var mediaPosition: TextView? = null
    private var mediaDuration: TextView? = null

    private lateinit var launcherTheme: ThemeManager.LauncherTheme
    private var appliedStyle = 0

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

    private val progressTicker = object : Runnable {
        override fun run() {
            renderProgress()
            val playing = controller?.playbackState?.state == PlaybackState.STATE_PLAYING
            if (playing) handler.postDelayed(this, PROGRESS_TICK_MS)
        }
    }

    /** Mode automatique : redessine l'écran au passage jour ↔ nuit. */
    private val themeTicker = object : Runnable {
        override fun run() {
            if (ThemeManager.styleFor(this@MainActivity) != appliedStyle) {
                recreate()
                return
            }
            handler.postDelayed(this, THEME_CHECK_MS)
        }
    }

    // ---------------------------------------------------------------- cycle de vie

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(frenchContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        appliedStyle = ThemeManager.apply(this)
        launcherTheme = ThemeManager.current(this)
        super.onCreate(savedInstanceState)
        setContentView(launcherTheme.layoutRes)
        prefs = getSharedPreferences("launcher", MODE_PRIVATE)
        store = FavoriteStore(this, prefs)
        pendingIconSlot = savedInstanceState?.getInt(STATE_PENDING_SLOT, -1) ?: -1

        weatherIcon = findViewById(R.id.weatherIcon)
        weatherText = findViewById(R.id.weatherText)
        mediaArt = findViewById(R.id.mediaArt)
        mediaTitle = findViewById(R.id.mediaTitle)
        mediaArtist = findViewById(R.id.mediaArtist)
        mediaSource = findViewById(R.id.mediaSource)
        btnPlay = findViewById(R.id.btnPlay)
        favGrid = findViewById(R.id.favGrid)
        mediaProgress = findViewById(R.id.mediaProgress)
        mediaPosition = findViewById(R.id.mediaPosition)
        mediaDuration = findViewById(R.id.mediaDuration)

        findViewById<View>(R.id.btnApps).setOnClickListener {
            startActivity(Intent(this, AppDrawerActivity::class.java))
        }
        findViewById<View>(R.id.btnSettings).apply {
            setOnClickListener { showLauncherMenu() }
            setOnLongClickListener {
                openAndroidSettings()
                true
            }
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
        Locale.setDefault(Locale.FRANCE)
        refreshClocks()
        if (ThemeManager.styleFor(this) != appliedStyle) {
            recreate()
            return
        }
        handler.removeCallbacks(themeTicker)
        handler.postDelayed(themeTicker, THEME_CHECK_MS)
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
        handler.removeCallbacks(themeTicker)
        handler.removeCallbacks(progressTicker)
        disconnectMedia()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusBar()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Un changement de configuration rétablit la langue du système : on repasse en français.
        Locale.setDefault(Locale.FRANCE)
        refreshClocks()
    }

    /** Reformate l'heure et la date (nouvelle langue par défaut). */
    private fun refreshClocks() {
        for (id in intArrayOf(R.id.clockTime, R.id.clockDate)) {
            val clock = findViewById<TextClock?>(id) ?: continue
            clock.format24Hour = clock.format24Hour
            clock.format12Hour = clock.format12Hour
        }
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
        val columns = resources.getInteger(launcherTheme.columnsRes).coerceIn(1, FAVORITE_SLOTS)
        val rows = (FAVORITE_SLOTS + columns - 1) / columns
        val margin = resources.getDimensionPixelSize(R.dimen.tile_margin)

        for (row in 0 until rows) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
                )
            }
            for (col in 0 until columns) {
                val slot = row * columns + col
                if (slot >= FAVORITE_SLOTS) break
                val tile = layoutInflater.inflate(launcherTheme.itemRes, rowLayout, false)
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
        val pkg = store.packageAt(slot)
        val entry = pkg?.let { Apps.info(this, it) }

        if (entry != null) {
            icon.setImageDrawable(store.displayIcon(slot, entry, launcherTheme))
            label.text = store.displayLabel(slot, entry)
            tile.alpha = 1f
            tile.setOnClickListener {
                if (!Apps.launch(this, entry.packageName)) toast(getString(R.string.launch_failed))
            }
            tile.setOnLongClickListener {
                showEditMenu(slot, entry)
                true
            }
        } else {
            icon.setImageResource(R.drawable.ic_add)
            label.setText(R.string.add_shortcut)
            tile.alpha = 0.6f
            tile.setOnClickListener { pickFavorite(slot) }
            tile.setOnLongClickListener {
                pickFavorite(slot)
                true
            }
        }
    }

    private fun dialog() = AlertDialog.Builder(this, R.style.LauncherDialog)

    private fun pickFavorite(slot: Int) {
        val apps = Apps.list(this)
        val labels = (listOf<CharSequence>(getString(R.string.clear_shortcut)) +
            apps.map { it.label }).toTypedArray()

        dialog()
            .setTitle(getString(R.string.choose_shortcut, slot + 1))
            .setItems(labels) { _, which ->
                if (which == 0) store.clear(slot) else store.setApp(slot, apps[which - 1].packageName)
                buildFavorites()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    // ---------------------------------------------------------------- édition d'un raccourci

    /** Menu de l'appui long sur un raccourci rempli (à utiliser à l'arrêt). */
    private fun showEditMenu(slot: Int, entry: AppEntry) {
        val actions = mutableListOf<Pair<Int, () -> Unit>>(
            R.string.edit_change_app to { pickFavorite(slot) },
            R.string.edit_rename to { showRenameDialog(slot, entry) },
            R.string.edit_choose_icon to { showIconChooser(slot, entry) },
            R.string.edit_import_icon to { startIconImport(slot) }
        )
        if (store.hasCustomization(slot)) {
            actions += R.string.edit_restore to {
                store.resetCustomization(slot)
                buildFavorites()
            }
        }
        actions += R.string.edit_clear to {
            store.clear(slot)
            buildFavorites()
        }

        val labels = actions.map { getString(it.first) as CharSequence }.toTypedArray()
        dialog()
            .setTitle(getString(R.string.edit_title, store.displayLabel(slot, entry)))
            .setItems(labels) { _, which -> actions[which].second() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showRenameDialog(slot: Int, entry: AppEntry) {
        val padding = (20 * resources.displayMetrics.density).toInt()
        val input = EditText(this).apply {
            setText(store.customLabel(slot) ?: entry.label)
            hint = getString(R.string.rename_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setSingleLine(true)
            textSize = 20f
            minHeight = (64 * resources.displayMetrics.density).toInt()
            setSelection(text.length)
        }
        val container = FrameLayout(this).apply {
            setPadding(padding, padding / 2, padding, 0)
            addView(input)
        }
        dialog()
            .setTitle(R.string.edit_rename)
            .setView(container)
            .setPositiveButton(R.string.ok) { _, _ ->
                val text = input.text.toString().trim()
                store.setLabel(slot, if (text == entry.label) null else text)
                buildFavorites()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /**
     * Grille de choix : icône de l'application, icône automatique, les 25 PNG NTG Chrome
     * (affichées telles quelles), puis les pictogrammes vectoriels.
     */
    private fun showIconChooser(slot: Int, entry: AppEntry) {
        class Choice(val label: String, val icon: Drawable?, val selected: Boolean, val action: () -> Unit)

        val source = store.iconSource(slot)
        val choices = mutableListOf(
            Choice(getString(R.string.icon_original), entry.icon, source == FavoriteStore.SOURCE_APP) {
                store.useAppIcon(slot)
            },
            Choice(getString(R.string.icon_auto), store.autoIcon(entry, launcherTheme), source == null) {
                store.useAutomaticIcon(slot)
            }
        )
        FavoriteStore.NTG_ICONS.forEach { icon ->
            choices += Choice(getString(icon.labelRes), getDrawable(icon.drawableRes), source == "ntg:${icon.key}") {
                store.setNtgIcon(slot, icon.key)
            }
        }
        FavoriteStore.BUILTIN_ICONS.forEach { builtin ->
            choices += Choice(getString(builtin.labelRes), getDrawable(builtin.drawableRes), source == "theme:${builtin.key}") {
                store.setBuiltinIcon(slot, builtin.key)
            }
        }

        val density = resources.displayMetrics.density
        val grid = GridView(this).apply {
            numColumns = GridView.AUTO_FIT
            columnWidth = (112 * density).toInt()
            stretchMode = GridView.STRETCH_COLUMN_WIDTH
            verticalSpacing = (6 * density).toInt()
            horizontalSpacing = (6 * density).toInt()
            val pad = (12 * density).toInt()
            setPadding(pad, pad, pad, pad)
            clipToPadding = false
        }
        grid.adapter = object : BaseAdapter() {
            override fun getCount() = choices.size
            override fun getItem(position: Int): Any = choices[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = convertView ?: layoutInflater.inflate(R.layout.item_icon_choice, parent, false)
                val choice = choices[position]
                view.findViewById<ImageView>(R.id.choiceIcon).setImageDrawable(choice.icon)
                view.findViewById<TextView>(R.id.choiceLabel).text = choice.label
                view.isActivated = choice.selected
                return view
            }
        }
        val dialog = dialog()
            .setTitle(R.string.edit_choose_icon)
            .setView(grid)
            .setNegativeButton(android.R.string.cancel, null)
            .create()
        grid.setOnItemClickListener { _, _, which, _ ->
            choices[which].action()
            dialog.dismiss()
            buildFavorites()
        }
        dialog.show()
    }

    /** Ouvre le sélecteur de fichiers Android (pas de permission de stockage nécessaire). */
    private fun startIconImport(slot: Int) {
        pendingIconSlot = slot
        val mimeTypes = arrayOf("image/png", "image/jpeg", "image/webp")
        val openDocument = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*")
            .putExtra(Intent.EXTRA_MIME_TYPES, mimeTypes)
        val getContent = Intent(Intent.ACTION_GET_CONTENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("image/*")
        try {
            startActivityForResult(openDocument, REQ_IMPORT_ICON)
        } catch (e: ActivityNotFoundException) {
            try {
                startActivityForResult(getContent, REQ_IMPORT_ICON)
            } catch (e2: ActivityNotFoundException) {
                pendingIconSlot = -1
                toast(getString(R.string.picker_missing))
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_IMPORT_ICON) return
        val slot = pendingIconSlot
        pendingIconSlot = -1
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null || slot !in 0 until FAVORITE_SLOTS) return

        Thread {
            val result = store.importIcon(slot, uri)
            handler.post {
                toast(
                    getString(
                        when (result) {
                            FavoriteStore.ImportResult.OK -> R.string.import_ok
                            FavoriteStore.ImportResult.TOO_LARGE -> R.string.import_too_large
                            FavoriteStore.ImportResult.INVALID -> R.string.import_invalid
                            FavoriteStore.ImportResult.ERROR -> R.string.import_error
                        }
                    )
                )
                buildFavorites()
            }
        }.start()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_PENDING_SLOT, pendingIconSlot)
    }

    // ---------------------------------------------------------------- menu Paramètres

    private fun showLauncherMenu() {
        val current = ThemeManager.current(this)
        val actions = listOf<Pair<CharSequence, () -> Unit>>(
            getString(R.string.menu_theme, getString(current.labelRes)) to { showThemeChooser() },
            getString(R.string.menu_day_night, getString(ThemeManager.modeLabelRes(ThemeManager.dayNightMode(this)))) to {
                showDayNightChooser()
            },
            getString(R.string.menu_reset_favorites) to { confirmResetFavorites() },
            getString(R.string.menu_reset_theme) to {
                if (ThemeManager.current(this).key != ThemeManager.THEMES[0].key) {
                    ThemeManager.reset(this)
                    recreate()
                }
            },
            getString(R.string.menu_android_settings) to { openAndroidSettings() }
        )
        dialog()
            .setTitle(R.string.menu_title)
            .setItems(actions.map { it.first }.toTypedArray()) { _, which -> actions[which].second() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showThemeChooser() {
        val themes = ThemeManager.THEMES
        val currentIndex = themes.indexOfFirst { it.key == ThemeManager.current(this).key }
        val names = themes.map { getString(it.labelRes) as CharSequence }.toTypedArray()
        dialog()
            .setTitle(R.string.choose_theme)
            .setSingleChoiceItems(names, currentIndex) { d, which ->
                d.dismiss()
                if (which != currentIndex) {
                    ThemeManager.set(this, themes[which].key)
                    recreate()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun showDayNightChooser() {
        val modes = ThemeManager.MODES
        val currentIndex = modes.indexOf(ThemeManager.dayNightMode(this))
        val names = modes.map { getString(ThemeManager.modeLabelRes(it)) as CharSequence }.toTypedArray()
        dialog()
            .setTitle(R.string.choose_day_night)
            .setSingleChoiceItems(names, currentIndex) { d, which ->
                d.dismiss()
                if (which != currentIndex) {
                    ThemeManager.setDayNightMode(this, modes[which])
                    if (ThemeManager.styleFor(this) != appliedStyle) recreate()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun confirmResetFavorites() {
        dialog()
            .setTitle(R.string.menu_reset_favorites)
            .setMessage(R.string.reset_confirm)
            .setPositiveButton(R.string.reset) { _, _ ->
                store.resetAll(FAVORITE_SLOTS)
                prefs.edit().putBoolean(KEY_INIT, false).apply()
                initDefaultFavorites()
                buildFavorites()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun openAndroidSettings() {
        try {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            toast(getString(R.string.access_settings_missing))
        }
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
            renderProgress()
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
        handler.removeCallbacks(progressTicker)
        handler.post(progressTicker)
    }

    /** Barre de progression : masquée si le lecteur ne donne pas la durée (aucune valeur inventée). */
    private fun renderProgress() {
        val c = controller
        val duration = c?.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val state = c?.playbackState
        val visible = duration > 0 && state != null && state.position >= 0
        val vis = if (visible) View.VISIBLE else View.GONE
        mediaProgress?.visibility = vis
        mediaPosition?.visibility = vis
        mediaDuration?.visibility = vis
        if (!visible || state == null) return

        var position = state.position
        if (state.state == PlaybackState.STATE_PLAYING && state.lastPositionUpdateTime > 0) {
            position += ((SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed).toLong()
        }
        position = position.coerceIn(0, duration)
        mediaProgress?.progress = (position * 1000 / duration).toInt()
        mediaPosition?.text = formatTime(position)
        mediaDuration?.text = formatTime(duration)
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
