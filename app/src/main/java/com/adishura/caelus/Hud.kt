package com.adishura.caelus

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Dark (default) or light mode. Every colour below reads it, so the whole app switches at once. */
object Palette {
    var light by mutableStateOf(false)
}

/** One full set of colours. */
private class Tones(
    val gold: Color, val orange: Color, val ember: Color, val pale: Color, val dim: Color, val muted: Color,
    val line: Color, val night: Color, val reactor: Color,
    val iceGold: Color, val iceOrange: Color, val iceEmber: Color, val icePale: Color,
    /** Background glow: warm centre and edge, then the same while listening. */
    val glowA: Color, val glowB: Color, val iceA: Color, val iceB: Color, val iceNight: Color,
    val surface: Color, val surfaceHigh: Color, val error: Color,
)

// Holographic palette: gold lines, orange glow, red accents on near-black.
private val DARK = Tones(
    gold = Color(0xFFFFC15E), orange = Color(0xFFFF7A1A), ember = Color(0xFFE0412F), pale = Color(0xFFFFE6BF),
    dim = Color(0xFF8A6A48), muted = Color(0xFFB3A391), line = Color(0xFF4A3322), night = Color(0xFF070504),
    reactor = Color(0xFF8FE9FF),
    iceGold = Color(0xFF7FD6F5), iceOrange = Color(0xFF2B9BD6), iceEmber = Color(0xFF1F6FA8), icePale = Color(0xFFE6FAFF),
    glowA = Color(0xFF1E0E06), glowB = Color(0xFF0E0805), iceA = Color(0xFF071624), iceB = Color(0xFF050B13), iceNight = Color(0xFF03060A),
    surface = Color(0xFF120C08), surfaceHigh = Color(0xFF1C130C), error = Color(0xFFFF6B5A),
)

// Light mode: the same hues as ink on warm paper, dark enough to read in a bright classroom.
private val LIGHT = Tones(
    // Secondary text is darker than a straight inversion of the dark palette: on paper, faint brown
    // reads poorly in a bright room (dim is about 5:1 against the paper, muted about 8:1).
    gold = Color(0xFF9A5A06), orange = Color(0xFFB84C14), ember = Color(0xFFB3301F), pale = Color(0xFF21170F),
    dim = Color(0xFF75634F), muted = Color(0xFF4E4033), line = Color(0xFFCDBA9A), night = Color(0xFFF7F1E6),
    reactor = Color(0xFF1A7FAE),
    iceGold = Color(0xFF1A7FAE), iceOrange = Color(0xFF2B8FC4), iceEmber = Color(0xFF1F6FA8), icePale = Color(0xFF0E3550),
    glowA = Color(0xFFFFF8EC), glowB = Color(0xFFF7EFE2), iceA = Color(0xFFEEF7FC), iceB = Color(0xFFE6F0F6), iceNight = Color(0xFFE1ECF3),
    surface = Color(0xFFFBF6EE), surfaceHigh = Color(0xFFF3EBDD), error = Color(0xFFB3261E),
)

private val tones get() = if (Palette.light) LIGHT else DARK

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
private fun cooled(warm: Color, ice: Color, cool: Float) = lerp(warm, ice, cool)

/** 0 normally, 1 while listening; animated so the colours glide rather than jump. */
@Composable
fun rememberCool(mode: Mode): Float {
    val listening = mode == Mode.Listening || mode == Mode.Teaching
    val v by animateFloatAsState(if (listening) 1f else 0f, tween(650, easing = FastOutSlowInEasing), label = "cool")
    return v
}
/** Hot-rod red for the tap flare. */
val HotRod = Color(0xFFE0262E)

@Composable
fun CaelusTheme(content: @Composable () -> Unit) {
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

/** Background, header and navigation shared by every screen. */
@Composable
fun Shell(
    state: CaelusState, tab: Tab, onTab: (Tab) -> Unit,
    onTheme: () -> Unit = {}, onPower: () -> Unit = {},
    content: @Composable (wide: Boolean) -> Unit,
) {
    val cool = rememberCool(state.mode)
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    listOf(lerp(tones.glowA, tones.iceA, cool), lerp(tones.glowB, tones.iceB, cool), lerp(Night, tones.iceNight, cool)),
                    radius = 1600f,
                ),
            )
            .drawBehind { backdrop(cool) },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 28.dp, vertical = 28.dp)) {
            val wide = maxWidth > maxHeight * 1.15f
            Column(Modifier.fillMaxSize()) {
                TopBar(state, tab, compact = !wide, onTab = onTab, onTheme = onTheme, onPower = onPower)
                Spacer(Modifier.height(36.dp))
                Box(Modifier.weight(1f).fillMaxWidth()) { content(wide) }
            }
        }
    }
}

/** Home: the core in the middle, systems on the left, protocols on the right. */
@Composable
fun HudScreen(state: CaelusState, wide: Boolean, onListen: () -> Unit, onRun: (Protocol) -> Unit, onConverse: () -> Unit = {}) {
    Column(Modifier.fillMaxSize()) {
        if (wide) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                SystemsPanel(state, Modifier.width(240.dp).fillMaxHeight())
                CoreArea(state, onListen, onConverse, Modifier.weight(1f).fillMaxHeight())
                ProtocolsPanel(state, onRun, Modifier.width(280.dp).fillMaxHeight())
            }
        } else {
            CoreArea(state, onListen, onConverse, Modifier.weight(1f).fillMaxWidth())
            // A soft fade at the right edge shows the row scrolls instead of cutting a chip off sharply.
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 40.dp),
                // Holds its height while protocols load, so nothing above or below jumps.
                modifier = Modifier.padding(top = 16.dp).heightIn(min = 42.dp)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        val f = 48.dp.toPx()
                        drawRect(
                            Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - f, endX = size.width),
                            topLeft = Offset(size.width - f, 0f), size = Size(f, size.height), blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                // Hidden protocols still answer when said; they just aren't offered here.
                items(state.protocols.filterNot { it.hidden }, key = { it.id }) { c -> Chip(c) { onRun(c) } }
            }
        }
        Spacer(Modifier.height(24.dp))
        Transcript(state)
    }
}

/** Aelina's logo: an open gold ring around a thin orange ring and a glowing core. */
@Composable
fun CoreMark(size: androidx.compose.ui.unit.Dp) {
    Canvas(Modifier.size(size)) {
        val s = this.size.minDimension
        val mid = Offset(s / 2, s / 2)
        val r = s * 0.38f
        drawArc(Gold, -44f, 314f, false, Offset(mid.x - r, mid.y - r), Size(r * 2, r * 2), style = Stroke(s * 0.075f, cap = StrokeCap.Round))
        drawCircle(Orange.copy(alpha = 0.9f), s * 0.22f, mid, style = Stroke(s * 0.04f))
        drawCircle(Pale, s * 0.09f, mid)
    }
}

enum class Tab(val label: String, val short: String) { Core("CORE", "CORE"), Speak("SPEAK", "SPEAK"), Ask("ASK", "ASK"), Protocols("PROTOCOLS", "PROTO") }

/** Header shown on every screen: name, status, the four sections as line icons, and the Deep Think switch. */
@Composable
fun TopBar(state: CaelusState, tab: Tab, compact: Boolean, onTab: (Tab) -> Unit, onTheme: () -> Unit = {}, onPower: () -> Unit = {}) {
    val t = rememberInfiniteTransition(label = "bar")
    val blink by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "blink")
    // A short tap on the theme or power button only says what holding it does, in place of the status.
    var hint by remember { mutableStateOf("") }
    LaunchedEffect(hint) { if (hint.isNotEmpty()) { kotlinx.coroutines.delay(1800); hint = "" } }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CoreMark(if (compact) 18.dp else 22.dp)
            Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
            Text("AELINA", color = Pale, fontFamily = Mono, fontSize = if (compact) 15.sp else 18.sp, letterSpacing = if (compact) 3.sp else 6.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            if (!compact) Text("   Voice interface", color = Muted, fontSize = 14.sp, maxLines = 1)
            Spacer(Modifier.weight(1f))
            val live = state.mode == Mode.Listening || state.mode == Mode.Teaching || state.mode == Mode.Thinking
            Text(
                if (hint.isNotEmpty()) hint else "● " + if (state.thinking) "COMPOSING" else stateLabel(state),
                color = if (hint.isNotEmpty()) Muted else statusColor(state.mode).copy(alpha = if (live || state.thinking) 0.4f + 0.6f * blink else 1f),
                fontFamily = Mono, fontSize = if (compact) 11.sp else 12.sp, letterSpacing = if (compact) 1.sp else 2.sp,
                maxLines = 1, softWrap = false,
            )
        }
        Spacer(Modifier.height(if (compact) 28.dp else 32.dp))
        // Phones spread the five icons across the full width; the panel keeps them together with wide gaps.
        Row(
            Modifier.then(if (compact) Modifier.fillMaxWidth() else Modifier),
            horizontalArrangement = if (compact) Arrangement.SpaceBetween else Arrangement.spacedBy(36.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { t2 ->
                NavIcon(on = t2 == tab, label = t2.label, compact = compact, onClick = { onTab(t2) }) { c, w -> navGlyph(t2, c, w) }
            }
            // A hairline sets the two system buttons apart from the sections. Both act only when held,
            // so a stray tap in class never switches the theme or closes Aelina.
            Box(Modifier.width(1.dp).height(24.dp).background(Line))
            val moon by animateFloatAsState(if (Palette.light) 0f else 1f, tween(450, easing = FastOutSlowInEasing), label = "moon")
            HoldIcon(
                label = if (Palette.light) "Light mode. Hold for dark mode" else "Dark mode. Hold for light mode", compact = compact,
                onTap = { hint = if (Palette.light) "HOLD FOR DARK" else "HOLD FOR LIGHT" }, onHold = onTheme,
            ) { c, w -> themeGlyph(c, w, moon) }
            HoldIcon(
                label = "Power. Hold to close Aelina", compact = compact,
                onTap = { hint = "HOLD TO POWER OFF" }, onHold = onPower,
            ) { c, w -> powerGlyph(c, w) }
        }
    }
}

/** One navigation button: a 56 dp touch target holding a 24 dp line icon. Selected sections keep the gold corner frame. */
@Composable
private fun NavIcon(on: Boolean, label: String, compact: Boolean, toggled: Boolean? = null, glow: Float = 0f, onClick: () -> Unit, glyph: DrawScope.(Color, Float) -> Unit) {
    val lit = on || toggled == true
    val tint by animateFloatAsState(if (lit) 1f else 0f, tween(250), label = "tint")
    Box(
        Modifier
            .size(if (compact) 52.dp else 56.dp)
            .semantics {
                contentDescription = label
                if (toggled == null) selected = on
            }
            .clickable(role = if (toggled == null) Role.Tab else Role.Switch, onClick = onClick)
            .drawBehind {
                if (on) {
                    drawRect(Gold.copy(alpha = 0.08f))
                    corners(Gold, 8.dp.toPx(), 1.5.dp.toPx())
                }
                if (glow > 0f) drawCircle(Brush.radialGradient(listOf(Gold.copy(alpha = 0.22f * glow), Color.Transparent)), radius = size.minDimension * 0.55f)
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(24.dp)) { glyph(lerp(Muted, Gold, tint), 1.6.dp.toPx()) }
    }
}

/** A system button that acts only when held: the theme switch and power. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HoldIcon(label: String, compact: Boolean, onTap: () -> Unit, onHold: () -> Unit, glyph: DrawScope.(Color, Float) -> Unit) {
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
private fun DrawScope.themeGlyph(c: Color, w: Float, moon: Float) {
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
private fun DrawScope.powerGlyph(c: Color, w: Float) {
    val s = size.minDimension
    val st = Stroke(w, cap = StrokeCap.Round)
    drawArc(c, -50f, 280f, false, Offset(s * 0.16f, s * 0.20f), Size(s * 0.68f, s * 0.68f), style = st)
    drawLine(c, Offset(s / 2, s * 0.08f), Offset(s / 2, s * 0.48f), w, StrokeCap.Round)
}

/** Minimal line icons, drawn in a 24 dp box. */
private fun DrawScope.navGlyph(tab: Tab, c: Color, w: Float) {
    val s = size.minDimension
    val mid = Offset(s / 2, s / 2)
    val st = Stroke(w, cap = StrokeCap.Round)
    when (tab) {
        // Core: a ring around a still point.
        Tab.Core -> {
            drawCircle(c, s * 0.40f, mid, style = st)
            drawCircle(c, s * 0.10f, mid)
        }
        // Speak: a source and two waves.
        Tab.Speak -> {
            val cx = s * 0.28f
            drawCircle(c, s * 0.07f, Offset(cx, s / 2))
            drawArc(c, -45f, 90f, false, Offset(cx - s * 0.26f, s * 0.24f), Size(s * 0.52f, s * 0.52f), style = st)
            drawArc(c, -45f, 90f, false, Offset(cx - s * 0.46f, s * 0.04f), Size(s * 0.92f, s * 0.92f), style = st)
        }
        // Ask: a single open question curve and its point.
        Tab.Ask -> {
            val p = Path().apply {
                moveTo(s * 0.32f, s * 0.34f)
                cubicTo(s * 0.32f, s * 0.12f, s * 0.70f, s * 0.10f, s * 0.70f, s * 0.32f)
                cubicTo(s * 0.70f, s * 0.48f, s * 0.50f, s * 0.48f, s * 0.50f, s * 0.64f)
            }
            drawPath(p, c, style = st)
            drawCircle(c, s * 0.06f, Offset(s * 0.50f, s * 0.86f))
        }
        // Protocols: three lines of decreasing length.
        Tab.Protocols -> {
            listOf(0.26f to 0.84f, 0.50f to 0.66f, 0.74f to 0.48f).forEach { (y, x2) ->
                drawLine(c, Offset(s * 0.16f, s * y), Offset(s * x2, s * y), w, StrokeCap.Round)
            }
        }
    }
}

/** Deep Think: an open ensō circle with a seed of thought inside; the circle closes a little when it is on. */
@Composable
private fun SystemsPanel(state: CaelusState, modifier: Modifier) {
    Column(modifier.padding(end = 32.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        PanelTitle("SYSTEMS")
        // Only what the core's corner readouts don't already show. The voice keeps its credit (Jenny, Dioco).
        Readout("HEARING", if (state.mode == Mode.Starting) "LOADING" else if (state.mode == Mode.Broken) "FAULT" else "ONLINE", state.mode != Mode.Starting)
        Readout("VOICE", when { state.voiceReady -> "JENNY (DIOCO)"; state.textOnly -> "TEXT ONLY"; else -> "LOADING" }, state.voiceReady)
        Readout("KNOWLEDGE", knowledgeLabel(state.knowledge) + if (state.knowledge == Knowledge.Online && state.brainBackend.isNotBlank()) "  ·  ${state.brainBackend}" else "", state.knowledge == Knowledge.Online)
        Readout("MIC", if (!state.phoneMic) "PANEL" else if (state.phoneConnected) "PHONE · LINKED" else "PHONE · WAITING", !state.phoneMic || state.phoneConnected)
        Readout("GAUNTLET", if (state.gauntletOn) "ON" else "OFF", state.gauntletOn)
        if (state.gate > 0) Readout("NOISE GATE", Mic.GATE_NAMES[state.gate], true)
    }
}

@Composable
private fun ProtocolsPanel(state: CaelusState, onRun: (Protocol) -> Unit, modifier: Modifier) {
    Column(modifier.padding(start = 32.dp)) {
        PanelTitle("PROTOCOLS  %02d/%02d".format(state.protocols.size, ProtocolStore.MAX))
        Spacer(Modifier.height(14.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(state.protocols.filterNot { it.hidden }, key = { it.id }) { c ->
                val live = c.hasLink || c.hasReply
                Row(
                    Modifier.fillMaxWidth().clickable { onRun(c) }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(5.dp).background(if (live) Gold else Line, RoundedCornerShape(50)))
                    Spacer(Modifier.width(12.dp))
                    Text(
                        c.phrase, color = if (live) Pale else Muted, fontSize = 15.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    Text(kind(c), color = Muted, fontFamily = Mono, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun CoreArea(state: CaelusState, onListen: () -> Unit, onConverse: () -> Unit, modifier: Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        var taps by remember { mutableIntStateOf(0) }
        // Live clock for the corner readout.
        val clock by produceState(now()) { while (true) { value = now(); kotlinx.coroutines.delay(1000) } }
        // While booting, the boot lines take the space below the core, so the corner readouts wait.
        val booting = state.mode == Mode.Starting || !(state.voiceReady || state.textOnly) || (!state.operational && state.mode != Mode.Broken)
        // The boot lines get their own strip under the core; the core shrinks to fit above it, then
        // grows back smoothly once loading is done, so the two never overlap.
        val bootH by animateDpAsState(if (booting) 64.dp else 0.dp, tween(600, easing = FastOutSlowInEasing), label = "bootH")
        val side: Dp = min(maxWidth.value * 1.04f, (maxHeight - bootH).value * 0.96f).dp
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        // No haptic tick on hold: on panels without a vibration motor it plays as a small speaker click.
        CompositionLocalProvider(LocalHapticFeedback provides NoHaptics) { Core(
            mode = state.mode,
            taps = taps,
            readouts = if (booting) emptyList() else listOf(
                "TIME" to clock,
                "STATE" to stateLabel(state),
                "KNOWLEDGE" to knowledgeLabel(state.knowledge),
                "VOICE" to if (state.voiceReady) "JENNY" else "--",
            ),
            modifier = Modifier
                .size(side)
                // Tap: listen once. Hold: conversation mode on or off.
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                    onLongClick = { taps++; onConverse() },
                ) { taps++; onListen() },
        ) }
        }
        if (bootH > 0.dp) Box(Modifier.fillMaxWidth().height(bootH).clipToBounds()) { BootReadout(state) }
        }
    }
}

@Composable
fun Transcript(state: CaelusState) {
    val cool = rememberCool(state.mode)
    Column(
        Modifier.fillMaxWidth().drawBehind { corners(cooled(Gold, IceGold, cool).copy(alpha = 0.5f), 12.dp.toPx(), 1.dp.toPx()) }.padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // While listening, what is being heard replaces "Listening…", and two quiet meters replace the hint.
        val listening = listeningNow(state)
        val text = if (listening && state.heard.isNotBlank()) "“${state.heard}”" else state.line
        val color = if (listening && state.heard.isNotBlank()) IceGold else cooled(Pale, IcePale, cool)
        // Live speech (what is heard) updates in place; everything else cross-fades: the old line
        // fades out slowly while the new one fades in. Up to three lines, smaller type for long ones.
        AnimatedContent(
            if (listening) "" else text,
            transitionSpec = { fadeIn(tween(700, delayMillis = 250)) togetherWith fadeOut(tween(900)) using SizeTransform(clip = false) { _, _ -> tween(500, easing = FastOutSlowInEasing) } },
            contentAlignment = Alignment.Center, label = "line",
        ) { shown ->
            val t = if (listening) text else shown
            Text(
                t, color = color,
                fontSize = if (t.length > 90) 17.sp else 20.sp, lineHeight = if (t.length > 90) 24.sp else 28.sp,
                fontWeight = Reading, textAlign = TextAlign.Center,
                maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 1000.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        if (listening) {
            VoiceRoomMeter(state.micDb, state.roomDb, Mic.GATES[state.gate], Modifier.height(18.dp))
        } else {
            Text(
                if (state.heard.isNotBlank()) "Heard  ›  “${state.heard}”" else hint(state),
                color = if (state.heard.isNotBlank()) cooled(Gold, IceGold, cool) else Muted, fontSize = 13.sp,
                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Two slim rows of boxes: VOICE fills with your speech, ROOM with the background. A thin gold tick
 * marks the noise gate across both. Voice past the tick lights ice blue (heard); background past
 * the tick turns amber, a sign the gate is set too low for this room.
 */
@Composable
fun VoiceRoomMeter(voiceDb: Float, roomDb: Float, gateDb: Float?, modifier: Modifier = Modifier) {
    fun norm(d: Float) = ((d - METER_MIN) / (METER_MAX - METER_MIN)).coerceIn(0f, 1f)
    val voice by animateFloatAsState(norm(voiceDb), tween(120), label = "voice")
    val room by animateFloatAsState(norm(roomDb), tween(400), label = "room")
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text("VOICE", color = Muted, fontFamily = Mono, fontSize = 7.sp, letterSpacing = 1.sp, lineHeight = 8.sp)
            Text("ROOM", color = Muted, fontFamily = Mono, fontSize = 7.sp, letterSpacing = 1.sp, lineHeight = 8.sp)
        }
        Spacer(Modifier.width(8.dp))
        Canvas(Modifier.width(160.dp).height(18.dp)) {
            val n = METER_BOXES
            val gap = 2.dp.toPx()
            val w = (size.width - gap * (n - 1)) / n
            val h = 4.dp.toPx()
            val rows = listOf(size.height / 2 - h - 1.dp.toPx(), size.height / 2 + 1.dp.toPx())
            for (r in 0..1) {
                val fill = if (r == 0) voice else room
                for (i in 0 until n) {
                    val t = (i + 0.5f) / n
                    val past = gateDb == null || METER_MIN + t * (METER_MAX - METER_MIN) >= gateDb
                    val color = when {
                        t > fill -> IcePale.copy(alpha = 0.08f)
                        r == 0 && past -> IceGold
                        r == 0 -> Muted.copy(alpha = 0.45f)
                        past && gateDb != null -> Amber
                        else -> Muted.copy(alpha = 0.55f)
                    }
                    drawRect(color, Offset(i * (w + gap), rows[r]), Size(w, h))
                }
            }
            if (gateDb != null) {
                val x = norm(gateDb) * size.width
                drawLine(Gold, Offset(x, 0f), Offset(x, size.height), 1.2.dp.toPx())
            }
        }
        // Balances the labels, so the meter stays centred under the line above.
        Spacer(Modifier.width(36.dp))
    }
}

private val Amber = Color(0xFFE0A040)
private const val METER_MIN = -70f
private const val METER_MAX = -10f
private const val METER_BOXES = 32

@Composable
fun PanelTitle(text: String) {
    Column {
        Text(text, color = Gold, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 2.5.sp)
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Brush.horizontalGradient(listOf(Gold.copy(alpha = 0.5f), Color.Transparent))))
    }
}

@Composable
internal fun Readout(label: String, value: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
        Text(value, color = if (ok) Pale else Muted, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 1.sp)
    }
}

@Composable
private fun Chip(c: Protocol, onClick: () -> Unit) {
    Box(
        Modifier
            .border(1.dp, Line, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) {
        Text(c.phrase, color = if (c.hasLink || c.hasReply) Pale else Muted, fontSize = 14.sp)
    }
}

/** Short tag for what a protocol does: ACT opens a link, VOX replies, A+V does both. */
fun kind(p: Protocol) = when {
    p.hasLink && p.hasReply -> "A+V"
    p.hasLink -> "ACT"
    p.hasReply -> "VOX"
    else -> "" // a note-only protocol: no tag, rather than a placeholder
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
fun DrawScope.backdrop(cool: Float = 0f) {
    val step = 48.dp.toPx()
    val grid = cooled(Line, IceEmber, cool).copy(alpha = 0.10f)
    var x = 0f
    while (x < size.width) { drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1f); x += step }
    var y = 0f
    while (y < size.height) { drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f); y += step }
}

/**
 * Shown under the core while Aelina loads: a slim Material 3 progress bar with one status line
 * beneath it. Each step fades in as the last one fades out, so the block never grows or moves.
 */
@Composable
private fun BootReadout(state: CaelusState) {
    val hearing = state.mode != Mode.Starting
    val voice = state.voiceReady || state.textOnly
    val steps = listOf(
        "INITIALISING AELINA" to true,
        "LOADING HEARING MODEL" to hearing,
        "LOADING VOICE CORE" to voice,
        "IMPORTING PREFERENCES  ·  %02d PROTOCOLS".format(state.protocols.size) to (hearing && voice),
        "SYNCING CLOUD PROTOCOLS" to (hearing && voice && state.cloudDone),
        "SYSTEMS FULLY OPERATIONAL" to state.operational,
    )
    val done = steps.count { it.second }
    val current = steps.firstOrNull { !it.second }?.first ?: steps.last().first
    val step = (steps.indexOfFirst { !it.second }.takeIf { it >= 0 } ?: steps.lastIndex) + 1
    val progress by animateFloatAsState(done / steps.size.toFloat(), tween(700, easing = FastOutSlowInEasing), label = "boot")
    // A light sweeps along the filled part so the bar looks alive while a step is still loading.
    val t = rememberInfiniteTransition(label = "bootSweep")
    val sweep by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "sweep")
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth(0.82f).widthIn(max = 420.dp)) {
            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                val h = size.height
                val r = CornerRadius(h / 2, h / 2)
                val fill = size.width * progress
                val gap = 4.dp.toPx()
                // M3 style: filled part, a small gap, the remaining track, and a stop dot at the end.
                if (fill + gap < size.width - h) drawRoundRect(Line, Offset(fill + gap, 0f), Size(size.width - fill - gap, h), r)
                drawCircle(Gold.copy(alpha = 0.6f), h / 2, Offset(size.width - h / 2, h / 2))
                if (fill > 0f) {
                    drawRoundRect(Gold, Offset.Zero, Size(fill, h), r)
                    val x = fill * sweep
                    drawRoundRect(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.55f), Color.Transparent), startX = x - 40f, endX = x + 40f),
                        Offset.Zero, Size(fill, h), r,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(
                    current,
                    transitionSpec = { (fadeIn(tween(450, delayMillis = 150)) togetherWith fadeOut(tween(300))) },
                    label = "bootLine", modifier = Modifier.weight(1f),
                ) { line ->
                    Text(line, color = Pale, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.5.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
                Text("%d / %d".format(step, steps.size), color = Muted, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp)
            }
        }
    }
}

private fun statusLabel(m: Mode) = when (m) {
    Mode.Starting -> "BOOTING"
    Mode.Idle -> "STANDBY"
    Mode.Listening -> "LISTENING"
    Mode.Speaking -> "RESPONDING"
    Mode.Thinking -> "ANALYSING"
    Mode.Teaching -> "LEARNING"
    Mode.Broken -> "FAULT"
}

private fun statusColor(m: Mode) = when (m) {
    Mode.Listening, Mode.Teaching -> Reactor
    Mode.Thinking -> Pale
    Mode.Broken -> Ember
    Mode.Speaking -> Gold
    else -> Gold
}

/** Like [statusLabel], but shows conversation mode while it is on. */
private fun stateLabel(s: CaelusState) =
    if (s.conversation && (s.mode == Mode.Listening || s.mode == Mode.Idle)) "CONVERSATION" else statusLabel(s.mode)

private fun listeningNow(s: CaelusState) = s.mode == Mode.Listening

private fun hint(s: CaelusState) = when {
    s.mode == Mode.Starting -> "Loading offline speech model"
    s.conversation -> "Conversation mode · speak freely · say “goodbye” or hold the core to end"
    s.mode == Mode.Broken -> "Speech core offline"
    s.mode == Mode.Thinking -> "Knowledge core · composing an answer"
    s.knowledge == Knowledge.Online -> "Tap the core · say a protocol or “Question” · hold to converse"
    else -> "Tap the core · say a protocol · hold to converse"
}

/**
 * The holographic core: layered gold rings, segmented arcs and tick scales that turn at different
 * speeds. Listening turns the inner ring cyan and spins everything up; speaking makes it pulse.
 */
@Composable
internal fun Core(mode: Mode, taps: Int, modifier: Modifier, readouts: List<Pair<String, String>> = emptyList()) {
    val listening = mode == Mode.Listening || mode == Mode.Teaching
    val active = listening || mode == Mode.Speaking || mode == Mode.Thinking
    val energy by animateFloatAsState(if (active) 1f else 0f, tween(500), label = "energy")
    val cool = rememberCool(mode)
    val gold = cooled(Gold, IceGold, cool)
    val orange = cooled(Orange, IceOrange, cool)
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
    val inner = lerp(lerp(Gold, HotRod, heat * 0.85f), Reactor, cool)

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
        arcs(c, r * 0.70f, lerp(gold, HotRod, heat * 0.7f).copy(alpha = 0.9f * s3), 3.5f * px, spin * (1.2f + 3f * energy + 10f * heat), listOf(0f to 40f * s3, 60f to 12f * s3, 120f to 40f * s3, 180f to 12f * s3, 240f to 40f * s3, 300f to 12f * s3))
        drawCircle(gold.copy(alpha = 0.25f * s3), r * 0.62f, c, style = Stroke(px))

        // Tap flare: hot-rod red and gold rings racing outward.
        if (flaring) {
            for (k in 0..2) {
                val p = (f * 1.25f - k * 0.12f).coerceIn(0f, 1f)
                if (p <= 0f) continue
                val rr = r * (0.42f + 0.6f * p)
                val col = if (k == 1) Gold else HotRod
                drawCircle(col.copy(alpha = (1f - p) * 0.8f), rr, c, style = Stroke((6f - 4f * p) * px))
            }
            drawCircle(Brush.radialGradient(listOf(HotRod.copy(alpha = 0.45f * heat), Gold.copy(alpha = 0.15f * heat), Color.Transparent), c, r), r, c)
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
        val heart = cooled(Color(0xFFFFE6BF), Color(0xFFE6FAFF), cool)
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

private fun now(): String = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.UK).format(java.util.Date())

private fun DrawScope.arcs(c: Offset, radius: Float, color: Color, width: Float, angle: Float, segs: List<Pair<Float, Float>>) {
    rotate(angle, c) {
        segs.forEach { (start, sweep) ->
            drawArc(color, start, sweep, false, Offset(c.x - radius, c.y - radius), Size(radius * 2, radius * 2), style = Stroke(width, cap = StrokeCap.Butt))
        }
    }
}

private fun DrawScope.ticks(c: Offset, radius: Float, count: Int, color: Color, angle: Float, every: Int) {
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
private fun DrawScope.segments(c: Offset, radius: Float, color: Color, count: Int, angle: Float, width: Float) {
    val sweep = 360f / count
    rotate(angle, c) {
        for (i in 0 until count) {
            drawArc(color.copy(alpha = 0.85f), i * sweep + 4f, sweep - 8f, false, Offset(c.x - radius, c.y - radius), Size(radius * 2, radius * 2), style = Stroke(width))
        }
    }
}

fun knowledgeLabel(k: Knowledge) = when (k) {
    Knowledge.Missing -> "NOT INSTALLED"
    Knowledge.Off -> "OFF"
    Knowledge.Installing -> "INSTALLING"
    Knowledge.Loading -> "LOADING"
    Knowledge.Online -> "ONLINE"
    Knowledge.Fault -> "FAULT"
}

/** Swallows haptic feedback (see the core's long press). */
private object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {}
}
