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
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.InputType
import android.speech.RecognizerIntent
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
import android.content.res.ColorStateList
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
        private const val REQ_VEHICLE_PHOTO = 45
        private const val REQ_BACKUP = 46
        private const val REQ_RESTORE = 47
        /** Favori 1 = carte Google Maps, favori 2 = carte musique, favoris 3 à 6 = raccourcis. */
        private const val SLOT_MAP = 0
        private const val SLOT_MEDIA = 1
        private val SHORTCUT_SLOTS = 2 until 6
        private const val STATE_PENDING_SLOT = "pending_icon_slot"
        private fun favKey(slot: Int) = "fav_$slot"

        /** Favoris de démonstration (1re installation seulement, si installés) : carte, puis raccourcis 3 à 6. */
        private const val DEFAULT_MAP_APP = "com.google.android.apps.maps"
        private val DEFAULT_SHORTCUTS = listOf(
            "org.videolan.vlc",
            "com.google.android.youtube",
            "com.waze",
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

    private var appliedStyle = 0
    private var mapCard: MapCard? = null
    private lateinit var status: StatusIndicators
    private lateinit var destinations: Destinations
    private lateinit var vehicle: VehicleCard
    private var weatherDetails: TextView? = null
    private val showProgress by lazy { resources.getBoolean(R.bool.show_progress) }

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
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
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
        weatherDetails = findViewById(R.id.weatherDetails)
        mediaArt.clipToOutline = true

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
        findViewById<View>(R.id.mediaCard).apply {
            setOnClickListener { onMediaCardClick() }
            setOnLongClickListener { editSlot(SLOT_MEDIA); true }
        }

        destinations = Destinations(this)
        vehicle = VehicleCard(this)
        status = StatusIndicators(this) { online -> mapCard?.setOnline(online) }
        bindCockpit()
        initDefaultFavorites()

        fitMediaControls()
        mapCard = MapCard(this, ThemeManager.isNight(this)) { openSlotApp(SLOT_MAP) }.also { it.onCreate(savedInstanceState) }
        applyGlassAlpha()
    }

    override fun onStart() {
        super.onStart()
        mapCard?.onStart()
    }

    override fun onStop() {
        super.onStop()
        mapCard?.onStop()
    }

    override fun onDestroy() {
        mapCard?.onDestroy()
        super.onDestroy()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapCard?.onLowMemory()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == MapCard.REQ_LOCATION) mapCard?.onPermissionsResult()
    }

    // ---------------------------------------------------------------- cockpit : rail, assistant, carte, véhicule

    private fun bindCockpit() {
        findViewById<View?>(R.id.railNav)?.setOnClickListener { openNavigationApp() }
        findViewById<View?>(R.id.railMusic)?.setOnClickListener { onMediaCardClick() }
        findViewById<View?>(R.id.railPhone)?.setOnClickListener { openPhone() }
        findViewById<View?>(R.id.assistantCard)?.setOnClickListener { openAssistant() }
        if (findViewById<View?>(R.id.assistantCard) != null && assistantIntent() == null) {
            findViewById<TextView>(R.id.assistantSub).setText(R.string.assistant_unavailable)
            findViewById<View>(R.id.assistantCard).alpha = 0.6f
        }
        findViewById<View>(R.id.mapHeader).apply {
            setOnClickListener { openSlotApp(SLOT_MAP) }
            setOnLongClickListener { editSlot(SLOT_MAP); true }
        }
        for ((id, key) in listOf(R.id.btnHome to Destinations.HOME, R.id.btnWork to Destinations.WORK)) {
            findViewById<View>(id).apply {
                setOnClickListener {
                    if (destinations.get(key) == null) editDestination(key)
                    else if (!destinations.navigate(key)) toast(getString(R.string.dest_no_app))
                }
                setOnLongClickListener { editDestination(key); true }
            }
        }
        findViewById<View?>(R.id.vehicleCard)?.setOnLongClickListener { showVehicleMenu(); true }
        renderDestinations()
        vehicle.render()
    }

    private fun renderDestinations() {
        val defs = listOf(
            Triple(Destinations.HOME, R.id.btnHomeLabel, R.id.btnHomeIcon) to Pair(R.string.dest_home, R.string.dest_define_home),
            Triple(Destinations.WORK, R.id.btnWorkLabel, R.id.btnWorkIcon) to Pair(R.string.dest_work, R.string.dest_define_work)
        )
        for ((ids, labels) in defs) {
            val defined = destinations.get(ids.first) != null
            findViewById<TextView?>(ids.second)?.setText(labels.first)
            findViewById<ImageView>(ids.third).setImageResource(
                if (defined) (if (ids.first == Destinations.HOME) R.drawable.ic_ck_home else R.drawable.ic_ck_work) else R.drawable.ic_ck_plus
            )
        }
    }

    private fun editDestination(key: String) {
        destinations.edit(key, mapCard?.lastFix) { renderDestinations() }
    }

    /** Transparence des panneaux réglée dans « Modifier l'accueil ». */
    private fun applyGlassAlpha() {
        val alpha = ThemeManager.glassAlpha(this)
        for (id in intArrayOf(R.id.rail, R.id.assistantCard, R.id.weatherCard, R.id.clockCard, R.id.mapCard, R.id.mediaCard, R.id.lowerCard)) {
            findViewById<View?>(id)?.background?.mutate()?.alpha = alpha
        }
    }

    private fun openSlotApp(slot: Int) {
        val pkg = store.packageAt(slot)
        if (pkg == null || !Apps.launch(this, pkg)) pickFavorite(slot)
    }

    private fun editSlot(slot: Int) {
        val entry = store.packageAt(slot)?.let { Apps.info(this, it) }
        if (entry != null) showEditMenu(slot, entry) else pickFavorite(slot)
    }

    private fun openNavigationApp() {
        val pkg = if (destinations.navApp() == Destinations.APP_WAZE) "com.waze" else "com.google.android.apps.maps"
        if (!Apps.launch(this, pkg)) openSlotApp(SLOT_MAP)
    }

    private fun openPhone() {
        try {
            startActivity(Intent(Intent.ACTION_DIAL))
        } catch (e: ActivityNotFoundException) {
            toast(getString(R.string.phone_unavailable))
        }
    }

    private fun assistantIntent(): Intent? =
        listOf(Intent(Intent.ACTION_VOICE_COMMAND), Intent(Intent.ACTION_ASSIST), Intent(RecognizerIntent.ACTION_VOICE_SEARCH_HANDS_FREE))
            .firstOrNull { it.resolveActivity(packageManager) != null }

    private fun openAssistant() {
        val intent = assistantIntent()
        if (intent == null) {
            toast(getString(R.string.assistant_unavailable))
            return
        }
        try {
            startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            toast(getString(R.string.assistant_unavailable))
        }
    }

    private fun showVehicleMenu() {
        val actions = mutableListOf<Pair<Int, () -> Unit>>(R.string.vehicle_choose_photo to { pickFile(REQ_VEHICLE_PHOTO, "image/*") })
        if (vehicle.hasPhoto) actions += R.string.vehicle_silhouette to { vehicle.clearPhoto(); vehicle.render() }
        actions += (if (vehicle.visible) R.string.vehicle_hide else R.string.vehicle_show) to {
            vehicle.visible = !vehicle.visible
            vehicle.render()
        }
        dialog()
            .setTitle(R.string.vehicle_menu_title)
            .setItems(actions.map { getString(it.first) as CharSequence }.toTypedArray()) { _, which -> actions[which].second() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /** Sélecteur de fichiers Android (aucune permission de stockage). */
    private fun pickFile(request: Int, mime: String, create: String? = null) {
        val intent = if (create != null) {
            Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime)
                .putExtra(Intent.EXTRA_TITLE, create)
        } else {
            Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime)
        }
        try {
            startActivityForResult(intent, request)
        } catch (e: ActivityNotFoundException) {
            toast(getString(R.string.picker_missing))
        }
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
        status.start()
        mapCard?.onResume()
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
        status.stop()
        mapCard?.onPause()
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

    /** 1re installation uniquement : n'écrase jamais des préférences existantes. */
    private fun initDefaultFavorites() {
        if (prefs.getBoolean(KEY_INIT, false)) return
        val editor = prefs.edit()
        if (Apps.isInstalled(this, DEFAULT_MAP_APP)) editor.putString(favKey(SLOT_MAP), DEFAULT_MAP_APP)
        Apps.list(this).firstOrNull { it.label.contains("nissan", ignoreCase = true) && it.packageName != packageName }
            ?.let { editor.putString(favKey(SLOT_MEDIA), it.packageName) }
        SHORTCUT_SLOTS.zip(DEFAULT_SHORTCUTS).forEach { (slot, pkg) ->
            if (Apps.isInstalled(this, pkg)) editor.putString(favKey(slot), pkg)
        }
        editor.putBoolean(KEY_INIT, true).apply()
    }

    /** Raccourcis 3 à 6 : 2 rangées de 2 tuiles. */
    private fun buildFavorites() {
        favGrid.removeAllViews()
        val slots = SHORTCUT_SLOTS.toList()
        val compact = !showProgress
        for (row in 0 until 2) {
            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                    .apply { if (row == 1) topMargin = ((if (compact) 0 else 4) * resources.displayMetrics.density).toInt() }
            }
            for (col in 0 until 2) {
                val slot = slots[row * 2 + col]
                val tile = layoutInflater.inflate(R.layout.item_shortcut, rowLayout, false)
                if (compact) {
                    tile.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                        .apply { if (col == 1) marginStart = (4 * resources.displayMetrics.density).toInt() }
                }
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
            icon.setImageDrawable(store.displayIcon(slot, entry))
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

    /** Liste des emplacements modifiables : les 4 raccourcis, le lecteur audio et l'application de navigation. */
    private fun showChangeApps() {
        fun labelOf(slot: Int): String =
            store.packageAt(slot)?.let { Apps.info(this, it) }?.let { store.displayLabel(slot, it) } ?: "—"
        val actions = mutableListOf<Pair<CharSequence, () -> Unit>>()
        SHORTCUT_SLOTS.forEachIndexed { i, slot ->
            actions += getString(R.string.shortcut_line, i + 1, labelOf(slot)) to { pickFavorite(slot) }
        }
        actions += getString(R.string.player_line, labelOf(SLOT_MEDIA)) to { pickFavorite(SLOT_MEDIA) }
        actions += getString(R.string.nav_line, getString(
            if (destinations.navApp() == Destinations.APP_WAZE) R.string.nav_app_waze else R.string.nav_app_maps
        )) to { destinations.chooseNavApp { } }
        dialog()
            .setTitle(R.string.menu_change_apps)
            .setItems(actions.map { it.first }.toTypedArray()) { _, which -> actions[which].second() }
            .setNegativeButton(R.string.close, null)
            .show()
        toast(getString(R.string.change_apps_hint))
    }

    private fun pickFavorite(slot: Int) {
        val apps = Apps.list(this)
        val labels = (listOf<CharSequence>(getString(R.string.clear_shortcut)) +
            apps.map { it.label }).toTypedArray()
        val title = when (slot) {
            SLOT_MEDIA -> getString(R.string.choose_player)
            in SHORTCUT_SLOTS -> getString(R.string.choose_shortcut, slot - SHORTCUT_SLOTS.first + 1)
            else -> getString(R.string.choose_shortcut, slot + 1)
        }

        dialog()
            .setTitle(title)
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
            // Paysage : pas de saisie plein écran, la boîte de dialogue reste visible au-dessus du clavier
            imeOptions = android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI or android.view.inputmethod.EditorInfo.IME_ACTION_DONE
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
            .window?.setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
            )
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
            Choice(getString(R.string.icon_auto), store.autoIcon(entry), source == null) {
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
        val picked = data?.data
        if (resultCode == RESULT_OK && picked != null) {
            when (requestCode) {
                REQ_VEHICLE_PHOTO -> {
                    Thread {
                        val ok = vehicle.importPhoto(picked)
                        handler.post {
                            toast(getString(if (ok) R.string.vehicle_photo_ok else R.string.import_invalid))
                            vehicle.render()
                        }
                    }.start()
                    return
                }
                REQ_BACKUP -> {
                    toast(getString(if (Backup.export(this, prefs, store, FAVORITE_SLOTS, picked)) R.string.backup_ok else R.string.import_error))
                    return
                }
                REQ_RESTORE -> {
                    confirmRestore(picked)
                    return
                }
            }
        }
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
        mapCard?.onSaveInstanceState(outState)
    }

    // ---------------------------------------------------------------- menu Paramètres

    private fun showLauncherMenu() {
        val actions = listOf<Pair<CharSequence, () -> Unit>>(
            getString(R.string.menu_change_apps) to { showChangeApps() },
            getString(R.string.menu_change_player) to { pickFavorite(SLOT_MEDIA) },
            getString(R.string.menu_edit_home) to { showEditHome() },
            getString(R.string.menu_day_night, getString(ThemeManager.modeLabelRes(ThemeManager.dayNightMode(this)))) to {
                showDayNightChooser()
            },
            getString(R.string.menu_backup) to { pickFile(REQ_BACKUP, "application/json", "nissan-launcher-favoris.json") },
            getString(R.string.menu_restore) to { pickFile(REQ_RESTORE, "application/json") },
            getString(R.string.menu_reset_favorites) to { confirmResetFavorites() },
            getString(R.string.menu_diagnostic) to { startActivity(Intent(this, DiagnosticActivity::class.java)) },
            getString(R.string.menu_android_settings) to { openAndroidSettings() }
        )
        dialog()
            .setTitle(R.string.menu_title)
            .setItems(actions.map { it.first }.toTypedArray()) { _, which -> actions[which].second() }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    /**
     * Édition de l'accueil (lot 1) : transparence, carte véhicule, photo, Domicile/Bureau, application de guidage.
     * À utiliser véhicule à l'arrêt : aucun signal fiable de l'état du véhicule n'est disponible pour le vérifier.
     */
    private fun showEditHome() {
        val glass = ThemeManager.GLASS_LEVELS
        val currentGlass = glass.firstOrNull { it.first == ThemeManager.glassAlpha(this) } ?: glass[0]
        val actions = mutableListOf<Pair<CharSequence, () -> Unit>>(
            getString(R.string.edit_transparency, getString(currentGlass.second)) to {
                val next = glass[(glass.indexOf(currentGlass) + 1) % glass.size]
                ThemeManager.setGlassAlpha(this, next.first)
                applyGlassAlpha()
                showEditHome()
            }
        )
        if (vehicle.exists) {
            actions += getString(if (vehicle.visible) R.string.vehicle_hide else R.string.vehicle_show) to {
                vehicle.visible = !vehicle.visible
                vehicle.render()
            }
            actions += getString(R.string.vehicle_choose_photo) to { pickFile(REQ_VEHICLE_PHOTO, "image/*") }
        }
        actions += getString(R.string.dest_home) + " : " + (destinations.describe(Destinations.HOME) ?: "—") to { editDestination(Destinations.HOME) }
        actions += getString(R.string.dest_work) + " : " + (destinations.describe(Destinations.WORK) ?: "—") to { editDestination(Destinations.WORK) }
        actions += getString(R.string.edit_nav_app, getString(
            if (destinations.navApp() == Destinations.APP_WAZE) R.string.nav_app_waze else R.string.nav_app_maps
        )) to { destinations.chooseNavApp { } }
        actions += getString(R.string.edit_reset_display) to {
            ThemeManager.setGlassAlpha(this, 255)
            vehicle.visible = true
            vehicle.clearPhoto()
            vehicle.render()
            applyGlassAlpha()
        }
        dialog()
            .setTitle(R.string.edit_home_title)
            .setItems(actions.map { it.first }.toTypedArray()) { _, which -> actions[which].second() }
            .setNegativeButton(R.string.close, null)
            .show()
    }

    private fun confirmRestore(uri: Uri) {
        dialog()
            .setTitle(R.string.menu_restore)
            .setMessage(R.string.restore_confirm)
            .setPositiveButton(R.string.restore) { _, _ ->
                if (Backup.import(this, prefs, store, FAVORITE_SLOTS, uri)) {
                    toast(getString(R.string.restore_ok))
                    recreate()
                } else {
                    toast(getString(R.string.restore_invalid))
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
            setArtPlaceholder()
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
        if (art != null) {
            mediaArt.imageTintList = null
            mediaArt.setPadding(0, 0, 0, 0)
            mediaArt.scaleType = ImageView.ScaleType.CENTER_CROP
            mediaArt.setImageBitmap(art)
        } else {
            setArtPlaceholder()
        }
        mediaSource.text = Apps.info(this, c.packageName)?.label ?: ""

        val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        btnPlay.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        handler.removeCallbacks(progressTicker)
        handler.post(progressTicker)
    }

    /** Pochette absente : note blanche sur dégradé (aucune image inventée). */
    private fun setArtPlaceholder() {
        val pad = resources.getDimensionPixelSize(R.dimen.art_pad)
        mediaArt.setPadding(pad, pad, pad, pad)
        mediaArt.scaleType = ImageView.ScaleType.FIT_CENTER
        mediaArt.imageTintList = ColorStateList.valueOf(0xFFFFFFFF.toInt())
        mediaArt.setImageResource(R.drawable.ic_ck_music)
    }

    /**
     * Colonne musique étroite (petits écrans) : la pochette rétrécit, puis disparaît, pour que
     * les trois boutons gardent leur cible de 64 dp.
     */
    private fun fitMediaControls() {
        val card = findViewById<View>(R.id.mediaCard)
        card.post {
            val d = resources.displayMetrics.density
            val gap = resources.getDimensionPixelSize(R.dimen.media_gap)
            val needed = (3 * 64 * d).toInt() + 2 * gap
            val lp = mediaArt.layoutParams
            val artMargin = (12 * d).toInt()
            val available = card.width - card.paddingLeft - card.paddingRight - lp.width - artMargin
            if (lp.width <= 0 || available >= needed || !showProgress) return@post
            val newSize = lp.width - (needed - available)
            if (newSize >= (48 * d).toInt()) {
                lp.width = newSize
                lp.height = newSize
                mediaArt.layoutParams = lp
            } else {
                mediaArt.visibility = View.GONE
            }
        }
    }

    /** Barre de progression : masquée si le lecteur ne donne pas la durée (aucune valeur inventée). */
    private fun renderProgress() {
        val c = controller
        val duration = c?.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val state = c?.playbackState
        val visible = showProgress && duration > 0 && state != null && state.position >= 0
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

    /** Sans lecture en cours : favori 2 (Nissan Média par défaut), sinon dernier lecteur utilisé. */
    private fun openLastMediaApp() {
        val pkg = store.packageAt(SLOT_MEDIA) ?: prefs.getString(KEY_LAST_MEDIA, null)
        if (pkg == null || !Apps.launch(this, pkg)) {
            if (store.packageAt(SLOT_MEDIA) == null) pickFavorite(SLOT_MEDIA)
            else startActivity(Intent(this, AppDrawerActivity::class.java))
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
                    findViewById<TextView?>(R.id.weatherPlace)?.setText(R.string.weather_place)
                    weatherText.text = getString(R.string.weather_format, r.temperature)
                    weatherDetails?.let { v ->
                        val show = resources.getBoolean(R.bool.show_weather_details) && r.humidity != null && r.wind != null
                        v.visibility = if (show) View.VISIBLE else View.GONE
                        if (show) v.text = getString(R.string.weather_details, r.humidity, r.wind)
                    }
                }
            } catch (e: Exception) {
                handler.post {
                    if (lastWeatherUpdate == 0L) {
                        weatherText.setText(R.string.weather_unavailable)
                        findViewById<TextView?>(R.id.weatherPlace)?.setText(R.string.weather_place_unavailable)
                    }
                }
            }
        }.start()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
