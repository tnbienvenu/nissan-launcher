package com.optimum.nissanlauncher

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Sauvegarde / restauration des réglages dans un fichier JSON choisi par l'utilisateur
 * (sélecteur de fichiers Android : aucune permission de stockage).
 * Contenu : les 6 favoris (application, nom, icône, image importée encodée), mode jour/nuit,
 * Domicile/Bureau, application de guidage, carte véhicule, transparence.
 */
object Backup {

    private const val VERSION = 1
    private val SIMPLE_KEYS = listOf("day_night", Destinations.HOME, Destinations.WORK, Destinations.KEY_APP, "glass_alpha",
        VehicleCard.KEY_VISIBLE, "map_traffic")

    fun export(ctx: Context, prefs: SharedPreferences, store: FavoriteStore, slots: Int, uri: Uri): Boolean = try {
        val favs = JSONArray()
        for (slot in 0 until slots) {
            val o = JSONObject().put("slot", slot)
            prefs.getString("fav_$slot", null)?.let { o.put("app", it) }
            prefs.getString("favLabel_$slot", null)?.let { o.put("label", it) }
            prefs.getString("favIcon_$slot", null)?.let { icon ->
                o.put("icon", icon)
                if (icon.startsWith("file:")) {
                    val f = File(store.iconDir, icon.removePrefix("file:"))
                    if (f.exists()) o.put("png", Base64.encodeToString(f.readBytes(), Base64.NO_WRAP))
                }
            }
            favs.put(o)
        }
        val root = JSONObject().put("format", "nissan-launcher").put("version", VERSION).put("favorites", favs)
        val settings = JSONObject()
        for ((k, v) in prefs.all) if (k in SIMPLE_KEYS && v != null) settings.put(k, v)
        root.put("settings", settings)
        ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(root.toString(2).toByteArray()) } != null
    } catch (e: Exception) {
        false
    }

    fun import(ctx: Context, prefs: SharedPreferences, store: FavoriteStore, slots: Int, uri: Uri): Boolean = try {
        val text = ctx.contentResolver.openInputStream(uri)?.use { input ->
            val data = input.readBytes()
            if (data.size > 4 * 1024 * 1024) null else String(data)
        } ?: throw IllegalStateException("fichier vide ou trop gros")
        val root = JSONObject(text)
        require(root.optString("format") == "nissan-launcher")
        val favs = root.getJSONArray("favorites")
        store.resetAll(slots)
        val editor = prefs.edit()
        for (i in 0 until favs.length()) {
            val o = favs.getJSONObject(i)
            val slot = o.getInt("slot")
            if (slot !in 0 until slots) continue
            o.optString("app").takeIf { it.isNotEmpty() }?.let { editor.putString("fav_$slot", it) }
            o.optString("label").takeIf { it.isNotEmpty() }?.let { editor.putString("favLabel_$slot", it.take(40)) }
            val icon = o.optString("icon")
            when {
                icon.startsWith("file:") && o.has("png") -> {
                    val name = "slot${slot}_${System.currentTimeMillis()}.png"
                    File(store.iconDir, name).writeBytes(Base64.decode(o.getString("png"), Base64.NO_WRAP))
                    editor.putString("favIcon_$slot", "file:$name")
                }
                icon.isNotEmpty() && !icon.startsWith("file:") -> editor.putString("favIcon_$slot", icon)
            }
        }
        root.optJSONObject("settings")?.let { s ->
            for (k in SIMPLE_KEYS) {
                if (!s.has(k)) continue
                when (val v = s.get(k)) {
                    is Boolean -> editor.putBoolean(k, v)
                    is Int -> editor.putInt(k, v)
                    is String -> editor.putString(k, v)
                }
            }
        }
        editor.putBoolean("init_done", true).apply()
        true
    } catch (e: Exception) {
        false
    }
}
