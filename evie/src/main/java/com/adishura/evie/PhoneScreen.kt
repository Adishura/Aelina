package com.adishura.evie

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.foundation.Canvas
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adishura.design.HoldIcon
import com.adishura.design.HoloCore
import com.adishura.design.Line
import com.adishura.design.Ember
import com.adishura.design.Mono
import com.adishura.design.Muted
import com.adishura.design.NoHaptics
import com.adishura.design.Night
import com.adishura.design.Pale
import com.adishura.design.Palette
import com.adishura.design.Reading
import com.adishura.design.AelinaTheme
import com.adishura.design.CoreMark
import com.adishura.design.CoreTint
import com.adishura.design.backdrop
import com.adishura.design.corners
import com.adishura.design.powerGlyph
import com.adishura.design.themeGlyph
import com.adishura.link.Link
import kotlin.math.min

/**
 * Evie's colours: Aelina's design with purple in place of gold, turning white while the panel
 * listens (where Aelina turns ice blue). On paper, light mode, "white" is a pale silver so the
 * rings stay visible.
 */
private val Purple: Color get() = if (Palette.light) Color(0xFF6A3FC8) else Color(0xFFB47CFF)
private val Violet: Color get() = if (Palette.light) Color(0xFF5A2DB0) else Color(0xFF7C4DFF)
private val Listen: Color get() = if (Palette.light) Color(0xFF8E88A6) else Color(0xFFFFFFFF)
private val ListenPale: Color get() = if (Palette.light) Color(0xFF3B3550) else Color(0xFFFFFFFF)

private fun evieTint() = CoreTint(
    ring = Purple, glow = Violet,
    flare = if (Palette.light) Color(0xFFA0249B) else Color(0xFFE040FB),
    heart = if (Palette.light) Color(0xFFE6DAFF) else Color(0xFFEBDDFF),
    iceRing = Listen, iceGlow = if (Palette.light) Color(0xFFB4AFC6) else Color(0xFFDCD6EE),
    iceCore = Listen, iceHeart = Color(0xFFFFFFFF),
)

/** Evie's voice settings, as the screen shows them. */
data class VoicePrefs(val you: String = "sir", val quiet: Boolean = false, val earOnly: Boolean = false)

/** What Evie is doing, in the words the header and caption use. */
private enum class Phase(val label: String, val line: String) {
    Off("OFF", "Evie is off. Tap the core to start."),
    Searching("SEARCHING", "Looking for Aelina's panel on this Wi-Fi…"),
    Linked("LINKED", "Linked to the panel. Tap the core to listen."),
    Busy("BUSY", "Aelina is using another remote. Evie connects when it is free."),
    Listening("LISTENING", "Aelina is listening. Speak now."),
}

private fun phase(s: PhoneMicState) = when {
    !s.running -> Phase.Off
    s.sending -> Phase.Listening
    s.panel != null && s.busyWith != null -> Phase.Busy
    s.panel != null -> Phase.Linked
    else -> Phase.Searching
}

/**
 * Evie's one screen, in Aelina's design: the same header with the Core logo and the two hold
 * buttons (light or dark mode, power), the same holographic core, and the same caption frame.
 * The core works like Aelina's: tap to listen, hold to converse. Stop ends listening or a
 * conversation, like the gauntlet's stop key.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhoneMicScreen(
    state: PhoneMicState,
    onStart: () -> Unit,
    onCommand: (Link.Cmd) -> Unit,
    onTheme: () -> Unit = {},
    onPower: () -> Unit = {},
    prefs: VoicePrefs = VoicePrefs(),
    onPrefs: (VoicePrefs) -> Unit = {},
    /** For screenshots: start with Voice settings open. */
    openSettings: Boolean = false,
) {
    var settingsOpen by remember { mutableStateOf(openSettings) }
    val p = phase(state)
    val cool by animateFloatAsState(if (p == Phase.Listening) 1f else 0f, tween(650, easing = FastOutSlowInEasing), label = "cool")
    Box(Modifier.fillMaxSize().background(Night).drawBehind { backdrop(cool, Listen) }) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 20.dp)) {
            Header(p, prefs.quiet, onTheme, onPower, onSettings = { settingsOpen = true })
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                var taps by remember { mutableIntStateOf(0) }
                val side = min(maxWidth.value * 1.04f, maxHeight.value * 0.96f).dp
                // No haptic tick on hold, as on the panel.
                CompositionLocalProvider(LocalHapticFeedback provides NoHaptics) {
                    HoloCore(
                        listening = p == Phase.Listening,
                        tint = evieTint(),
                        // The core pulses while Evie speaks, as Aelina's does.
                        active = p == Phase.Listening || state.speaking,
                        taps = taps,
                        readouts = listOf(
                            "PANEL" to (state.panel ?: if (state.running) "SEARCHING" else "--"),
                            "STATE" to p.label,
                            "MIC" to if (state.running) "ON" else "OFF",
                            "POWER" to power(state),
                        ),
                        modifier = Modifier
                            .size(side)
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() }, indication = null,
                                onLongClick = { taps++; if (state.running) onCommand(Link.Cmd.Converse) else onStart() },
                            ) { taps++; if (state.running) onCommand(Link.Cmd.Listen) else onStart() },
                    )
                }
            }
            Caption(state, p, cool, onStop = { onCommand(Link.Cmd.Stop) })
        }
    }
    if (settingsOpen) SettingsDialog(prefs, onPrefs, onClose = { settingsOpen = false })
}

/** "82% · CHARGING", live. */
private fun power(s: PhoneMicState) = when {
    s.battery < 0 -> "--"
    s.charging -> "${s.battery}% · CHARGING"
    else -> "${s.battery}%"
}

/** Aelina's header: the Core logo and name, the status, then the two hold-to-act buttons. */
@Composable
private fun Header(p: Phase, quiet: Boolean, onTheme: () -> Unit, onPower: () -> Unit, onSettings: () -> Unit) {
    val t = rememberInfiniteTransition(label = "bar")
    val blink by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "blink")
    var hint by remember { mutableStateOf("") }
    LaunchedEffect(hint) { if (hint.isNotEmpty()) { kotlinx.coroutines.delay(1800); hint = "" } }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CoreMark(18.dp, ring = Purple, inner = Violet, dot = Pale)
            Spacer(Modifier.width(10.dp))
            Text("EVIE", color = Pale, fontFamily = Mono, fontSize = 15.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.weight(1f))
            val color = when (p) { Phase.Listening -> Listen; Phase.Linked -> Purple; else -> Muted }
            Text(
                if (hint.isNotEmpty()) hint else "● " + p.label,
                color = if (hint.isNotEmpty()) Muted else color.copy(alpha = if (p == Phase.Listening || p == Phase.Searching) 0.4f + 0.6f * blink else 1f),
                fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp, maxLines = 1, softWrap = false,
            )
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (quiet) "QUIET MODE" else "VOICE REMOTE FOR AELINA", color = Muted, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.5.sp, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(44.dp).semantics { contentDescription = "Voice settings" }.clickable(onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) { Canvas(Modifier.size(20.dp)) { slidersGlyph(Muted, 1.5.dp.toPx()) } }
            Box(Modifier.width(1.dp).height(24.dp).background(Line))
            Spacer(Modifier.width(8.dp))
            val moon by animateFloatAsState(if (Palette.light) 0f else 1f, tween(450, easing = FastOutSlowInEasing), label = "moon")
            HoldIcon(
                label = if (Palette.light) "Light mode. Hold for dark mode" else "Dark mode. Hold for light mode", compact = true,
                onTap = { hint = if (Palette.light) "HOLD FOR DARK" else "HOLD FOR LIGHT" }, onHold = onTheme,
            ) { c, w -> themeGlyph(c, w, moon) }
            HoldIcon(
                label = "Power. Hold to stop Evie and close", compact = true,
                onTap = { hint = "HOLD TO POWER OFF" }, onHold = onPower,
            ) { c, w -> powerGlyph(c, w) }
        }
    }
}

/** The caption frame under the core, as on the panel: what is happening, the mic level, and Stop. */
@Composable
private fun Caption(state: PhoneMicState, p: Phase, cool: Float, onStop: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .drawBehind { corners(lerp(Purple, Listen, cool).copy(alpha = 0.5f), 12.dp.toPx(), 1.dp.toPx()) }
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            when {
                state.error.isNotBlank() -> state.error
                p == Phase.Busy -> "Aelina is connected to ${state.busyWith}. Evie connects when it is free."
                else -> p.line
            },
            color = if (state.error.isNotBlank()) Ember else lerp(Pale, ListenPale, cool),
            fontSize = 18.sp, fontWeight = Reading, textAlign = TextAlign.Center, lineHeight = 26.sp,
        )
        Meter(if (state.running) state.level else Level.SILENT, p == Phase.Listening)
        Text(
            when (p) {
                Phase.Off, Phase.Searching -> "Same Wi-Fi as the panel. Aelina switches to Evie's mic by herself."
                Phase.Busy -> "One remote at a time: Evie or Veronica."
                else -> "Tap the core · hold to converse"
            } + if (state.running) "\nNoise suppression " + if (state.suppressor) "on" else "not on this phone" else "",
            color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 18.sp,
        )
        if (state.running) {
            Text(
                "STOP", color = Ember, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 2.sp,
                modifier = Modifier
                    .clickable(onClick = onStop)
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
    }
}

/** A slim level bar: purple while idle, white while the panel is listening. */
@Composable
private fun Meter(db: Float, live: Boolean) {
    // -70 dB (quiet) to -10 dB (loud) fills the bar.
    val fill = ((db + 70f) / 60f).coerceIn(0f, 1f)
    Box(Modifier.fillMaxWidth().height(4.dp).background(Line)) {
        Box(Modifier.fillMaxWidth(fill).height(4.dp).background(if (live) Listen else Purple))
    }
}

/** Three sliders: the settings button. */
private fun DrawScope.slidersGlyph(c: Color, w: Float) {
    val s = size.minDimension
    listOf(0.25f to 0.35f, 0.5f to 0.7f, 0.75f to 0.45f).forEach { (y, knob) ->
        drawLine(c, Offset(s * 0.12f, s * y), Offset(s * 0.88f, s * y), w, StrokeCap.Round)
        drawCircle(Night, s * 0.09f, Offset(s * knob, s * y))
        drawCircle(c, s * 0.09f, Offset(s * knob, s * y), style = Stroke(w))
    }
}

/**
 * Aelina's theme in Evie's colours: dialogs, switches, chips and text fields in purple instead of
 * gold, on a faintly violet surface.
 */
@Composable
fun EvieTheme(content: @Composable () -> Unit) = AelinaTheme {
    val base = MaterialTheme.colorScheme
    val light = Palette.light
    MaterialTheme(
        colorScheme = base.copy(
            primary = Purple,
            onPrimary = if (light) Color.White else Color(0xFF1A0F2A),
            secondaryContainer = if (light) Color(0xFFE9DEFA) else Color(0xFF2E2242),
            onSecondaryContainer = if (light) Color(0xFF2A1A4A) else Color(0xFFEBDDFF),
            surfaceContainerHigh = if (light) Color(0xFFFCFAFF) else Color(0xFF16111E),
            surfaceContainerHighest = if (light) Color(0xFFEDE7F5) else Color(0xFF2A2236),
            outline = if (light) Color(0xFFB9AED0) else Color(0xFF4A3D60),
            outlineVariant = if (light) Color(0xFFDCD3EA) else Color(0xFF30283E),
            onSurface = Pale,
            onSurfaceVariant = Muted,
        ),
        content = content,
    )
}

/** How Evie addresses you, quiet mode, and earphones only. */
@Composable
private fun SettingsDialog(prefs: VoicePrefs, onPrefs: (VoicePrefs) -> Unit, onClose: () -> Unit) {
    val presets = listOf("sir", "ma'am")
    var custom by remember { mutableStateOf(prefs.you !in presets) }
    var name by remember { mutableStateOf(if (prefs.you in presets) "" else prefs.you) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Voice settings", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Label("EVIE CALLS ME")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.forEach { v ->
                        FilterChip(
                            selected = !custom && prefs.you == v,
                            onClick = { custom = false; name = ""; onPrefs(prefs.copy(you = v)) },
                            label = { Text(v.replaceFirstChar { it.uppercase() }) },
                        )
                    }
                    FilterChip(selected = custom, onClick = { custom = true }, label = { Text("Name") })
                }
                if (custom) {
                    OutlinedTextField(
                        name, { name = it.take(30); if (it.isNotBlank()) onPrefs(prefs.copy(you = it.trim())) },
                        placeholder = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                Label("SOUND")
                SwitchRow("Quiet mode", "Screen only, no voice. For exams.", prefs.quiet) { onPrefs(prefs.copy(quiet = it)) }
                SwitchRow("Only through earphones", "Silent on the speaker until earphones are in.", prefs.earOnly) { onPrefs(prefs.copy(earOnly = it)) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("DONE", fontFamily = Mono, letterSpacing = 1.5.sp) } },
    )
}

/** Small section heading inside the dialog. */
@Composable
private fun Label(text: String) =
    Text(text, color = Purple, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 2.sp)

@Composable
private fun SwitchRow(title: String, note: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Pale, fontSize = 16.sp)
            Text(note, color = Muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = on, onCheckedChange = onChange)
    }
}
