package com.adishura.caelus

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService
import java.util.Calendar
import java.util.Locale

enum class Mode { Starting, Idle, Listening, Speaking, Teaching, Broken }

data class CaelusState(
    val mode: Mode = Mode.Starting,
    /** Big line on screen: what Caelus just said, or what it's doing. */
    val line: String = "Caelus is starting up…",
    /** What it heard, shown small. */
    val heard: String = "",
    val protocols: List<Protocol> = emptyList(),
    val address: String = "sir",
    /** Caelus's own voice is loaded. */
    val voiceReady: Boolean = false,
    /** Neither Caelus's voice nor the device voice is available: replies are text only. */
    val textOnly: Boolean = false,
    /** Lines typed on the Speak screen, newest first. */
    val spoken: List<String> = emptyList(),
    /** True while a line is being generated (first time it's said). */
    val thinking: Boolean = false,
)

/**
 * Caelus: listens offline (Vosk), finds the protocol you asked for, answers in its own voice and
 * opens links. Lives in a ViewModel so rotating the screen doesn't stop it.
 */
class Assistant(app: Application) : AndroidViewModel(app) {
    private val store = ProtocolStore(app)
    private val speech = Speech(app)
    private val main = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(CaelusState(protocols = store.load(), address = store.address, spoken = store.spoken))
    val state: StateFlow<CaelusState> = _state

    private var model: Model? = null
    private var listener: SpeechService? = null
    private var voiceFailed = false
    private var greeted = false
    private var sayToken = 0
    private var lastLine = 0

    // Device voice: only used if Caelus's own voice can't load.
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
        return "$opening Caelus at your service. Importing all preferences to home interface."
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
        lines.forEach { runCatching { speech.render(spoken(it)) } }
    }

    private fun reply(p: Protocol) = p.reply.replace("{you}", you)

    /** Text as Caelus pronounces it: fixed spellings plus each protocol's "pronounce as". */
    private fun spoken(text: String): String =
        speech.spoken(text, _state.value.protocols.filter { it.pronounce.isNotBlank() }.associate { it.phrase to it.pronounce })

    /** Shows [text] and says it in Caelus's voice (or the device voice), then runs [then]. */
    private fun say(text: String, then: () -> Unit = { idle() }) {
        val token = ++sayToken
        speech.stop()
        fallback?.stop()
        _state.update { it.copy(mode = Mode.Speaking, line = text) }
        if (speech.ready) {
            _state.update { it.copy(thinking = true) }
            viewModelScope.launch(Dispatchers.Default) {
                val file = runCatching { speech.render(spoken(text)) }.getOrNull()
                withContext(Dispatchers.Main) {
                    if (token != sayToken) return@withContext
                    _state.update { it.copy(thinking = false) }
                    if (file == null || !speech.play(file, then)) main.postDelayed(then, 900)
                }
            }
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

    private fun idle() = _state.update { if (it.mode == Mode.Speaking) it.copy(mode = Mode.Idle) else it }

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
                    @Deprecated("Deprecated in Java")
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
        when (_state.value.mode) {
            Mode.Listening, Mode.Teaching -> { stopListening(); _state.update { it.copy(mode = Mode.Idle) }; return }
            Mode.Starting, Mode.Broken -> return
            else -> {}
        }
        say("Yes, $you?") { startListening(m, teach = false) { heard -> handle(heard) } }
    }

    private fun startListening(m: Model, teach: Boolean, onHeard: (String) -> Unit) {
        stopListening()
        val rec = runCatching {
            if (teach) Recognizer(m, 16000f)
            else Recognizer(m, 16000f, JSONArray(Matcher.grammar(_state.value.protocols)).toString())
        }.getOrElse {
            say("Speech recognition is offline, $you.")
            return
        }
        _state.update { it.copy(mode = if (teach) Mode.Teaching else Mode.Listening, line = if (teach) "Say it now…" else "Listening…", heard = "") }
        val service = runCatching { SpeechService(rec, 16000f) }.getOrElse {
            rec.close()
            say("Audio input is unavailable, $you.")
            return
        }
        listener = service
        var done = false
        fun finish(json: String?) {
            if (done) return
            val text = json?.let { runCatching { JSONObject(it).optString("text") }.getOrNull() }.orEmpty().trim()
            if (text.isEmpty()) return
            done = true
            stopListening()
            _state.update { it.copy(heard = text) }
            onHeard(text)
        }
        service.startListening(object : RecognitionListener {
            override fun onPartialResult(hypothesis: String?) {
                val p = hypothesis?.let { runCatching { JSONObject(it).optString("partial") }.getOrNull() }.orEmpty()
                if (p.isNotBlank()) _state.update { it.copy(heard = p) }
            }
            override fun onResult(hypothesis: String?) = finish(hypothesis)
            override fun onFinalResult(hypothesis: String?) {
                finish(hypothesis)
                if (!done) { done = true; stopListening(); say(NO_INPUT.format(you)) }
            }
            override fun onError(exception: Exception?) {
                done = true; stopListening()
                say("Audio input reported a fault, $you.")
            }
            override fun onTimeout() {
                if (done) return
                done = true; stopListening()
                say(NO_INPUT.format(you))
            }
        }, LISTEN_MS)
    }

    private fun stopListening() {
        listener?.let { runCatching { it.stop() }; runCatching { it.shutdown() } }
        listener = null
    }

    private fun handle(heard: String) {
        when (val r = Matcher.match(heard, _state.value.protocols)) {
            is Matcher.Result.Match -> run(r.protocol)
            is Matcher.Result.Unsure -> say("Two protocols match, $you. ${r.first.phrase}, or ${r.second.phrase}. Please specify.") {
                model?.let { m -> startListening(m, teach = false) { handle(it) } }
            }
            Matcher.Result.Nothing -> say(NOT_RECOGNISED.format(you))
        }
    }

    /** Carries out a protocol: reply, open its link, or reply then open. */
    fun run(p: Protocol) {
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

    fun stopTalking() {
        sayToken++
        speech.stop()
        fallback?.stop()
        _state.update { it.copy(mode = if (it.mode == Mode.Speaking) Mode.Idle else it.mode, thinking = false) }
    }

    // ------------------------------------------------------------------ teaching & editing

    /** Listens with no word list, so [onHeard] gets how the model hears you say a phrase. */
    fun teach(onHeard: (String) -> Unit) {
        val m = model ?: return
        stopTalking()
        startListening(m, teach = true) { heard ->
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

    private fun setProtocols(list: List<Protocol>) {
        store.save(list)
        _state.update { it.copy(protocols = list) }
    }

    fun setAddress(a: String) {
        store.address = a
        _state.update { it.copy(address = store.address) }
        if (speech.ready) viewModelScope.launch(Dispatchers.Default) { warmUp() }
    }

    override fun onCleared() {
        stopListening()
        speech.release()
        fallback?.shutdown()
        model?.close()
    }

    private companion object {
        const val LISTEN_MS = 7000

        // Caelus speaks as a system reporting to its operator: calm, brief, slightly formal.
        const val NOT_RECOGNISED = "Command not recognised, %s."
        const val NO_INPUT = "No input detected, %s."
    }
}
