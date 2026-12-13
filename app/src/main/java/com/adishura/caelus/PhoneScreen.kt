package com.adishura.caelus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * This phone is Aelina's mic: it shows whether the panel is found and listening, how loud the mic is,
 * and three buttons that work like the gauntlet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhoneMicScreen(
    state: PhoneMicState,
    onStart: () -> Unit,
    onCommand: (Link.Cmd) -> Unit,
    onExit: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Night).drawBehind { backdrop() }) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 28.dp, vertical = 28.dp).verticalScroll(rememberScrollState()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(Ember))
                Spacer(Modifier.width(10.dp))
                Text("AELINA", color = Pale, fontFamily = Mono, fontSize = 15.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("PHONE MIC", color = Gold, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 2.sp)
            }
            Spacer(Modifier.height(40.dp))

            PanelTitle("STATUS")
            Spacer(Modifier.height(18.dp))
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Readout("MIC", if (state.running) "ON" else "OFF", state.running)
                Readout("PANEL", state.panel ?: if (state.running) "SEARCHING…" else "--", state.panel != null)
                Readout("SENDING", if (state.sending) "YES · PANEL LISTENING" else "NO", state.sending)
                Readout("NOISE SUPPRESSION", if (!state.running) "--" else if (state.suppressor) "ON" else "NOT ON THIS PHONE", state.suppressor)
            }
            Spacer(Modifier.height(20.dp))
            Meter(if (state.running) state.level else Mic.SILENT, state.sending)
            if (state.error.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Text(state.error, color = Ember, fontSize = 14.sp)
            }

            Spacer(Modifier.height(40.dp))
            PanelTitle("CONTROLS")
            Spacer(Modifier.height(18.dp))
            if (!state.running) {
                Bracket(onClick = onStart) { Text("START PHONE MIC", color = Gold, fontFamily = Mono, fontSize = 16.sp, letterSpacing = 2.sp) }
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Bracket(onClick = { onCommand(Link.Cmd.Listen) }) { Text("LISTEN", color = Gold, fontFamily = Mono, fontSize = 16.sp, letterSpacing = 2.sp) }
                    Bracket(onClick = { onCommand(Link.Cmd.Converse) }) { Text("CONVERSE", color = Gold, fontFamily = Mono, fontSize = 16.sp, letterSpacing = 2.sp) }
                    Bracket(onClick = { onCommand(Link.Cmd.Stop) }) { Text("STOP", color = Ember, fontFamily = Mono, fontSize = 16.sp, letterSpacing = 2.sp) }
                }
            }

            Spacer(Modifier.height(40.dp))
            Text(
                "Keep this phone on the same Wi-Fi as the panel, or have the panel join this phone's hotspot. " +
                    "Clip the earphone mic near your collar. On the panel: Protocols → Settings → Microphone → Phone. " +
                    "The screen can be switched off; the mic keeps working until you stop it.",
                color = Muted, fontSize = 14.sp, lineHeight = 22.sp,
            )
            Spacer(Modifier.height(32.dp))
            Bracket(onClick = onExit) { Text("LEAVE PHONE MIC MODE", color = Muted, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.5.sp) }
        }
    }
}

/** A slim level bar: gold while idle, ice blue while the panel is listening. */
@Composable
private fun Meter(db: Float, live: Boolean) {
    // -70 dB (quiet) to -10 dB (loud) fills the bar.
    val fill = ((db + 70f) / 60f).coerceIn(0f, 1f)
    Box(Modifier.fillMaxWidth().height(6.dp).background(Line)) {
        Box(Modifier.fillMaxWidth(fill).height(6.dp).background(if (live) IceGold else Gold))
    }
}
