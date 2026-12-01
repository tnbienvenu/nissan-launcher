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
 *  - favIcon_N  : source de l'icône — absent = icône d'origine,
 *                 "theme:<clé>" = icône du thème, "file:<nom>" = image importée
 *
 * [ctx] doit être une Activity : les icônes du thème prennent ses couleurs.
 */
class FavoriteStore(private val ctx: Context, private val prefs: SharedPreferences) {

    enum class ImportResult { OK, TOO_LARGE, INVALID, ERROR }

    data class BuiltinIcon(val key: String, val labelRes: Int, val drawableRes: Int)

    companion object {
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

    fun displayIcon(slot: Int, entry: AppEntry): Drawable {
        val source = prefs.getString(keyIcon(slot), null) ?: return entry.icon
        return when {
            source.startsWith("theme:") -> {
                val icon = BUILTIN_ICONS.firstOrNull { it.key == source.removePrefix("theme:") }
                icon?.let { ctx.getDrawable(it.drawableRes) } ?: entry.icon
            }
            source.startsWith("file:") -> {
                val file = File(iconDir, source.removePrefix("file:"))
                BitmapFactory.decodeFile(file.path)?.let { BitmapDrawable(ctx.resources, it) } ?: entry.icon
            }
            else -> entry.icon
        }
    }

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

    fun setBuiltinIcon(slot: Int, key: String) {
        deleteImportedFile(slot)
        prefs.edit().putString(keyIcon(slot), "theme:$key").apply()
    }

    fun restoreOriginalIcon(slot: Int) {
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
