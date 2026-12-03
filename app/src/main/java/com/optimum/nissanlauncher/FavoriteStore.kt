package com.optimum.nissanlauncher

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Personnalisation des raccourcis favoris : application, libellé, icône.
 *
 * Préférences par emplacement :
 *  - fav_N      : nom de paquet (clé historique, inchangée)
 *  - favLabel_N : libellé personnalisé (absent = nom de l'application)
 *  - favIcon_N  : source de l'icône —
 *                 absent        = automatique : icône du thème correspondant à l'application
 *                                 (PNG NTG ou pictogramme), sinon icône de l'application ;
 *                 "app"         = icône de l'application (choix explicite) ;
 *                 "ntg:<nom>"   = une des 25 icônes PNG NTG Chrome (choix explicite) ;
 *                 "theme:<clé>" = pictogramme vectoriel ; "file:<nom>" = image importée.
 * Les choix explicites ne changent jamais avec le thème ; seules les icônes automatiques le suivent.
 *
 * [ctx] doit être une Activity : les icônes du thème prennent ses couleurs.
 */
class FavoriteStore(private val ctx: Context, private val prefs: SharedPreferences) {

    enum class ImportResult { OK, TOO_LARGE, INVALID, ERROR }

    data class BuiltinIcon(val key: String, val labelRes: Int, val drawableRes: Int)

    companion object {
        const val SOURCE_APP = "app"
        const val MAX_IMPORT_BYTES = 2L * 1024 * 1024  // 2 Mo
        const val MAX_ICON_PX = 256                     // côté maximal stocké
        private const val MAX_SOURCE_PIXELS = 40_000_000L

        val BUILTIN_ICONS = listOf(
            BuiltinIcon("nav", R.string.icon_nav, R.drawable.ic_tile_nav),
            BuiltinIcon("music", R.string.icon_music, R.drawable.ic_tile_music),
            BuiltinIcon("phone", R.string.icon_phone, R.drawable.ic_tile_phone),
            BuiltinIcon("video", R.string.icon_video, R.drawable.ic_tile_video),
            BuiltinIcon("radio", R.string.icon_radio, R.drawable.ic_tile_radio),
            BuiltinIcon("car", R.string.icon_car, R.drawable.ic_tile_car),
            BuiltinIcon("bluetooth", R.string.icon_bluetooth, R.drawable.ic_tile_bluetooth)
        )

        /** Les 25 icônes PNG NTG Chrome, utilisées telles quelles (drawable-nodpi). */
        val NTG_ICONS = listOf(
            BuiltinIcon("android_auto", R.string.ntg_icon_android_auto, R.drawable.ntg_android_auto),
            BuiltinIcon("applications", R.string.ntg_icon_applications, R.drawable.ntg_applications),
            BuiltinIcon("bluetooth", R.string.ntg_icon_bluetooth, R.drawable.ntg_bluetooth),
            BuiltinIcon("calendrier", R.string.ntg_icon_calendrier, R.drawable.ntg_calendrier),
            BuiltinIcon("camera", R.string.ntg_icon_camera, R.drawable.ntg_camera),
            BuiltinIcon("carplay", R.string.ntg_icon_carplay, R.drawable.ntg_carplay),
            BuiltinIcon("compteur", R.string.ntg_icon_compteur, R.drawable.ntg_compteur),
            BuiltinIcon("equaliseur", R.string.ntg_icon_equaliseur, R.drawable.ntg_equaliseur),
            BuiltinIcon("fichiers", R.string.ntg_icon_fichiers, R.drawable.ntg_fichiers),
            BuiltinIcon("google_maps", R.string.ntg_icon_google_maps, R.drawable.ntg_google_maps),
            BuiltinIcon("meteo", R.string.ntg_icon_meteo, R.drawable.ntg_meteo),
            BuiltinIcon("microphone", R.string.ntg_icon_microphone, R.drawable.ntg_microphone),
            BuiltinIcon("musique", R.string.ntg_icon_musique, R.drawable.ntg_musique),
            BuiltinIcon("navigateur", R.string.ntg_icon_navigateur, R.drawable.ntg_navigateur),
            BuiltinIcon("navigation", R.string.ntg_icon_navigation, R.drawable.ntg_navigation),
            BuiltinIcon("parametres", R.string.ntg_icon_parametres, R.drawable.ntg_parametres),
            BuiltinIcon("radio", R.string.ntg_icon_radio, R.drawable.ntg_radio),
            BuiltinIcon("spotify", R.string.ntg_icon_spotify, R.drawable.ntg_spotify),
            BuiltinIcon("telephone", R.string.ntg_icon_telephone, R.drawable.ntg_telephone),
            BuiltinIcon("vehicule", R.string.ntg_icon_vehicule, R.drawable.ntg_vehicule),
            BuiltinIcon("video", R.string.ntg_icon_video, R.drawable.ntg_video),
            BuiltinIcon("vlc", R.string.ntg_icon_vlc, R.drawable.ntg_vlc),
            BuiltinIcon("waze", R.string.ntg_icon_waze, R.drawable.ntg_waze),
            BuiltinIcon("whatsapp", R.string.ntg_icon_whatsapp, R.drawable.ntg_whatsapp),
            BuiltinIcon("youtube", R.string.ntg_icon_youtube, R.drawable.ntg_youtube)
        )

        /** Correspondance automatique application → icône NTG. */
        private val NTG_BY_PACKAGE = mapOf(
            "com.google.android.apps.maps" to "google_maps",
            "com.waze" to "waze",
            "org.videolan.vlc" to "vlc",
            "com.google.android.youtube" to "youtube",
            "com.android.chrome" to "navigateur",
            "com.spotify.music" to "spotify",
            "com.whatsapp" to "whatsapp",
            "com.google.android.projection.gearhead" to "android_auto",
            "com.google.android.calendar" to "calendrier",
            "com.android.settings" to "parametres",
            "com.android.dialer" to "telephone",
            "com.google.android.dialer" to "telephone"
        )

        /** Pictogramme des thèmes autres que NTG, pour la même icône NTG. */
        private val GLYPH_BY_NTG = mapOf(
            "google_maps" to R.drawable.ic_app_map,
            "waze" to R.drawable.ic_app_nearme,
            "vlc" to R.drawable.ic_app_cone,
            "youtube" to R.drawable.ic_app_playrect,
            "navigateur" to R.drawable.ic_app_globe,
            "whatsapp" to R.drawable.ic_app_chat,
            "spotify" to R.drawable.ic_app_music,
            "musique" to R.drawable.ic_app_music
        )

        /** Nom de l'icône NTG associée automatiquement à une application (ou null). */
        fun autoNtgName(entry: AppEntry): String? =
            NTG_BY_PACKAGE[entry.packageName]
                ?: if (entry.label.contains("nissan", ignoreCase = true)) "musique" else null

        private fun keyApp(slot: Int) = "fav_$slot"
        private fun keyLabel(slot: Int) = "favLabel_$slot"
        private fun keyIcon(slot: Int) = "favIcon_$slot"
    }

    private val iconDir: File by lazy { File(ctx.filesDir, "icons").apply { mkdirs() } }

    // ------------------------------------------------------------ lecture

    fun packageAt(slot: Int): String? = prefs.getString(keyApp(slot), null)

    fun customLabel(slot: Int): String? =
        prefs.getString(keyLabel(slot), null)?.takeIf { it.isNotBlank() }

    fun hasCustomization(slot: Int): Boolean =
        prefs.contains(keyLabel(slot)) || prefs.contains(keyIcon(slot))

    fun displayLabel(slot: Int, entry: AppEntry): String = customLabel(slot) ?: entry.label

    fun displayIcon(slot: Int, entry: AppEntry, theme: ThemeManager.LauncherTheme): Drawable {
        val source = prefs.getString(keyIcon(slot), null) ?: return autoIcon(entry, theme)
        return when {
            source == SOURCE_APP -> entry.icon
            source.startsWith("ntg:") -> {
                val icon = NTG_ICONS.firstOrNull { it.key == source.removePrefix("ntg:") }
                icon?.let { ctx.getDrawable(it.drawableRes) } ?: entry.icon
            }
            source.startsWith("theme:") -> {
                val icon = BUILTIN_ICONS.firstOrNull { it.key == source.removePrefix("theme:") }
                icon?.let { ctx.getDrawable(it.drawableRes) } ?: entry.icon
            }
            source.startsWith("file:") -> {
                val file = File(iconDir, source.removePrefix("file:"))
                BitmapFactory.decodeFile(file.path)?.let { BitmapDrawable(ctx.resources, it) } ?: entry.icon
            }
            else -> autoIcon(entry, theme)
        }
    }

    /** Icône automatique : suit le thème actif. */
    fun autoIcon(entry: AppEntry, theme: ThemeManager.LauncherTheme): Drawable {
        val name = autoNtgName(entry) ?: return entry.icon
        val res = if (theme.usesNtgIcons) NTG_ICONS.firstOrNull { it.key == name }?.drawableRes else GLYPH_BY_NTG[name]
        return res?.let { ctx.getDrawable(it) } ?: entry.icon
    }

    /** Source actuelle de l'icône (null = automatique). */
    fun iconSource(slot: Int): String? = prefs.getString(keyIcon(slot), null)

    // ------------------------------------------------------------ écriture

    /** Nouvelle application : libellé et icône personnalisés sont remis à zéro. */
    fun setApp(slot: Int, packageName: String) {
        resetCustomization(slot)
        prefs.edit().putString(keyApp(slot), packageName).apply()
    }

    fun setLabel(slot: Int, label: String?) {
        val clean = label?.trim().orEmpty()
        val editor = prefs.edit()
        if (clean.isEmpty()) editor.remove(keyLabel(slot)) else editor.putString(keyLabel(slot), clean.take(40))
        editor.apply()
    }

    fun setNtgIcon(slot: Int, key: String) = setIconSource(slot, "ntg:$key")

    /** Icône de l'application, choisie explicitement (ne suit plus le thème). */
    fun useAppIcon(slot: Int) = setIconSource(slot, SOURCE_APP)

    private fun setIconSource(slot: Int, source: String) {
        deleteImportedFile(slot)
        prefs.edit().putString(keyIcon(slot), source).apply()
    }

    fun setBuiltinIcon(slot: Int, key: String) {
        deleteImportedFile(slot)
        prefs.edit().putString(keyIcon(slot), "theme:$key").apply()
    }

    /** Revient à l'icône automatique (celle du thème si elle existe). */
    fun useAutomaticIcon(slot: Int) {
        deleteImportedFile(slot)
        prefs.edit().remove(keyIcon(slot)).apply()
    }

    /** Libellé et icône d'origine. */
    fun resetCustomization(slot: Int) {
        deleteImportedFile(slot)
        prefs.edit().remove(keyLabel(slot)).remove(keyIcon(slot)).apply()
    }

    fun clear(slot: Int) {
        resetCustomization(slot)
        prefs.edit().remove(keyApp(slot)).apply()
    }

    fun resetAll(slots: Int) {
        for (slot in 0 until slots) clear(slot)
        iconDir.listFiles()?.forEach { it.delete() }
    }

    // ------------------------------------------------------------ import d'image

    /**
     * Copie une image choisie via le sélecteur de fichiers dans le stockage interne,
     * réduite à [MAX_ICON_PX] px de côté. Bloquant : à appeler hors du thread principal.
     */
    fun importIcon(slot: Int, uri: Uri): ImportResult {
        return try {
            declaredSize(uri)?.let { if (it > MAX_IMPORT_BYTES) return ImportResult.TOO_LARGE }

            val bytes = readLimited(uri) ?: return ImportResult.TOO_LARGE

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return ImportResult.INVALID
            if (bounds.outWidth.toLong() * bounds.outHeight > MAX_SOURCE_PIXELS) return ImportResult.TOO_LARGE

            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_ICON_PX) sample *= 2
            val decoded = BitmapFactory.decodeByteArray(
                bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return ImportResult.INVALID

            val scale = MAX_ICON_PX.toFloat() / max(decoded.width, decoded.height)
            val icon = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).roundToInt().coerceAtLeast(1),
                    (decoded.height * scale).roundToInt().coerceAtLeast(1),
                    true
                )
            } else decoded

            val name = "slot${slot}_${System.currentTimeMillis()}.png"
            FileOutputStream(File(iconDir, name)).use { icon.compress(Bitmap.CompressFormat.PNG, 100, it) }

            deleteImportedFile(slot)
            prefs.edit().putString(keyIcon(slot), "file:$name").apply()
            ImportResult.OK
        } catch (e: Exception) {
            ImportResult.ERROR
        }
    }

    private fun declaredSize(uri: Uri): Long? = try {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getLong(0) else null
        }
    } catch (e: Exception) {
        null
    }

    /** Lit au plus MAX_IMPORT_BYTES ; null si le fichier est plus gros. */
    private fun readLimited(uri: Uri): ByteArray? {
        val input = ctx.contentResolver.openInputStream(uri) ?: throw IllegalStateException("flux vide")
        return input.use { stream ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            var tooLarge = false
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                total += n
                if (total > MAX_IMPORT_BYTES) {
                    tooLarge = true
                    break
                }
                out.write(buffer, 0, n)
            }
            if (tooLarge) null else out.toByteArray()
        }
    }

    private fun deleteImportedFile(slot: Int) {
        val source = prefs.getString(keyIcon(slot), null) ?: return
        if (source.startsWith("file:")) File(iconDir, source.removePrefix("file:")).delete()
    }
}
