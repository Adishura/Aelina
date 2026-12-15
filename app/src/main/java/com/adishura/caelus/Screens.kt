package com.adishura.caelus

import androidx.compose.foundation.clickable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material3.Switch
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---------------------------------------------------------------- Speak

/** Type anything; Aelina says it. Recent lines stay for one-tap repeats. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeakScreen(state: CaelusState, wide: Boolean, onSpeak: (String) -> Unit, onStop: () -> Unit, onForget: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val busy = state.mode == Mode.Speaking

    @Composable
    fun composer(modifier: Modifier) = Column(modifier) {
        PanelTitle("COMPOSE")
        Spacer(Modifier.height(20.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(600) },
            placeholder = { Text("Type what Aelina should say…", color = Dim) },
            textStyle = MaterialTheme.typography.titleLarge.copy(color = Pale, fontWeight = Reading),
            minLines = 4, maxLines = 8,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Text("{you} becomes “${state.address}”", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(24.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Bracket(onClick = { if (state.voiceReady || state.textOnly) onSpeak(text) }) {
                Text(if (state.thinking) "COMPOSING…" else "SPEAK", color = Gold, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.5.sp)
            }
            if (busy) Bracket(onClick = onStop) { Text("STOP", color = Ember, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.5.sp) }
            Bracket(onClick = { text = "" }) { Text("CLEAR", color = Dim, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.5.sp) }
        }
        if (!state.voiceReady && !state.textOnly) {
            Spacer(Modifier.height(14.dp))
            Text("Voice is still loading…", color = Dim, fontFamily = Mono, fontSize = 12.sp)
        }
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(24.dp))
        Transcript(state)
    }

    @Composable
    fun recent(modifier: Modifier) = Column(modifier) {
        PanelTitle("RECENT  %02d".format(state.spoken.size))
        Spacer(Modifier.height(14.dp))
        if (state.spoken.isEmpty()) {
            Text("Lines you speak appear here. Tap one to say it again.", color = Muted, fontSize = 14.sp)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.spoken, key = { it }) { line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        line, color = Pale, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).clickable { text = line; onSpeak(line) }.padding(vertical = 14.dp),
                    )
                    IconButton(onClick = { onForget(line) }) { Icon(Icons.Filled.Close, "Remove", tint = Muted) }
                }
            }
        }
    }

    if (wide) {
        Row(Modifier.fillMaxSize()) {
            composer(Modifier.weight(1.4f).fillMaxHeight().padding(end = 40.dp))
            recent(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            composer(Modifier.weight(1f).fillMaxWidth())
            Spacer(Modifier.height(32.dp))
            recent(Modifier.heightIn(max = 260.dp).fillMaxWidth())
        }
    }
}

// ---------------------------------------------------------------- Protocols

/** Everything Aelina responds to: up to 50 phrases, each with a reply, a link, or both. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProtocolsScreen(
    state: CaelusState,
    wide: Boolean,
    onSave: (Protocol) -> Boolean,
    onRemove: (Protocol, Boolean) -> Unit,
    onClearAll: (Boolean) -> Unit,
    onForgetNote: (Protocol) -> Unit,
    onRestoreNotes: (List<Protocol>) -> Int,
    onRun: (Protocol) -> Unit,
    onPreview: (String) -> Unit,
    onTeach: ((String) -> Unit) -> Unit,
    onCancelTeach: () -> Unit,
    onAddress: (String) -> Unit,
    onGauntlet: () -> Unit = {},
    onGate: (Int) -> Unit = {},
    onPhoneMic: (Boolean) -> Unit = {},
    onDeepThink: (Boolean) -> Unit = {},
    onBrainOn: (Boolean) -> Unit = {},
    onCloudRepo: (String) -> Unit = {},
    onSync: () -> Unit = {},
    data: DataActions = DataActions(),
) {
    var editing by remember { mutableStateOf<Protocol?>(null) }
    var removing by remember { mutableStateOf<Protocol?>(null) }
    var clearing by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var address by remember(state.address) { mutableStateOf(state.address) }
    val full = state.protocols.count { !it.cloud } >= ProtocolStore.MAX

    var settings by remember { mutableStateOf(false) }
    var storage by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(ALL) }
    val categories = ProtocolTools.categories(state.protocols)
    // A filter whose last protocol was removed falls back to ALL.
    if (filter != ALL && filter != RECENT && filter !in categories) filter = ALL
    val recent = ProtocolTools.recentOf(state.protocols, state.recent)
    val ranAt = state.recent.toMap()
    val now = System.currentTimeMillis()
    val shown = ProtocolTools.search(
        when (filter) {
            ALL -> state.protocols
            RECENT -> recent
            else -> state.protocols.filter { ProtocolTools.categoryOf(it) == filter }
        },
        query,
    )

    Column(Modifier.fillMaxSize()) {
        // Only the list and how to add to it; settings and clearing live behind SETTINGS.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (wide) "PROTOCOLS  %02d / %02d".format(state.protocols.size, ProtocolStore.MAX) else "%02d / %02d".format(state.protocols.size, ProtocolStore.MAX),
                color = Gold, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 2.5.sp,
            )
            Spacer(Modifier.weight(1f))
            Bracket(onClick = { if (!full) editing = Protocol(phrase = "") }) {
                Text(if (full) "LIST FULL" else "+ NEW", color = if (full) Dim else Gold, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.sp)
            }
            Spacer(Modifier.width(28.dp))
            Bracket(onClick = { settings = true }) {
                Text("SETTINGS", color = Muted, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        SearchField(query, { query = it.take(40) })
        Spacer(Modifier.height(12.dp))
        // Filters: everything, recently run, then one per category in use.
        LazyRow(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
            val tabs = listOf(ALL) + (if (recent.isNotEmpty()) listOf(RECENT) else emptyList()) + (if (categories.size > 1) categories else emptyList())
            items(tabs) { t -> FilterTab(t.uppercase(), t == filter) { filter = t } }
        }
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (shown.isEmpty() && state.protocols.isNotEmpty()) item {
                Text(
                    if (query.isNotBlank()) "No protocol matches “${query.trim()}”" else "Nothing here yet",
                    color = Muted, fontSize = 14.sp, modifier = Modifier.padding(vertical = 20.dp),
                )
            }
            items(shown, key = { it.id }) { p ->
                Row(
                    Modifier.fillMaxWidth().clickable { editing = p }.padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (p.hidden) "HIDE" else if (p.cloud) "CLOUD" else kind(p), color = if (p.hidden) Dim else if (p.cloud) Gold else Muted, fontFamily = Mono, fontSize = 11.sp, modifier = Modifier.width(56.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(p.phrase, color = if (p.hidden) Muted else Pale, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(
                                if (filter == RECENT) ranAt[p.id]?.let { "Ran ${ProtocolTools.ago(it, now)}" }
                                else ProtocolTools.categoryOf(p).takeIf { categories.size > 1 && filter == ALL },
                                p.reply.takeIf { it.isNotBlank() }?.let { "“$it”" },
                                p.link.takeIf { it.isNotBlank() },
                            ).joinToString("  ·  ").ifBlank { "Tap to add a reply or a link" },
                            color = Muted,
                            fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(20.dp))
                    Bracket(onClick = { onRun(p) }) { Text("RUN", color = Gold, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp) }
                }
            }
            item {
                // Protocols kept in the knowledge core.
                Column(
                    Modifier.fillMaxWidth().clickable(enabled = state.notes.isNotEmpty()) { showNotes = true }.padding(top = 32.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("KNOWLEDGE CORE  %02d".format(state.notes.size), color = Gold, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 2.sp)
                    Text(
                        if (state.notes.isEmpty()) "Removed protocols can be kept here for the knowledge core"
                        else "Kept for answering questions · tap to view or restore",
                        color = Muted, fontSize = 14.sp, maxLines = 2,
                    )
                }
            }
            item { Spacer(Modifier.height(48.dp)) }
        }
    }

    editing?.takeIf { it.cloud }?.let { p ->
        CloudDialog(p, state.cloudRepo, onRun = { onRun(it); editing = null }, onDismiss = { editing = null })
    }

    editing?.takeIf { !it.cloud }?.let { p ->
        ProtocolDialog(
            start = p,
            teaching = state.mode == Mode.Teaching,
            heard = state.heard,
            onTeach = onTeach,
            onCancelTeach = onCancelTeach,
            onPreview = onPreview,
            onRun = onRun,
            onDismiss = { onCancelTeach(); editing = null },
            onSave = { if (onSave(it)) editing = null },
            onDelete = if (state.protocols.any { it.id == p.id }) ({ onCancelTeach(); editing = null; removing = p }) else null,
            categories = categories.filter { it != ProtocolTools.GENERAL },
            // The copy opens in the editor and is only added when saved.
            onDuplicate = if (state.protocols.any { it.id == p.id } && !full) ({ cur -> onCancelTeach(); editing = ProtocolTools.duplicate(cur, state.protocols) }) else null,
        )
    }

    removing?.let { p ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove “${p.phrase}”?") },
            text = { Text("Save it to the knowledge core, so Aelina can still use it when answering questions, or remove it for good.") },
            confirmButton = { TextButton(onClick = { onRemove(p, true); removing = null }) { Text("Save to knowledge core") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { onRemove(p, false); removing = null }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { removing = null }) { Text("Cancel") }
                }
            },
        )
    }

    if (clearing) {
        val n = state.protocols.size
        AlertDialog(
            // Closing the box keeps them: they move to the knowledge core, the same as No.
            onDismissRequest = { onClearAll(true); clearing = false },
            title = { Text("Clear all $n protocols?") },
            text = {
                Text(
                    "Yes: delete them all and begin fresh.\n\n" +
                        "No: move them to the knowledge core, so Aelina can still use them when answering questions. " +
                        "Closing this box does the same as No.\n\nEither way the protocol list starts empty.",
                )
            },
            confirmButton = { TextButton(onClick = { onClearAll(true); clearing = false }) { Text("No, keep in knowledge core") } },
            dismissButton = { TextButton(onClick = { onClearAll(false); clearing = false }) { Text("Yes, begin fresh", color = MaterialTheme.colorScheme.error) } },
        )
    }

    if (showNotes) NotesDialog(state, onForgetNote, onRestoreNotes) { showNotes = false }

    if (storage) DataDialog(
        state, data,
        onNotes = { storage = false; showNotes = true },
        onClearProtocols = { storage = false; clearing = true },
        onClose = { storage = false },
    )

    if (settings) SettingsDialog(
        state = state, address = address, onAddressChange = { address = it.take(30) }, onAddress = onAddress,
        onGate = onGate, onPhoneMic = onPhoneMic, onGauntlet = onGauntlet, onPreview = onPreview,
        onDeepThink = onDeepThink, onBrainOn = onBrainOn, onCloudRepo = onCloudRepo, onSync = onSync,
        onStorage = { settings = false; data.refresh(); storage = true },
        onClose = { settings = false },
    )
}

private const val ALL = "All"
private const val RECENT = "Recent"

/** A slim search line in the HUD style: a small lens, the text, a thin underline. */
@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().drawBehind {
            drawLine(Line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(16.dp)) {
            val w = 1.5.dp.toPx()
            drawCircle(Muted, size.minDimension * 0.32f, Offset(size.width * 0.42f, size.height * 0.42f), style = Stroke(w))
            drawLine(Muted, Offset(size.width * 0.66f, size.height * 0.66f), Offset(size.width * 0.92f, size.height * 0.92f), w, StrokeCap.Round)
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text("Search protocols", color = Dim, fontSize = 15.sp)
            BasicTextField(
                value, onChange, singleLine = true,
                textStyle = TextStyle(color = Pale, fontSize = 15.sp), cursorBrush = SolidColor(Gold),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search protocols" },
            )
        }
        if (value.isNotEmpty()) Text("CLEAR", color = Muted, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp,
            modifier = Modifier.clickable { onChange("") }.padding(start = 12.dp))
    }
}

/** A filter label; the chosen one is gold with a short underline. */
@Composable
private fun FilterTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label, color = if (selected) Gold else Muted, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 1.5.sp,
        modifier = Modifier
            .clickable(onClick = onClick)
            .semantics { this.selected = selected; role = Role.Tab }
            .padding(vertical = 10.dp)
            .drawBehind {
                if (selected) drawLine(Gold, Offset(0f, size.height), Offset(size.width.coerceAtMost(24.dp.toPx()), size.height), 1.5.dp.toPx())
            },
    )
}

/** Settings in four groups: Audio, Hardware, Assistant, Data. Every control acts on the real setting. */
@Composable
private fun SettingsDialog(
    state: CaelusState,
    address: String,
    onAddressChange: (String) -> Unit,
    onAddress: (String) -> Unit,
    onGate: (Int) -> Unit,
    onPhoneMic: (Boolean) -> Unit,
    onGauntlet: () -> Unit,
    onPreview: (String) -> Unit,
    onDeepThink: (Boolean) -> Unit,
    onBrainOn: (Boolean) -> Unit,
    onCloudRepo: (String) -> Unit,
    onSync: () -> Unit,
    onStorage: () -> Unit,
    onClose: () -> Unit,
) {
    var repo by remember(state.cloudRepo) { mutableStateOf(state.cloudRepo) }
    @Composable fun Note(t: String) = Text(t, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    @Composable fun Choice(label: String, on: Boolean, onClick: () -> Unit) =
        TextButton(onClick = onClick, modifier = Modifier.semantics { selected = on }) { Text(label, color = if (on) Gold else Muted) }
    @Composable fun Toggle(title: String, on: Boolean, onChange: (Boolean) -> Unit) = Row(
        Modifier.fillMaxWidth().clickable { onChange(!on) }.semantics { role = Role.Switch }, verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        Switch(on, onChange)
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Section("AUDIO", first = true)
                Column {
                    Text("Microphone", style = MaterialTheme.typography.titleSmall)
                    Row { Choice("Panel", !state.phoneMic) { onPhoneMic(false) }; Choice("Phone", state.phoneMic) { onPhoneMic(true) } }
                    Note(
                        when {
                            !state.phoneMic -> "Aelina listens through the panel's own microphone."
                            state.phoneConnected -> "Phone mic connected. Aelina listens through the phone."
                            else -> "Waiting for the phone mic. Open Stacy on the phone, on the same Wi-Fi as the panel."
                        },
                    )
                }
                Column {
                    Text("Noise gate", style = MaterialTheme.typography.titleSmall)
                    Row { Mic.GATE_NAMES.forEachIndexed { i, name -> Choice(name.lowercase().replaceFirstChar { it.uppercase() }, state.gate == i) { onGate(i) } } }
                    Note(
                        if (state.gate == 0) "Aelina hears everything the microphone picks up. To test the mic, tap the core and watch the VOICE and ROOM meters."
                        else "Ignores speech quieter than %.0f dB. To test it, tap the core and watch the VOICE and ROOM meters.".format(Mic.GATES[state.gate]),
                    )
                }
                Column {
                    Text("Voice", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Note(if (state.voiceReady) "Jenny · offline" else if (state.textOnly) "Device voice (Jenny failed to load)" else "Loading…")
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { onPreview("This is Aelina, ${state.address}. Voice check complete.") }, enabled = state.voiceReady || state.textOnly) { Text("Test voice") }
                    }
                }

                Section("HARDWARE")
                Column {
                    Text("Vambrace buttons", style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = onGauntlet) {
                        Text(if (state.gauntletOn) "On · open accessibility settings" else "Off · switch on in accessibility settings", color = if (state.gauntletOn) Gold else Muted)
                    }
                    Note("A paired Bluetooth controller's F9 to F12 keys open Aelina, listen, stop, and switch conversation mode, even when Aelina is closed.")
                }

                Section("ASSISTANT")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(address, onAddressChange, label = { Text("Aelina calls me") }, singleLine = true, modifier = Modifier.weight(1f))
                    if (address.trim() != state.address) TextButton(onClick = { onAddress(address) }) { Text("Save") }
                }
                Column {
                    Toggle("Knowledge core", state.knowledgeOn, onBrainOn)
                    Note(if (state.modelName.isNotBlank()) "${state.modelName} · answers questions offline. Manage it on the Ask screen." else "No model installed. Add one on the Ask screen.")
                }
                Column {
                    Toggle("Deep think", state.deepThink, onDeepThink)
                    Note("The knowledge core reasons before it answers: slower, more careful. Also on the top bar.")
                }

                Section("CLOUD PROTOCOLS")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        repo, { repo = it.take(120) }, label = { Text("GitHub repo") },
                        placeholder = { Text(Cloud.DEFAULT_REPO) }, singleLine = true, modifier = Modifier.weight(1f),
                    )
                    if (repo.trim() != state.cloudRepo) TextButton(onClick = { onCloudRepo(repo) }) { Text("Save") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Note(
                        when {
                            state.cloudRepo.isBlank() -> "Off. Add a repo to sync protocols from its ${Cloud.FILE}."
                            state.syncing -> "Syncing…"
                            state.cloudNote.isNotBlank() -> state.cloudNote
                            else -> "Not synced yet"
                        },
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onSync, enabled = state.cloudRepo.isNotBlank() && !state.syncing) { Text("Sync now") }
                }
                Note("Protocols from ${Cloud.FILE} in this repo sync at start-up, or say \"update protocols\". They are read-only here: change them on GitHub. Saved copies work without internet.")

                Section("DATA")
                TextButton(onClick = onStorage) { Text("Data & storage", color = Pale) }
                Note("Memories, conversations, knowledge notes, the voice cache, the AI model and protocols: view, delete one, or clear all.")
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } },
    )
}

@Composable
internal fun Section(title: String, first: Boolean = false) {
    Column {
        if (!first) Spacer(Modifier.height(10.dp))
        Text(title, color = Gold, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 2.5.sp)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(Line))
    }
}

/** What the Data & storage screen can do. Every action changes the real data on the panel. */
data class DataActions(
    val refresh: () -> Unit = {},
    val deleteMemory: (String) -> Unit = {},
    val clearMemories: () -> Unit = {},
    val deleteExchange: (String) -> Unit = {},
    val clearConversations: () -> Unit = {},
    val clearVoice: () -> Unit = {},
    val removeModel: () -> Unit = {},
    /** Save protocols, notes and address to a file; load them back (merged, nothing lost). */
    val exportAll: () -> Unit = {},
    val importAll: () -> Unit = {},
)

private fun mb(bytes: Long) = if (bytes < 1_000_000) "%.0f KB".format(bytes / 1000.0) else "%.1f MB".format(bytes / 1_000_000.0)

/**
 * Everything Aelina keeps on the panel, in one place: see how much there is, open a list to
 * delete single items, or clear a whole kind after a confirmation.
 */
@Composable
internal fun DataDialog(state: CaelusState, data: DataActions, onNotes: () -> Unit, onClearProtocols: () -> Unit, onClose: () -> Unit) {
    var open by rememberSaveable { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    val st = state.storage

    @Composable fun Head(title: String, detail: String, list: Boolean, onClear: (() -> Unit)?, clearLabel: String = "Clear all") {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f).then(if (list) Modifier.clickable { open = if (open == title) "" else title } else Modifier)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(detail + if (list) (if (open == title) "  ·  hide" else "  ·  show") else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            onClear?.let { c -> TextButton(onClick = { confirm = "$clearLabel: ${title.lowercase()}?" to c }) { Text(clearLabel, color = MaterialTheme.colorScheme.error) } }
        }
    }
    @Composable fun Item(main: String, sub: String, onDelete: () -> Unit) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(main, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(sub, fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onDelete) { Icon(Icons.Filled.Close, "Delete") }
        }
    }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Data & storage") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    if (st.freeBytes >= 0) "Panel storage free: %.1f GB".format(st.freeBytes / 1e9) else "Panel storage free: not reported",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Section("MEMORY", first = true)
                Head("Memories", "${state.memories.size} saved  ·  end a line with “dot” to add one", state.memories.isNotEmpty(), data.clearMemories.takeIf { state.memories.isNotEmpty() })
                if (open == "Memories") state.memories.forEach { m -> Item(m.text, Memory.day(m.time)) { data.deleteMemory(m.id) } }
                Head("Conversations", if (state.conversations.size == 1) "1 question and answer" else "${state.conversations.size} questions and answers", state.conversations.isNotEmpty(), data.clearConversations.takeIf { state.conversations.isNotEmpty() })
                if (open == "Conversations") state.conversations.forEach { e -> Item(e.question, Memory.day(e.time) + "  ·  " + e.answer) { data.deleteExchange(e.id) } }
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Knowledge notes", style = MaterialTheme.typography.titleSmall)
                        Text("${state.notes.size} kept from removed protocols", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = onNotes, enabled = state.notes.isNotEmpty()) { Text("Open") }
                }

                Section("FILES")
                Head("Voice cache", "${st.voiceFiles} lines  ·  ${mb(st.voiceBytes)}  ·  made again when next spoken", false, data.clearVoice.takeIf { st.voiceFiles > 0 }, "Clear")
                Head(
                    "AI model",
                    if (state.modelMb > 0) "${state.modelName.ifBlank { "Model" }}  ·  ${"%,d".format(state.modelMb)} MB" else "Not installed",
                    false, data.removeModel.takeIf { state.modelMb > 0 }, "Remove",
                )

                Section("PROTOCOLS")
                Head("Protocols", "${state.protocols.size} of ${ProtocolStore.MAX}", false, onClearProtocols.takeIf { state.protocols.isNotEmpty() })
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Backup", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Protocols, knowledge notes and how Aelina addresses you, in one file. Import adds to your list; nothing is lost.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row {
                    TextButton(onClick = data.exportAll, enabled = state.protocols.isNotEmpty() || state.notes.isNotEmpty()) { Text("Export") }
                    TextButton(onClick = data.importAll) { Text("Import") }
                }
                if (state.dataNote.isNotBlank()) Text(state.dataNote, style = MaterialTheme.typography.bodySmall, color = Gold)
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } },
    )

    confirm?.let { (question, act) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(question.replaceFirstChar { it.uppercase() }) },
            text = { Text("This cannot be undone.") },
            confirmButton = { TextButton(onClick = { act(); confirm = null }) { Text("Yes", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } },
        )
    }
}

/** Protocols kept in the knowledge core: restore them to the list, or forget them. */
@Composable
private fun NotesDialog(state: CaelusState, onForget: (Protocol) -> Unit, onRestore: (List<Protocol>) -> Int, onClose: () -> Unit) {
    var message by remember { mutableStateOf("") }
    fun restore(list: List<Protocol>) {
        val n = onRestore(list)
        message = if (n < list.size) "The protocol list is full (${ProtocolStore.MAX}). Restored $n." else ""
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Knowledge core · ${state.notes.size}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Aelina reads these when she answers a question. They no longer run as protocols.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                Spacer(Modifier.height(8.dp))
                state.notes.forEach { n ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                            Text(n.phrase, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull(n.reply.takeIf { it.isNotBlank() }?.let { "“$it”" }, n.link.takeIf { it.isNotBlank() }).joinToString("  →  "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        TextButton(onClick = { restore(listOf(n)) }) { Text("Restore") }
                        IconButton(onClick = { onForget(n) }) { Icon(Icons.Filled.Close, "Forget") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
        dismissButton = { if (state.notes.isNotEmpty()) TextButton(onClick = { restore(state.notes) }) { Text("Restore all") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProtocolDialog(
    start: Protocol,
    teaching: Boolean,
    heard: String,
    onTeach: ((String) -> Unit) -> Unit,
    onCancelTeach: () -> Unit,
    onPreview: (String) -> Unit,
    onRun: (Protocol) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Protocol) -> Unit,
    onDelete: (() -> Unit)?,
    categories: List<String> = emptyList(),
    onDuplicate: ((Protocol) -> Unit)? = null,
) {
    var category by remember(start.id) { mutableStateOf(start.category) }
    // Keyed on the id, so opening a duplicate starts from the copy.
    var phrase by remember(start.id) { mutableStateOf(start.phrase) }
    var reply by remember(start.id) { mutableStateOf(start.reply) }
    var link by remember(start.id) { mutableStateOf(start.link) }
    var sayings by remember(start.id) { mutableStateOf(start.sayings) }
    var pronounce by remember(start.id) { mutableStateOf(start.pronounce) }
    var hidden by remember(start.id) { mutableStateOf(start.hidden) }
    var typed by remember { mutableStateOf("") }
    var more by remember { mutableStateOf(false) }
    val current = start.copy(phrase = phrase.trim(), reply = reply.trim(), link = link.trim(), sayings = sayings, pronounce = pronounce.trim(), category = category.trim(), hidden = hidden)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (start.phrase.isBlank()) "New protocol" else start.phrase) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    phrase, { phrase = it.take(60) }, label = { Text("When I say") },
                    placeholder = { Text("Zeus Cyclonix  ·  What do you say") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    reply, { reply = it.take(300) }, label = { Text("Aelina replies (optional)") },
                    placeholder = { Text("I have indeed been uploaded, {you}.") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    link, { link = it.trim() }, label = { Text("Then opens link (optional)") },
                    placeholder = { Text("https://adishura.github.io/…") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    category, { category = it.take(24) }, label = { Text("Category (optional)") },
                    placeholder = { Text("Botany  ·  Physics") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                // Existing categories, one tap to reuse.
                val picks = categories.filter { !it.equals(category.trim(), ignoreCase = true) }
                if (picks.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    picks.forEach { c -> InputChip(selected = false, onClick = { category = c }, label = { Text(c) }) }
                }
                // Hidden: still answers when said, but not offered on the Core screen.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Show on Core screen", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (hidden) "Hidden. Still answers when you say it." else "Shown with the other protocols.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = !hidden, onCheckedChange = { hidden = !it })
                }
                Text(
                    when {
                        current.hasReply && current.hasLink -> "Aelina will reply, then open the link."
                        current.hasReply -> "Aelina will reply. No action."
                        current.hasLink -> "Aelina will say a launch line, then open the link."
                        else -> "Add a reply, a link, or both."
                    },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (teaching) {
                    Text("Listening… say “${phrase.ifBlank { "the phrase" }}”", color = MaterialTheme.colorScheme.tertiary)
                    if (heard.isNotBlank()) Text("“$heard”", fontFamily = Mono)
                    TextButton(onClick = onCancelTeach) { Text("Stop") }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = {
                            onTeach { h ->
                                val t = Matcher.clean(h)
                                if (t.isNotBlank() && t !in sayings) sayings = sayings + t
                            }
                        }) { Text(if (sayings.isEmpty()) "Teach my voice" else "Teach again") }
                        TextButton(onClick = { onPreview(current.reply) }, enabled = current.hasReply) { Text("Hear reply") }
                        TextButton(onClick = { onRun(current) }, enabled = current.hasLink || current.hasReply) { Text("Test") }
                        onDuplicate?.let { d -> TextButton(onClick = { d(current) }) { Text("Duplicate") } }
                    }
                }
                TextButton(onClick = { more = !more }) {
                    Text(if (more) "Hide extra options" else "Extra options (${sayings.size} sound-alikes)")
                }
                if (more) {
                    Text(
                        "Made-up names aren't in the speech dictionary. Teach my voice, or type real words that sound alike.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    sayings.forEach { s ->
                        InputChip(
                            selected = false, onClick = {}, label = { Text(s) },
                            trailingIcon = { Icon(Icons.Filled.Close, "Remove", Modifier.clickable { sayings = sayings - s }) },
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(typed, { typed = it.take(60) }, label = { Text("Sounds like") }, singleLine = true, modifier = Modifier.weight(1f))
                        TextButton(
                            onClick = {
                                val t = Matcher.clean(typed)
                                if (t.isNotBlank() && t !in sayings) sayings = sayings + t
                                typed = ""
                            },
                            enabled = typed.isNotBlank(),
                        ) { Text("Add") }
                    }
                    OutlinedTextField(
                        pronounce, { pronounce = it.take(60) }, label = { Text("Aelina pronounces it as") },
                        placeholder = { Text("Fyto Helios") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(current) }, enabled = phrase.isNotBlank()) { Text("Save") } },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = it) { Text("Delete", color = MaterialTheme.colorScheme.error) } }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

/** A cloud protocol: shown read-only, since it is changed in the GitHub file. */
@Composable
private fun CloudDialog(p: Protocol, repo: String, onRun: (Protocol) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(p.phrase) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("CLOUD", color = Gold, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 2.sp)
                if (p.reply.isNotBlank()) Text("Says  “${p.reply}”", style = MaterialTheme.typography.bodyMedium)
                if (p.link.isNotBlank()) Text("Opens  ${p.link}", style = MaterialTheme.typography.bodyMedium)
                if (p.hidden) Text("Hidden from the Core screen", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "From ${Cloud.FILE} in $repo. To change or remove it, edit that file on GitHub, then sync.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = { onRun(p) }) { Text("Run") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
