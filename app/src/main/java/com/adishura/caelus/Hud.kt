package com.adishura.caelus

import com.adishura.design.*
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.geometry.CornerRadius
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

/** 0 normally, 1 while listening; animated so the colours glide rather than jump. */
@Composable
fun rememberCool(mode: Mode): Float {
    val listening = mode == Mode.Listening || mode == Mode.Teaching
    val v by animateFloatAsState(if (listening) 1f else 0f, tween(650, easing = FastOutSlowInEasing), label = "cool")
    return v
}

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

/** Home: the core in the middle, systems on the left, the protocol count on the right. Protocol names are never shown here. */
@Composable
fun HudScreen(state: CaelusState, wide: Boolean, onListen: () -> Unit, onConverse: () -> Unit = {}) {
    Column(Modifier.fillMaxSize()) {
        if (wide) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                SystemsPanel(state, Modifier.width(240.dp).fillMaxHeight())
                CoreArea(state, onListen, onConverse, Modifier.weight(1f).fillMaxHeight())
                ProtocolsPanel(state, Modifier.width(280.dp).fillMaxHeight())
            }
        } else {
            CoreArea(state, onListen, onConverse, Modifier.weight(1f).fillMaxWidth())
        }
        Spacer(Modifier.height(24.dp))
        Transcript(state)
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

/** Protocols aren't listed on the Core screen: only how many there are. Say one to run it. */
@Composable
private fun ProtocolsPanel(state: CaelusState, modifier: Modifier) {
    Column(modifier.padding(start = 32.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        PanelTitle("PROTOCOLS  %02d".format(state.protocols.size))
        Text("Say a protocol to run it.", color = Muted, fontSize = 14.sp)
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

/** Short tag for what a protocol does: ACT opens a link, VOX replies, A+V does both. */
fun kind(p: Protocol) = when {
    p.hasLink && p.hasReply -> "A+V"
    p.hasLink -> "ACT"
    p.hasReply -> "VOX"
    else -> "" // a note-only protocol: no tag, rather than a placeholder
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

/** The holographic core for Aelina's modes (the drawing itself is shared with Evie). */
@Composable
internal fun Core(mode: Mode, taps: Int, modifier: Modifier, readouts: List<Pair<String, String>> = emptyList()) =
    HoloCore(
        listening = mode == Mode.Listening || mode == Mode.Teaching,
        active = mode == Mode.Listening || mode == Mode.Teaching || mode == Mode.Speaking || mode == Mode.Thinking,
        taps = taps, modifier = modifier, readouts = readouts,
    )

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

