package com.cielonocturno.dreams

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
import kotlin.math.roundToInt

object WeatherClient {
    fun fetchCurrentWeather(lat: String, lon: String, onResult: (String) -> Unit) {
        thread(start = true) {
            try {
                val url = URL(
                    "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto"
                )
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    requestMethod = "GET"
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val current = JSONObject(body).getJSONObject("current")
                val temp = current.getDouble("temperature_2m").roundToInt()
                val code = current.getInt("weather_code")
                val desc = describeWmoCode(code)
                onResult("${temp}°C · $desc")
            } catch (_: Exception) {
                onResult("Clima no disponible")
            }
        }
    }

    private fun describeWmoCode(code: Int): String = when (code) {
        0 -> "Despejado"
        1, 2 -> "Parcialmente nublado"
        3 -> "Nublado"
        45, 48 -> "Niebla"
        51, 53, 55, 61, 63, 65, 80, 81, 82 -> "Lluvia"
        71, 73, 75, 85, 86 -> "Nieve"
        95, 96, 99 -> "Tormenta"
        else -> "Variable"
    }
}
