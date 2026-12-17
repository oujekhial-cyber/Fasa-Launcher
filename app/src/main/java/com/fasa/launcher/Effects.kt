package com.fasa.launcher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Current sky and how much snow/wetness has built up on surfaces (0..1, read lazily while drawing). */
val LocalSky = compositionLocalOf { Sky.CLEAR }
val LocalSnow = compositionLocalOf<() -> Float> { { 0f } }

private class P(var x: Float, var y: Float, var vx: Float, var vy: Float, var r: Float, var ph: Float)

private fun spawn(sky: Sky, s: IntSize, d: Float, r: Random, initial: Boolean): P {
    val w = max(1, s.width).toFloat(); val h = max(1, s.height).toFloat()
    val x = r.nextFloat() * w
    val y = if (initial) r.nextFloat() * h else -20f * d
    return when (sky) {
        Sky.SNOW -> { val sz = 1.2f + r.nextFloat() * 3.2f; P(x, y, 0f, (26f + sz * 14f) * d, sz * d, r.nextFloat() * 6.28f) }
        Sky.CLEAR -> P(x, r.nextFloat() * h * 0.6f, 0f, 0f, (0.6f + r.nextFloat() * 1.2f) * d, r.nextFloat() * 6.28f)
        else -> { val v = (900f + r.nextFloat() * 500f) * d; P(x, y, -v * 0.12f, v, (0.8f + r.nextFloat()) * d, 0f) }
    }
}

private fun step(p: P, sky: Sky, s: IntSize, dt: Float, t: Float, d: Float, r: Random) {
    when (sky) {
        Sky.SNOW -> {
            p.y += p.vy * dt
            p.x += (sin(t * 0.9f + p.ph) * 22f + 6f) * d * dt
            if (p.y > s.height + 10f) { p.y = -10f; p.x = r.nextFloat() * s.width }
            if (p.x > s.width + 10f) p.x = -10f
            if (p.x < -10f) p.x = s.width + 10f
        }
        Sky.RAIN, Sky.DRIZZLE, Sky.THUNDER -> {
            p.x += p.vx * dt; p.y += p.vy * dt
            if (p.y > s.height) { p.y = -30f; p.x = r.nextFloat() * (s.width + 200f) }
        }
        else -> {}
    }
}

@Composable
fun WeatherEffects(sky: Sky, intensity: Float, night: Boolean, modifier: Modifier = Modifier) {
    val dens = LocalDensity.current.density
    var size by remember { mutableStateOf(IntSize.Zero) }
    val rnd = remember { Random(7) }
    val base = when (sky) {
        Sky.SNOW -> 150; Sky.RAIN -> 160; Sky.THUNDER -> 200; Sky.DRIZZLE -> 70
        Sky.CLEAR -> if (night) 70 else 0
        else -> 0
    }
    val count = (base * intensity).toInt()
    val parts = remember(sky, count, size) { List(count) { spawn(sky, size, dens, rnd, true) } }
    var tick by remember { mutableLongStateOf(0L) }
    val storm = remember { floatArrayOf(0f, 3f) }
    val animated = sky == Sky.SNOW || sky == Sky.RAIN || sky == Sky.DRIZZLE || sky == Sky.THUNDER ||
        sky == Sky.FOG || sky == Sky.CLOUDY || (sky == Sky.CLEAR && night)

    LaunchedEffect(parts, sky, animated) {
        if (!animated) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
                last = now
                val t = now / 1_000_000_000f
                parts.forEach { step(it, sky, size, dt, t, dens, rnd) }
                if (sky == Sky.THUNDER) {
                    storm[0] = max(0f, storm[0] - dt * 2.2f)
                    if (t > storm[1]) { storm[0] = 1f; storm[1] = t + 3f + rnd.nextFloat() * 7f }
                }
                tick = now
            }
        }
    }

    Canvas(modifier.fillMaxSize().onSizeChanged { size = it }) {
        val t = tick / 1_000_000_000f
        val w = this.size.width; val h = this.size.height
        when (sky) {
            Sky.SNOW -> {
                drawRect(Color(0x149CC4FF))
                parts.forEach {
                    drawCircle(Color.White.copy(alpha = 0.2f), it.r * 2.2f, Offset(it.x, it.y))
                    drawCircle(Color.White.copy(alpha = 0.88f), it.r, Offset(it.x, it.y))
                }
            }
            Sky.RAIN, Sky.DRIZZLE, Sky.THUNDER -> {
                drawRect(Brush.verticalGradient(listOf(Color(0x55101826), Color.Transparent)), size = Size(w, h * 0.6f))
                parts.forEach {
                    drawLine(Color(0xFFCFE3FF).copy(alpha = 0.5f), Offset(it.x, it.y),
                        Offset(it.x + it.vx * 0.022f, it.y + it.vy * 0.022f), strokeWidth = it.r, cap = StrokeCap.Round)
                }
                if (sky == Sky.THUNDER) drawRect(Color.White.copy(alpha = storm[0] * 0.35f))
            }
            Sky.CLEAR -> if (night) {
                parts.forEach {
                    val a = 0.35f + 0.65f * abs(sin(t * 1.2f + it.ph))
                    drawCircle(Color.White.copy(alpha = a), it.r, Offset(it.x, it.y))
                }
            } else {
                drawRect(Brush.radialGradient(listOf(Color(0x66FFD27A), Color.Transparent), center = Offset(w * 0.9f, 0f), radius = w))
            }
            Sky.PARTLY -> drawRect(Brush.radialGradient(listOf(Color(0x33FFD27A), Color.Transparent), center = Offset(w * 0.9f, 0f), radius = w * 0.8f))
            Sky.FOG, Sky.CLOUDY -> {
                val a = if (sky == Sky.FOG) 0.24f else 0.12f
                val col = if (sky == Sky.FOG) Color.White else Color(0xFFB8C2D0)
                for (i in 0..2) {
                    val cx = w * (0.2f + 0.3f * i) + sin(t * 0.1f + i) * w * 0.25f
                    val cy = h * (0.25f + 0.25f * i)
                    drawCircle(Brush.radialGradient(listOf(col.copy(alpha = a), Color.Transparent), center = Offset(cx, cy), radius = w * 0.6f),
                        radius = w * 0.6f, center = Offset(cx, cy))
                }
            }
        }
    }
}

/** Snow caps on top of surfaces in snow, wet drops in rain. [level] is read at draw time. */
fun Modifier.weatherCap(sky: Sky, level: () -> Float, corner: Dp, enabled: Boolean = true): Modifier {
    if (!enabled) return this
    return when (sky) {
        Sky.SNOW -> drawWithContent { drawContent(); drawSnow(level(), corner.toPx()) }
        Sky.RAIN, Sky.DRIZZLE, Sky.THUNDER -> drawWithContent { drawContent(); drawDrops(level()) }
        else -> this
    }
}

private fun topEdge(x: Float, w: Float, c: Float): Float {
    val cc = min(c, w / 2)
    return when {
        x < cc -> cc - sqrt(max(0f, cc * cc - (cc - x) * (cc - x)))
        x > w - cc -> cc - sqrt(max(0f, cc * cc - (x - (w - cc)) * (x - (w - cc))))
        else -> 0f
    }
}

private fun DrawScope.drawSnow(level: Float, corner: Float) {
    if (level < 0.02f) return
    val w = size.width; val h = size.height
    val capH = min(h * 0.24f, 15.dp.toPx()) * (0.35f + 0.65f * level)
    val n = max(5, (w / 5.dp.toPx()).toInt())
    val seed = w.toInt() * 31 + h.toInt()
    for (pass in 0..1) {
        val rnd = Random(seed)
        for (i in 0..n) {
            val x = w * i / n
            val r = capH * (0.55f + 0.45f * rnd.nextFloat())
            val y = topEdge(x, w, corner) - r * 0.2f + (if (pass == 0) 1.8.dp.toPx() else 0f)
            drawCircle(if (pass == 0) Color(0xFF9DB8DD).copy(alpha = 0.55f) else Color.White, r, Offset(x, y))
        }
    }
}

private fun DrawScope.drawDrops(level: Float) {
    if (level < 0.02f) return
    val rnd = Random(size.width.toInt() + 3)
    repeat(4) {
        val x = size.width * (0.15f + 0.7f * rnd.nextFloat())
        val y = size.height * (0.1f + 0.6f * rnd.nextFloat())
        val r = (1.2f + rnd.nextFloat() * 1.8f).dp.toPx() * level
        drawCircle(Color.White.copy(alpha = 0.25f), r, Offset(x, y))
        drawCircle(Color.White.copy(alpha = 0.7f), r * 0.35f, Offset(x - r * 0.3f, y - r * 0.3f))
    }
}
