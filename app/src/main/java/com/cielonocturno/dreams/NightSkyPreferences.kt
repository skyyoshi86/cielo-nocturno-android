package com.cielonocturno.dreams

import android.content.Context
import android.content.SharedPreferences

class NightSkyPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("cielo_nocturno_prefs", Context.MODE_PRIVATE)

    var showConstellations: Boolean
        get() = prefs.getBoolean("show_constellations", true)
        set(value) = prefs.edit().putBoolean("show_constellations", value).apply()

    var showConstellationLines: Boolean
        get() = prefs.getBoolean("show_constellation_lines", true)
        set(value) = prefs.edit().putBoolean("show_constellation_lines", value).apply()

    var showConstellationNames: Boolean
        get() = prefs.getBoolean("show_constellation_names", true)
        set(value) = prefs.edit().putBoolean("show_constellation_names", value).apply()

    var showPlanets: Boolean
        get() = prefs.getBoolean("show_planets", true)
        set(value) = prefs.edit().putBoolean("show_planets", value).apply()

    var rotationSpeed: Int
        get() = prefs.getInt("rotation_speed", 4)
        set(value) = prefs.edit().putInt("rotation_speed", value.coerceIn(1, 25)).apply()

    var use24HourClock: Boolean
        get() = prefs.getBoolean("use_24h_clock", true)
        set(value) = prefs.edit().putBoolean("use_24h_clock", value).apply()

    var showChargeTimeRemaining: Boolean
        get() = prefs.getBoolean("show_charge_time_remaining", true)
        set(value) = prefs.edit().putBoolean("show_charge_time_remaining", value).apply()

    var clockBrightnessPercent: Int
        get() = prefs.getInt("clock_brightness", 72)
        set(value) = prefs.edit().putInt("clock_brightness", value.coerceIn(25, 100)).apply()

    var weatherLat: String
        get() = prefs.getString("weather_lat", "19.4326") ?: "19.4326"
        set(value) = prefs.edit().putString("weather_lat", value.trim()).apply()

    var weatherLon: String
        get() = prefs.getString("weather_lon", "-99.1332") ?: "-99.1332"
        set(value) = prefs.edit().putString("weather_lon", value.trim()).apply()
}
