package com.adishura.caelus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Ask Caelus anything; the knowledge core answers offline and Caelus says the answer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AskScreen(
    state: CaelusState,
    wide: Boolean,
    onAsk: (String) -> Unit,
    onStop: () -> Unit,
    onPick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val online = state.knowledge == Knowledge.Online
    val busy = state.mode == Mode.Thinking || state.mode == Mode.Speaking

    @Composable
    fun asker(modifier: Modifier) = Column(modifier) {
        PanelTitle("ASK CAELUS")
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(400) },
            placeholder = { Text(if (online) "Why do insects have six legs?" else "Install the knowledge core to ask questions →", color = Dim) },
            textStyle = MaterialTheme.typography.titleLarge.copy(color = Pale, fontWeight = FontWeight.Light),
            minLines = 2, maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Bracket(onClick = { if (online && text.isNotBlank()) onAsk(text) }) {
                Text(if (state.mode == Mode.Thinking) "ANALYSING…" else "ASK", color = if (online) Gold else Dim, fontFamily = Mono, fontSize = 14.sp, letterSpacing = 3.sp)
            }
            if (busy) Bracket(onClick = onStop) { Text("STOP", color = Ember, fontFamily = Mono, fontSize = 14.sp, letterSpacing = 3.sp) }
            Bracket(onClick = { text = "" }) { Text("CLEAR", color = Dim, fontFamily = Mono, fontSize = 14.sp, letterSpacing = 3.sp) }
        }
        if (online) {
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                EXAMPLES.forEach { q ->
                    Bracket(onClick = { text = q; onAsk(q) }) { Text(q, color = Dim, fontSize = 13.sp) }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            if (state.question.isNotBlank()) {
                Text("QUERY  ›  " + state.question.uppercase(), color = Gold, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    state.answer.ifBlank { "Analysing…" },
                    color = Pale, fontSize = 22.sp, fontWeight = FontWeight.Light, lineHeight = 32.sp,
                )
            } else {
                Text(
                    "Answers appear here and Caelus reads them aloud. On the Core screen, tap the core and say “Question”, then ask.",
                    color = Dim, fontSize = 15.sp,
                )
            }
        }
    }

    if (wide) {
        Row(Modifier.fillMaxSize()) {
            asker(Modifier.weight(1.5f).fillMaxHeight().padding(end = 24.dp))
            CorePanel(state, onPick, onToggle, onRemove, Modifier.width(340.dp).fillMaxHeight())
        }
    } else {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            CorePanel(state, onPick, onToggle, onRemove, Modifier.fillMaxWidth())
            Spacer(Modifier.height(20.dp))
            asker(Modifier.height(520.dp).fillMaxWidth())
        }
    }
}

/** Status of the knowledge core and the buttons to install, switch off or remove it. */
@Composable
private fun CorePanel(state: CaelusState, onPick: () -> Unit, onToggle: (Boolean) -> Unit, onRemove: () -> Unit, modifier: Modifier) {
    var confirm by remember { mutableStateOf(false) }
    val k = state.knowledge
    val working = k == Knowledge.Installing || k == Knowledge.Loading
    val installed = state.modelMb > 0
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PanelTitle("KNOWLEDGE CORE")
        Readout("STATUS", knowledgeLabel(k), k == Knowledge.Online)
        Readout("MODEL", if (installed) "GEMMA 3 1B  ·  ${state.modelMb} MB" else "NONE", installed)
        Readout("RUNS ON", "CPU  ·  OFFLINE", true)
        if (k == Knowledge.Installing) {
            LinearProgressIndicator(progress = { state.installProgress }, modifier = Modifier.fillMaxWidth(), color = Gold, trackColor = Line)
            Text("Copying model  ·  %d%%".format((state.installProgress * 100).toInt()), color = Dim, fontFamily = Mono, fontSize = 12.sp)
        }
        if (k == Knowledge.Loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = Gold, trackColor = Line)
            Text("Loading into memory, about 10 seconds…", color = Dim, fontFamily = Mono, fontSize = 12.sp)
        }
        if (state.knowledgeNote.isNotBlank()) Text(state.knowledgeNote, color = Ember, fontSize = 13.sp)
        if (state.crashNote.isNotBlank()) Text(state.crashNote, color = Ember, fontSize = 13.sp)
        if (k == Knowledge.Unsupported) {
            Text("This device has a 32-bit processor. The knowledge core needs 64-bit ARM.", color = Ember, fontSize = 13.sp)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Bracket(onClick = { if (!working) onPick() }) {
                    Text(if (installed) "REPLACE MODEL" else "LOAD MODEL FILE", color = if (working) Dim else Gold, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 2.sp)
                }
                if (installed && !working) {
                    Bracket(onClick = { onToggle(!state.knowledgeOn) }) {
                        Text(if (state.knowledgeOn) "SWITCH OFF" else "SWITCH ON", color = Gold, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 2.sp)
                    }
                }
            }
            if (installed && !working) {
                Bracket(onClick = { confirm = true }) { Text("REMOVE MODEL", color = Ember, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 2.sp) }
            }
        }
        if (!installed && k != Knowledge.Unsupported) {
            Text(
                "Setup, once:\n" +
                    "1. Sign in at huggingface.co and accept the Gemma licence on litert-community/Gemma3-1B-IT.\n" +
                    "2. Download gemma3-1b-it-int4.litertlm (529 MB) and copy it to the panel.\n" +
                    "3. Tap LOAD MODEL FILE and pick it.",
                color = Dim, fontSize = 13.sp, lineHeight = 19.sp,
            )
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Remove the model?") },
            text = { Text("Frees ${state.modelMb} MB. You can load it again later.") },
            confirmButton = { TextButton(onClick = { confirm = false; onRemove() }) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
        )
    }
}

private val EXAMPLES = listOf(
    "What is photosynthesis?",
    "Why do insects have six legs?",
    "How does DNA copy itself?",
)
