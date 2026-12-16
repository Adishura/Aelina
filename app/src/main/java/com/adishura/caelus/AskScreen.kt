package com.adishura.caelus

import com.adishura.design.*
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
    onPick: (Slot) -> Unit,
    onRemove: (Slot) -> Unit,
    onDeepThink: (Boolean) -> Unit = {},
    onThinkBudget: (Int) -> Unit = {},
    onSlot: (Slot) -> Unit = {},
    onGpu: (Boolean) -> Unit = {},
) {
    val smartSlot = state.slot == Slot.Smart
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
            textStyle = MaterialTheme.typography.titleLarge.copy(color = Pale, fontWeight = Reading),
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
            // Deep think belongs to the SMART model only.
            if (smartSlot) Bracket(onClick = { onDeepThink(!state.deepThink) }) {
                Text(if (state.deepThink) "DEEP THINK ON" else "DEEP THINK OFF", color = if (state.deepThink) Gold else Muted, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.5.sp)
            }
        }
        if (smartSlot && state.deepThink) {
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
                    color = Pale, fontSize = if (fill) 22.sp else 19.sp, fontWeight = Reading, lineHeight = if (fill) 32.sp else 28.sp,
                )
                // One quiet line: how long the first words took, on which model and processor.
                if (state.answerSecs > 0f) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "%.1f s  ·  %s  ·  %s".format(state.answerSecs, state.slot.name.uppercase(), state.brainBackend.ifBlank { "--" }),
                        color = Dim, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp,
                    )
                }
            } else {
                Text(
                    "Answers appear here and Aelina reads them aloud. On the Core screen, tap the core and say “Question”, then ask, or hold the core to talk freely.",
                    color = Muted, fontSize = 15.sp,
                )
            }
        }
    }

    // The model is two quiet lines; its settings open in their own window, never pushing the question aside.
    var settingsOpen by rememberSaveable { mutableStateOf(false) }

    Column(if (wide) Modifier.fillMaxSize() else Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ModelBar(state, onSlot = onSlot) { settingsOpen = true }
        ModelProgress(state)
        Spacer(Modifier.height(32.dp))
        if (wide) asker(Modifier.weight(1f).fillMaxWidth().widthIn(max = 1000.dp), fill = true)
        else asker(Modifier.fillMaxWidth(), fill = false)
    }
    if (settingsOpen) ModelsDialog(state, onPick, onRemove, onGpu) { settingsOpen = false }
}

/** Copying or loading progress, and any fault, under the model line; nothing when all is well. */
@Composable
private fun ModelProgress(state: CaelusState) {
    val k = state.knowledge
    if (k == Knowledge.Installing || k == Knowledge.Loading) {
        Spacer(Modifier.height(12.dp))
        if (k == Knowledge.Installing) {
            LinearProgressIndicator(progress = { state.installProgress }, modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(), color = Gold, trackColor = Line)
        } else {
            LinearProgressIndicator(modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(), color = Gold, trackColor = Line)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (k == Knowledge.Installing) "Copying model  ·  %d%%".format((state.installProgress * 100).toInt()) else "Loading into memory, about 10 seconds…",
            color = Dim, fontFamily = Mono, fontSize = 11.sp,
        )
    }
    val fault = state.knowledgeNote.ifBlank { state.crashNote }
    if (fault.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        Text(fault, color = Ember, fontSize = 13.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The model, in two quiet lines: the FAST | SMART switch with a link to Model settings, then
 * which model is in use, where it runs and whether it's online.
 */
@Composable
private fun ModelBar(state: CaelusState, onSlot: (Slot) -> Unit, onSettings: () -> Unit) {
    val online = state.knowledge == Knowledge.Online
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SlotTab("FAST", state.slot == Slot.Fast) { onSlot(Slot.Fast) }
            Text("|", color = Line, fontFamily = Mono, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp))
            SlotTab("SMART", state.slot == Slot.Smart) { onSlot(Slot.Smart) }
            Spacer(Modifier.weight(1f))
            Text(
                "Model settings", color = if (state.modelMb == 0) Gold else Muted, fontSize = 13.sp,
                modifier = Modifier.clickable(onClick = onSettings).padding(vertical = 8.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).background(if (online) Gold else Muted, RoundedCornerShape(50)))
            Spacer(Modifier.width(10.dp))
            val parts = listOfNotNull(
                if (state.modelMb > 0) state.modelName.ifBlank { "MODEL" } else "NO MODEL",
                state.brainBackend.takeIf { online && it.isNotBlank() },
                knowledgeLabel(state.knowledge),
            )
            Text(
                parts.joinToString("  ·  "), color = if (online) Pale else Muted, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One side of the FAST | SMART switch: gold when chosen, dim otherwise. */
@Composable
private fun SlotTab(label: String, on: Boolean, onClick: () -> Unit) {
    Text(
        label, color = if (on) Gold else Dim, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 2.sp,
        modifier = Modifier.clickable(onClick = onClick).padding(vertical = 8.dp),
    )
}

/** Model settings: the two slots, and whether the GPU may be used. */
@Composable
private fun ModelsDialog(
    state: CaelusState, onPick: (Slot) -> Unit, onRemove: (Slot) -> Unit, onGpu: (Boolean) -> Unit, onClose: () -> Unit,
) {
    var confirm by remember { mutableStateOf<Slot?>(null) }
    val working = state.knowledge == Knowledge.Installing || state.knowledge == Knowledge.Loading
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Model settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Section("MODELS", first = true)
                SlotRow("FAST", state.fastSlot, working, { onClose(); onPick(Slot.Fast) }, { confirm = Slot.Fast })
                SlotRow("SMART", state.smartSlot, working, { onClose(); onPick(Slot.Smart) }, { confirm = Slot.Smart })
                if (state.fastSlot.mb == 0 || state.smartSlot.mb == 0) {
                    Text(
                        "Models are .litertlm files from litert-community on huggingface.co. FAST: a small one, such as " +
                            "Gemma 3 1B. SMART: gemma-4-E2B-it.litertlm (2.5 GB). Copy the file to this device, then tap LOAD.",
                        color = Dim, fontSize = 13.sp, lineHeight = 19.sp,
                    )
                }
                Section("PROCESSOR")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SlotTab("GPU", state.gpuOn) { if (!state.gpuOn) onGpu(true) }
                    Text("|", color = Line, fontFamily = Mono, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp))
                    SlotTab("CPU", !state.gpuOn) { if (state.gpuOn) onGpu(false) }
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (state.brainBackend.isBlank()) "NOT LOADED" else "RUNNING ON ${state.brainBackend}",
                        color = Muted, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp,
                    )
                }
                Text(
                    when {
                        state.gpuNote.isNotBlank() -> "The GPU could not run the model: ${state.gpuNote} Tap GPU to try again."
                        state.gpuOn -> "Uses the GPU when this device can, and the CPU when it can't."
                        else -> "Always uses the CPU: slower, but works everywhere."
                    },
                    color = if (state.gpuNote.isNotBlank()) Ember else Dim, fontSize = 13.sp, lineHeight = 19.sp,
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } },
    )
    confirm?.let { slot ->
        val info = if (slot == Slot.Fast) state.fastSlot else state.smartSlot
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text("Remove the ${slot.name.uppercase()} model?") },
            text = { Text("Frees ${info.mb} MB. You can load it again later.") },
            confirmButton = { TextButton(onClick = { confirm = null; onRemove(slot) }) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

/** One model slot on one line: its name and size on the left, LOAD or REPLACE and REMOVE on the right. */
@Composable
private fun SlotRow(label: String, info: SlotInfo, working: Boolean, onLoad: () -> Unit, onRemove: () -> Unit) {
    val installed = info.mb > 0
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Gold, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                if (installed) "${info.name.ifBlank { "MODEL" }}  ·  ${info.mb} MB" else "Empty",
                color = if (installed) Pale else Dim, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            if (installed) "REPLACE" else "LOAD", color = if (working) Dim else Gold, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp,
            modifier = Modifier.clickable(enabled = !working, onClick = onLoad).padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
        )
        if (installed) {
            Text(
                "REMOVE", color = if (working) Dim else Ember, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp,
                modifier = Modifier.clickable(enabled = !working, onClick = onRemove).padding(start = 18.dp, top = 10.dp, bottom = 10.dp),
            )
        }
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
