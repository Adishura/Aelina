package com.adishura.caelus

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
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.StorageService
import java.util.Calendar
import java.util.Locale

enum class Mode { Starting, Idle, Listening, Thinking, Speaking, Teaching, Broken }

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
    /** Listening through the phone mic instead of the panel's microphone. */
    val phoneMic: Boolean = false,
    /** A phone mic is on the network and has been heard from recently. */
    val phoneConnected: Boolean = false,
)

/**
 * Aelina: listens offline (Vosk), finds the protocol you asked for, answers in its own voice and
 * opens links. Lives in a ViewModel so rotating the screen doesn't stop it.
 */
class Assistant(app: Application) : AndroidViewModel(app) {
    private val store = ProtocolStore(app)
    private val speech = Speech(app)
    private val brain = Brain(app)
    private var askJob: Job? = null
    private var sayJob: Job? = null
    private val main = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(
        CaelusState(
            protocols = store.load(), address = store.address, spoken = store.spoken, notes = store.notes,
            gate = store.gate, deepThink = store.deepThink, phoneMic = store.phoneMic,
        ),
    )
    val state: StateFlow<CaelusState> = _state

    private var model: Model? = null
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
        StorageService.unpack(app, "model-en-in", "model",
            { m -> model = m; maybeGreet() },
            { e -> _state.update { it.copy(mode = Mode.Broken, line = "Speech recognition failed to load: ${e.message}") } },
        )
        viewModelScope.launch(Dispatchers.Default) {
            val ok = runCatching { speech.load() }.isSuccess
            withContext(Dispatchers.Main) {
                if (ok) _state.update { it.copy(voiceReady = true) } else startFallback()
                maybeGreet()
            }
            if (ok) warmUp()
        }
        _state.update { it.copy(knowledgeOn = store.brainOn, modelMb = modelMb(), modelName = brain.modelName(), knowledge = restingKnowledge(), crashNote = lastCrash()) }
        if (brain.installed && store.brainOn) loadBrain()
        if (store.phoneMic) startLink()
    }

    // ------------------------------------------------------------------ phone mic

    /** Listen through a phone in phone-mic mode (true) or the panel's own microphone (false). */
    fun setPhoneMic(on: Boolean) {
        store.phoneMic = on
        _state.update { it.copy(phoneMic = on) }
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
            while (true) {
                _state.update { it.copy(phoneConnected = l.connected) }
                delay(1000)
            }
        }
    }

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
        val lines = listOf(greeting(), "Yes, $you?", NOT_RECOGNISED.format(you), NO_INPUT.format(you)) +
            list.filter { it.hasReply }.map { reply(it) } +
            list.filter { it.hasLink }.flatMap { launchLines(it) }
        for (line in lines) for (part in speech.sentences(spoken(line))) {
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
        _state.update { it.copy(mode = Mode.Speaking, line = text) }
        if (speech.ready) {
            _state.update { it.copy(thinking = true) }
            val parts = Channel<String>(Channel.UNLIMITED)
            speech.sentences(spoken(text)).forEach { parts.trySend(it) }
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
    private fun speakParts(parts: ReceiveChannel<String>, then: () -> Unit) {
        val token = ++sayToken
        speech.stop()
        sayJob?.cancel()
        sayJob = viewModelScope.launch {
            val files = Channel<File?>(Channel.UNLIMITED)
            val maker = launch(Dispatchers.Default) {
                for (p in parts) files.send(runCatching { speech.render(p) }.getOrNull())
                files.close()
            }
            var played = false
            try {
                for (file in files) {
                    if (token != sayToken) return@launch
                    if (file == null) continue
                    _state.update { it.copy(thinking = false, mode = Mode.Speaking) }
                    val ok = suspendCancellableCoroutine { cont ->
                        if (!speech.play(file) { if (cont.isActive) cont.resume(true) }) cont.resume(false)
                    }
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
        if (_state.value.phoneMic && (l == null || !l.connected)) {
            _state.update { it.copy(conversation = false) }
            say("The phone mic is not connected, $you.")
            return
        }
        val rec = runCatching {
            if (free) Recognizer(m, 16000f)
            else Recognizer(m, 16000f, JSONArray(Matcher.grammar(_state.value.protocols)).toString())
        }.getOrElse {
            say("Speech recognition is offline, $you.")
            return
        }
        _state.update {
            it.copy(mode = if (teach) Mode.Teaching else Mode.Listening, line = if (teach) "Say it now…" else prompt, heard = "", micDb = Mic.SILENT, roomDb = Mic.SILENT)
        }
        var done = false
        fun silence() { if (onSilence != null) onSilence() else say(NO_INPUT.format(you)) }
        // Teaching must hear the operator however quietly they speak, so it skips the noise gate.
        val mic = Mic(rec, if (teach) null else Mic.GATES[_state.value.gate], object : Mic.Listener {
            override fun partial(text: String) = _state.update { it.copy(heard = text) }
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
        }, if (_state.value.phoneMic && l != null) l.source() else Mic.DeviceSource())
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
        val list = _state.value.protocols
        val exists = list.any { it.id == p.id }
        if (!exists && list.size >= ProtocolStore.MAX) return false
        setProtocols(if (exists) list.map { if (it.id == p.id) p else it } else list + p)
        return true
    }

    fun deleteProtocol(p: Protocol) = setProtocols(_state.value.protocols.filterNot { it.id == p.id })

    /** Removes [p] from the protocols; with [keep] it moves into the knowledge core instead of being deleted. */
    fun removeProtocol(p: Protocol, keep: Boolean) {
        if (keep) addNotes(listOf(p))
        deleteProtocol(p)
    }

    /** Clears every protocol. Yes: start fresh. No ([keep]): they move into the knowledge core. */
    fun clearProtocols(keep: Boolean) {
        if (keep) addNotes(_state.value.protocols)
        setProtocols(emptyList())
    }

    private fun addNotes(moved: List<Protocol>) {
        val phrases = moved.map { Matcher.clean(it.phrase) }.toSet()
        // A newer copy of the same phrase replaces the older note.
        setNotes((_state.value.notes.filterNot { Matcher.clean(it.phrase) in phrases } + moved).takeLast(ProtocolStore.MAX_NOTES))
    }

    fun forgetNote(n: Protocol) = setNotes(_state.value.notes.filterNot { it.id == n.id })

    /** Moves notes back into the protocols, as many as fit. Returns how many were restored. */
    fun restoreNotes(list: List<Protocol>): Int {
        val room = ProtocolStore.MAX - _state.value.protocols.size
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

    private fun setProtocols(list: List<Protocol>) {
        store.save(list)
        _state.update { it.copy(protocols = list) }
    }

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

    private fun loadBrain() {
        _state.update { it.copy(knowledge = Knowledge.Loading, knowledgeNote = "") }
        viewModelScope.launch(Dispatchers.Default) {
            val r = runCatching { brain.load() }
            withContext(Dispatchers.Main) {
                r.onSuccess { _state.update { it.copy(knowledge = Knowledge.Online, knowledgeNote = "") } }
                r.onFailure { e -> _state.update { it.copy(knowledge = Knowledge.Fault, knowledgeNote = e.message ?: e.javaClass.simpleName) } }
            }
        }
    }

    /** Copies a model file picked by the operator into the app, then loads it. */
    fun installBrain(uri: Uri) {
        if (_state.value.knowledge == Knowledge.Installing || _state.value.knowledge == Knowledge.Loading) return
        stopTalking()
        _state.update { it.copy(knowledge = Knowledge.Installing, installProgress = 0f, knowledgeNote = "") }
        viewModelScope.launch(Dispatchers.IO) {
            var last = 0f
            val r = runCatching {
                brain.install(uri) { p ->
                    if (p - last >= 0.01f || p >= 1f) { last = p; _state.update { it.copy(installProgress = p) } }
                }
            }
            withContext(Dispatchers.Main) {
                _state.update { it.copy(modelMb = modelMb(), modelName = brain.modelName()) }
                r.onFailure { e -> _state.update { it.copy(knowledge = Knowledge.Fault, knowledgeNote = e.message ?: "Copy failed.") } }
                r.onSuccess {
                    store.brainOn = true
                    _state.update { it.copy(knowledgeOn = true) }
                    loadBrain()
                }
            }
        }
    }

    fun setBrainOn(on: Boolean) {
        store.brainOn = on
        _state.update { it.copy(knowledgeOn = on) }
        if (on) {
            if (brain.installed && !brain.ready) loadBrain()
        } else {
            stopTalking()
            brain.release()
            _state.update { it.copy(knowledge = restingKnowledge(), knowledgeNote = "") }
        }
    }

    fun removeBrain() {
        stopTalking()
        brain.delete()
        _state.update { it.copy(knowledge = restingKnowledge(), modelMb = 0, modelName = "", knowledgeNote = "", answer = "", question = "") }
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
        if (!brain.ready) return say(knowledgeOffline())
        val facts = Notes.relevant(q, _state.value.notes).map { Notes.fact(it, you) }
        val followUp = _state.value.conversation
        val deep = _state.value.deepThink
        _state.update { it.copy(mode = Mode.Thinking, question = q, answer = "", line = if (deep) "Thinking deeply…" else "Analysing…", heard = q) }
        askJob = viewModelScope.launch {
            var raw = ""
            // Finished sentences go to the voice while the model is still writing the rest.
            val stream = speech.ready
            val parts = Channel<String>(Channel.UNLIMITED)
            var sent = 0
            fun feed(final: Boolean) {
                if (!stream) return
                val all = speech.sentences(Brain.forSpeech(raw, sentences = MAX_SPOKEN))
                val done = if (final) all else all.dropLast(1) // the last piece may be unfinished
                while (sent < done.size) {
                    parts.trySend(spoken(done[sent]))
                    if (sent == 0) speakParts(parts) { idle() }
                    sent++
                }
            }
            try {
                brain.ask(q, you, facts, followUp, deep).flowOn(Dispatchers.Default).collect { s ->
                    raw = s
                    val shown = Brain.forSpeech(s, sentences = 99)
                    _state.update { it.copy(answer = shown, line = if (it.mode == Mode.Speaking) shown else it.line) }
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
            _state.update { it.copy(answer = shown.ifBlank { spokenAnswer }, line = shown.ifBlank { spokenAnswer }) }
            feed(final = true)
            parts.close()
            askJob = null
            if (sent == 0) say(spokenAnswer)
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
        when (val turn = Matcher.conversationTurn(heard, _state.value.protocols)) {
            Matcher.Turn.End -> endConversation("Conversation mode ended, $you.")
            Matcher.Turn.Noise -> converse()
            is Matcher.Turn.Run -> run(turn.protocol)
            Matcher.Turn.Ask -> if (brain.ready) ask(heard) else say(NOT_RECOGNISED.format(you))
        }
    }

    override fun onCleared() {
        askJob?.cancel()
        brain.release()
        stopListening()
        link?.close()
        speech.release()
        fallback?.shutdown()
        model?.close()
    }

    companion object {
        const val LISTEN_MS = 7000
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
        const val NO_INPUT = "No input detected, %s."
    }
}
