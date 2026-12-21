package com.cielonocturno.dreams

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.location.LocationManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.util.Locale

class SettingsActivity : AppCompatActivity() {

    private val locationRequestCode = 1001
    private lateinit var prefs: NightSkyPreferences
    private lateinit var latInput: EditText
    private lateinit var lonInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = NightSkyPreferences(this)
        val pad = (20 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
            setPadding(pad, pad, pad, pad)
        }

        fun addToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
            val sw = Switch(this).apply {
                text = label
                isChecked = checked
                setTextColor(Color.parseColor("#E2E8F0"))
                textSize = 15f
                setPadding(0, pad / 2, 0, pad / 2)
                setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
            }
            root.addView(sw)
        }

        fun addLabel(text: String): TextView = TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 14f
            setPadding(0, pad / 2, 0, 4)
        }.also { root.addView(it) }

        addToggle("Mostrar constelaciones (estrellas)", prefs.showConstellations) {
            prefs.showConstellations = it
        }
        addToggle("Mostrar líneas de constelaciones", prefs.showConstellationLines) {
            prefs.showConstellationLines = it
        }
        addToggle("Mostrar nombres de constelaciones", prefs.showConstellationNames) {
            prefs.showConstellationNames = it
        }
        addToggle("Mostrar 8 planetas (incl. Plutón)", prefs.showPlanets) {
            prefs.showPlanets = it
        }
        addToggle("Reloj en formato 24 horas", prefs.use24HourClock) {
            prefs.use24HourClock = it
        }
        addToggle("Mostrar tiempo restante de carga", prefs.showChargeTimeRemaining) {
            prefs.showChargeTimeRemaining = it
        }

        val speedLabel = addLabel("Velocidad de rotación: ${prefs.rotationSpeed}")
        root.addView(SeekBar(this).apply {
            max = 24
            progress = (prefs.rotationSpeed - 1).coerceIn(0, 24)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    val speed = value + 1
                    prefs.rotationSpeed = speed
                    speedLabel.text = "Velocidad de rotación: $speed"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        val brightLabel = addLabel("Brillo del reloj: ${prefs.clockBrightnessPercent}%")
        root.addView(SeekBar(this).apply {
            max = 75
            progress = (prefs.clockBrightnessPercent - 25).coerceIn(0, 75)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, value: Int, fromUser: Boolean) {
                    val pct = value + 25
                    prefs.clockBrightnessPercent = pct
                    brightLabel.text = "Brillo del reloj: $pct%"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        addLabel("Coordenadas para clima (Open-Meteo)")
        latInput = EditText(this).apply {
            hint = "Latitud (ej. 19.4326)"
            setText(prefs.weatherLat)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        lonInput = EditText(this).apply {
            hint = "Longitud (ej. -99.1332)"
            setText(prefs.weatherLon)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        root.addView(latInput)
        root.addView(lonInput)

        root.addView(Button(this).apply {
            text = "Usar mi ubicación actual"
            setOnClickListener { requestOrFetchLocation() }
        })

        root.addView(Button(this).apply {
            text = "Guardar coordenadas"
            setOnClickListener {
                prefs.weatherLat = latInput.text.toString()
                prefs.weatherLon = lonInput.text.toString()
                Toast.makeText(this@SettingsActivity, "Coordenadas guardadas", Toast.LENGTH_SHORT).show()
            }
        })

        root.addView(Button(this).apply {
            text = "Abrir ajustes de Protector de pantalla"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
            }
        })

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(root)
        })
    }

    private fun requestOrFetchLocation() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            fetchLastKnownLocation()
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION),
                locationRequestCode
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == locationRequestCode) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                fetchLastKnownLocation()
            } else {
                Toast.makeText(this, "Permiso de ubicación denegado", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun fetchLastKnownLocation() {
        val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            Toast.makeText(this, "Ubicación no disponible", Toast.LENGTH_SHORT).show()
            return
        }
        val providers = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER,
            LocationManager.GPS_PROVIDER
        )
        var best: Location? = null
        for (provider in providers) {
            try {
                val loc = lm.getLastKnownLocation(provider) ?: continue
                if (best == null || loc.time > best.time) {
                    best = loc
                }
            } catch (_: Exception) {
                // Provider disabled or unavailable
            }
        }

        if (best != null) {
            val latStr = String.format(Locale.US, "%.4f", best.latitude)
            val lonStr = String.format(Locale.US, "%.4f", best.longitude)
            latInput.setText(latStr)
            lonInput.setText(lonStr)
            prefs.weatherLat = latStr
            prefs.weatherLon = lonStr
            Toast.makeText(this, "Ubicación actualizada: $latStr, $lonStr", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(
                this,
                "No se encontró ubicación reciente. Activa el GPS o escríbelas manualmente.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
