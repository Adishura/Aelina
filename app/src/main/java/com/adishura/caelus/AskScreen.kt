package com.adishura.caelus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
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

/** Ask Aelina anything; the knowledge core answers offline and Aelina says the answer. */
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
    onDeepThink: (Boolean) -> Unit = {},
    onThinkBudget: (Int) -> Unit = {},
) {
    var text by rememberSaveable { mutableStateOf("") }
    val online = state.knowledge == Knowledge.Online
    val busy = state.mode == Mode.Thinking || state.mode == Mode.Speaking

    @Composable
    fun asker(modifier: Modifier, fill: Boolean) = Column(modifier) {
        PanelTitle("ASK AELINA")
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(400) },
            placeholder = { Text(if (online) "Why do insects have six legs?" else "Install the knowledge core to ask questions →", color = Dim) },
            textStyle = MaterialTheme.typography.titleLarge.copy(color = Pale, fontWeight = FontWeight.Light),
            minLines = 2, maxLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Bracket(onClick = { if (online && text.isNotBlank()) onAsk(text) }) {
                Text(if (state.mode == Mode.Thinking) "ANALYSING…" else "ASK", color = if (online) Gold else Dim, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.5.sp)
            }
            if (busy) Bracket(onClick = onStop) { Text("STOP", color = Ember, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.5.sp) }
            Bracket(onClick = { text = "" }) { Text("CLEAR", color = Dim, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.5.sp) }
            Bracket(onClick = { onDeepThink(!state.deepThink) }) {
                Text(if (state.deepThink) "DEEP THINK ON" else "DEEP THINK OFF", color = if (state.deepThink) Gold else Muted, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.5.sp)
            }
        }
        if (state.deepThink) {
            Spacer(Modifier.height(18.dp))
            DepthWheel(state.thinkBudget, onThinkBudget)
        }
        // Examples help before the first question; after that the answer gets the space.
        if (online && state.question.isBlank()) {
            Spacer(Modifier.height(20.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EXAMPLES.forEach { q ->
                    Bracket(onClick = { text = q; onAsk(q) }) { Text(q, color = Muted, fontSize = 14.sp) }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        // Wide: the answer scrolls in its own space. Narrow: the whole screen scrolls instead.
        Column(if (fill) Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()) else Modifier.fillMaxWidth()) {
            if (state.question.isNotBlank()) {
                Text("Asked  ›  " + state.question, color = Gold, fontSize = 14.sp)
                Spacer(Modifier.height(14.dp))
                Text(
                    state.answer.ifBlank { "Analysing…" },
                    color = Pale, fontSize = if (fill) 22.sp else 19.sp, fontWeight = FontWeight.Light, lineHeight = if (fill) 32.sp else 28.sp,
                )
            } else {
                Text(
                    "Answers appear here and Aelina reads them aloud. On the Core screen, tap the core and say “Question”, then ask, or hold the core to talk freely.",
                    color = Muted, fontSize = 15.sp,
                )
            }
        }
    }

    // The model is one quiet status line; its settings open only when asked for (or when it needs attention).
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    val needsAttention = state.modelMb == 0 || state.knowledge == Knowledge.Fault ||
        state.knowledge == Knowledge.Installing || state.knowledge == Knowledge.Loading || state.crashNote.isNotBlank()
    val showSettings = settingsOpen || needsAttention

    Column(if (wide) Modifier.fillMaxSize() else Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ModelBar(state, showSettings, canClose = !needsAttention) { settingsOpen = !settingsOpen }
        if (showSettings) {
            Spacer(Modifier.height(24.dp))
            CorePanel(state, onPick, onToggle, onRemove, if (wide) Modifier.widthIn(max = 520.dp) else Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(32.dp))
        if (wide) asker(Modifier.weight(1f).fillMaxWidth().widthIn(max = 1000.dp), fill = true)
        else asker(Modifier.fillMaxWidth(), fill = false)
    }
}

/** One line: which model, whether it's online, and a link to its settings. */
@Composable
private fun ModelBar(state: CaelusState, open: Boolean, canClose: Boolean, onToggle: () -> Unit) {
    val online = state.knowledge == Knowledge.Online
    Row(
        Modifier.fillMaxWidth().clickable(enabled = canClose, onClick = onToggle).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).background(if (online) Gold else Muted, RoundedCornerShape(50)))
        Spacer(Modifier.width(10.dp))
        Text(
            (if (state.modelMb > 0) state.modelName.ifBlank { "MODEL" } else "NO MODEL") + "  ·  " + knowledgeLabel(state.knowledge),
            color = if (online) Pale else Muted, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 1.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        if (canClose) Text(if (open) "Close" else "Model settings", color = Muted, fontSize = 13.sp)
    }
}

/** Status of the knowledge core and the buttons to install, switch off or remove it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CorePanel(state: CaelusState, onPick: () -> Unit, onToggle: (Boolean) -> Unit, onRemove: () -> Unit, modifier: Modifier) {
    var confirm by remember { mutableStateOf(false) }
    val k = state.knowledge
    val working = k == Knowledge.Installing || k == Knowledge.Loading
    val installed = state.modelMb > 0
    Column(modifier, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        PanelTitle("KNOWLEDGE CORE")
        Readout("MODEL", if (installed) "${state.modelName.ifBlank { "MODEL" }}  ·  ${state.modelMb} MB" else "NONE", installed)
        Readout("RUNS ON", "${state.brainBackend.ifBlank { "--" }}  ·  OFFLINE", state.brainBackend.isNotBlank())
        Readout("DEEP THINK", if (state.deepThink) "ON  ·  ${state.thinkBudget} TOKENS" else "OFF", state.deepThink)
        Readout("NOTES", if (state.notes.isEmpty()) "NONE" else "%d FROM PROTOCOLS".format(state.notes.size), state.notes.isNotEmpty())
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
        FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Bracket(onClick = { if (!working) onPick() }) {
                Text(if (installed) "REPLACE MODEL" else "LOAD MODEL FILE", color = if (working) Dim else Gold, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 1.sp)
            }
            if (installed && !working) {
                Bracket(onClick = { onToggle(!state.knowledgeOn) }) {
                    Text(if (state.knowledgeOn) "SWITCH OFF" else "SWITCH ON", color = Gold, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 1.sp)
                }
            }
        }
        if (installed && !working) {
            Bracket(onClick = { confirm = true }) { Text("REMOVE MODEL", color = Ember, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 1.sp) }
        }
        if (!installed) {
            Text(
                "Setup, once (no sign-in needed):\n" +
                    "1. On huggingface.co open litert-community/gemma-4-E2B-it-litert-lm → Files.\n" +
                    "2. Download gemma-4-E2B-it.litertlm (2.5 GB) and copy it to the panel.\n" +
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

/**
 * Deep think depth: how much Aelina may reason before answering, from [Brain.MIN_THINK] (quicker)
 * to [Brain.MAX_THINK] tokens (more careful). Snaps to steps of [Brain.THINK_STEP].
 */
@Composable
private fun DepthWheel(tokens: Int, onChange: (Int) -> Unit) {
    var drag by remember { mutableFloatStateOf(tokens.toFloat()) }
    LaunchedEffect(tokens) { drag = tokens.toFloat() }
    val shown = drag.toInt()
    Column(Modifier.widthIn(max = 520.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("DEPTH", color = Gold, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 2.sp)
            Spacer(Modifier.weight(1f))
            Text("$shown TOKENS", color = Pale, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 1.sp)
        }
        Slider(
            value = drag,
            onValueChange = { drag = it },
            onValueChangeFinished = { onChange(drag.toInt()) },
            valueRange = Brain.MIN_THINK.toFloat()..Brain.MAX_THINK.toFloat(),
            steps = (Brain.MAX_THINK - Brain.MIN_THINK) / Brain.THINK_STEP - 1,
            colors = SliderDefaults.colors(
                thumbColor = Gold, activeTrackColor = Gold, inactiveTrackColor = Line,
                activeTickColor = Night, inactiveTickColor = Dim,
            ),
        )
        Row {
            Text("QUICKER", color = Dim, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp)
            Spacer(Modifier.weight(1f))
            Text("MORE CAREFUL", color = Dim, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp)
        }
    }
}
