package com.adishura.caelus

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
@Composable
fun SpeakScreen(state: CaelusState, wide: Boolean, onSpeak: (String) -> Unit, onStop: () -> Unit, onForget: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val busy = state.mode == Mode.Speaking

    @Composable
    fun composer(modifier: Modifier) = Column(modifier) {
        PanelTitle("COMPOSE")
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it.take(600) },
            placeholder = { Text("Type what Aelina should say…", color = Dim) },
            textStyle = MaterialTheme.typography.titleLarge.copy(color = Pale, fontWeight = FontWeight.Light),
            minLines = 4, maxLines = 8,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Text("{you} becomes “${state.address}”", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Bracket(onClick = { if (state.voiceReady || state.textOnly) onSpeak(text) }) {
                Text(if (state.thinking) "COMPOSING…" else "SPEAK", color = Gold, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.5.sp)
            }
            if (busy) Bracket(onClick = onStop) { Text("STOP", color = Ember, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.5.sp) }
            Bracket(onClick = { text = "" }) { Text("CLEAR", color = Dim, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.5.sp) }
        }
        if (!state.voiceReady && !state.textOnly) {
            Spacer(Modifier.height(10.dp))
            Text("Voice is still loading…", color = Dim, fontFamily = Mono, fontSize = 12.sp)
        }
        Spacer(Modifier.weight(1f))
        Transcript(state)
    }

    @Composable
    fun recent(modifier: Modifier) = Column(modifier) {
        PanelTitle("RECENT  %02d".format(state.spoken.size))
        Spacer(Modifier.height(8.dp))
        if (state.spoken.isEmpty()) {
            Text("Lines you speak appear here. Tap one to say it again.", color = Muted, fontSize = 14.sp)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(state.spoken, key = { it }) { line ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        line, color = Pale, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).clickable { text = line; onSpeak(line) }.padding(vertical = 10.dp),
                    )
                    IconButton(onClick = { onForget(line) }) { Icon(Icons.Filled.Close, "Remove", tint = Muted) }
                }
            }
        }
    }

    if (wide) {
        Row(Modifier.fillMaxSize()) {
            composer(Modifier.weight(1.4f).fillMaxHeight().padding(end = 24.dp))
            recent(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            composer(Modifier.weight(1f).fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            recent(Modifier.heightIn(max = 260.dp).fillMaxWidth())
        }
    }
}

// ---------------------------------------------------------------- Protocols

/** Everything Aelina responds to: up to 50 phrases, each with a reply, a link, or both. */
@Composable
fun ProtocolsScreen(
    state: CaelusState,
    wide: Boolean,
    onSave: (Protocol) -> Boolean,
    onDelete: (Protocol) -> Unit,
    onRun: (Protocol) -> Unit,
    onPreview: (String) -> Unit,
    onTeach: ((String) -> Unit) -> Unit,
    onCancelTeach: () -> Unit,
    onAddress: (String) -> Unit,
    onGauntlet: () -> Unit = {},
) {
    var editing by remember { mutableStateOf<Protocol?>(null) }
    var address by remember(state.address) { mutableStateOf(state.address) }
    val full = state.protocols.size >= ProtocolStore.MAX

    Column(Modifier.fillMaxSize()) {
        @Composable
        fun actions() {
            Bracket(onClick = onGauntlet) {
                Text(if (state.gauntletOn) "GAUNTLET ON" else "GAUNTLET OFF", color = if (state.gauntletOn) Gold else Muted, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.sp)
            }
            Spacer(Modifier.width(24.dp))
            Bracket(onClick = { if (!full) editing = Protocol(phrase = "") }) {
                Text(if (full) "LIST FULL" else "+ NEW PROTOCOL", color = if (full) Dim else Gold, fontFamily = Mono, fontSize = 13.sp, letterSpacing = 1.sp)
            }
        }
        val title = "PROTOCOLS  %02d / %02d".format(state.protocols.size, ProtocolStore.MAX)
        if (wide) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Gold, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 2.5.sp)
                Spacer(Modifier.weight(1f))
                actions()
            }
        } else {
            // Narrow screens: title on its own line, the two actions below it.
            Text(title, color = Gold, fontFamily = Mono, fontSize = 12.sp, letterSpacing = 2.5.sp)
            Row(verticalAlignment = Alignment.CenterVertically) { actions() }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = address, onValueChange = { address = it.take(30) },
                label = { Text("Aelina calls me") }, singleLine = true,
                modifier = Modifier.width(if (wide) 320.dp else 220.dp),
            )
            if (address.trim() != state.address) TextButton(onClick = { onAddress(address) }) { Text("Save") }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "ACT opens a link · VOX replies · A+V replies then opens",
            color = Muted, fontSize = 12.sp,
        )
        Spacer(Modifier.height(6.dp))
        LazyColumn(Modifier.fillMaxSize()) {
            items(state.protocols, key = { it.id }) { p ->
                Row(
                    Modifier.fillMaxWidth().clickable { editing = p }.padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(kind(p), color = Muted, fontFamily = Mono, fontSize = 11.sp, modifier = Modifier.width(44.dp))
                    Column(Modifier.weight(1f)) {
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
                    Bracket(onClick = { onRun(p) }) { Text("RUN", color = Gold, fontFamily = Mono, fontSize = 11.sp, letterSpacing = 1.sp) }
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
            onDelete = if (state.protocols.any { it.id == p.id }) ({ onDelete(p); editing = null }) else null,
        )
    }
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
