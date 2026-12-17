package com.adishura.caelus

import com.adishura.design.*
import com.adishura.voice.*
import com.adishura.link.Link
import android.app.Application
import android.content.Intent
import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.os.Build
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.StorageService
import java.util.Calendar
import java.util.Locale

enum class Mode { Starting, Idle, Listening, Thinking, Speaking, Teaching, Broken }

/** Knowledge core model slots: a quick small model, and a slower, better one. */
enum class Slot { Fast, Smart }

/** One model slot as Model settings shows it. */
data class SlotInfo(val mb: Int = 0, val name: String = "", val ready: Boolean = false)

/** The knowledge core (offline language model). */
enum class Knowledge { Missing, Off, Installing, Loading, Online, Fault }

data class CaelusState(
    val mode: Mode = Mode.Starting,
    /** Big line on screen: what Aelina just said, or what it's doing. */
    val line: String = "Aelina is starting up…",
    /** What it heard, shown small. */
    val heard: String = "",
    val protocols: List<Protocol> = emptyList(),
    val address: String = "sir",
    /** Aelina's own voice is loaded. */
    val voiceReady: Boolean = false,
    /** Neither Aelina's voice nor the device voice is available: replies are text only. */
    val textOnly: Boolean = false,
    /** Lines typed on the Speak screen, newest first. */
    val spoken: List<String> = emptyList(),
    /** Things the operator asked Aelina to remember ("… dot"), newest first. */
    val memories: List<MemoryItem> = emptyList(),
    /** Questions to the knowledge core and their answers, newest first. */
    val conversations: List<Exchange> = emptyList(),
    /** Data & storage figures, refreshed when that screen opens. */
    val storage: StorageInfo = StorageInfo(),
    /** Protocols run lately, newest first: id and time. */
    val recent: List<Pair<String, Long>> = emptyList(),
    /** True while a line is being generated (first time it's said). */
    val thinking: Boolean = false,
    /** Knowledge core status, and why it failed if it did. */
    val knowledge: Knowledge = Knowledge.Missing,
    val knowledgeNote: String = "",
    /** 0..1 while a model file is being copied in. */
    val installProgress: Float = 0f,
    val knowledgeOn: Boolean = true,
    /** Size of the installed model file in MB, 0 if none. */
    val modelMb: Int = 0,
    /** Readable name of the installed model, e.g. "GEMMA 4 E2B". */
    val modelName: String = "",
    /** Last question asked and its answer (grows while the model writes). */
    val question: String = "",
    val answer: String = "",
    /** The gauntlet's accessibility service is switched on. */
    val gauntletOn: Boolean = false,
    /** Shown once if the previous session closed by crashing. */
    val crashNote: String = "",
    /** Protocols kept in the knowledge core instead of being deleted. */
    val notes: List<Protocol> = emptyList(),
    /** Conversation mode: the mic reopens after every reply until it is ended. */
    val conversation: Boolean = false,
    /** Noise gate level, an index into [Mic.GATES]: 0 off … 3 high. */
    val gate: Int = 0,
    /** Live voice level while listening (silent when nothing stands out from the room), in dB below full scale. */
    val micDb: Float = Mic.SILENT,
    /** Background level while listening, in dB below full scale. */
    val roomDb: Float = Mic.SILENT,
    /** Deep think: the knowledge core reasons before it answers (slower, more careful). */
    val deepThink: Boolean = false,
    /** Deep think depth: most tokens of reasoning before an answer. */
    val thinkBudget: Int = Brain.MAX_THINK,
    /** Where the knowledge core runs: "GPU", "CPU", or "" before it loads. */
    val brainBackend: String = "",
    /** Model slot in use. */
    val slot: Slot = Slot.Smart,
    val fastSlot: SlotInfo = SlotInfo(),
    val smartSlot: SlotInfo = SlotInfo(),
    /** The operator allows the GPU; [gpuNote] says why it last failed, if it did. */
    val gpuOn: Boolean = true,
    val gpuNote: String = "",
    /** Seconds from asking to the first words of the last answer; 0 until one is timed. */
    val answerSecs: Float = 0f,
    /** Start-up is complete: Aelina has said "Systems are now fully operational" (or was busy, so skipped it). */
    val operational: Boolean = true,
    /** Result of the last export or import, shown in Data settings. */
    val dataNote: String = "",
    /** Listening through the phone mic instead of the panel's microphone. */
    val evieAuto: Boolean = false,
    /** A phone mic is on the network and has been heard from recently. */
    val phoneConnected: Boolean = false,
    /** The connected remote, "Evie" or "Veronica", while [phoneConnected]. */
    val remoteName: String = "Evie",
    /** Cloud protocols: the GitHub repo they come from (blank: off), how many there are, and the last sync result. */
    val cloudRepo: String = "",
    val cloudCount: Int = 0,
    val cloudNote: String = "",
    val syncing: Boolean = false,
    /** The start-up sync has finished (or cloud protocols are off). */
    val cloudDone: Boolean = true,
)

/**
 * Aelina: listens offline (Vosk), finds the protocol you asked for, answers in its own voice and
 * opens links. Lives in a ViewModel so rotating the screen doesn't stop it.
 */
class Assistant(app: Application) : AndroidViewModel(app) {
    private val store = ProtocolStore(app)
    private val memory = MemoryStore(app)
    private val speech = Speech(app)
    private val smart = Brain(app, "brain")
    private val fast = Brain(app, "brain-fast")
    /** The model in use: [fast] or [smart]. */
    private var brain = if (store.fastModel) fast else smart
    private fun brainFor(s: Slot) = if (s == Slot.Fast) fast else smart
    private fun slotOf(b: Brain) = if (b === fast) Slot.Fast else Slot.Smart
    /**
     * Whether [b] can be loaded now and still leave the device comfortable room: measured at that
     * moment, since a phone with plenty of total memory may have little left (RC XXVII kept both
     * models whenever the device had 6 GB, and phones ran out of memory).
     */
    private fun roomFor(b: Brain): Boolean = runCatching {
        val mi = android.app.ActivityManager.MemoryInfo()
        getApplication<Application>().getSystemService(android.app.ActivityManager::class.java).getMemoryInfo(mi)
        !mi.lowMemory && mi.availMem - b.file.length() > SPARE_MEMORY
    }.getOrDefault(false)
    /** One model loads at a time (the GPU start check relies on it). */
    private val loadLock = kotlinx.coroutines.sync.Mutex()
    private var askJob: Job? = null
    private var sayJob: Job? = null
    private val main = Handler(Looper.getMainLooper())
    /** Protocols made on this device, including any a cloud protocol with the same phrase replaces for now. */
    private var local: List<Protocol> = store.load()
    /** Cloud protocols from the last good sync. */
    private var cloud: List<Protocol> = store.cloud
    private val _state = MutableStateFlow(
        CaelusState(
            protocols = Cloud.merge(local, cloud),
            cloudRepo = store.cloudRepo, cloudCount = cloud.size, cloudNote = syncedNote(store.cloudSynced, cloud.size),
            cloudDone = Cloud.url(store.cloudRepo) == null, address = store.address, spoken = store.spoken, notes = store.notes, recent = store.recent,
            operational = false,
            memories = memory.memories, conversations = memory.conversations,
            gate = store.gate, deepThink = store.deepThink, thinkBudget = store.thinkBudget, evieAuto = store.evieAuto,
            slot = if (store.fastModel) Slot.Fast else Slot.Smart, gpuOn = store.gpuOn, gpuNote = store.gpuNote,
        ),
    )
    val state: StateFlow<CaelusState> = _state

    private var model: Model? = null
    /** Free-speech recognizer (Kroko); null until loaded, or if it failed (Vosk then hears everything). */
    @Volatile private var kroko: com.k2fsa.sherpa.onnx.OnlineRecognizer? = null
    private var listener: Mic? = null
    private var link: PanelLink? = null
    private var linkJob: Job? = null
    private val _remote = MutableSharedFlow<Link.Cmd>(extraBufferCapacity = 8)
    /** LISTEN / CONVERSE / STOP pressed on the phone mic. */
    val remote: SharedFlow<Link.Cmd> = _remote
    private var voiceFailed = false
    private var greeted = false
    private var sayToken = 0
    private var lastLine = 0
    /** When something was last heard in conversation mode. */
    private var lastHeardAt = 0L

    // Device voice: only used if Aelina's own voice can't load.
    private var fallback: TextToSpeech? = null
    private var fallbackReady = false
    private val afterFallback = HashMap<String, () -> Unit>()

    private val you get() = _state.value.address

    init {
        syncCloud()
        // Keep the cloud protocols fresh while Aelina runs: a quiet check every few minutes.
        viewModelScope.launch {
            while (true) {
                delay(Cloud.EVERY_MS)
                syncIfStale(Cloud.EVERY_MS)
            }
        }
        StorageService.unpack(app, "model-en-in", "model",
            { m -> model = m; maybeGreet() },
            { e -> _state.update { it.copy(mode = Mode.Broken, operational = true, line = "Speech recognition failed to load: ${e.message}") } },
        )
        viewModelScope.launch(Dispatchers.Default) { kroko = runCatching { KrokoEar.load(app.assets) }.getOrNull() }
        viewModelScope.launch(Dispatchers.Default) {
            val ok = runCatching { speech.load() }.isSuccess
            withContext(Dispatchers.Main) {
                if (ok) _state.update { it.copy(voiceReady = true) } else startFallback()
                maybeGreet()
            }
            if (ok) warmUp()
        }
        _state.update { it.copy(knowledgeOn = store.brainOn, modelMb = modelMb(), modelName = brain.modelName(), knowledge = restingKnowledge(), crashNote = lastCrash()) }
        refreshSlots()
        if (store.brainOn) loadModels()
        if (store.evieAuto) startLink()
    }

    // ------------------------------------------------------------------ phone mic

    /** Microphone on Auto: Evie's mic whenever Evie is connected, the panel's otherwise (true), or always the panel's (false). */
    fun setEvieAuto(on: Boolean) {
        store.evieAuto = on
        _state.update { it.copy(evieAuto = on) }
        if (on) startLink() else stopLink()
    }

    private fun startLink() {
        if (link != null) return
        val l = runCatching { PanelLink() }.getOrElse {
            _state.update { it.copy(phoneConnected = false) }
            return
        }
        link = l
        linkJob = viewModelScope.launch {
            launch { l.commands.collect { _remote.emit(it) } }
            launch { l.refused.collect { refusedRemote(it) } }
            while (true) {
                val name = l.device
                val s = _state.value
                val was = if (s.phoneConnected) s.remoteName else null
                if (name != was) {
                    _state.update { it.copy(phoneConnected = name != null, remoteName = name ?: it.remoteName) }
                    // A remote that leaves and another that joins in the same second: both are said.
                    if (was != null) evieChanged(false, was)
                    if (name != null) evieChanged(true, name)
                }
                delay(1000)
            }
        }
    }

    /**
     * A remote (Evie or Veronica) connected or left: the microphone switches by itself, and Aelina
     * says so when she is free to (not during start-up, and never over a reply or while listening).
     */
    private fun evieChanged(connected: Boolean, name: String) {
        val s = _state.value
        // The remote left while Aelina was listening through it: stop, so the next listen uses the panel's mic.
        if (!connected && (s.mode == Mode.Listening || s.mode == Mode.Teaching)) stopAll()
        if (!s.operational || _state.value.mode != Mode.Idle) return
        say(remoteLine(connected, name, you))
    }

    /** A second remote tried to connect while one is in use: only one at a time. */
    private fun refusedRemote(name: String) {
        val s = _state.value
        if (!s.operational || s.mode != Mode.Idle || !s.phoneConnected) return
        say(busyLine(s.remoteName, name, you))
    }

    /** Aelina listens through Evie now: Auto is on and Evie is connected. */
    private fun throughEvie(): Boolean = _state.value.evieAuto && link?.connected == true

    private fun stopLink() {
        linkJob?.cancel()
        linkJob = null
        if (_state.value.mode == Mode.Listening || _state.value.mode == Mode.Teaching) stopAll()
        link?.close()
        link = null
        _state.update { it.copy(phoneConnected = false) }
    }

    // ------------------------------------------------------------------ voice out

    private fun greeting(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        // By the panel's clock: morning 5–11, afternoon 12–16, evening 17–21, late night 22–4.
        val opening = when (hour) {
            in 5..11 -> "Good morning, $you."
            in 12..16 -> "Good afternoon, $you."
            in 17..21 -> "Good evening, $you."
            else -> "Working late, $you?"
        }
        return "$opening Aelina at your service. Importing all preferences to home interface."
    }

    private fun launchLines(p: Protocol): List<String> = listOf(
        "Yes, $you. Initiating simulation, ${p.phrase}.",
        "Indeed, $you. Summoning the ${p.phrase} simulation.",
        "Of course, $you. Initialising the ${p.phrase} simulation.",
    )

    /** Generates the most common lines in the background, so they play instantly later. */
    private suspend fun warmUp() {
        val list = _state.value.protocols
        val lines = listOf(greeting(), OPERATIONAL.format(you), "Yes, $you?", NOT_RECOGNISED.format(you), NO_INPUT.format(you)) +
            list.filter { it.hasReply }.map { reply(it) } +
            list.filter { it.hasLink }.flatMap { launchLines(it) }
        for (line in lines) for (part in speech.sentences(line).map { spoken(it) }) {
            // Warm-up gives way: a reply or answer being spoken right now always comes first.
            while (sayJob?.isActive == true || askJob?.isActive == true) delay(300)
            runCatching { speech.render(part) }
        }
    }

    private fun reply(p: Protocol) = p.reply.replace("{you}", you)

    /** Text as Aelina pronounces it: fixed spellings plus each protocol's "pronounce as". */
    private fun spoken(text: String): String =
        speech.spoken(text, _state.value.protocols.filter { it.pronounce.isNotBlank() }.associate { it.phrase to it.pronounce })

    /** Shows [text] and says it in Aelina's voice (or the device voice), then runs [then]. */
    private fun say(text: String, then: () -> Unit = { idle() }) {
        val token = ++sayToken
        speech.stop()
        fallback?.stop()
        val pieces = if (speech.ready) speech.sentences(text) else emptyList()
        // On screen, each piece appears as it is spoken; until the first is ready, show the opening one.
        _state.update { it.copy(mode = Mode.Speaking, line = pieces.firstOrNull() ?: text) }
        if (speech.ready) {
            _state.update { it.copy(thinking = true) }
            val parts = Channel<Part>(Channel.UNLIMITED)
            pieces.forEach { parts.trySend(Part(it, spoken(it))) }
            parts.close()
            speakParts(parts, then)
            return
        }
        val t = fallback
        if (t != null && fallbackReady) {
            val id = "u$token"
            afterFallback[id] = then
            t.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        } else {
            main.postDelayed(then, 1200)
        }
    }

    /**
     * Speaks sentences as they arrive on [parts]: each is made while the one before plays, so speech
     * starts as soon as the first sentence is ready (for answers, even before the model has finished).
     */
    /** One piece of speech: [show] is the caption on screen, [say] is the text sent to the voice. */
    private data class Part(val show: String, val say: String)

    private fun speakParts(parts: ReceiveChannel<Part>, then: () -> Unit) {
        val token = ++sayToken
        speech.stop()
        sayJob?.cancel()
        sayJob = viewModelScope.launch {
            val files = Channel<Pair<String, File?>>(Channel.UNLIMITED)
            val maker = launch(Dispatchers.Default) {
                for (p in parts) files.send(p.show to runCatching { speech.render(p.say) }.getOrNull())
                files.close()
            }
            var played = false
            try {
                for ((show, file) in files) {
                    if (token != sayToken) return@launch
                    if (file == null) continue
                    // The caption follows the voice: each piece replaces the last as it starts playing.
                    // A long piece is shown in short parts, paced to how long the audio runs.
                    val bits = Captions.split(show)
                    _state.update { it.copy(thinking = false, mode = Mode.Speaking, line = bits.first()) }
                    val pacer = if (bits.size > 1) launch {
                        val ms = Captions.wavMillis(file)
                        val total = bits.sumOf { it.length }.coerceAtLeast(1)
                        for (i in 0 until bits.lastIndex) {
                            delay(ms * bits[i].length / total)
                            _state.update { if (it.mode == Mode.Speaking) it.copy(line = bits[i + 1]) else it }
                        }
                    } else null
                    val ok = suspendCancellableCoroutine { cont ->
                        if (!speech.play(file) { if (cont.isActive) cont.resume(true) }) cont.resume(false)
                    }
                    pacer?.cancel()
                    played = played || ok
                }
            } finally {
                maker.cancel()
            }
            if (token != sayToken) return@launch
            _state.update { it.copy(thinking = false) }
            if (played) then() else main.postDelayed(then, 900)
        }
    }

    /** Called when Aelina finishes speaking: stand by, or in conversation mode listen again. */
    private fun idle() {
        _state.update { if (it.mode == Mode.Speaking) it.copy(mode = Mode.Idle, micDb = Mic.SILENT, roomDb = Mic.SILENT) else it }
        if (_state.value.conversation && _state.value.mode == Mode.Idle) converse()
    }

    private fun maybeGreet() {
        val voiceSettled = speech.ready || voiceFailed
        if (greeted || model == null || !voiceSettled) return
        greeted = true
        say(greeting())
        // The fifth and last start-up step, about five seconds after the greeting began. Timed on its
        // own rather than after the greeting, because a greeting cut short by a tap never "finishes":
        // start-up must still complete. If the operator is already using Aelina, the line is skipped.
        viewModelScope.launch {
            delay(OPERATIONAL_AFTER_MS)
            var waited = 0L
            while (_state.value.mode == Mode.Speaking && waited < GREETING_MAX_MS) { delay(200); waited += 200 }
            val free = _state.value.mode == Mode.Idle && !_state.value.conversation
            _state.update { it.copy(operational = true) }
            if (free) say(OPERATIONAL.format(you))
        }
    }

    private fun startFallback() {
        voiceFailed = true
        fallback = TextToSpeech(getApplication()) { status ->
            fallbackReady = status == TextToSpeech.SUCCESS
            val t = fallback
            if (fallbackReady && t != null) {
                t.language = Locale.UK
                t.setPitch(0.85f)
                t.setSpeechRate(0.95f)
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String) {}
                    override fun onDone(id: String) { main.post { afterFallback.remove(id)?.invoke() } }
                    @Suppress("OVERRIDE_DEPRECATION") // still the one every Android version calls
                    override fun onError(id: String) { main.post { afterFallback.remove(id)?.invoke() } }
                })
            }
            main.post { _state.update { it.copy(textOnly = !fallbackReady) } }
        }
    }

    // ------------------------------------------------------------------ listening

    /** Tap, Space, Enter or a headset button: answer, then listen for one protocol. */
    fun listen() {
        val m = model ?: return
        if (_state.value.conversation) return endConversation("Conversation mode ended, $you.")
        when (_state.value.mode) {
            Mode.Listening, Mode.Teaching -> { stopListening(); _state.update { it.copy(mode = Mode.Idle) }; return }
            Mode.Thinking -> { stopTalking(); return }
            Mode.Starting, Mode.Broken -> return
            else -> {}
        }
        say("Yes, $you?") { startListening(m, free = false) { heard -> handle(heard) } }
    }

    /**
     * Listens for one utterance. [free] listens for any words (teaching, questions); otherwise only
     * protocol phrases are allowed, which makes made-up names far more reliable.
     */
    private fun startListening(
        m: Model, free: Boolean, teach: Boolean = false, prompt: String = "Listening…", ms: Int = LISTEN_MS,
        onSilence: (() -> Unit)? = null,
        onHeard: (String) -> Unit,
    ) {
        stopListening()
        val l = link
        val evie = throughEvie()
        val k = kroko
        val rec: Ear = runCatching {
            // Questions and conversation use the far more accurate Kroko model; protocols and
            // teaching stay on Vosk with the phrase list, which keeps made-up names reliable.
            if (free && !teach && k != null) KrokoEar(k)
            else if (free) VoskEar(Recognizer(m, 16000f))
            else VoskEar(Recognizer(m, 16000f, JSONArray(Matcher.grammar(_state.value.protocols)).toString()))
        }.getOrElse {
            say("Speech recognition is offline, $you.")
            return
        }
        _state.update {
            it.copy(mode = if (teach) Mode.Teaching else Mode.Listening, line = if (teach) "Say it now…" else prompt, heard = "", micDb = Mic.SILENT, roomDb = Mic.SILENT)
        }
        var done = false
        // Commands act as soon as a protocol is clearly heard, without waiting for silence:
        // the same confident match on two partial results in a row (about 0.2 s) is enough.
        var lastPartial = ""
        var steady = 0
        fun silence() { if (onSilence != null) onSilence() else say(NO_INPUT.format(you)) }
        // Teaching must hear the operator however quietly they speak, so it skips the noise gate.
        val mic = Mic(rec, if (teach) null else Mic.GATES[_state.value.gate], object : Mic.Listener {
            override fun partial(text: String) {
                _state.update { it.copy(heard = text) }
                if (free || teach || done) return
                if (text == lastPartial) steady++ else { lastPartial = text; steady = 0 }
                if (steady < 1) return
                val early = Matcher.isQuestion(text) ||
                    (Matcher.match(text, _state.value.protocols) as? Matcher.Result.Match)?.let { it.score >= EARLY_MIN } == true
                if (!early) return
                done = true
                stopListening()
                onHeard(text)
            }
            override fun heard(text: String, db: Float) {
                if (done) return
                done = true
                stopListening()
                _state.update { it.copy(heard = text) }
                onHeard(text)
            }
            // Speech below the noise gate: clear any half-heard words and keep listening.
            override fun ignored(text: String, db: Float) = _state.update { it.copy(heard = "") }
            override fun level(voice: Float, room: Float) = _state.update { it.copy(micDb = voice, roomDb = room) }
            override fun timeout() {
                if (done) return
                done = true
                stopListening()
                silence()
            }
            override fun error(e: Exception) {
                if (done) return
                done = true
                stopListening()
                _state.update { it.copy(conversation = false) }
                say("Audio input reported a fault, $you.")
            }
        }, if (evie && l != null) l.source() else Mic.DeviceSource())
        runCatching { mic.start(ms) }.onFailure {
            _state.update { it.copy(conversation = false) }
            say("Audio input is unavailable, $you.")
            return
        }
        listener = mic
    }

    private fun stopListening() {
        listener?.stop()
        listener = null
    }

    private fun handle(heard: String) {
        Memory.command(heard)?.let { return memoryCommand(it) }
        if (Matcher.isSync(heard)) return syncCloud(byVoice = true)
        if (Matcher.isQuestion(heard)) return askByVoice()
        when (val r = Matcher.match(heard, _state.value.protocols)) {
            is Matcher.Result.Match -> run(r.protocol)
            is Matcher.Result.Unsure -> say("Two protocols match, $you. ${r.first.phrase}, or ${r.second.phrase}. Please specify.") {
                model?.let { m -> startListening(m, free = false) { handle(it) } }
            }
            Matcher.Result.Nothing -> say(NOT_RECOGNISED.format(you))
        }
    }

    /** Carries out a protocol: reply, open its link, or reply then open. */
    fun run(p: Protocol) {
        // Remember it for the RECENT filter (only saved protocols; a test run from the editor may be unsaved).
        if (_state.value.protocols.any { it.id == p.id }) {
            val r = ProtocolTools.ran(_state.value.recent, p.id, System.currentTimeMillis())
            store.recent = r
            _state.update { it.copy(recent = r) }
        }
        // Opening a link puts the browser in front, where the mic can't listen: conversation mode ends.
        if (p.hasLink) _state.update { it.copy(conversation = false) }
        when {
            p.hasReply && p.hasLink -> say(reply(p)) { idle(); open(p.link) }
            p.hasReply -> say(reply(p))
            p.hasLink -> {
                // One of three lines, never the same one twice in a row.
                val n = ((0..2) - lastLine).random().also { lastLine = it }
                say(launchLines(p)[n]) { idle(); open(p.link) }
            }
            else -> say("Protocol ${p.phrase} has no response configured, $you.")
        }
    }

    private fun open(link: String) {
        val uri = Uri.parse(if (link.contains("://")) link.trim() else "https://${link.trim()}")
        runCatching {
            getApplication<Application>().startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { say("Unable to open the link, $you. No browser is available.") }
    }

    // ------------------------------------------------------------------ Speak screen

    /** Says whatever was typed, and remembers it for quick repeats. */
    fun speak(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        val list = (listOf(t) + _state.value.spoken.filter { it != t }).take(ProtocolStore.MAX_SPOKEN)
        store.spoken = list
        _state.update { it.copy(spoken = list) }
        say(t.replace("{you}", you))
    }

    fun forgetSpoken(text: String) {
        val list = _state.value.spoken - text
        store.spoken = list
        _state.update { it.copy(spoken = list) }
    }

    /** Lets the editor play a reply before saving. */
    fun preview(text: String) {
        if (text.isNotBlank()) say(text.replace("{you}", you))
    }

    fun setGauntlet(on: Boolean) = _state.update { it.copy(gauntletOn = on) }

    /** Noise gate: 0 off, 1 low, 2 medium, 3 high. Takes effect the next time Aelina listens. */
    fun setGate(level: Int) {
        store.gate = level
        _state.update { it.copy(gate = store.gate) }
    }

    /** Deep think depth, in tokens of reasoning ([Brain.MIN_THINK]..[Brain.MAX_THINK]). */
    fun setThinkBudget(tokens: Int) {
        val t = tokens.coerceIn(Brain.MIN_THINK, Brain.MAX_THINK)
        store.thinkBudget = t
        _state.update { it.copy(thinkBudget = t) }
    }

    fun setDeepThink(on: Boolean) {
        store.deepThink = on
        _state.update { it.copy(deepThink = on) }
    }

    /** The gauntlet's Stop key: end any speech, listening or answer at once. */
    fun stopAll() {
        stopTalking()
        stopListening()
        _state.update { it.copy(conversation = false) }
        _state.update {
            if (it.mode == Mode.Listening || it.mode == Mode.Teaching || it.mode == Mode.Thinking || it.mode == Mode.Speaking)
                it.copy(mode = Mode.Idle, line = "Standing by.", heard = "") else it
        }
    }

    fun stopTalking() {
        sayJob?.cancel()
        sayJob = null
        askJob?.cancel()
        askJob = null
        sayToken++
        speech.stop()
        fallback?.stop()
        _state.update { it.copy(mode = if (it.mode == Mode.Speaking || it.mode == Mode.Thinking) Mode.Idle else it.mode, thinking = false) }
    }

    // ------------------------------------------------------------------ teaching & editing

    /** Listens with no word list, so [onHeard] gets how the model hears you say a phrase. */
    fun teach(onHeard: (String) -> Unit) {
        val m = model ?: return
        _state.update { it.copy(conversation = false) }
        stopTalking()
        startListening(m, free = true, teach = true) { heard ->
            _state.update { it.copy(mode = Mode.Idle, line = "Heard \"$heard\"") }
            onHeard(heard)
        }
    }

    fun cancelTeach() {
        stopListening()
        _state.update { it.copy(mode = Mode.Idle) }
    }

    /** False when the list is full. */
    fun saveProtocol(p: Protocol): Boolean {
        if (p.cloud) return true // read-only here: changed on GitHub
        val list = _state.value.protocols
        val exists = list.any { it.id == p.id }
        if (!exists && list.count { !it.cloud } >= ProtocolStore.MAX) return false
        setProtocols(if (exists) list.map { if (it.id == p.id) p else it } else list + p)
        return true
    }

    fun deleteProtocol(p: Protocol) {
        if (!p.cloud) setProtocols(_state.value.protocols.filterNot { it.id == p.id })
    }

    /** Removes [p] from the protocols; with [keep] it moves into the knowledge core instead of being deleted. */
    fun removeProtocol(p: Protocol, keep: Boolean) {
        if (keep) addNotes(listOf(p))
        deleteProtocol(p)
    }

    /** Clears every protocol. Yes: start fresh. No ([keep]): they move into the knowledge core. */
    fun clearProtocols(keep: Boolean) {
        if (keep) addNotes(local)
        local = emptyList()
        store.save(local)
        _state.update { it.copy(protocols = Cloud.merge(local, cloud)) }
    }

    private fun addNotes(moved: List<Protocol>) {
        val phrases = moved.map { Matcher.clean(it.phrase) }.toSet()
        // A newer copy of the same phrase replaces the older note.
        setNotes((_state.value.notes.filterNot { Matcher.clean(it.phrase) in phrases } + moved).takeLast(ProtocolStore.MAX_NOTES))
    }

    fun forgetNote(n: Protocol) = setNotes(_state.value.notes.filterNot { it.id == n.id })

    /** Moves notes back into the protocols, as many as fit. Returns how many were restored. */
    fun restoreNotes(list: List<Protocol>): Int {
        val room = ProtocolStore.MAX - _state.value.protocols.count { !it.cloud }
        val back = list.take(room.coerceAtLeast(0))
        if (back.isEmpty()) return 0
        val ids = back.map { it.id }.toSet()
        setProtocols(_state.value.protocols.filterNot { it.id in ids } + back)
        setNotes(_state.value.notes.filterNot { it.id in ids })
        return back.size
    }

    private fun setNotes(list: List<Protocol>) {
        store.notes = list
        _state.update { it.copy(notes = list) }
    }

    /**
     * Saves the local protocols in [list] (cloud ones are never saved here). Local protocols a cloud
     * protocol replaces aren't in the list Aelina shows, so they are carried over unchanged.
     */
    private fun setProtocols(list: List<Protocol>) {
        val keys = cloud.map { Matcher.clean(it.phrase) }.toSet()
        val mine = list.filterNot { it.cloud }
        val ids = mine.map { it.id }.toSet()
        local = mine + local.filter { Matcher.clean(it.phrase) in keys && it.id !in ids }
        store.save(local)
        _state.update { it.copy(protocols = Cloud.merge(local, cloud)) }
    }

    // ------------------------------------------------------------------ cloud protocols

    /** Changes where the cloud protocols come from, then syncs. Blank turns them off. */
    fun setCloudRepo(repo: String) {
        store.cloudRepo = repo
        _state.update { it.copy(cloudRepo = store.cloudRepo) }
        if (Cloud.url(store.cloudRepo) == null) {
            cloud = emptyList()
            store.cloud = cloud
            store.cloudSynced = 0L
            _state.update { it.copy(protocols = Cloud.merge(local, cloud), cloudCount = 0, cloudNote = "") }
        } else {
            syncCloud()
        }
    }

    /**
     * Fetches the cloud protocols from GitHub. At start-up it is quiet; asked by voice ("update
     * protocols"), Aelina says how it went. A failed sync keeps the last good copy.
     */
    /** Syncs quietly if the last sync is older than [maxAgeMs] and Aelina is free (not talking or listening). */
    fun syncIfStale(maxAgeMs: Long = Cloud.STALE_MS) {
        if (_state.value.mode != Mode.Idle) return
        if (System.currentTimeMillis() - store.cloudSynced < maxAgeMs) return
        syncCloud()
    }

    fun syncCloud(byVoice: Boolean = false) {
        val url = Cloud.url(store.cloudRepo)
        if (url == null) {
            _state.update { it.copy(cloudDone = true) }
            if (byVoice) say("Cloud protocols are off, $you. Add a GitHub repo in Settings.")
            return
        }
        if (_state.value.syncing) return
        _state.update { it.copy(syncing = true) }
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { Cloud.fetch(url) }
            val kept = cloud.size
            val (note, line) = when (r) {
                is Cloud.Result.Ok -> {
                    cloud = r.protocols
                    store.cloud = cloud
                    store.cloudSynced = System.currentTimeMillis()
                    syncedNote(store.cloudSynced, cloud.size) to
                        "Protocols updated, $you. ${cloud.size} from the cloud."
                }
                Cloud.Result.NotFound ->
                    "No ${Cloud.FILE} found in ${store.cloudRepo}" + keptNote(kept) to
                        "I couldn't find the protocols file on GitHub, $you."
                Cloud.Result.BadFile ->
                    "${Cloud.FILE} has a mistake in it" + keptNote(kept) to
                        "The protocols file on GitHub has a mistake, $you. I kept the saved protocols."
                is Cloud.Result.Offline ->
                    "Couldn't reach GitHub (${r.why})" + keptNote(kept) to
                        "I couldn't reach GitHub, $you. Using the saved protocols."
            }
            _state.update {
                it.copy(
                    protocols = Cloud.merge(local, cloud), cloudCount = cloud.size, cloudNote = note,
                    syncing = false, cloudDone = true,
                )
            }
            if (byVoice) say(line)
        }
    }

    private fun keptNote(n: Int) = if (n > 0) " · using the saved $n" else ""

    private fun syncedNote(at: Long, n: Int): String =
        if (at == 0L) "" else "Synced %s · %d protocol%s".format(
            java.text.SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(java.util.Date(at)), n, if (n == 1) "" else "s",
        )

    // ------------------------------------------------------------------ backup

    /** Protocols, knowledge notes and address as one file, for Data settings → Export. */
    fun backup(): String = store.backupJson(_state.value.protocols.filterNot { it.cloud }, _state.value.notes, _state.value.address)

    /** Says how an export went, in Data settings. */
    fun exported(ok: Boolean) {
        val n = _state.value.protocols.count { !it.cloud }
        _state.update { it.copy(dataNote = if (ok) "Exported $n protocol${if (n == 1) "" else "s"}." else "Export failed. Try another folder.") }
    }

    /**
     * Adds a backup's protocols to the list without losing any: one with the same phrase is
     * updated, new ones are added while there is room. Notes are merged the same way.
     */
    fun restore(text: String) {
        val b = store.readBackup(text)
        if (b == null) {
            _state.update { it.copy(dataNote = "That file isn't an Aelina backup.") }
            return
        }
        var list = _state.value.protocols.filterNot { it.cloud }
        var updated = 0
        var added = 0
        var full = 0
        for (p in b.protocols) {
            val i = list.indexOfFirst { Matcher.clean(it.phrase) == Matcher.clean(p.phrase) }
            when {
                i >= 0 -> { list = list.toMutableList().also { it[i] = p.copy(id = list[i].id) }; updated++ }
                list.size < ProtocolStore.MAX -> { list = list + p; added++ }
                else -> full++
            }
        }
        setProtocols(list)
        if (b.notes.isNotEmpty()) addNotes(b.notes)
        if (b.address.isNotBlank() && b.address != _state.value.address) setAddress(b.address)
        _state.update {
            it.copy(
                dataNote = buildString {
                    append("Imported: $added new, $updated updated")
                    if (full > 0) append(", $full skipped (the list holds ${ProtocolStore.MAX})")
                    append(".")
                },
            )
        }
    }

    fun clearDataNote() = _state.update { it.copy(dataNote = "") }

    fun setAddress(a: String) {
        store.address = a
        _state.update { it.copy(address = store.address) }
        if (speech.ready) viewModelScope.launch(Dispatchers.Default) { warmUp() }
    }

    // ------------------------------------------------------------------ knowledge core

    /** Describes how the previous session ended, if it crashed and that hasn't been reported yet. */
    private fun lastCrash(): String {
        if (Build.VERSION.SDK_INT < 30) return ""
        return runCatching {
            val am = getApplication<Application>().getSystemService(ActivityManager::class.java)
            val info = am.getHistoricalProcessExitReasons(null, 0, 1).firstOrNull() ?: return ""
            if (info.timestamp <= store.lastCrashSeen) return ""
            store.lastCrashSeen = info.timestamp
            val kind = when (info.reason) {
                ApplicationExitInfo.REASON_CRASH -> "app error"
                ApplicationExitInfo.REASON_CRASH_NATIVE -> "native crash"
                ApplicationExitInfo.REASON_LOW_MEMORY -> "out of memory"
                ApplicationExitInfo.REASON_ANR -> "not responding"
                else -> return ""
            }
            val log = File(getApplication<Application>().filesDir, CRASH_LOG)
            val detail = runCatching { log.readText().trim() }.getOrDefault("")
            log.delete()
            val time = java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.UK).format(java.util.Date(info.timestamp))
            "Last session closed unexpectedly ($kind, $time)." + (if (detail.isNotBlank()) " $detail" else "")
        }.getOrDefault("")
    }


    private fun modelMb() = if (brain.installed) (brain.file.length() / (1024 * 1024)).toInt() else 0

    /** Status when nothing is loading. */
    private fun restingKnowledge() = when {
        !brain.installed -> Knowledge.Missing
        brain.ready -> Knowledge.Online
        !store.brainOn -> Knowledge.Off
        else -> Knowledge.Loading
    }

    /** Model settings' view of both slots. */
    private fun refreshSlots() {
        fun info(b: Brain) = SlotInfo(if (b.installed) (b.file.length() / (1024 * 1024)).toInt() else 0, if (b.installed) b.modelName() else "", b.ready)
        _state.update { it.copy(fastSlot = info(fast), smartSlot = info(smart)) }
    }

    /** Loads the model in use, then the other one too if there is memory for both. */
    private fun loadModels() {
        if (brain.installed && !brain.ready) loadBrain(brain)
        val other = if (brain === fast) smart else fast
        // Loads after the model in use (the lock keeps them in turn), and only if memory allows then.
        if (other.installed && !other.ready) loadBrain(other, onlyIfRoom = true)
    }

    private fun loadBrain(b: Brain = brain, onlyIfRoom: Boolean = false) {
        if (b === brain) _state.update { it.copy(knowledge = Knowledge.Loading, knowledgeNote = "") }
        viewModelScope.launch(Dispatchers.Default) {
            val r = loadLock.withLock {
                if (b.ready) return@withLock Result.success(Unit)
                if (onlyIfRoom && !roomFor(b)) return@withLock Result.success(Unit)
                // A native crash while starting on the GPU can't be caught: the flag survives it, so the
                // next start goes straight to the CPU instead of crashing again.
                if (store.gpuTrying) {
                    store.gpuTrying = false
                    store.gpuBroken = true
                    store.gpuNote = "The GPU crashed while starting the model."
                }
                val gpu = store.gpuOn && !store.gpuBroken
                if (gpu) store.gpuTrying = true
                val res = runCatching { b.load(gpu) }
                if (gpu) store.gpuTrying = false
                if (gpu && b.backend == "CPU") {
                    store.gpuBroken = true
                    store.gpuNote = b.gpuError.ifBlank { "The GPU could not run this model." }
                }
                res
            }
            withContext(Dispatchers.Main) {
                refreshSlots()
                _state.update { it.copy(gpuNote = store.gpuNote) }
                if (b !== brain) return@withContext
                // A background load skipped for lack of memory also "succeeds": only a loaded model is online.
                r.onSuccess { _state.update { it.copy(knowledge = if (b.ready) Knowledge.Online else restingKnowledge(), knowledgeNote = "", brainBackend = b.backend) } }
                r.onFailure { e -> _state.update { it.copy(knowledge = Knowledge.Fault, knowledgeNote = e.message ?: e.javaClass.simpleName) } }
            }
        }
    }

    /** FAST or SMART: switches the model in use (instant if it's already loaded). */
    fun setSlot(s: Slot) {
        if (s == slotOf(brain)) return
        stopTalking()
        val old = brain
        brain = brainFor(s)
        store.fastModel = s == Slot.Fast
        // Keep the old model only if the new one fits beside it.
        val target = brain
        if (!target.ready && old.ready && !roomFor(target)) old.release()
        _state.update {
            it.copy(
                slot = s, modelMb = modelMb(), modelName = brain.modelName().takeIf { brain.installed } ?: "",
                knowledge = restingKnowledge(), knowledgeNote = "", brainBackend = brain.backend, answerSecs = 0f,
            )
        }
        refreshSlots()
        if (store.brainOn && brain.installed && !brain.ready) loadBrain(brain)
    }

    /** Allows or forbids the GPU. Allowing it again retries the GPU, even after it failed. */
    fun setGpu(on: Boolean) {
        stopTalking()
        store.gpuOn = on
        if (on) { store.gpuBroken = false; store.gpuNote = "" }
        _state.update { it.copy(gpuOn = on, gpuNote = store.gpuNote) }
        fast.release()
        smart.release()
        _state.update { it.copy(knowledge = restingKnowledge(), brainBackend = "") }
        refreshSlots()
        if (store.brainOn) loadModels()
    }

    /** Which slot the file picker installs into. */
    private var installSlot = Slot.Smart

    /** Picks the slot that the next [installBrain] fills. */
    fun pickSlot(s: Slot) { installSlot = s }

    /** Copies a model file picked by the operator into the slot chosen with [pickSlot], then loads it. */
    fun installBrain(uri: Uri) {
        val target = brainFor(installSlot)
        if (_state.value.knowledge == Knowledge.Installing || _state.value.knowledge == Knowledge.Loading) return
        stopTalking()
        _state.update { it.copy(knowledge = Knowledge.Installing, installProgress = 0f, knowledgeNote = "") }
        viewModelScope.launch(Dispatchers.IO) {
            var last = 0f
            val r = runCatching {
                target.install(uri) { p ->
                    if (p - last >= 0.01f || p >= 1f) { last = p; _state.update { it.copy(installProgress = p) } }
                }
            }
            withContext(Dispatchers.Main) {
                _state.update { it.copy(modelMb = modelMb(), modelName = brain.modelName()) }
                refreshSlots()
                r.onFailure { e -> _state.update { it.copy(knowledge = Knowledge.Fault, knowledgeNote = e.message ?: "Copy failed.") } }
                r.onSuccess {
                    store.brainOn = true
                    _state.update { it.copy(knowledgeOn = true, knowledge = restingKnowledge()) }
                    if (target === brain) loadBrain(target) else loadBrain(target, onlyIfRoom = true)
                }
            }
        }
    }

    fun setBrainOn(on: Boolean) {
        store.brainOn = on
        _state.update { it.copy(knowledgeOn = on) }
        if (on) {
            loadModels()
        } else {
            stopTalking()
            fast.release()
            smart.release()
            refreshSlots()
            _state.update { it.copy(knowledge = restingKnowledge(), knowledgeNote = "") }
        }
    }

    fun removeBrain(s: Slot = slotOf(brain)) {
        stopTalking()
        val b = brainFor(s)
        b.delete()
        refreshSlots()
        if (b !== brain) return
        _state.update { it.copy(knowledge = restingKnowledge(), modelMb = 0, modelName = "", knowledgeNote = "", answer = "", question = "", brainBackend = "") }
    }

    private fun knowledgeOffline(): String = when (_state.value.knowledge) {
        Knowledge.Missing -> "No knowledge core is installed, $you."
        Knowledge.Loading, Knowledge.Installing -> "My knowledge core is still loading, $you."
        else -> "My knowledge core is offline, $you."
    }

    /** "Question": Aelina listens for any words, then answers from the knowledge core. */
    private fun askByVoice() {
        val m = model ?: return
        if (!brain.ready) return say(knowledgeOffline())
        say("Go ahead, $you.") {
            startListening(m, free = true, prompt = "Listening for your question…", ms = QUESTION_MS) { heard -> ask(heard) }
        }
    }

    /**
     * Answers [question] from the knowledge core, showing the answer as it is written, then says it.
     * In conversation mode the question can follow on from the ones before.
     */
    fun ask(question: String) {
        val q = question.trim()
        if (q.isEmpty()) return
        stopTalking()
        stopListening()
        // "… dot" saves a memory and "forget that" removes one; neither needs the knowledge core.
        Memory.command(q)?.let { return memoryCommand(it) }
        if (!brain.ready) return say(knowledgeOffline())
        // Questions about Aelina's own screen get a short description of it, so she can answer them.
        // Then anything the operator asked her to remember that relates to the question.
        val facts = AppGuide.facts(q) + Memory.relevant(q, _state.value.memories).map(Memory::fact) +
            Notes.relevant(q, _state.value.notes).map { Notes.fact(it, you) }
        val followUp = _state.value.conversation
        // Deep think only exists on the SMART model.
        val deep = _state.value.deepThink && brain === smart
        _state.update { it.copy(mode = Mode.Thinking, question = q, answer = "", answerSecs = 0f, line = if (deep) "Thinking deeply…" else "Analysing…", heard = q) }
        val asked = android.os.SystemClock.elapsedRealtime()
        askJob = viewModelScope.launch {
            var raw = ""
            var timed = false
            // Finished sentences go to the voice while the model is still writing the rest.
            val stream = speech.ready
            val parts = Channel<Part>(Channel.UNLIMITED)
            var sent = 0
            var started = false
            // Deep think: say something at once, so the reasoning doesn't feel like dead air.
            if (deep && stream) {
                val wait = "One moment, $you."
                parts.trySend(Part(wait, spoken(wait)))
                speakParts(parts) { idle() }
                started = true
            }
            fun feed(final: Boolean) {
                if (!stream) return
                // The first piece may be a short clause, so the voice starts as soon as possible.
                val all = speech.sentences(Brain.forSpeech(raw, sentences = MAX_SPOKEN), quickStart = true)
                val done = if (final) all else all.dropLast(1) // the last piece may be unfinished
                while (sent < done.size) {
                    parts.trySend(Part(done[sent], spoken(done[sent])))
                    if (!started) { speakParts(parts) { idle() }; started = true }
                    sent++
                }
            }
            try {
                brain.ask(q, you, facts, followUp, deep, _state.value.thinkBudget).flowOn(Dispatchers.Default).collect { s ->
                    raw = s
                    val shown = Brain.forSpeech(s, sentences = 99)
                    // Time to the first words: what the class actually waits for.
                    if (!timed && shown.isNotBlank()) {
                        timed = true
                        val secs = (android.os.SystemClock.elapsedRealtime() - asked) / 1000f
                        _state.update { it.copy(answer = shown, answerSecs = secs) }
                    } else {
                        _state.update { it.copy(answer = shown) }
                    }
                    feed(final = false)
                }
            } catch (e: CancellationException) {
                parts.close()
                throw e
            } catch (e: Throwable) {
                if (raw.isBlank()) {
                    parts.close()
                    _state.update { it.copy(answer = "") }
                    askJob = null
                    say("My knowledge core reported a fault, $you.")
                    return@launch
                }
            }
            val shown = Brain.forSpeech(raw, sentences = 99)
            val spokenAnswer = Brain.forSpeech(raw, sentences = MAX_SPOKEN).ifBlank { "I have no answer to that, $you." }
            // While speaking, the caption keeps following the voice; the full answer is on the Ask screen.
            _state.update { it.copy(answer = shown.ifBlank { spokenAnswer }, line = if (sent > 0) it.line else shown.ifBlank { spokenAnswer }) }
            feed(final = true)
            // The voice already started (deep think) but the answer gave no sentences: say the fallback there.
            if (sent == 0 && started) { parts.trySend(Part(spokenAnswer, spoken(spokenAnswer))); sent = 1 }
            parts.close()
            askJob = null
            if (raw.isNotBlank()) logExchange(q, shown.ifBlank { spokenAnswer })
            if (sent == 0) say(spokenAnswer)
        }
    }

    // ------------------------------------------------------------------ memory and storage

    private fun memoryCommand(c: Memory.Command) {
        when (c) {
            is Memory.Command.Remember -> {
                setMemories(Memory.add(_state.value.memories, MemoryItem(text = c.text, time = System.currentTimeMillis())))
                _state.update { it.copy(heard = c.text) }
                say("Noted, $you.")
            }
            Memory.Command.ForgetLast -> {
                val list = _state.value.memories
                if (list.isEmpty()) return say("There is nothing in memory to forget, $you.")
                setMemories(list.drop(1))
                say("Forgotten, $you.")
            }
        }
    }

    private fun setMemories(list: List<MemoryItem>) {
        memory.memories = list
        _state.update { it.copy(memories = list) }
    }

    fun deleteMemory(id: String) = setMemories(_state.value.memories.filterNot { it.id == id })
    fun clearMemories() = setMemories(emptyList())

    private fun logExchange(q: String, a: String) {
        val list = (listOf(Exchange(question = q, answer = a, time = System.currentTimeMillis())) + _state.value.conversations).take(Memory.MAX_LOG)
        memory.conversations = list
        _state.update { it.copy(conversations = list) }
    }

    fun deleteExchange(id: String) {
        val list = _state.value.conversations.filterNot { it.id == id }
        memory.conversations = list
        _state.update { it.copy(conversations = list) }
    }

    fun clearConversations() {
        memory.conversations = emptyList()
        _state.update { it.copy(conversations = emptyList()) }
    }

    /** Measures the voice cache and free space, for the Data & storage screen. */
    fun refreshStorage() {
        viewModelScope.launch(Dispatchers.IO) {
            val (files, bytes) = speech.cacheStats()
            val free = runCatching { android.os.StatFs(getApplication<Application>().filesDir.path).availableBytes }.getOrDefault(-1L)
            _state.update { it.copy(storage = StorageInfo(files, bytes, free)) }
        }
    }

    /** Deletes the saved voice lines. They are made again the next time they are spoken. */
    fun clearVoiceCache() {
        stopTalking()
        viewModelScope.launch(Dispatchers.IO) {
            speech.clearCache()
            refreshStorage()
        }
    }

    // ------------------------------------------------------------------ conversation mode

    /** Long-press on the core: start or end conversation mode. */
    fun toggleConversation() {
        if (_state.value.conversation) endConversation("Conversation mode ended, $you.") else startConversation()
    }

    private fun startConversation() {
        if (model == null) return
        when (_state.value.mode) { Mode.Starting, Mode.Broken -> return; else -> {} }
        stopTalking()
        stopListening()
        brain.forget()
        lastHeardAt = System.currentTimeMillis()
        _state.update { it.copy(conversation = true, heard = "") }
        say(
            if (brain.ready) "Conversation mode, $you. I am listening."
            else "Conversation mode, $you. My knowledge core is offline, so protocols only.",
        )
    }

    /** Ends conversation mode, saying [line] if given. */
    private fun endConversation(line: String? = null) {
        _state.update { it.copy(conversation = false) }
        stopListening()
        if (line != null) say(line) else _state.update { it.copy(mode = Mode.Idle, line = "Standing by.", heard = "") }
    }

    /** Listens again; long silence ends conversation mode by itself. */
    private fun converse() {
        val m = model ?: return
        if (!_state.value.conversation) return
        if (System.currentTimeMillis() - lastHeardAt > CONVERSE_IDLE_MS) {
            return endConversation("No one has spoken for a while, $you. Conversation mode ended.")
        }
        startListening(m, free = true, prompt = "Conversation · listening…", ms = CONVERSE_LISTEN_MS, onSilence = { converse() }) { heard ->
            onConversation(heard)
        }
    }

    private fun onConversation(heard: String) {
        lastHeardAt = System.currentTimeMillis()
        if (Matcher.isSync(heard)) return syncCloud(byVoice = true)
        when (val turn = Matcher.conversationTurn(heard, _state.value.protocols)) {
            Matcher.Turn.End -> endConversation("Conversation mode ended, $you.")
            Matcher.Turn.Noise -> converse()
            is Matcher.Turn.Run -> run(turn.protocol)
            Matcher.Turn.Ask -> if (brain.ready) ask(heard) else say(NOT_RECOGNISED.format(you))
        }
    }

    override fun onCleared() {
        askJob?.cancel()
        fast.release()
        smart.release()
        stopListening()
        link?.close()
        speech.release()
        fallback?.shutdown()
        model?.close()
    }

    companion object {
        const val LISTEN_MS = 7000
        /** A partial result this sure of a protocol runs it before the speaker falls silent. */
        const val EARLY_MIN = 0.9
        const val QUESTION_MS = 10000
        /** Conversation mode: each listen lasts this long, then quietly starts again. */
        const val CONVERSE_LISTEN_MS = 15000
        /** Conversation mode ends by itself after this long without hearing anyone. */
        const val CONVERSE_IDLE_MS = 3 * 60 * 1000L
        /** Most sentences of an answer that are read aloud (all are shown). */
        const val MAX_SPOKEN = 4
        const val CRASH_LOG = "last_crash.txt"

        /** Saves the error behind an app crash (first lines of the stack trace) so the next start can show it. */
        fun installCrashLog(context: android.content.Context) {
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            val file = File(context.filesDir, CRASH_LOG)
            Thread.setDefaultUncaughtExceptionHandler { t, e ->
                runCatching {
                    val lines = e.stackTraceToString().lines().take(4).joinToString(" | ") { it.trim() }
                    file.writeText(lines.take(400))
                }
                previous?.uncaughtException(t, e)
            }
        }

        // Aelina speaks as a system reporting to its operator: calm, brief, slightly formal.
        const val NOT_RECOGNISED = "Command not recognised, %s."
        /** Said once, after the greeting, when start-up is complete. */
        const val OPERATIONAL = "Systems are now fully operational, %s."
        /** "Fully operational" comes this long after the greeting begins. */
        const val OPERATIONAL_AFTER_MS = 5000L
        /** Longest wait for a slow greeting to end before start-up completes anyway. */
        const val GREETING_MAX_MS = 8000L
        /** Memory left free after loading a second model: room for hearing, voice and Android. */
        const val SPARE_MEMORY = 1536L * 1024 * 1024
        const val NO_INPUT = "No input detected, %s."
    }
}

/** Figures for the Data & storage screen. [freeBytes] is -1 when the panel did not report it. */
data class StorageInfo(val voiceFiles: Int = 0, val voiceBytes: Long = 0, val freeBytes: Long = -1)

/** What Aelina says when a remote (Evie or Veronica) connects or leaves. */
internal fun remoteLine(connected: Boolean, name: String, you: String) =
    if (connected) "$name connected, $you. I'm listening through $name."
    else "$name disconnected, $you. Back to the panel microphone."

/** What Aelina says when [other] tries to connect while [inUse] is connected. */
internal fun busyLine(inUse: String, other: String, you: String) =
    if (inUse == other) "Another $other is trying to connect, $you. $inUse is already connected."
    else "$inUse is already connected, $you. Disconnect $inUse to use $other."
