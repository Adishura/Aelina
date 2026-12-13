package com.adishura.caelus

import androidx.compose.foundation.clickable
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
            textStyle = MaterialTheme.typography.titleLarge.copy(color = Pale, fontWeight = FontWeight.Light),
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
    onPhoneMode: () -> Unit = {},
) {
    var editing by remember { mutableStateOf<Protocol?>(null) }
    var removing by remember { mutableStateOf<Protocol?>(null) }
    var clearing by remember { mutableStateOf(false) }
    var showNotes by remember { mutableStateOf(false) }
    var address by remember(state.address) { mutableStateOf(state.address) }
    val full = state.protocols.size >= ProtocolStore.MAX

    var settings by remember { mutableStateOf(false) }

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
        Spacer(Modifier.height(20.dp))
        LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(state.protocols, key = { it.id }) { p ->
                Row(
                    Modifier.fillMaxWidth().clickable { editing = p }.padding(vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(kind(p), color = Muted, fontFamily = Mono, fontSize = 11.sp, modifier = Modifier.width(56.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(p.phrase, color = Pale, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(
                                p.reply.takeIf { it.isNotBlank() }?.let { "“$it”" },
                                p.link.takeIf { it.isNotBlank() },
                            ).joinToString("  →  ").ifBlank { "Tap to add a reply or a link" },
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

    editing?.let { p ->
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

    if (settings) {
        AlertDialog(
            onDismissRequest = { settings = false },
            title = { Text("Settings") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(22.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = address, onValueChange = { address = it.take(30) },
                            label = { Text("Aelina calls me") }, singleLine = true, modifier = Modifier.weight(1f),
                        )
                        if (address.trim() != state.address) TextButton(onClick = { onAddress(address) }) { Text("Save") }
                    }
                    Column {
                        Text("Noise gate", style = MaterialTheme.typography.titleSmall)
                        Row {
                            Mic.GATE_NAMES.forEachIndexed { i, name ->
                                TextButton(onClick = { onGate(i) }) {
                                    Text(name.lowercase().replaceFirstChar { it.uppercase() }, color = if (state.gate == i) Gold else Muted)
                                }
                            }
                        }
                        Text(
                            if (state.gate == 0) "Aelina hears everything the microphone picks up."
                            else "Ignores speech quieter than %.0f dB. The VOICE and ROOM meters on the Core screen show where you are.".format(Mic.GATES[state.gate]),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column {
                        Text("Microphone", style = MaterialTheme.typography.titleSmall)
                        Row {
                            TextButton(onClick = { onPhoneMic(false) }) { Text("Panel", color = if (!state.phoneMic) Gold else Muted) }
                            TextButton(onClick = { onPhoneMic(true) }) { Text("Phone", color = if (state.phoneMic) Gold else Muted) }
                        }
                        Text(
                            when {
                                !state.phoneMic -> "Aelina listens through the panel's own microphone."
                                state.phoneConnected -> "Phone mic connected. Aelina listens through the phone."
                                else -> "Waiting for the phone mic. On the phone, open Aelina → Protocols → Settings → Use this phone as the mic. Same Wi-Fi as the panel."
                            },
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = { settings = false; onPhoneMode() }) {
                            Text("Use this phone as the mic…", color = Muted)
                        }
                    }
                    Column {
                        Text("Gauntlet", style = MaterialTheme.typography.titleSmall)
                        TextButton(onClick = onGauntlet) {
                            Text(if (state.gauntletOn) "On · open accessibility settings" else "Off · switch on in accessibility settings", color = if (state.gauntletOn) Gold else Muted)
                        }
                    }
                    if (state.protocols.isNotEmpty()) {
                        TextButton(onClick = { settings = false; clearing = true }) {
                            Text("Clear all protocols…", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { settings = false }) { Text("Done") } },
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
) {
    var phrase by remember { mutableStateOf(start.phrase) }
    var reply by remember { mutableStateOf(start.reply) }
    var link by remember { mutableStateOf(start.link) }
    var sayings by remember { mutableStateOf(start.sayings) }
    var pronounce by remember { mutableStateOf(start.pronounce) }
    var typed by remember { mutableStateOf("") }
    var more by remember { mutableStateOf(false) }
    val current = start.copy(phrase = phrase.trim(), reply = reply.trim(), link = link.trim(), sayings = sayings, pronounce = pronounce.trim())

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
