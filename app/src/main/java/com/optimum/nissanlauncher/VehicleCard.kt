package com.optimum.nissanlauncher

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.View
import android.widget.ImageView
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Carte véhicule : illustration uniquement (aucune donnée du véhicule n'est lue ni simulée).
 * Silhouette SUV neutre par défaut, remplaçable par une photo de l'utilisateur (copie interne réduite).
 */
class VehicleCard(private val activity: Activity) {

    companion object {
        const val KEY_VISIBLE = "vehicle_visible"
        private const val PHOTO = "vehicle.jpg"
        private const val MAX_BYTES = 12L * 1024 * 1024
        private const val MAX_PX = 1280
    }

    private val prefs = activity.getSharedPreferences("launcher", Activity.MODE_PRIVATE)
    private val card: View? = activity.findViewById(R.id.vehicleCard)
    private val divider: View? = activity.findViewById(R.id.vehicleDivider)
    private val image: ImageView? = activity.findViewById(R.id.vehicleImage)
    private val photoFile get() = File(activity.filesDir, PHOTO)

    val exists: Boolean get() = card != null
    val hasPhoto: Boolean get() = photoFile.exists()
    var visible: Boolean
        get() = prefs.getBoolean(KEY_VISIBLE, true)
        set(value) = prefs.edit().putBoolean(KEY_VISIBLE, value).apply()

    fun render() {
        val c = card ?: return
        val show = visible
        c.visibility = if (show) View.VISIBLE else View.GONE
        divider?.visibility = c.visibility
        activity.findViewById<View>(R.id.vehicleHint)?.visibility =
            if (show && activity.resources.getBoolean(R.bool.show_vehicle_hint) && !hasPhoto) View.VISIBLE else View.GONE
        val bmp = if (hasPhoto) BitmapFactory.decodeFile(photoFile.path) else null
        if (bmp != null) {
            image?.scaleType = ImageView.ScaleType.CENTER_CROP
            image?.setImageBitmap(bmp)
            image?.clipToOutline = true
        } else {
            image?.scaleType = ImageView.ScaleType.FIT_CENTER
            image?.setImageResource(R.drawable.ck_suv)
        }
    }

    fun clearPhoto() {
        photoFile.delete()
    }

    /** Copie la photo choisie (réduite à 1280 px). Bloquant : hors du thread principal. */
    fun importPhoto(uri: Uri): Boolean = try {
        val bytes = activity.contentResolver.openInputStream(uri)?.use { input ->
            val data = input.readBytes()
            if (data.size > MAX_BYTES) null else data
        }
        if (bytes == null) {
            false
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0) {
                false
            } else {
                var sample = 1
                while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_PX) sample *= 2
                val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                if (decoded == null) {
                    false
                } else {
                    val scale = MAX_PX.toFloat() / max(decoded.width, decoded.height)
                    val out = if (scale < 1f) Bitmap.createScaledBitmap(
                        decoded, (decoded.width * scale).roundToInt(), (decoded.height * scale).roundToInt(), true
                    ) else decoded
                    FileOutputStream(photoFile).use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                    true
                }
            }
        }
    } catch (e: Exception) {
        false
    }
}
