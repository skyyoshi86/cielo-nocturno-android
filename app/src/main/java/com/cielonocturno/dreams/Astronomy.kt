package com.cielonocturno.dreams

import android.graphics.Color
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos

data class PolarPoint(val r: Float, val a: Float)

data class Constellation(
    val name: String,
    val stars: List<PolarPoint>,
    val lines: List<Pair<Int, Int>>
)

data class PlanetRing(
    val rx: Float,
    val ry: Float,
    val tiltDeg: Float,
    val color: Int,
    val strokeWidth: Float
)

data class Planet(
    val name: String,
    val polar: PolarPoint,
    val color: Int,
    val radius: Float,
    val ring: PlanetRing? = null
)

data class MoonPhaseInfo(
    val phase: Float, // 0..1
    val phaseName: String,
    val illuminationPercent: Int,
    val monthlyName: String
)

object Astronomy {
    private val MONTHLY_MOON_NAMES = listOf(
        "Luna del Lobo", "Luna de Nieve", "Luna del Gusano", "Luna Rosa",
        "Luna de las Flores", "Luna de Fresa", "Luna del Ciervo", "Luna del Esturión",
        "Luna de la Cosecha", "Luna del Cazador", "Luna del Castor", "Luna Fría"
    )

    fun raDecToPolar(raHours: Double, decDeg: Double): PolarPoint {
        val r = ((90.0 - decDeg) / 145.0).toFloat()
        val a = ((raHours / 24.0) * (2.0 * PI)).toFloat()
        return PolarPoint(r, a)
    }

    fun getCurrentMoonPhase(): MoonPhaseInfo {
        val synodic = 29.530588853
        val ref = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2000, Calendar.JANUARY, 6, 18, 14, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val now = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        val days = (now.timeInMillis - ref.timeInMillis) / 86_400_000.0
        val phase = (((days % synodic) + synodic) % synodic / synodic).toFloat()

        val phaseName = when {
            phase < 0.03f || phase > 0.97f -> "Luna nueva"
            phase < 0.22f -> "Creciente"
            phase < 0.28f -> "Cuarto creciente"
            phase < 0.47f -> "Gibosa creciente"
            phase < 0.53f -> "Luna llena"
            phase < 0.72f -> "Gibosa menguante"
            phase < 0.78f -> "Cuarto menguante"
            else -> "Menguante"
        }
        val illum = (((1.0 - cos(phase * 2.0 * PI)) / 2.0) * 100.0).toInt().coerceIn(0, 100)
        val monthIdx = Calendar.getInstance().get(Calendar.MONTH).coerceIn(0, 11)
        return MoonPhaseInfo(phase, phaseName, illum, MONTHLY_MOON_NAMES[monthIdx])
    }

    private fun c(name: String, pts: List<Pair<Double, Double>>, lines: List<Pair<Int, Int>>) =
        Constellation(name, pts.map { (ra, dec) -> raDecToPolar(ra, dec) }, lines)

    val CONSTELLATIONS: List<Constellation> = listOf(
        c("Osa Menor", listOf(2.53 to 89.26, 17.54 to 86.59, 16.77 to 82.04, 15.73 to 77.79, 14.85 to 74.16, 15.35 to 71.83, 16.29 to 75.75), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6, 6 to 3)),
        c("Osa Mayor", listOf(11.06 to 61.75, 11.03 to 56.38, 11.90 to 53.69, 12.26 to 57.03, 12.90 to 55.96, 13.40 to 54.93, 13.79 to 49.31), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0, 3 to 4, 4 to 5, 5 to 6)),
        c("Casiopea", listOf(0.15 to 59.15, 0.68 to 56.54, 0.95 to 60.72, 1.43 to 60.24, 1.91 to 63.67), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4)),
        c("Cefeo", listOf(21.31 to 62.59, 21.48 to 70.56, 22.83 to 66.20, 23.66 to 77.63, 22.18 to 58.20), listOf(0 to 1, 1 to 3, 3 to 2, 2 to 4, 4 to 0)),
        c("Dragón", listOf(17.94 to 51.49, 17.51 to 52.30, 17.15 to 65.71, 16.40 to 61.51, 14.07 to 64.38, 12.56 to 69.79, 11.52 to 69.33), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6)),
        c("Orión", listOf(5.92 to 7.41, 5.42 to 6.35, 5.53 to -0.30, 5.60 to -1.20, 5.68 to -1.94, 5.24 to -8.20, 5.79 to -9.67), listOf(0 to 1, 0 to 4, 1 to 2, 2 to 3, 3 to 4, 2 to 5, 4 to 6, 5 to 6)),
        c("Tauro", listOf(4.60 to 16.51, 4.33 to 15.63, 4.48 to 19.18, 5.44 to 28.61, 5.63 to 21.14, 3.79 to 24.11), listOf(0 to 1, 1 to 2, 2 to 3, 0 to 4, 1 to 5)),
        c("Géminis", listOf(7.58 to 31.89, 7.76 to 28.03, 6.63 to 16.40, 6.38 to 22.51, 7.07 to 20.57), listOf(0 to 1, 0 to 3, 1 to 4, 4 to 2)),
        c("Cáncer", listOf(8.97 to 11.86, 8.74 to 18.15, 8.27 to 9.19, 8.72 to 28.76), listOf(0 to 1, 1 to 2, 1 to 3)),
        c("Leo", listOf(10.14 to 11.97, 10.33 to 19.84, 10.12 to 23.42, 11.24 to 20.52, 11.82 to 14.57, 11.24 to 15.43), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 0)),
        c("Virgo", listOf(13.42 to -11.16, 12.69 to -1.45, 13.04 to 10.96, 11.84 to 1.76, 13.58 to -0.60), listOf(0 to 4, 4 to 1, 1 to 2, 1 to 3)),
        c("Libra", listOf(14.85 to -16.04, 15.28 to -9.38, 15.59 to -14.79, 15.07 to -25.28), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0)),
        c("Escorpio", listOf(16.49 to -26.43, 16.00 to -22.62, 15.98 to -26.11, 16.84 to -34.29, 17.56 to -37.10, 17.62 to -42.99), listOf(1 to 2, 1 to 0, 0 to 3, 3 to 4, 4 to 5)),
        c("Sagitario", listOf(18.40 to -34.38, 18.46 to -29.83, 18.92 to -26.30, 19.04 to -29.88, 18.35 to -25.42, 19.16 to -21.02), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0, 1 to 4, 2 to 5)),
        c("Capricornio", listOf(20.29 to -12.51, 20.35 to -14.78, 21.67 to -16.66, 21.78 to -16.13, 20.77 to -25.27), listOf(0 to 1, 1 to 4, 4 to 2, 2 to 3, 3 to 0)),
        c("Acuario", listOf(22.10 to -0.32, 21.53 to -5.57, 22.36 to -1.39, 22.88 to -15.82, 23.16 to -21.17), listOf(1 to 0, 0 to 2, 2 to 3, 3 to 4)),
        c("Piscis", listOf(2.03 to 2.76, 23.99 to 6.86, 23.29 to 3.28, 1.52 to 15.35), listOf(2 to 1, 1 to 0, 0 to 3)),
        c("Aries", listOf(2.12 to 23.46, 1.91 to 20.81, 1.89 to 19.29), listOf(0 to 1, 1 to 2)),
        c("Cisne", listOf(20.69 to 45.28, 20.37 to 40.26, 19.51 to 27.96, 19.75 to 45.13, 20.77 to 33.97), listOf(0 to 1, 1 to 2, 3 to 1, 1 to 4)),
        c("Lira", listOf(18.62 to 38.78, 18.83 to 33.36, 18.98 to 32.69, 18.91 to 36.90), listOf(0 to 3, 3 to 2, 2 to 1, 1 to 3)),
        c("Águila", listOf(19.85 to 8.87, 19.77 to 10.61, 19.92 to 6.41, 19.09 to 13.86), listOf(1 to 0, 0 to 2, 0 to 3)),
        c("Pegaso", listOf(23.08 to 15.21, 23.06 to 28.08, 0.14 to 15.18, 0.22 to 29.09), listOf(0 to 1, 1 to 3, 3 to 2, 2 to 0)),
        c("Andrómeda", listOf(0.22 to 29.09, 0.65 to 30.86, 1.16 to 35.62, 2.06 to 42.33), listOf(0 to 1, 1 to 2, 2 to 3)),
        c("Perseo", listOf(3.41 to 49.86, 3.14 to 40.96, 3.96 to 40.01, 3.90 to 31.88), listOf(0 to 1, 1 to 2, 2 to 3)),
        c("Auriga", listOf(5.28 to 46.00, 5.99 to 44.95, 5.99 to 37.21, 5.44 to 28.61, 4.95 to 33.17), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 0)),
        c("Can Mayor", listOf(6.75 to -16.72, 6.38 to -17.96, 7.14 to -26.39, 7.40 to -29.30, 6.98 to -28.97), listOf(0 to 1, 0 to 2, 2 to 3, 2 to 4)),
        c("Can Menor", listOf(7.66 to 5.23, 7.45 to 8.29), listOf(0 to 1)),
        c("Boyero", listOf(14.26 to 19.18, 14.75 to 27.07, 15.03 to 40.39, 14.53 to 38.31, 14.68 to 13.73), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0, 0 to 4)),
        c("Corona Boreal", listOf(15.58 to 26.71, 15.46 to 29.11, 15.71 to 26.30, 15.83 to 26.88), listOf(1 to 0, 0 to 2, 2 to 3)),
        c("Hércules", listOf(17.24 to 14.39, 16.69 to 31.60, 16.71 to 38.92, 17.01 to 30.93, 17.25 to 36.81), listOf(0 to 1, 1 to 3, 3 to 4, 4 to 2, 2 to 1)),
        c("Cruz del Sur", listOf(12.44 to -63.10, 12.52 to -57.11, 12.80 to -59.69, 12.25 to -58.75), listOf(0 to 1, 2 to 3))
    )

    val PLANETS: List<Planet> = listOf(
        Planet("Mercurio", raDecToPolar(16.9, -21.5), Color.parseColor("#CBD5E1"), 1.8f),
        Planet("Venus", raDecToPolar(14.8, -15.2), Color.parseColor("#FEF9C3"), 3.1f),
        Planet("Marte", raDecToPolar(8.6, 19.8), Color.parseColor("#F87171"), 2.5f),
        Planet("Júpiter", raDecToPolar(4.5, 21.1), Color.parseColor("#FDE68A"), 3.6f),
        Planet(
            "Saturno", raDecToPolar(23.4, -6.2), Color.parseColor("#FCD34D"), 3.0f,
            PlanetRing(7.0f, 2.2f, -20f, Color.argb(185, 253, 230, 138), 1.6f)
        ),
        Planet(
            "Urano", raDecToPolar(3.6, 19.0), Color.parseColor("#67E8F9"), 2.4f,
            PlanetRing(5.2f, 1.3f, 72f, Color.argb(145, 165, 243, 252), 1.0f)
        ),
        Planet(
            "Neptuno", raDecToPolar(23.9, -1.6), Color.parseColor("#60A5FA"), 2.3f,
            PlanetRing(4.6f, 1.1f, -28f, Color.argb(95, 147, 197, 253), 0.9f)
        ),
        Planet("Plutón", raDecToPolar(20.1, -23.1), Color.parseColor("#D6D3D1"), 1.3f)
    )
}
