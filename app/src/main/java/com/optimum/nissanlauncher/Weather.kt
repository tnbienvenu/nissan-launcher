package com.optimum.nissanlauncher

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/** Météo via Open-Meteo (gratuit, sans clé). Position par défaut : Abidjan. */
object Weather {

    const val LATITUDE = 5.36
    const val LONGITUDE = -4.01

    data class Result(val temperature: Int, val icon: String, val label: String)

    /** Appel réseau bloquant : à lancer hors du thread principal. */
    fun fetch(): Result {
        val url = URL(
            "https://api.open-meteo.com/v1/forecast?latitude=$LATITUDE&longitude=$LONGITUDE" +
                "&current=temperature_2m,weather_code&timezone=auto"
        )
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        try {
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val current = JSONObject(text).getJSONObject("current")
            val temp = current.getDouble("temperature_2m").roundToInt()
            val code = current.getInt("weather_code")
            val (icon, label) = describe(code)
            return Result(temp, icon, label)
        } finally {
            conn.disconnect()
        }
    }

    private fun describe(code: Int): Pair<String, String> = when (code) {
        0 -> "☀️" to "Ensoleillé"
        1, 2 -> "🌤️" to "Éclaircies"
        3 -> "☁️" to "Couvert"
        45, 48 -> "🌫️" to "Brouillard"
        in 51..57 -> "🌦️" to "Bruine"
        in 61..67 -> "🌧️" to "Pluie"
        in 71..77 -> "❄️" to "Neige"
        in 80..82 -> "🌧️" to "Averses"
        in 95..99 -> "⛈️" to "Orage"
        else -> "🌡️" to "—"
    }
}
