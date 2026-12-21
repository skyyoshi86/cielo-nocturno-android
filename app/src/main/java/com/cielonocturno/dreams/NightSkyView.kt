package com.cielonocturno.dreams

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.BatteryManager
import android.view.View
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

class NightSkyView(
    context: Context,
    private val prefs: NightSkyPreferences
) : View(context) {

    private var running = false
    private var rotation = 0f
    private var t = 0f
    private var weatherText = "Clima --"
    private var moonInfo = Astronomy.getCurrentMoonPhase()
    private var lastMoonCheckMs = 0L

    private val density = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-thin", Typeface.NORMAL)
    }
    private val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 13f * density
    }
    private val hillPath = Path()
    private val moonClipPath = Path()
    private val ovalRect = RectF()

    private data class BgStar(
        val angle: Float,
        val radius: Float,
        val size: Float,
        val color: Int,
        val twinkleSpeed: Float,
        val twinkleOffset: Float,
        val baseAlpha: Float
    )

    private data class Satellite(var x: Float, var y: Float, val vx: Float, val vy: Float, var flareTimer: Float)
    private data class StarlinkTrain(var x: Float, var y: Float, val vx: Float, val vy: Float, val count: Int = 12)
    private data class Plane(var x: Float, var y: Float, val vx: Float, val vy: Float, var blink: Float)
    private data class Drone(var x: Float, var y: Float, val vx: Float, val baseY: Float, var phase: Float)
    private data class TrailPt(val x: Float, val y: Float, var age: Int, val baseHue: Float)
    private data class Meteor(
        var x: Float, var y: Float, val vx: Float, val vy: Float,
        var life: Int, val maxLife: Int, val type: String,
        val trail: MutableList<TrailPt> = mutableListOf()
    )
    private data class Spark(var x: Float, var y: Float, val vx: Float, var vy: Float, var life: Int, val maxLife: Int, val color: Int, val size: Float)
    private data class Cow(val rx: Float, var dir: Float, var state: String = "grazing", var waitTimer: Int = 0, var walkX: Float = 0f)
    private data class Tree(val rx: Float, val kind: String, val h: Float)
    private data class Ufo(
        var phase: String, var x: Float, var y: Float,
        val targetX: Float, val hoverY: Float, val targetY: Float,
        val cowIdx: Int, var cowOffsetY: Float = 0f, var beamAlpha: Float = 0f, var timer: Int = 0
    )

    private val starColors = listOf(
        Color.WHITE, Color.parseColor("#DBEAFE"), Color.parseColor("#FEF3C7"),
        Color.parseColor("#BFDBFE"), Color.parseColor("#FDE68A"), Color.parseColor("#E2E8F0")
    )
    private val rainbowColors = listOf(
        Color.parseColor("#FF2E63"), Color.parseColor("#FF8C42"), Color.parseColor("#FFD166"),
        Color.parseColor("#06D6A0"), Color.parseColor("#118AB2"), Color.parseColor("#8338EC"),
        Color.parseColor("#FF5EA8")
    )

    private val bgStars = List(340) {
        BgStar(
            angle = Random.nextFloat() * (2f * PI.toFloat()),
            radius = 0.02f + Random.nextFloat().pow(0.78f) * 1.25f,
            size = if (Random.nextFloat() < 0.06f) 1.5f + Random.nextFloat() * 0.9f else 0.45f + Random.nextFloat() * 0.85f,
            color = starColors.random(),
            twinkleSpeed = 0.5f + Random.nextFloat() * 2.1f,
            twinkleOffset = Random.nextFloat() * (2f * PI.toFloat()),
            baseAlpha = 0.14f + Random.nextFloat() * 0.38f
        )
    }

    private val trees = listOf(
        Tree(0.05f, "pine", 42f), Tree(0.09f, "pine", 32f), Tree(0.14f, "round", 28f),
        Tree(0.44f, "pine", 38f), Tree(0.49f, "pine", 46f), Tree(0.54f, "round", 30f),
        Tree(0.58f, "pine", 28f), Tree(0.87f, "round", 32f), Tree(0.92f, "pine", 40f),
        Tree(0.96f, "pine", 30f)
    )

    private val cows = mutableListOf(
        Cow(0.22f, 1f), Cow(0.34f, -1f), Cow(0.68f, 1f), Cow(0.80f, -1f)
    )

    private val moonPolar = PolarPoint(0.44f, 5.5f)
    private val satellites = mutableListOf<Satellite>()
    private val starlinkTrains = mutableListOf<StarlinkTrain>()
    private val planes = mutableListOf<Plane>()
    private val drones = mutableListOf<Drone>()
    private val meteors = mutableListOf<Meteor>()
    private val sparks = mutableListOf<Spark>()
    private var ufo: Ufo? = null

    fun setWeatherText(text: String) {
        weatherText = text
    }

    fun startAnimation() {
        if (running) return
        running = true
        postInvalidateOnAnimation()
    }

    fun stopAnimation() {
        running = false
    }

    private fun getHillY(x: Float, h: Float): Float {
        val base = h - 42f * density
        return base + sin(x * 0.0085f / density + 0.5f) * 12f * density +
            sin(x * 0.021f / density + 2.1f) * 5f * density
    }

    private fun spawnSatellite(w: Float, h: Float) {
        val fromLeft = Random.nextBoolean()
        satellites.add(
            Satellite(
                x = if (fromLeft) -20f * density else w + 20f * density,
                y = (25f + Random.nextFloat() * 0.5f * h),
                vx = (if (fromLeft) 1f else -1f) * (0.45f + Random.nextFloat() * 0.35f) * density,
                vy = (Random.nextFloat() - 0.5f) * 0.2f * density,
                flareTimer = Random.nextFloat() * 6f + 2f
            )
        )
    }

    private fun spawnStarlink(w: Float, h: Float) {
        val fromLeft = Random.nextBoolean()
        starlinkTrains.add(
            StarlinkTrain(
                x = if (fromLeft) -30f * density else w + 30f * density,
                y = 40f * density + Random.nextFloat() * h * 0.4f,
                vx = (if (fromLeft) 1f else -1f) * 1.15f * density,
                vy = (Random.nextFloat() - 0.5f) * 0.28f * density
            )
        )
    }

    private fun spawnPlane(w: Float, h: Float) {
        val fromLeft = Random.nextBoolean()
        planes.add(
            Plane(
                x = if (fromLeft) -30f * density else w + 30f * density,
                y = 55f * density + Random.nextFloat() * h * 0.48f,
                vx = (if (fromLeft) 1f else -1f) * (0.7f + Random.nextFloat() * 0.4f) * density,
                vy = (Random.nextFloat() - 0.5f) * 0.14f * density,
                blink = 0f
            )
        )
    }

    private fun spawnDrone(w: Float, h: Float) {
        val fromLeft = Random.nextBoolean()
        val baseY = h * (0.48f + Random.nextFloat() * 0.26f)
        drones.add(
            Drone(
                x = if (fromLeft) -25f * density else w + 25f * density,
                y = baseY,
                vx = (if (fromLeft) 1f else -1f) * (1.2f + Random.nextFloat() * 0.7f) * density,
                baseY = baseY,
                phase = Random.nextFloat() * 10f
            )
        )
    }

    private fun spawnMeteor(w: Float, h: Float) {
        val type = when {
            Random.nextFloat() < 0.08f -> "rainbow"
            Random.nextFloat() < 0.35f -> "bolide"
            Random.nextFloat() < 0.5f -> "fast"
            else -> "shower"
        }
        if (type == "rainbow") {
            val fromLeft = Random.nextFloat() < 0.65f
            meteors.add(
                Meteor(
                    x = if (fromLeft) -30f * density else w + 30f * density,
                    y = 28f * density + Random.nextFloat() * h * 0.22f,
                    vx = (if (fromLeft) 1f else -1f) * 3.1f * density,
                    vy = (0.75f + Random.nextFloat() * 0.5f) * density,
                    life = 0,
                    maxLife = (w / (2.2f * density)).toInt() + 100,
                    type = "rainbow"
                )
            )
            return
        }
        val angle = (PI * 0.18 + Random.nextFloat() * 0.42).toFloat()
        val fromLeft = Random.nextFloat() < 0.65f
        val spd = (if (type == "fast") 9.5f else if (type == "bolide") 6.2f else 4.6f) * density
        meteors.add(
            Meteor(
                x = if (fromLeft) Random.nextFloat() * w * 0.7f else w * (0.3f + Random.nextFloat() * 0.7f),
                y = 8f * density + Random.nextFloat() * h * 0.35f,
                vx = (if (fromLeft) 1f else -1f) * cos(angle) * spd,
                vy = sin(angle) * spd,
                life = 0,
                maxLife = if (type == "bolide") 58 else if (type == "fast") 28 else 42,
                type = type
            )
        )
    }

    private fun spawnUfo(w: Float, h: Float) {
        if (ufo != null) return
        val available = cows.indices.filter { cows[it].state == "grazing" }
        if (available.isEmpty()) return
        val idx = available.random()
        val tx = w * cows[idx].rx
        val ty = getHillY(tx, h) - 5f * density
        ufo = Ufo(
            phase = "enter",
            x = -90f * density,
            y = 85f * density,
            targetX = tx,
            hoverY = max(90f * density, ty - 135f * density),
            targetY = ty,
            cowIdx = idx
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val nowMs = System.currentTimeMillis()
        if (nowMs - lastMoonCheckMs > 300_000L) {
            moonInfo = Astronomy.getCurrentMoonPhase()
            lastMoonCheckMs = nowMs
        }

        t += 0.016f
        rotation += 0.00014f * prefs.rotationSpeed

        // Very dark OLED night sky background
        paint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(Color.BLACK, Color.parseColor("#01030A"), Color.parseColor("#040814")),
            floatArrayOf(0f, 0.75f, 1f),
            Shader.TileMode.CLAMP
        )
        paint.style = Paint.Style.FILL
        canvas.drawRect(0f, 0f, w, h, paint)
        paint.shader = null

        val poleX = w * 0.48f
        val poleY = h * 0.25f
        val maxR = max(w, h) * 0.62f

        // Background stars
        for (s in bgStars) {
            val a = s.angle + rotation
            val x = poleX + cos(a) * s.radius * maxR
            val y = poleY + sin(a) * s.radius * maxR
            if (x < -10f || x > w + 10f || y < -10f || y > h - 20f * density) continue
            val tw = 0.72f + 0.28f * sin(t * s.twinkleSpeed + s.twinkleOffset)
            paint.color = s.color
            paint.alpha = (s.baseAlpha * tw * 255f).toInt().coerceIn(0, 255)
            canvas.drawCircle(x, y, s.size * density, paint)
        }
        paint.alpha = 255

        // Constellations (independent toggles)
        val showC = prefs.showConstellations
        val showL = prefs.showConstellationLines
        val showN = prefs.showConstellationNames
        if (showC || showL || showN) {
            textPaint.textSize = 11f * density
            for (c in Astronomy.CONSTELLATIONS) {
                val pts = c.stars.map { st ->
                    Pair(
                        poleX + cos(st.a + rotation) * st.r * maxR,
                        poleY + sin(st.a + rotation) * st.r * maxR
                    )
                }
                if (pts.all { it.first < -30f || it.first > w + 30f || it.second < -30f || it.second > h }) continue
                if (showL) {
                    paint.color = Color.argb(32, 148, 163, 184)
                    paint.strokeWidth = 0.8f * density
                    for ((i, j) in c.lines) {
                        canvas.drawLine(pts[i].first, pts[i].second, pts[j].first, pts[j].second, paint)
                    }
                }
                if (showC) {
                    paint.color = Color.argb(105, 224, 242, 254)
                    for (p in pts) {
                        canvas.drawCircle(p.first, p.second, 1.3f * density, paint)
                    }
                }
                if (showN) {
                    textPaint.color = Color.argb(65, 148, 163, 184)
                    canvas.drawText(c.name, pts[0].first + 5f * density, pts[0].second - 5f * density, textPaint)
                }
            }
        }

        // 8 Planets (incl. Pluto, rings on Saturn, Uranus, Neptune)
        if (prefs.showPlanets) {
            textPaint.textSize = 11f * density
            for (p in Astronomy.PLANETS) {
                val a = p.polar.a + rotation
                val x = poleX + cos(a) * p.polar.r * maxR
                val y = poleY + sin(a) * p.polar.r * maxR
                if (x < -20f || x > w + 20f || y < -20f || y > h - 25f * density) continue
                p.ring?.let { ring ->
                    canvas.save()
                    canvas.translate(x, y)
                    canvas.rotate(ring.tiltDeg)
                    paint.style = Paint.Style.STROKE
                    paint.color = ring.color
                    paint.strokeWidth = ring.strokeWidth * density
                    ovalRect.set(-ring.rx * density, -ring.ry * density, ring.rx * density, ring.ry * density)
                    canvas.drawOval(ovalRect, paint)
                    paint.style = Paint.Style.FILL
                    canvas.restore()
                }
                paint.color = p.color
                canvas.drawCircle(x, y, p.radius * density, paint)
                textPaint.color = Color.argb(150, 203, 213, 225)
                val offset = if (p.ring != null) 9f else 5f
                canvas.drawText(p.name, x + offset * density, y + 4f * density, textPaint)
            }
        }

        // Moon rotating with Earth
        val moonA = moonPolar.a + rotation
        val moonX = poleX + cos(moonA) * moonPolar.r * maxR
        val moonY = poleY + sin(moonA) * moonPolar.r * maxR
        if (moonX > -40f * density && moonX < w + 40f * density && moonY > -40f * density && moonY < h - 10f * density) {
            drawMoon(canvas, moonX, moonY, 22f * density, moonInfo.phase)
        }

        // Ambient spawns
        if (Random.nextFloat() < 0.002f && satellites.size < 2) spawnSatellite(w, h)
        if (Random.nextFloat() < 0.00025f && starlinkTrains.isEmpty()) spawnStarlink(w, h)
        if (Random.nextFloat() < 0.0015f && planes.size < 2) spawnPlane(w, h)
        if (Random.nextFloat() < 0.0005f && drones.isEmpty()) spawnDrone(w, h)
        if (Random.nextFloat() < 0.0065f) spawnMeteor(w, h)
        if (Random.nextFloat() < 0.0002f) spawnUfo(w, h)

        // Satellites
        satellites.removeAll { sat ->
            sat.x += sat.vx; sat.y += sat.vy; sat.flareTimer -= 0.016f
            val flare = if (abs(sat.flareTimer) < 0.3f) 1.8f else 1f
            paint.color = if (flare > 1f) Color.WHITE else Color.argb(185, 226, 232, 240)
            canvas.drawCircle(sat.x, sat.y, 1.2f * flare * density, paint)
            sat.x < -40f * density || sat.x > w + 40f * density
        }

        // Starlink trains
        starlinkTrains.removeAll { tr ->
            tr.x += tr.vx; tr.y += tr.vy
            val len = max(1f, hypot(tr.vx, tr.vy))
            val ux = tr.vx / len; val uy = tr.vy / len
            paint.color = Color.argb(220, 224, 242, 254)
            for (i in 0 until tr.count) {
                val off = -i * 18f * density
                canvas.drawCircle(tr.x + ux * off, tr.y + uy * off, 1.2f * density, paint)
            }
            tr.x < -300f * density || tr.x > w + 300f * density
        }

        // Airplanes
        planes.removeAll { p ->
            p.x += p.vx; p.y += p.vy; p.blink += 0.016f
            paint.color = Color.argb(20, 226, 232, 240)
            paint.strokeWidth = 1f * density
            canvas.drawLine(p.x, p.y, p.x - p.vx * 24f, p.y - p.vy * 24f, paint)
            paint.color = Color.parseColor(if (p.vx > 0f) "#22C55E" else "#EF4444")
            canvas.drawCircle(p.x, p.y, 1.4f * density, paint)
            if (sin(p.blink * 6f) > 0.84f) {
                paint.color = Color.WHITE
                canvas.drawCircle(p.x - (if (p.vx > 0f) 4f else -4f) * density, p.y, 2f * density, paint)
            }
            p.x < -50f * density || p.x > w + 50f * density
        }

        // Drones
        drones.removeAll { dr ->
            dr.phase += 0.05f; dr.x += dr.vx; dr.y = dr.baseY + sin(dr.phase * 1.4f) * 6f * density
            paint.color = Color.parseColor("#1E293B")
            canvas.drawRect(dr.x - 5f * density, dr.y - 1.5f * density, dr.x + 5f * density, dr.y + 1.5f * density, paint)
            paint.color = Color.parseColor(if (sin(dr.phase * 7f) > 0f) "#EF4444" else "#7F1D1D")
            canvas.drawCircle(dr.x - 5f * density, dr.y, 1.5f * density, paint)
            paint.color = Color.parseColor(if (sin(dr.phase * 7f + PI.toFloat()) > 0f) "#22C55E" else "#14532D")
            canvas.drawCircle(dr.x + 5f * density, dr.y, 1.5f * density, paint)
            dr.x < -40f * density || dr.x > w + 40f * density
        }

        // Shooting stars (incl. rainbow with backward-cycling wake!)
        meteors.removeAll { m ->
            m.x += m.vx; m.y += m.vy; m.life++
            if (m.type == "rainbow") {
                m.trail.add(TrailPt(m.x, m.y, 0, (m.life * 6f) % 360f))
                paint.strokeCap = Paint.Cap.ROUND
                for (i in 1 until m.trail.size) {
                    val p0 = m.trail[i - 1]; val p1 = m.trail[i]
                    val alpha = max(0f, 1f - p1.age / 46f)
                    if (alpha <= 0f) continue
                    val hue = ((p1.baseHue - p1.age * 2.4f) % 360f + 360f) % 360f
                    paint.color = Color.HSVToColor((alpha * 230f).toInt(), floatArrayOf(hue, 0.92f, 0.95f))
                    paint.strokeWidth = max(0.8f, alpha * 5.0f) * density
                    canvas.drawLine(p0.x, p0.y, p1.x, p1.y, paint)
                }
                m.trail.forEach { it.age++ }
                m.trail.removeAll { it.age >= 46 }

                paint.shader = RadialGradient(
                    m.x, m.y, 11f * density,
                    intArrayOf(Color.WHITE, Color.argb(215, 255, 224, 130), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP
                )
                canvas.drawCircle(m.x, m.y, 11f * density, paint)
                paint.shader = null

                repeat(3) {
                    sparks.add(
                        Spark(
                            m.x, m.y,
                            -m.vx * (0.15f + Random.nextFloat() * 0.25f) + (Random.nextFloat() - 0.5f) * 1.8f * density,
                            -m.vy * (0.15f + Random.nextFloat() * 0.25f) + (Random.nextFloat() - 0.5f) * 1.8f * density + 0.3f * density,
                            0, 24 + Random.nextInt(24), rainbowColors.random(), (1f + Random.nextFloat() * 1.4f) * density
                        )
                    )
                }
                val offScreen = m.x < -180f * density || m.x > w + 180f * density || m.y > h
                offScreen && m.trail.isEmpty()
            } else {
                val alpha = max(0f, 1f - m.life.toFloat() / m.maxLife)
                val tailLen = if (m.type == "bolide") 14f else 8f
                paint.shader = LinearGradient(
                    m.x, m.y, m.x - m.vx * tailLen, m.y - m.vy * tailLen,
                    if (m.type == "bolide") Color.argb((alpha * 255).toInt(), 255, 251, 235)
                    else Color.argb((alpha * 255).toInt(), 255, 255, 255),
                    Color.TRANSPARENT, Shader.TileMode.CLAMP
                )
                paint.strokeWidth = (if (m.type == "bolide") 2.6f else 1.3f) * density
                canvas.drawLine(m.x, m.y, m.x - m.vx * tailLen, m.y - m.vy * tailLen, paint)
                paint.shader = null
                m.life >= m.maxLife
            }
        }

        // Rainbow sparks
        sparks.removeAll { sp ->
            sp.x += sp.vx; sp.y += sp.vy; sp.vy += 0.03f * density; sp.life++
            val a = max(0f, 1f - sp.life.toFloat() / sp.maxLife)
            paint.color = sp.color
            paint.alpha = (a * 255f).toInt()
            canvas.drawCircle(sp.x, sp.y, sp.size, paint)
            sp.life >= sp.maxLife
        }
        paint.alpha = 255

        // Slow black-oval UFO abduction sequence
        ufo?.let { u ->
            when (u.phase) {
                "enter" -> {
                    u.x += (u.targetX - u.x) * 0.012f
                    u.y += (u.hoverY - u.y) * 0.012f
                    if (abs(u.x - u.targetX) < 2f * density) { u.phase = "beam"; u.timer = 0 }
                }
                "beam" -> {
                    u.beamAlpha = (u.beamAlpha + 0.012f).coerceAtMost(0.45f)
                    if (++u.timer > 55) u.phase = "lift"
                }
                "lift" -> {
                    u.cowOffsetY -= 0.45f * density
                    if (u.targetY + u.cowOffsetY < u.y + 12f * density) {
                        u.phase = "depart"
                        val c = cows[u.cowIdx]
                        c.state = "waiting"
                        c.waitTimer = 240 + Random.nextInt(600)
                    }
                }
                "depart" -> {
                    u.beamAlpha = (u.beamAlpha - 0.02f).coerceAtLeast(0f)
                    u.x += 1.6f * density; u.y -= 0.35f * density
                    if (u.x > w + 100f * density) ufo = null
                }
            }
            ufo?.let { active ->
                if (active.beamAlpha > 0.01f) {
                    val beam = Path().apply {
                        moveTo(active.x - 10f * density, active.y + 6f * density)
                        lineTo(active.x + 10f * density, active.y + 6f * density)
                        lineTo(active.x + 32f * density, active.targetY + 10f * density)
                        lineTo(active.x - 32f * density, active.targetY + 10f * density)
                        close()
                    }
                    paint.shader = LinearGradient(
                        active.x, active.y + 6f * density, active.x, active.targetY + 12f * density,
                        Color.argb((active.beamAlpha * 255).toInt(), 110, 231, 183),
                        Color.argb(10, 110, 231, 183), Shader.TileMode.CLAMP
                    )
                    canvas.drawPath(beam, paint)
                    paint.shader = null
                }
                canvas.save()
                canvas.translate(active.x, active.y)
                ovalRect.set(-26f * density, -8f * density, 26f * density, 8f * density)
                paint.style = Paint.Style.FILL
                paint.color = Color.BLACK
                canvas.drawOval(ovalRect, paint)
                paint.style = Paint.Style.STROKE
                paint.color = Color.argb(64, 148, 163, 184)
                paint.strokeWidth = 0.8f * density
                canvas.drawOval(ovalRect, paint)
                paint.style = Paint.Style.FILL
                val numLights = 10
                for (i in 0 until numLights) {
                    val ang = (i.toFloat() / numLights) * (2f * PI.toFloat()) + t * 1.4f
                    if (sin(ang) < -0.25f) continue
                    val lx = cos(ang) * 21f * density
                    val ly = sin(ang) * 5.2f * density
                    paint.color = if (i % 2 == 0) {
                        Color.parseColor(if (sin(t * 7f + i) > 0f) "#6EE7B7" else "#A7F3D0")
                    } else {
                        Color.parseColor(if (sin(t * 7f + i) > 0f) "#FDE68A" else "#FEF3C7")
                    }
                    canvas.drawCircle(lx, ly, 1.35f * density, paint)
                }
                canvas.restore()
            }
        }

        // Soft aurora borealis along the low horizon to silhouette trees & cows
        drawAurora(canvas, w, h)

        // Ground hill silhouette
        hillPath.reset()
        hillPath.moveTo(0f, h)
        var x = 0f
        while (x <= w + 8f * density) {
            hillPath.lineTo(x, getHillY(x, h))
            x += 8f * density
        }
        hillPath.lineTo(w, h)
        hillPath.close()
        paint.color = Color.BLACK
        canvas.drawPath(hillPath, paint)

        // Trees silhouette
        for (tr in trees) {
            val tx = w * tr.rx
            drawTree(canvas, tx, getHillY(tx, h), tr.kind, tr.h * density)
        }

        // Cows (grazing, lifted, waiting, walking back in)
        cows.forEachIndexed { idx, cow ->
            val targetX = w * cow.rx
            when (cow.state) {
                "waiting" -> {
                    cow.waitTimer--
                    if (cow.waitTimer <= 0) {
                        cow.state = "walkingIn"
                        val fromLeft = cow.rx < 0.5f
                        cow.walkX = if (fromLeft) -25f * density else w + 25f * density
                        cow.dir = if (fromLeft) 1f else -1f
                    }
                }
                "walkingIn" -> {
                    cow.walkX += cow.dir * 0.45f * density
                    drawCow(canvas, cow.walkX, getHillY(cow.walkX, h), cow.dir, 1f, true)
                    if ((cow.dir == 1f && cow.walkX >= targetX) || (cow.dir == -1f && cow.walkX <= targetX)) {
                        cow.state = "grazing"
                    }
                }
                else -> {
                    var cy = getHillY(targetX, h)
                    var scale = 1f
                    val active = ufo
                    if (active != null && active.cowIdx == idx && active.phase != "depart") {
                        cy += active.cowOffsetY
                        scale = max(0.55f, 1f + active.cowOffsetY / (190f * density))
                    }
                    drawCow(canvas, targetX, cy, cow.dir, scale, false)
                }
            }
        }

        // Giant Nightstand Clock (shifts height every minute to prevent OLED burn-in)
        val clockAlpha = (prefs.clockBrightnessPercent * 2.55f).toInt().coerceIn(50, 255)
        val nowCal = Calendar.getInstance()
        val minute = nowCal.get(Calendar.MINUTE)
        val heightFrac = 0.28f + ((minute * 37) % 100) / 100f * 0.34f
        val centerY = h * heightFrac

        val pattern = if (prefs.use24HourClock) "HH:mm" else "h:mm"
        val timeStr = SimpleDateFormat(pattern, Locale.getDefault()).format(nowCal.time)
        clockPaint.textSize = (minOf(w, h) * 0.24f).coerceIn(52f * density, 128f * density)
        clockPaint.color = Color.argb(clockAlpha, 226, 232, 240)
        clockPaint.setShadowLayer(18f * density, 0f, 0f, Color.BLACK)
        canvas.drawText(timeStr, w / 2f, centerY, clockPaint)

        metaPaint.color = Color.argb((clockAlpha * 0.85f).toInt().coerceIn(40, 220), 148, 163, 184)
        val metaLine = "$weatherText  ·  ${moonInfo.monthlyName}  ·  ${moonInfo.phaseName} (${moonInfo.illuminationPercent}%)"
        canvas.drawText(metaLine, w / 2f, centerY + 26f * density, metaPaint)

        // Battery indicator on a slowly drifting black silhouette hot air balloon
        drawBatteryBalloon(canvas, w, h, clockAlpha)

        if (running) {
            postInvalidateOnAnimation()
        }
    }

    private fun drawMoon(canvas: Canvas, mx: Float, my: Float, r: Float, phase: Float) {
        canvas.save()
        paint.shader = RadialGradient(
            mx, my, r * 3.1f,
            intArrayOf(Color.argb(46, 203, 213, 225), Color.TRANSPARENT),
            floatArrayOf(0.25f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawCircle(mx, my, r * 3.1f, paint)
        paint.shader = null

        moonClipPath.reset()
        moonClipPath.addCircle(mx, my, r, Path.Direction.CW)
        canvas.clipPath(moonClipPath)

        paint.color = Color.parseColor("#030712")
        canvas.drawRect(mx - r, my - r, mx + r, my + r, paint)

        val cosP = cos(phase * 2.0 * PI).toFloat()
        val waxing = phase <= 0.5f
        paint.color = Color.parseColor("#E2E8F0")
        ovalRect.set(mx - r, my - r, mx + r, my + r)
        canvas.drawArc(ovalRect, if (waxing) -90f else 90f, 180f, true, paint)

        if (abs(cosP) > 0.001f) {
            paint.color = if (phase < 0.25f || phase > 0.75f) Color.parseColor("#030712") else Color.parseColor("#E2E8F0")
            val rx = r * abs(cosP)
            ovalRect.set(mx - rx, my - r, mx + rx, my + r)
            canvas.drawOval(ovalRect, paint)
        }

        paint.color = Color.argb(56, 71, 85, 105)
        canvas.drawCircle(mx - 0.3f * r, my - 0.2f * r, 0.2f * r, paint)
        canvas.drawCircle(mx + 0.25f * r, my + 0.18f * r, 0.16f * r, paint)
        canvas.drawCircle(mx - 0.1f * r, my + 0.35f * r, 0.14f * r, paint)
        canvas.drawCircle(mx + 0.15f * r, my - 0.32f * r, 0.12f * r, paint)
        canvas.restore()
    }

    private fun drawTree(canvas: Canvas, x: Float, y: Float, kind: String, h: Float) {
        canvas.save()
        canvas.translate(x, y)
        paint.color = Color.BLACK
        if (kind == "pine") {
            canvas.drawRect(-1.5f * density, -h * 0.25f, 1.5f * density, 4f * density, paint)
            val p1 = Path().apply { moveTo(0f, -h); lineTo(-h * 0.24f, -h * 0.45f); lineTo(h * 0.24f, -h * 0.45f); close() }
            val p2 = Path().apply { moveTo(0f, -h * 0.72f); lineTo(-h * 0.32f, -h * 0.15f); lineTo(h * 0.32f, -h * 0.15f); close() }
            canvas.drawPath(p1, paint)
            canvas.drawPath(p2, paint)
        } else {
            canvas.drawRect(-2f * density, -h * 0.55f, 2f * density, 4f * density, paint)
            canvas.drawCircle(0f, -h * 0.72f, h * 0.34f, paint)
            canvas.drawCircle(-h * 0.18f, -h * 0.58f, h * 0.22f, paint)
            canvas.drawCircle(h * 0.18f, -h * 0.58f, h * 0.22f, paint)
        }
        canvas.restore()
    }

    private fun drawAurora(canvas: Canvas, w: Float, h: Float) {
        val base = h - 38f * density
        val maskTop = base - 76f * density
        val maskPath = Path().apply {
            moveTo(0f, h)
            var x = 0f
            while (x <= w + 12f * density) {
                val wave = sin(x * 0.011f / density + t * 0.65f) * 14f * density +
                    sin(x * 0.025f / density - t * 0.42f) * 7f * density
                lineTo(x, maskTop + wave)
                x += 12f * density
            }
            lineTo(w, h)
            close()
        }
        canvas.save()
        canvas.clipPath(maskPath)

        val curtains = listOf(
            Triple(0.42f, 0.014f, 0.0f to Color.rgb(52, 211, 153)),
            Triple(0.34f, 0.009f, 2.3f to Color.rgb(16, 185, 129)),
            Triple(0.28f, 0.011f, 4.1f to Color.rgb(99, 102, 241))
        )
        for ((wFrac, speed, phaseColor) in curtains) {
            val (phase, baseColor) = phaseColor
            val cx = w * (0.08f + 0.84f * ((sin(t * speed * 10f + phase) + 1f) * 0.5f))
            val cy = (base - 26f * density) + sin(t * (speed * 19f) + phase * 1.7f) * 82f * density
            val heightScale = 0.7f + 0.65f * ((sin(t * (speed * 23f) + phase) + 1f) * 0.5f)
            val halfW = w * wFrac * 0.5f
            val r = max(halfW, 85f * density) * heightScale
            val red = Color.red(baseColor)
            val green = Color.green(baseColor)
            val blue = Color.blue(baseColor)
            paint.shader = RadialGradient(
                cx, cy, r,
                intArrayOf(
                    Color.argb(62, red, green, blue),
                    Color.argb(28, red, green, blue),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(cx - r, maskTop - 24f * density, cx + r, base + 12f * density, paint)
        }
        paint.shader = null
        canvas.restore()
    }

    private var balloonX = Float.NaN

    private fun drawBatteryBalloon(canvas: Canvas, w: Float, h: Float, clockAlpha: Int) {
        val margin = 38f * density * 1.45f
        if (balloonX.isNaN()) {
            balloonX = w * 0.22f
        }
        balloonX += 0.22f * density
        if (balloonX >= w) balloonX -= w
        val by = h * 0.20f + sin(t * 0.55f) * 8f * density

        val positions = mutableListOf(balloonX)
        if (balloonX + margin > w) positions.add(balloonX - w)
        if (balloonX - margin < 0f) positions.add(balloonX + w)

        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100
        val alpha = (clockAlpha * 0.85f).toInt().coerceIn(55, 220)

        for (bxPos in positions) {
            drawSingleBalloon(canvas, bxPos, by, pct, alpha, intent)
        }
    }

    private fun drawSingleBalloon(
        canvas: Canvas,
        bxPos: Float,
        by: Float,
        pct: Int,
        alpha: Int,
        intent: Intent?
    ) {
        canvas.save()
        canvas.translate(bxPos, by)
        canvas.scale(1.45f, 1.45f)

        // Complete balloon silhouette (envelope + tapered skirt) with full subtle outline
        val envR = 22f * density
        val envPath = Path().apply {
            addCircle(0f, -6f * density, envR, Path.Direction.CW)
            moveTo(-envR * 0.72f, 8f * density)
            lineTo(-7f * density, 22f * density)
            lineTo(7f * density, 22f * density)
            lineTo(envR * 0.72f, 8f * density)
            close()
        }
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        canvas.drawPath(envPath, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.85f * density
        paint.color = Color.argb(65, 148, 163, 184)
        canvas.drawPath(envPath, paint)

        // Ropes with subtle outline visibility
        paint.strokeWidth = 1.0f * density
        paint.color = Color.argb(80, 148, 163, 184)
        canvas.drawLine(-6f * density, 22f * density, -4.5f * density, 29f * density, paint)
        canvas.drawLine(6f * density, 22f * density, 4.5f * density, 29f * density, paint)

        // Flickering burner flame + much smaller subtle warm glow
        val flicker = 0.85f + 0.18f * sin(t * 14f) + 0.1f * sin(t * 23f)
        val flameY = 25.5f * density
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            0f, flameY - 1f * density, 6.5f * density * flicker,
            intArrayOf(
                Color.argb((140 * flicker).toInt().coerceIn(50, 175), 251, 191, 36),
                Color.argb((55 * flicker).toInt().coerceIn(20, 85), 249, 115, 22),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(0f, flameY - 1f * density, 6.5f * density * flicker, paint)
        paint.shader = null

        val flamePath = Path().apply {
            moveTo(-2.0f * density, flameY + 1.2f * density)
            quadTo(0f, flameY - 4.8f * density * flicker, 2.0f * density, flameY + 1.2f * density)
            close()
        }
        paint.color = Color.parseColor("#FDBA74")
        canvas.drawPath(flamePath, paint)
        paint.color = Color.parseColor("#FEF3C7")
        canvas.drawCircle(0f, flameY, 1.0f * density, paint)

        // Basket (black fill + full subtle outline)
        ovalRect.set(-5.5f * density, 29f * density, 5.5f * density, 36f * density)
        paint.style = Paint.Style.FILL
        paint.color = Color.BLACK
        canvas.drawRect(ovalRect, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 0.85f * density
        paint.color = Color.argb(75, 148, 163, 184)
        canvas.drawRect(ovalRect, paint)

        // Charging type detection (USB / Lenta / Normal / Rápida)
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val maxCurrentUa = intent?.getIntExtra("max_charging_current", 0) ?: 0
        val maxVoltageUv = intent?.getIntExtra("max_charging_voltage", 0) ?: 0
        val powerW = if (maxCurrentUa > 0 && maxVoltageUv > 0) {
            (maxCurrentUa.toLong() * maxVoltageUv.toLong()) / 1_000_000_000_000.0
        } else 0.0

        val chargeLabel = when {
            !isCharging -> ""
            plugged == BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            powerW >= 15.0 || maxCurrentUa >= 2_500_000 -> "Rápida"
            (powerW > 0.0 && powerW <= 6.0) || (maxCurrentUa in 1..1_000_000) -> "Lenta"
            else -> "Normal"
        }

        // Visible battery indicator centered inside the wide part of the balloon envelope
        val bw = 18f * density
        val bh = 9f * density
        val bx = -bw / 2f
        val bTop = -20f * density
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.1f * density
        paint.color = Color.argb(alpha, 203, 213, 225)
        ovalRect.set(bx, bTop, bx + bw, bTop + bh)
        canvas.drawRoundRect(ovalRect, 1.5f * density, 1.5f * density, paint)
        paint.style = Paint.Style.FILL
        canvas.drawRect(bx + bw + 0.8f * density, bTop + 2.2f * density, bx + bw + 2.4f * density, bTop + bh - 2.2f * density, paint)

        val pad = 1.6f * density
        val fillW = ((bw - pad * 2f) * (pct / 100f)).coerceAtLeast(0f)
        paint.color = when {
            pct <= 20 -> Color.argb(alpha, 248, 113, 113)
            chargeLabel == "Rápida" -> Color.argb(alpha, 56, 189, 248)
            chargeLabel == "USB" -> Color.argb(alpha, 251, 191, 36)
            chargeLabel == "Lenta" -> Color.argb(alpha, 251, 146, 60)
            else -> Color.argb(alpha, 52, 211, 153)
        }
        canvas.drawRect(bx + pad, bTop + pad, bx + pad + fillW, bTop + bh - pad, paint)

        val chargeIcon = when (chargeLabel) {
            "USB" -> "🔌 "
            "Lenta" -> "🐢 "
            "Normal" -> "⚡ "
            "Rápida" -> "🔥 "
            else -> ""
        }

        val etaText = if (isCharging && prefs.showChargeTimeRemaining && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val remainingMs = bm?.computeChargeTimeRemaining() ?: -1L
            if (remainingMs > 0L) {
                val totalMin = ((remainingMs + 59_999L) / 60_000L).toInt()
                if (totalMin >= 60) "${totalMin / 60}h${totalMin % 60}m" else "${totalMin}min"
            } else ""
        } else ""

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 8.5f * density
        textPaint.color = Color.argb(alpha, 226, 232, 240)
        canvas.drawText("$chargeIcon$pct%", 0f, -2.5f * density, textPaint)
        var nextY = 4.5f * density
        if (etaText.isNotEmpty()) {
            textPaint.textSize = 6.8f * density
            textPaint.color = Color.argb((alpha * 0.9f).toInt(), 203, 213, 225)
            canvas.drawText(etaText, 0f, nextY, textPaint)
            nextY += 7.0f * density
        }
        if (chargeLabel.isNotEmpty()) {
            textPaint.textSize = 6.8f * density
            textPaint.color = Color.argb((alpha * 0.85f).toInt(), 203, 213, 225)
            canvas.drawText(chargeLabel, 0f, nextY, textPaint)
        }
        textPaint.textAlign = Paint.Align.LEFT

        canvas.restore()
    }

    private fun drawCow(canvas: Canvas, x: Float, y: Float, dir: Float, scale: Float, walking: Boolean) {
        canvas.save()
        canvas.translate(x, y)
        canvas.scale(dir * scale * density, scale * density)
        paint.color = Color.BLACK
        canvas.drawRect(-7f, -7f, 7f, 0f, paint)
        canvas.drawRect(5f, -10f, 10f, -5f, paint)
        val step = if (walking) sin(t * 9f) * 1.6f else 0f
        canvas.drawRect(-6f + step, -1f, -4f + step, 3f, paint)
        canvas.drawRect(-2f - step, -1f, 0f - step, 3f, paint)
        canvas.drawRect(3f + step, -1f, 5f + step, 3f, paint)
        canvas.drawRect(5f - step, -1f, 7f - step, 3f, paint)
        canvas.restore()
    }
}
