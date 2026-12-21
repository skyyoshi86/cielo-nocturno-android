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
        // Conformal stereographic projection from the North Celestial Pole without
        // clamping southern constellations (so Cruz del Sur, Escorpio, etc. stay true).
        val safeDec = decDeg.coerceIn(-85.0, 90.0)
        val colatRad = Math.toRadians(90.0 - safeDec)
        val r = (kotlin.math.tan(colatRad / 2.0) * 0.52).toFloat()
        val a = (-(raHours / 24.0) * (2.0 * PI)).toFloat()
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
        val localNow = Calendar.getInstance()
        val monthIdx = localNow.get(Calendar.MONTH).coerceIn(0, 11)
        val year = localNow.get(Calendar.YEAR)

        // Monthly Blue Moon: true when this cycle's full moon is the 2nd full moon in the same calendar month
        val daysToFull = (0.5 - phase) * synodic
        val prevFullCal = Calendar.getInstance().apply {
            timeInMillis = localNow.timeInMillis + ((daysToFull - synodic) * 86_400_000.0).toLong()
        }
        val currFullCal = Calendar.getInstance().apply {
            timeInMillis = localNow.timeInMillis + (daysToFull * 86_400_000.0).toLong()
        }
        val isBlueMoon = currFullCal.get(Calendar.YEAR) == year &&
            currFullCal.get(Calendar.MONTH) == monthIdx &&
            prevFullCal.get(Calendar.YEAR) == year &&
            prevFullCal.get(Calendar.MONTH) == monthIdx

        val monthlyName = if (isBlueMoon) "Luna Azul" else MONTHLY_MOON_NAMES[monthIdx]
        return MoonPhaseInfo(phase, phaseName, illum, monthlyName)
    }

    private fun c(name: String, pts: List<Pair<Double, Double>>, lines: List<Pair<Int, Int>>) =
        Constellation(name, pts.map { (ra, dec) -> raDecToPolar(ra, dec) }, lines)

    val CONSTELLATIONS: List<Constellation> = listOf(
        c("Osa Menor", listOf(2.53 to 89.26, 17.54 to 86.59, 16.77 to 82.04, 15.73 to 77.79, 14.85 to 74.16, 15.35 to 71.83, 16.29 to 75.75), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6, 6 to 3)),
        c("Osa Mayor", listOf(11.06 to 61.75, 11.03 to 56.38, 11.90 to 53.69, 12.26 to 57.03, 12.90 to 55.96, 13.40 to 54.93, 13.79 to 49.31), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0, 3 to 4, 4 to 5, 5 to 6)),
        c("Casiopea", listOf(0.15 to 59.15, 0.68 to 56.54, 0.95 to 60.72, 1.43 to 60.24, 1.91 to 63.67), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4)),
        c("Cefeo", listOf(21.31 to 62.59, 21.48 to 70.56, 22.83 to 66.20, 23.66 to 77.63, 22.18 to 58.20), listOf(0 to 1, 1 to 3, 3 to 2, 2 to 4, 4 to 0)),
        c("Dragón", listOf(17.94 to 51.49, 17.51 to 52.30, 17.15 to 65.71, 16.40 to 61.51, 14.07 to 64.38, 12.56 to 69.79, 11.52 to 69.33), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 6)),
        c("Orión", listOf(
            5.92 to 7.41, 5.42 to 6.35, // Betelgeuse, Bellatrix
            5.53 to -0.30, 5.60 to -1.20, 5.68 to -1.94, // Mintaka, Alnilam, Alnitak
            5.24 to -8.20, 5.79 to -9.67, // Rigel, Saiph
            5.58 to 9.93, 5.59 to -5.42 // Meissa (head), Sword
        ), listOf(0 to 1, 0 to 4, 1 to 2, 2 to 3, 3 to 4, 2 to 5, 4 to 6, 5 to 6, 0 to 7, 1 to 7, 3 to 8)),
        c("Tauro", listOf(
            4.60 to 16.51, 4.33 to 15.63, 4.48 to 19.18,
            5.44 to 28.61, 5.63 to 21.14, 3.79 to 24.11, 4.01 to 12.49
        ), listOf(0 to 1, 1 to 2, 2 to 3, 0 to 4, 1 to 5, 1 to 6)),
        c("Géminis", listOf(
            7.58 to 31.89, 7.76 to 28.03, // Castor, Pollux
            6.63 to 16.40, 6.38 to 22.51, // Alhena, Tejat
            7.07 to 20.57, 7.34 to 21.98, 6.73 to 25.13 // Mekbuda, Wasat, Mebsuta
        ), listOf(0 to 1, 0 to 6, 6 to 3, 1 to 5, 5 to 4, 4 to 2)),
        c("Cáncer", listOf(8.97 to 11.86, 8.74 to 18.15, 8.27 to 9.19, 8.72 to 28.76), listOf(0 to 1, 1 to 2, 1 to 3)),
        c("Leo", listOf(
            10.14 to 11.97, 10.33 to 19.84, 10.28 to 23.42, // Regulus, Algieba, Adhafera
            9.76 to 26.01, 10.12 to 16.76, // Rasalas, Eta Leonis
            11.24 to 20.52, 11.82 to 14.57, 11.24 to 15.43 // Zosma, Denebola, Chertan
        ), listOf(0 to 4, 4 to 1, 1 to 2, 2 to 3, 1 to 5, 5 to 6, 6 to 7, 7 to 0)),
        c("Virgo", listOf(13.42 to -11.16, 12.69 to -1.45, 13.04 to 10.96, 11.84 to 1.76, 13.58 to -0.60), listOf(0 to 4, 4 to 1, 1 to 2, 1 to 3)),
        c("Libra", listOf(14.85 to -16.04, 15.28 to -9.38, 15.59 to -14.79, 15.07 to -25.28), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0)),
        c("Escorpio", listOf(
            16.49 to -26.43, 16.00 to -22.62, 15.98 to -26.11, // Antares, Dschubba, Pi
            16.09 to -19.81, // Graffias
            16.84 to -34.29, 17.56 to -37.10, 17.51 to -37.29, 17.62 to -42.99 // Epsilon, Shaula, Lesath, Sargas
        ), listOf(3 to 1, 1 to 2, 1 to 0, 0 to 4, 4 to 7, 7 to 5, 5 to 6)),
        c("Sagitario", listOf(
            18.40 to -34.38, 18.46 to -29.83, 18.92 to -26.30, // Kaus Australis, Media, Nunki
            19.04 to -29.88, 18.35 to -25.42, 19.16 to -21.02, // Ascella, Kaus Borealis, Pi
            18.10 to -30.42, 18.76 to -27.03 // Nash, Phi
        ), listOf(0 to 1, 1 to 2, 2 to 3, 3 to 0, 1 to 4, 4 to 6, 6 to 0, 2 to 5, 1 to 7)),
        c("Capricornio", listOf(20.29 to -12.51, 20.35 to -14.78, 21.67 to -16.66, 21.78 to -16.13, 20.77 to -25.27), listOf(0 to 1, 1 to 4, 4 to 2, 2 to 3, 3 to 0)),
        c("Acuario", listOf(
            20.79 to -9.49,  // 0: Albali (Epsilon)
            20.88 to -8.98,  // 1: Mu Aquarii
            21.16 to -11.37, // 2: Nu Aquarii
            21.53 to -5.57,  // 3: Sadalsuud (Beta)
            22.10 to -0.32,  // 4: Sadalmelik (Alpha)
            22.36 to -1.39,  // 5: Sadachbia (Gamma)
            22.48 to -0.02,  // 6: Zeta Aquarii
            22.59 to -0.12,  // 7: Eta Aquarii
            22.42 to 1.38,   // 8: Pi Aquarii
            22.11 to -13.87, // 9: Iota Aquarii
            22.83 to -7.58,  // 10: Lambda Aquarii
            22.82 to -13.59, // 11: Tau Aquarii
            22.91 to -15.82  // 12: Skat (Delta)
        ), listOf(
            0 to 1, 1 to 3, 2 to 3,
            3 to 4, 4 to 5, 5 to 6, 6 to 7, 6 to 8,
            3 to 9, 9 to 11, 11 to 12,
            4 to 10, 10 to 11
        )),
        c("Piscis", listOf(
            2.03 to 2.76,   // 0: Alrescha (V knot)
            23.99 to 6.86,  // 1: Omega (west cord)
            23.29 to 3.28,  // 2: West circlet bottom
            23.47 to 5.63,  // 3: West circlet top-left
            23.72 to 3.92,  // 4: West circlet top-right
            23.62 to 1.78,  // 5: West circlet bottom-right
            1.52 to 15.35,  // 6: Eta Piscium (north cord)
            1.38 to 17.60,  // 7: North fish loop left
            1.72 to 16.80   // 8: North fish loop right
        ), listOf(
            0 to 1, 1 to 4, 4 to 3, 3 to 2, 2 to 5, 5 to 4,
            0 to 6, 6 to 7, 7 to 8, 8 to 6
        )),
        c("Aries", listOf(2.12 to 23.46, 1.91 to 20.81, 1.89 to 19.29), listOf(0 to 1, 1 to 2)),
        c("Cisne", listOf(20.69 to 45.28, 20.37 to 40.26, 19.51 to 27.96, 19.75 to 45.13, 20.77 to 33.97), listOf(0 to 1, 1 to 2, 3 to 1, 1 to 4)),
        c("Lira", listOf(18.62 to 38.78, 18.83 to 33.36, 18.98 to 32.69, 18.91 to 36.90), listOf(0 to 3, 3 to 2, 2 to 1, 1 to 3)),
        c("Águila", listOf(
            19.85 to 8.87, 19.77 to 10.61, 19.92 to 6.41,
            19.09 to 13.86, 20.19 to -0.82, 19.42 to 3.11
        ), listOf(1 to 0, 0 to 2, 0 to 3, 0 to 4, 0 to 5)),
        c("Pegaso", listOf(
            23.08 to 15.21, 23.06 to 28.08, 0.14 to 15.18, 0.22 to 29.09,
            21.74 to 9.88, 22.12 to 6.20 // Enif, Biham
        ), listOf(0 to 1, 1 to 3, 3 to 2, 2 to 0, 0 to 5, 5 to 4)),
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
