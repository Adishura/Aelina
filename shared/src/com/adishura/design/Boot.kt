package com.adishura.design

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** The loading screen's colours: the Core logo's three parts, and the progress bar's track. */
class BootTint(val ring: Color, val inner: Color, val dot: Color, val track: Color)

/** Aelina's: gold ring, orange inner ring, cream core. */
fun aelinaBootTint() = BootTint(ring = Gold, inner = Orange, dot = Pale, track = Line)

/**
 * The loading screen of both apps: glowing points swirl in and assemble into the Core logo while
 * the outer rings spin; once loading is done the logo turns solid, the rings lock with a soft
 * flash, and the screen fades out. Underneath, an M3 progress bar follows the real [steps]
 * (label to done). [onFinished] is called once it has faded out.
 *
 * Drawn live on a Canvas: no images, no 3D, the same on a phone and an 86-inch panel.
 */
@Composable
fun CoreBoot(
    title: String,
    steps: List<Pair<String, Boolean>>,
    tint: BootTint,
    /** Loading is over (all steps done, or given up waiting): lock the logo and fade out. */
    finished: Boolean,
    onFinished: () -> Unit,
) {
    val done = steps.count { it.second }
    val progress by animateFloatAsState(
        if (finished) 1f else done / steps.size.toFloat(), tween(700, easing = FastOutSlowInEasing), label = "bootBar",
    )
    val current = if (finished) steps.last().first else steps.firstOrNull { !it.second }?.first ?: steps.last().first
    val particles = remember { BootParticles(COUNT) }
    // Seconds since the screen appeared, and since loading finished (the lock and fade-out).
    var time by remember { mutableFloatStateOf(0f) }
    var lockAt by remember { mutableFloatStateOf(-1f) }
    val isFinished by rememberUpdatedState(finished)
    val finish by rememberUpdatedState(onFinished)
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            time = (now - start) / 1e9f
            // The logo locks once loading is done and the points have arrived.
            if (lockAt < 0f && isFinished && time >= ASSEMBLE_S) lockAt = time
            if (lockAt >= 0f && time - lockAt >= LOCK_S + FADE_S) { finish(); break }
        }
    }
    val lock = if (lockAt < 0f) 0f else ease(((time - lockAt) / LOCK_S))
    val fade = if (lockAt < 0f) 1f else 1f - ((time - lockAt - LOCK_S) / FADE_S).coerceIn(0f, 1f)

    Box(
        Modifier.fillMaxSize().alpha(fade).background(Night).drawBehind { backdrop() }
            .semantics { contentDescription = "$title is loading: $current" },
    ) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(0.6f))
            Text(title.toCharArray().joinToString(" "), color = Pale, fontFamily = Mono, fontSize = 30.sp, letterSpacing = 6.sp)
            Spacer(Modifier.height(10.dp))
            Text(if (lock >= 1f) "ONLINE" else "INITIALISING", color = tint.ring, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 3.sp)
            BoxWithConstraints(Modifier.weight(4f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val side = min(maxWidth.value, maxHeight.value).dp
                Canvas(Modifier.size(side)) { drawBoot(particles, time, lock, tint) }
            }
            Column(Modifier.fillMaxWidth(0.82f).widthIn(max = 460.dp)) {
                Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                    val h = size.height
                    val r = CornerRadius(h / 2, h / 2)
                    val fill = size.width * progress
                    val gap = 4.dp.toPx()
                    // M3 style: the filled part, a small gap, the remaining track, a stop dot at the end.
                    if (fill + gap < size.width - h) {
                        drawRoundRect(tint.track, Offset(fill + gap, 0f), Size(size.width - fill - gap, h), r)
                        drawCircle(tint.ring, h / 2, Offset(size.width - h / 2, h / 2))
                    }
                    if (fill > 0f) drawRoundRect(tint.ring, Offset.Zero, Size(fill, h), r)
                }
                Spacer(Modifier.height(12.dp))
                Row {
                    Text(current, color = Pale, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("${(progress * 100).toInt()}%", color = tint.ring, fontFamily = Mono, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.weight(0.8f))
        }
    }
}

/** How many points form the logo. */
private const val COUNT = 1500
/** Seconds the points take to assemble, at the least. */
private const val ASSEMBLE_S = 2.4f
/** Seconds for the lock (logo turns solid, rings settle, flash), then the fade-out. */
private const val LOCK_S = 0.7f
private const val FADE_S = 0.5f

private fun ease(x: Float): Float { val t = x.coerceIn(0f, 1f); return 1f - (1f - t).pow(3) }

/**
 * The points: where each starts (scattered around the logo), where it lands on the logo (the open
 * ring, the inner ring or the core), and a small random delay so they arrive in a stream. Places
 * are fractions of the canvas, so the logo scales with any screen.
 */
private class BootParticles(n: Int) {
    val layer = IntArray(n)
    val tx = FloatArray(n); val ty = FloatArray(n)
    val sa = FloatArray(n); val sr = FloatArray(n)
    val delay = FloatArray(n); val swirl = FloatArray(n)
    val buf = Array(3) { ArrayList<Offset>(n) }

    init {
        val rnd = Random(7)
        for (i in 0 until n) {
            val u = rnd.nextFloat()
            val (a, r) = when {
                // 55 %: the open outer ring, from -44° round to 270° (the logo's gap at the top right).
                u < 0.55f -> { layer[i] = 0; Math.toRadians(-44.0 + rnd.nextDouble() * 314.0).toFloat() to (R + (rnd.nextFloat() - 0.5f) * 0.05f) }
                // 25 %: the inner ring.
                u < 0.80f -> { layer[i] = 1; (rnd.nextFloat() * 2 * PI).toFloat() to (R * 0.58f + (rnd.nextFloat() - 0.5f) * 0.02f) }
                // 20 %: the core, filled evenly.
                else -> { layer[i] = 2; (rnd.nextFloat() * 2 * PI).toFloat() to (R * 0.24f * sqrt(rnd.nextFloat())) }
            }
            tx[i] = 0.5f + cos(a) * r; ty[i] = 0.5f + sin(a) * r
            sa[i] = (rnd.nextFloat() * 2 * PI).toFloat(); sr[i] = 0.42f + rnd.nextFloat() * 0.18f
            delay[i] = rnd.nextFloat() * 0.6f
            swirl[i] = 0.6f + rnd.nextFloat() * 1.0f
        }
    }

    companion object { const val R = 0.27f }
}

private fun DrawScope.drawBoot(p: BootParticles, time: Float, lock: Float, tint: BootTint) {
    val s = size.minDimension
    val c = Offset(size.width / 2, size.height / 2)
    val appear = ease(time / 0.6f)
    val spin = time * 0.9f * (1f - 0.85f * lock)

    // The outer HUD: three arc segments and a ring of ticks, scaling in and spinning, slowing at the lock.
    val sc = 1.15f - 0.15f * appear
    val outer = s * 0.44f * sc
    repeat(3) { k ->
        val a0 = Math.toDegrees((spin + k * 2 * PI / 3).toDouble()).toFloat()
        drawArc(tint.ring.copy(alpha = 0.75f * appear), a0, 75f, false, Offset(c.x - outer, c.y - outer), Size(outer * 2, outer * 2), style = Stroke(s * 0.007f))
    }
    val tickR = s * 0.405f * sc
    for (i in 0 until 120) {
        val a = i * 2 * PI.toFloat() / 120 - spin * 0.25f
        val len = s * if (i % 10 == 0) 0.02f else 0.01f
        val dx = cos(a); val dy = sin(a)
        drawLine(
            tint.ring.copy(alpha = (if (i % 10 == 0) 0.85f else 0.4f) * appear),
            Offset(c.x + dx * tickR, c.y + dy * tickR), Offset(c.x + dx * (tickR - len), c.y + dy * (tickR - len)), s * 0.0025f,
        )
    }

    // The points, swirling in on curved paths from all around and landing on the logo.
    p.buf.forEach { it.clear() }
    for (i in p.tx.indices) {
        val k = ease((time - 0.15f - p.delay[i]) / 1.6f)
        val ta = kotlin.math.atan2(p.ty[i] - 0.5f, p.tx[i] - 0.5f)
        val tr = sqrt((p.tx[i] - 0.5f).let { it * it } + (p.ty[i] - 0.5f).let { it * it })
        val a = p.sa[i] + (ta - p.sa[i] + p.swirl[i]) * k - p.swirl[i] * k * k
        val r = p.sr[i] + (tr - p.sr[i]) * k
        var x = 0.5f + cos(a) * r; var y = 0.5f + sin(a) * r
        val snap = k * k * k * k
        x += (p.tx[i] - x) * snap; y += (p.ty[i] - y) * snap
        p.buf[p.layer[i]].add(Offset(x * s + (size.width - s) / 2, y * s + (size.height - s) / 2))
    }
    val pointsAlpha = appear * (1f - 0.85f * lock)
    val colours = listOf(tint.ring, tint.inner, tint.dot)
    for (l in 0..2) {
        drawPoints(p.buf[l], PointMode.Points, colours[l].copy(alpha = 0.25f * pointsAlpha), strokeWidth = s * 0.012f, cap = StrokeCap.Round)
        drawPoints(p.buf[l], PointMode.Points, colours[l].copy(alpha = pointsAlpha), strokeWidth = s * 0.0045f, cap = StrokeCap.Round)
    }

    // At the lock: the crisp logo with its glow, and a soft flash around it.
    if (lock > 0f) {
        val R = s * BootParticles.R
        val tl = Offset(c.x - R, c.y - R)
        drawArc(tint.ring.copy(alpha = 0.25f * lock), -44f, 314f, false, tl, Size(R * 2, R * 2), style = Stroke(s * 0.075f, cap = StrokeCap.Round))
        drawArc(tint.ring.copy(alpha = lock), -44f, 314f, false, tl, Size(R * 2, R * 2), style = Stroke(s * 0.04f, cap = StrokeCap.Round))
        drawCircle(tint.inner.copy(alpha = 0.92f * lock), R * 0.58f, c, style = Stroke(s * 0.016f))
        drawCircle(tint.dot.copy(alpha = 0.3f * lock), R * 0.36f, c)
        drawCircle(tint.dot.copy(alpha = lock), R * 0.24f, c)
        val flash = sin(lock * PI).toFloat()
        if (flash > 0.01f) drawCircle(tint.ring.copy(alpha = 0.35f * flash), s * 0.38f, c, style = Stroke(s * 0.012f))
    }
}
