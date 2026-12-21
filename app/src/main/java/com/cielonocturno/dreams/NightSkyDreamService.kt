package com.cielonocturno.dreams

import android.service.dreams.DreamService

class NightSkyDreamService : DreamService() {
    private var skyView: NightSkyView? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = false

        val prefs = NightSkyPreferences(this)
        val view = NightSkyView(this, prefs)
        skyView = view
        setContentView(view)

        WeatherClient.fetchCurrentWeather(prefs.weatherLat, prefs.weatherLon) { text ->
            view.post { view.setWeatherText(text) }
        }
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        skyView?.startAnimation()
    }

    override fun onDreamingStopped() {
        skyView?.stopAnimation()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        skyView?.stopAnimation()
        skyView = null
        super.onDetachedFromWindow()
    }
}
