package com.adishura.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/*
 * Aelina's design, shared by both apps (Aelina on the panel, Evie on the phone): the palette with
 * dark and light mode, the theme, the Core logo, the holographic core, the hold-to-act header
 * buttons and the small HUD pieces. Both apps compile this same file, so they always look alike.
 */

/** Dark (default) or light mode. Every colour below reads it, so the whole app switches at once. */
object Palette {
    var light by mutableStateOf(false)
}

/** One full set of colours. */
internal class Tones(
    val gold: Color, val orange: Color, val ember: Color, val pale: Color, val dim: Color, val muted: Color,
    val line: Color, val night: Color, val reactor: Color,
    val iceGold: Color, val iceOrange: Color, val iceEmber: Color, val icePale: Color,
    /** Background glow: warm centre and edge, then the same while listening. */
    val glowA: Color, val glowB: Color, val iceA: Color, val iceB: Color, val iceNight: Color,
    val surface: Color, val surfaceHigh: Color, val error: Color,
)

// Holographic palette: gold lines, orange glow, red accents on near-black.
internal val DARK = Tones(
    gold = Color(0xFFFFC15E), orange = Color(0xFFFF7A1A), ember = Color(0xFFE0412F), pale = Color(0xFFFFE6BF),
    dim = Color(0xFF8A6A48), muted = Color(0xFFB3A391), line = Color(0xFF4A3322), night = Color(0xFF070504),
    reactor = Color(0xFF8FE9FF),
    iceGold = Color(0xFF7FD6F5), iceOrange = Color(0xFF2B9BD6), iceEmber = Color(0xFF1F6FA8), icePale = Color(0xFFE6FAFF),
    glowA = Color(0xFF1E0E06), glowB = Color(0xFF0E0805), iceA = Color(0xFF071624), iceB = Color(0xFF050B13), iceNight = Color(0xFF03060A),
    surface = Color(0xFF120C08), surfaceHigh = Color(0xFF1C130C), error = Color(0xFFFF6B5A),
)

// Light mode: the same hues as ink on warm paper, dark enough to read in a bright classroom.
internal val LIGHT = Tones(
    // Secondary text is darker than a straight inversion of the dark palette: on paper, faint brown
    // reads poorly in a bright room (dim is about 5:1 against the paper, muted about 8:1).
    gold = Color(0xFF9A5A06), orange = Color(0xFFB84C14), ember = Color(0xFFB3301F), pale = Color(0xFF21170F),
    dim = Color(0xFF75634F), muted = Color(0xFF4E4033), line = Color(0xFFCDBA9A), night = Color(0xFFF7F1E6),
    reactor = Color(0xFF1A7FAE),
    iceGold = Color(0xFF1A7FAE), iceOrange = Color(0xFF2B8FC4), iceEmber = Color(0xFF1F6FA8), icePale = Color(0xFF0E3550),
    glowA = Color(0xFFFFF8EC), glowB = Color(0xFFF7EFE2), iceA = Color(0xFFEEF7FC), iceB = Color(0xFFE6F0F6), iceNight = Color(0xFFE1ECF3),
    surface = Color(0xFFFBF6EE), surfaceHigh = Color(0xFFF3EBDD), error = Color(0xFFB3261E),
)

internal val tones get() = if (Palette.light) LIGHT else DARK

val Gold: Color get() = tones.gold
val Orange: Color get() = tones.orange
val Ember: Color get() = tones.ember
val Pale: Color get() = tones.pale
val Dim: Color get() = tones.dim
/**
 * Large reading text: thin on the dark HUD, regular on paper, where thin strokes wash out.
 */
val Reading: FontWeight get() = if (Palette.light) FontWeight.Normal else FontWeight.Light

/** Soft grey-beige for secondary text and inactive states. */
val Muted: Color get() = tones.muted
val Line: Color get() = tones.line
val Night: Color get() = tones.night
/** Arc-reactor blue for listening. */
val Reactor: Color get() = tones.reactor

// Listening palette: while Aelina listens the whole HUD fades from gold to ice blue (and back).
val IceGold: Color get() = tones.iceGold
val IceOrange: Color get() = tones.iceOrange
val IceEmber: Color get() = tones.iceEmber
val IcePale: Color get() = tones.icePale

/** Gold → ice blue as [cool] goes 0 → 1. */
internal fun cooled(warm: Color, ice: Color, cool: Float) = lerp(warm, ice, cool)


/** Hot-rod red for the tap flare. */
val HotRod = Color(0xFFE0262E)

@Composable
fun AelinaTheme(content: @Composable () -> Unit) {
    val t = tones
    MaterialTheme(
        colorScheme = if (Palette.light) {
            lightColorScheme(
                primary = Gold, onPrimary = Night, secondary = Orange, tertiary = Ember,
                background = Night, surface = t.surface, surfaceContainerHigh = t.surfaceHigh,
                onSurface = Pale, onSurfaceVariant = Dim, outline = Line, error = t.error,
            )
        } else {
            darkColorScheme(
                primary = Gold, onPrimary = Night, secondary = Orange, tertiary = Ember,
                background = Night, surface = t.surface, surfaceContainerHigh = t.surfaceHigh,
                onSurface = Pale, onSurfaceVariant = Dim, outline = Line, error = t.error,
            )
        },
        content = content,
    )
}

val Mono = FontFamily.Monospace

/** Aelina's logo: an open gold ring around a thin orange ring and a glowing core. */
@Composable
fun CoreMark(size: androidx.compose.ui.unit.Dp, ring: Color = Gold, inner: Color = Orange, dot: Color = Pale) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        val mid = Offset(s / 2, s / 2)
        val r = s * 0.38f
        drawArc(ring, -44f, 314f, false, Offset(mid.x - r, mid.y - r), Size(r * 2, r * 2), style = Stroke(s * 0.075f, cap = StrokeCap.Round))
        drawCircle(inner.copy(alpha = 0.9f), s * 0.22f, mid, style = Stroke(s * 0.04f))
        drawCircle(dot, s * 0.09f, mid)
    }
}


/** A system button that acts only when held: the theme switch and power. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HoldIcon(label: String, compact: Boolean, onTap: () -> Unit, onHold: () -> Unit, glyph: DrawScope.(Color, Float) -> Unit) {
    // No haptic tick on hold: panels without a vibration motor play it as a speaker click.
    CompositionLocalProvider(LocalHapticFeedback provides NoHaptics) {
        Box(
            Modifier
                .size(if (compact) 44.dp else 48.dp)
                .semantics { contentDescription = label }
                .combinedClickable(role = Role.Button, onClick = onTap, onLongClick = onHold),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(20.dp)) { glyph(Muted, 1.5.dp.toPx()) }
        }
    }
}

/** Sun (0) turning into a crescent moon (1): the rays draw in as the disc is bitten away. */
fun DrawScope.themeGlyph(c: Color, w: Float, moon: Float) {
    val s = size.minDimension
    val mid = Offset(s / 2, s / 2)
    val r = s * (0.22f + 0.12f * moon)
    val disc = Path().apply { addOval(androidx.compose.ui.geometry.Rect(mid, r)) }
    val bite = Path().apply {
        val bc = Offset(mid.x + r * (1.6f - 0.95f * moon), mid.y - r * (1.2f - 0.65f * moon))
        addOval(androidx.compose.ui.geometry.Rect(bc, r * 0.92f))
    }
    val shape = if (moon > 0.02f) Path().apply { op(disc, bite, PathOperation.Difference) } else disc
    drawPath(shape, c, style = Stroke(w, cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    val rays = 1f - moon
    if (rays > 0.02f) {
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            val d = Offset(cos(a).toFloat(), sin(a).toFloat())
            val r0 = r + s * 0.09f
            drawLine(c.copy(alpha = c.alpha * rays), mid + d * r0, mid + d * (r0 + s * 0.11f * rays), w, StrokeCap.Round)
        }
    }
}

/** The standard power symbol: a broken ring with a stroke through the gap. */
fun DrawScope.powerGlyph(c: Color, w: Float) {
    val s = size.minDimension
    val st = Stroke(w, cap = StrokeCap.Round)
    drawArc(c, -50f, 280f, false, Offset(s * 0.16f, s * 0.20f), Size(s * 0.68f, s * 0.68f), style = st)
    drawLine(c, Offset(s / 2, s * 0.08f), Offset(s / 2, s * 0.48f), w, StrokeCap.Round)
}


@Composable
fun PanelTitle(text: String) {
    Column {
        Text(text, color = Gold, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 2.5.sp)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Gold.copy(alpha = 0.5f), Color.Transparent))))
    }
}

@Composable
fun Readout(label: String, value: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
        Text(value, color = if (ok) Pale else Muted, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 1.sp)
    }
}


/** The HUD's button: a plain label with a thin gold underline. */
@Composable
fun Bracket(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 12.dp)
            .drawBehind {
                val y = size.height + 4.dp.toPx()
                drawLine(Gold.copy(alpha = 0.45f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            },
    ) { content() }
}

fun DrawScope.corners(color: Color, len: Float, w: Float) {
    val (W, H) = size.width to size.height
    listOf(
        Offset(0f, 0f) to Offset(len, 0f), Offset(0f, 0f) to Offset(0f, len),
        Offset(W, 0f) to Offset(W - len, 0f), Offset(W, 0f) to Offset(W, len),
        Offset(0f, H) to Offset(len, H), Offset(0f, H) to Offset(0f, H - len),
        Offset(W, H) to Offset(W - len, H), Offset(W, H) to Offset(W, H - len),
    ).forEach { (a, b) -> drawLine(color, a, b, w) }
}

/** A faint grid behind everything. */
fun DrawScope.backdrop(cool: Float = 0f, ice: Color = IceEmber) {
    val step = 48.dp.toPx()
    val grid = cooled(Line, ice, cool).copy(alpha = 0.10f)
    var x = 0f
    while (x < size.width) { drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
    var y = 0f
    while (y < size.height) { drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f); y += step }
}


/**
 * The core's colours: [ring] and [glow] normally, [iceRing] and [iceGlow] while listening, [flare]
 * for the tap ripple, [heart] for the centre. Aelina is gold turning ice blue; Evie is purple
 * turning white.
 */
class CoreTint(
    val ring: Color, val glow: Color, val flare: Color, val heart: Color,
    val iceRing: Color, val iceGlow: Color, val iceCore: Color, val iceHeart: Color,
)

/** Aelina's core: gold and orange, ice blue while listening. Reads the current mode, light or dark. */
fun aelinaTint() = CoreTint(
    ring = Gold, glow = Orange, flare = HotRod, heart = Color(0xFFFFE6BF),
    iceRing = IceGold, iceGlow = IceOrange, iceCore = Reactor, iceHeart = Color(0xFFE6FAFF),
)

/**
 * The holographic core: layered gold rings, segmented arcs and tick scales that turn at different
 * speeds. Listening turns the inner ring cyan and spins everything up; speaking makes it pulse.
 */
@Composable
fun HoloCore(listening: Boolean, active: Boolean, taps: Int, modifier: Modifier, readouts: List<Pair<String, String>> = emptyList(), tint: CoreTint = aelinaTint()) {
    val energy by animateFloatAsState(if (active) 1f else 0f, tween(500), label = "energy")
    val cool by animateFloatAsState(if (listening) 1f else 0f, tween(650, easing = FastOutSlowInEasing), label = "cool")
    val gold = cooled(tint.ring, tint.iceRing, cool)
    val orange = cooled(tint.glow, tint.iceGlow, cool)
    val measurer = rememberTextMeasurer()
    val t = rememberInfiniteTransition(label = "core")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(48000, easing = LinearEasing)), label = "spin")
    val pulse by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "pulse")

    // Opening the app: the rings draw themselves in, one after another.
    val boot = remember { Animatable(0f) }
    LaunchedEffect(Unit) { boot.animateTo(1f, tween(2200, easing = FastOutSlowInEasing)) }

    // Tapping the core: a red-and-gold flare that ripples outward, then settles.
    val flare = remember { Animatable(0f) }
    LaunchedEffect(taps) {
        if (taps == 0) return@LaunchedEffect
        flare.snapTo(0f)
        flare.animateTo(1f, tween(1200, easing = LinearOutSlowInEasing))
    }
    val f = flare.value
    val flaring = taps > 0 && f < 1f
    val heat = if (flaring) (1f - f) else 0f
    // Listening: cool reactor blue. Otherwise gold, warmed toward red by the flare.
    val inner = lerp(lerp(tint.ring, tint.flare, heat * 0.85f), tint.iceCore, cool)

    Canvas(modifier) {
        val c = center
        val r = size.minDimension / 2f
        val px = 1.dp.toPx()
        val b = boot.value
        fun stage(start: Float) = ((b - start) / (1f - start).coerceAtLeast(0.01f) * 1.6f).coerceIn(0f, 1f)

        // Outer glow.
        // Kept low while listening so blue never mixes with warm haze into a muddy brown.
        drawCircle(Brush.radialGradient(listOf(orange.copy(alpha = (0.14f + 0.10f * energy) * (1f - 0.45f * cool)), Color.Transparent), c, r), r, c)

        // Crosshair lines through the centre.
        drawLine(gold.copy(alpha = 0.18f), Offset(c.x - r, c.y), Offset(c.x - r * 0.62f, c.y), px)
        drawLine(gold.copy(alpha = 0.18f), Offset(c.x + r * 0.62f, c.y), Offset(c.x + r, c.y), px)
        drawLine(gold.copy(alpha = 0.18f), Offset(c.x, c.y - r), Offset(c.x, c.y - r * 0.62f), px)
        drawLine(gold.copy(alpha = 0.18f), Offset(c.x, c.y + r * 0.62f), Offset(c.x, c.y + r), px)

        val s1 = stage(0.45f); val s2 = stage(0.30f); val s3 = stage(0.15f); val s4 = stage(0f)
        ticks(c, r * 0.97f, (120 * s1).toInt(), gold.copy(alpha = 0.35f * s1), spin * 0.2f, every = 10)
        arcs(c, r * 0.90f, orange.copy(alpha = 0.75f * s1), 1.6f * px, spin - 90f * (1 - s1), listOf(10f to 60f * s1, 95f to 18f * s1, 130f to 85f * s1, 240f to 30f * s1, 290f to 50f * s1))
        arcs(c, r * 0.83f, gold.copy(alpha = 0.35f * s2), 1f * px, -spin * 0.6f, listOf(0f to 170f * s2, 190f to 150f * s2))
        arcs(c, r * 0.70f, lerp(gold, tint.flare, heat * 0.7f).copy(alpha = 0.9f * s3), 3.5f * px, spin * (1.2f + 3f * energy + 10f * heat), listOf(0f to 40f * s3, 60f to 12f * s3, 120f to 40f * s3, 180f to 12f * s3, 240f to 40f * s3, 300f to 12f * s3))
        drawCircle(gold.copy(alpha = 0.25f * s3), r * 0.62f, c, style = Stroke(px))

        // Tap flare: hot-rod red and gold rings racing outward.
        if (flaring) {
            for (k in 0..2) {
                val p = (f * 1.25f - k * 0.12f).coerceIn(0f, 1f)
                if (p <= 0f) continue
                val rr = r * (0.42f + 0.6f * p)
                val col = if (k == 1) tint.ring else tint.flare
                drawCircle(col.copy(alpha = (1f - p) * 0.8f), rr, c, style = Stroke((6f - 4f * p) * px))
            }
            drawCircle(Brush.radialGradient(listOf(tint.flare.copy(alpha = 0.45f * heat), tint.ring.copy(alpha = 0.15f * heat), Color.Transparent), c, r), r, c)
        }

        // Inner ring and lit centre.
        val ring = r * (0.40f + 0.02f * pulse * (0.3f + energy) + 0.05f * heat) * (0.6f + 0.4f * s4)
        drawCircle(Brush.radialGradient(listOf(inner.copy(alpha = 0.55f), Color.Transparent), c, ring * 1.5f), ring * 1.5f, c)
        drawCircle(inner, ring, c, style = Stroke(4f * px))
        drawCircle(inner.copy(alpha = 0.5f), ring * 0.86f, c, style = Stroke(1.5f * px))
        segments(c, ring * 0.72f, inner, 10, spin * 2.2f, 3.5f * px)
        val core = ring * 0.42f
        // The light at the centre is always a warm (or, listening, cool) glow, never the text colour:
        // in light mode that is dark ink and would leave a dark hole in the core.
        val heart = cooled(tint.heart, tint.iceHeart, cool)
        drawCircle(Brush.radialGradient(listOf(Color.White, heart, inner.copy(alpha = 0.3f)), c, core), core * (0.3f + 0.7f * s4), c)

        if (energy > 0.01f) {
            // Voice bars around the inner ring while listening or speaking.
            val n = 48
            for (i in 0 until n) {
                val a = Math.toRadians(i * 360.0 / n)
                val wave = 0.5f + 0.5f * sin((i * 0.9f + pulse * 6f).toDouble()).toFloat()
                val len = ring * 0.18f * energy * (0.3f + wave)
                val r0 = ring * 1.08f
                drawLine(
                    inner.copy(alpha = 0.8f),
                    Offset(c.x + r0 * cos(a).toFloat(), c.y + r0 * sin(a).toFloat()),
                    Offset(c.x + (r0 + len) * cos(a).toFloat(), c.y + (r0 + len) * sin(a).toFloat()),
                    1.8f * px, StrokeCap.Round,
                )
            }
        }

        // Corner readouts with thin leader lines to the outer ring, like callouts on a schematic.
        val label = TextStyle(color = gold.copy(alpha = 0.55f * s1), fontFamily = Mono, fontSize = 9.sp, letterSpacing = 1.5.sp)
        val value = TextStyle(color = cooled(Pale, IcePale, cool).copy(alpha = 0.9f * s1), fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.5.sp)
        readouts.take(4).forEachIndexed { i, (name, v) ->
            val left = i % 2 == 0
            val top = i < 2
            val sx = if (left) -1f else 1f
            val sy = if (top) -1f else 1f
            val ring45 = Offset(c.x + sx * r * 0.70f, c.y + sy * r * 0.70f)
            val elbow = Offset(c.x + sx * r * 0.80f, c.y + sy * r * 0.80f)
            val end = Offset(c.x + sx * r * 0.98f, elbow.y)
            drawLine(gold.copy(alpha = 0.35f * s1), ring45, elbow, px)
            drawLine(gold.copy(alpha = 0.35f * s1), elbow, end, px)
            drawCircle(gold.copy(alpha = 0.7f * s1), 1.8f * px, ring45)
            val a = measurer.measure(name, label)
            val b = measurer.measure(v, value)
            val x = if (left) end.x else end.x - maxOf(a.size.width, b.size.width)
            val y = if (top) elbow.y - a.size.height - b.size.height - 3f * px else elbow.y + 3f * px
            drawText(a, topLeft = Offset(if (left) x else end.x - a.size.width, y))
            drawText(b, topLeft = Offset(if (left) x else end.x - b.size.width, y + a.size.height))
        }
    }
}

/** Swallows haptic feedback (see the core's long press). */
object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {}
}

internal fun DrawScope.arcs(c: Offset, radius: Float, color: Color, width: Float, angle: Float, segs: List<Pair<Float, Float>>) {
    rotate(angle, c) {
        segs.forEach { (start, sweep) ->
            drawArc(color, start, sweep, false, Offset(c.x - radius, c.y - radius), Size(radius * 2, radius * 2), style = Stroke(width, cap = StrokeCap.Butt))
        }
    }
}

internal fun DrawScope.ticks(c: Offset, radius: Float, count: Int, color: Color, angle: Float, every: Int) {
    for (i in 0 until count) {
        val a = Math.toRadians(i * 360.0 / count + angle)
        val long = i % every == 0
        val inner = radius * if (long) 0.94f else 0.975f
        drawLine(
            color,
            Offset(c.x + inner * cos(a).toFloat(), c.y + inner * sin(a).toFloat()),
            Offset(c.x + radius * cos(a).toFloat(), c.y + radius * sin(a).toFloat()),
            if (long) 2f else 1f,
        )
    }
}

/** Evenly spaced short blocks around a circle, like the segments of a lit ring. */
internal fun DrawScope.segments(c: Offset, radius: Float, color: Color, count: Int, angle: Float, width: Float) {
    val sweep = 360f / count
    rotate(angle, c) {
        for (i in 0 until count) {
            drawArc(color.copy(alpha = 0.85f), i * sweep + 4f, sweep - 8f, false, Offset(c.x - radius, c.y - radius), Size(radius * 2, radius * 2), style = Stroke(width))
        }
    }
}
