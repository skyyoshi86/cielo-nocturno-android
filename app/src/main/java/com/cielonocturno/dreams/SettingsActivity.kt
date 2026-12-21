package com.cielonocturno.dreams

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = NightSkyPreferences(this)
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
        val latInput = EditText(this).apply {
            hint = "Latitud (ej. 19.4326)"
            setText(prefs.weatherLat)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        val lonInput = EditText(this).apply {
            hint = "Longitud (ej. -99.1332)"
            setText(prefs.weatherLon)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        root.addView(latInput)
        root.addView(lonInput)

        root.addView(Button(this).apply {
            text = "Guardar coordenadas"
            setOnClickListener {
                prefs.weatherLat = latInput.text.toString()
                prefs.weatherLon = lonInput.text.toString()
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
}
