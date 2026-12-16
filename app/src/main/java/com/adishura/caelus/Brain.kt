package com.adishura.caelus

import com.adishura.design.*
import com.adishura.voice.*
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformWhile
import java.io.File

/**
 * Aelina's knowledge core: a small language model (Gemma 4 E2B, .litertlm) run fully offline by
 * Google's LiteRT-LM. The model file is too large for the APK, so it is picked once from the
 * panel's storage and copied into the app.
 */
class Brain(private val context: Context, dirName: String = "brain") {
    private val dir = File(context.filesDir, dirName).apply { mkdirs() }
    val file = File(dir, "model.litertlm")
    private val nameFile = File(dir, "model.name")
    private var engine: Engine? = null

    /**
     * The last question's conversation. It is NOT closed as soon as its answer finishes: LiteRT-LM
     * signals "done" from its own worker thread, and deleting the conversation at that moment frees
     * memory the worker is still using, which crashed the app. It is closed when the next question
     * starts (long after the worker has finished), or when the model is released.
     */
    @Volatile private var last: Conversation? = null

    /** True while [last] is still writing an answer. */
    @Volatile private var busy = false

    /** [last] finished its answer normally, so a follow-up question may continue it. */
    @Volatile private var clean = false

    /** Questions asked in [last] so far. */
    private var turns = 0

    /** The next question starts a new conversation (used when conversation mode begins). */
    @Volatile private var freshNext = true

    /** Whether [last] was made with deep think on, and its thinking budget. */
    private var lastDeep = false
    private var lastBudget = 0

    /** Where the model runs once loaded: "GPU" or "CPU". */
    @Volatile var backend = ""
        private set

    /** Why the GPU could not run the model, if it was tried and failed. */
    @Volatile var gpuError = ""
        private set

    val installed get() = file.isFile && file.length() > MIN_BYTES
    val ready get() = engine != null

    /** Copies a model picked with the file picker into the app. [progress] gets 0..1. Call off the main thread. */
    @android.annotation.SuppressLint("Recycle") // closed by use {}; lint can't see through !!
    fun install(uri: Uri, progress: (Float) -> Unit) {
        release()
        val resolver = context.contentResolver
        val total = resolver.openAssetFileDescriptor(uri, "r")?.use { it.length }?.takeIf { it > 0 } ?: -1L
        val tmp = File(dir, "model.part")
        resolver.openInputStream(uri)!!.use { input ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(1 shl 20)
                var done = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    if (total > 0) progress((done.toFloat() / total).coerceIn(0f, 1f))
                }
            }
        }
        if (tmp.length() < MIN_BYTES) {
            tmp.delete()
            error("That file is too small to be a language model.")
        }
        file.delete()
        if (!tmp.renameTo(file)) error("Could not save the model.")
        nameFile.writeText(displayName(uri) ?: "")
    }

    /**
     * Loads the model into memory (5–15 s). Call off the main thread. Tries the GPU first (several
     * times faster) unless [gpu] is false, and falls back to the CPU if the GPU can't run it.
     */
    fun load(gpu: Boolean = true) {
        if (engine != null) return
        check(installed) { "No model installed." }
        // Any model still being closed (this one or the other slot's) is gone first, so two never
        // sit in memory together: on a phone that is enough to run out.
        val pending = synchronized(closing) { closing.toList().also { closing.clear() } }
        pending.forEach { runCatching { it.join(CLOSE_WAIT_MS) } }
        gpuError = ""
        if (gpu) {
            val r = runCatching { start(Backend.GPU()) }
            r.getOrNull()?.let { engine = it; backend = "GPU"; return }
            gpuError = r.exceptionOrNull()?.let { it.message?.lineSequence()?.firstOrNull()?.take(160) ?: it.javaClass.simpleName }.orEmpty()
        }
        engine = start(Backend.CPU())
        backend = "CPU"
    }

    private fun start(b: Backend): Engine {
        val e = Engine(
            EngineConfig(
                modelPath = file.absolutePath,
                backend = b,
                // Room for a few follow-up questions in conversation mode.
                maxNumTokens = 2048,
                cacheDir = context.cacheDir.absolutePath,
            ),
        )
        try {
            e.initialize()
        } catch (t: Throwable) {
            runCatching { e.close() }
            throw t
        }
        return e
    }

    /** Forgets earlier questions: the next one starts a new conversation. */
    fun forget() { freshNext = true }

    /**
     * Answers [question] as Aelina. Emits the answer so far, growing as the model writes it.
     * [facts] are notes kept in the knowledge core that may help. With [followUp], the question
     * continues the previous conversation (conversation mode), up to [MAX_TURNS] questions;
     * otherwise each question starts fresh, so answers never drift or run out of memory.
     */
    fun ask(
        question: String, address: String, facts: List<String> = emptyList(), followUp: Boolean = false, deep: Boolean = false,
        budget: Int = MAX_THINK,
    ): Flow<String> = flow {
        val e = checkNotNull(engine) { "Knowledge core offline." }
        val reuse = followUp && !freshNext && clean && !busy && turns < MAX_TURNS && last != null && deep == lastDeep && (!deep || budget == lastBudget)
        val c = if (reuse) {
            turns++
            last!!
        } else {
            val system = Contents.of(persona(address))
            val sampler = SamplerConfig(topK = 40, topP = 0.9, temperature = 0.5)
            // Deep think: Gemma 4 reasons first. Its reasoning arrives in a separate channel, so only
            // the answer is shown and spoken. Off: the library's default config, exactly as before.
            val config = if (deep) {
                ConversationConfig(systemInstruction = system, samplerConfig = sampler, thinkingConfig = ThinkingConfig(true, budget.coerceIn(MIN_THINK, MAX_THINK)))
            } else {
                ConversationConfig(systemInstruction = system, samplerConfig = sampler)
            }
            retire()
            lastDeep = deep
            lastBudget = budget
            turns = 1
            freshNext = false
            e.createConversation(config).also { last = it }
        }
        busy = true
        clean = false
        run {
            val sb = StringBuilder()
            var finished = false
            try {
                c.sendMessageAsync(withFacts(question, facts))
                    .transformWhile { m ->
                        sb.append(text(m))
                        emit(sb.toString())
                        sb.length < MAX_CHARS
                    }
                    .collect { emit(it) }
                finished = sb.length < MAX_CHARS
                clean = finished
            } finally {
                // Stopped early (too long, or the operator pressed Stop): halt the model.
                if (!finished) runCatching { c.cancelProcess() }
                busy = false
            }
        }
    }

    /** Stops and closes the previous conversation, after giving its worker thread time to finish. */
    private suspend fun retire() {
        val old = last ?: return
        last = null
        if (busy) runCatching { old.cancelProcess() }
        busy = false
        delay(SETTLE_MS)
        runCatching { old.close() }
    }

    fun release() {
        val old = last
        last = null
        clean = false
        freshNext = true
        val wasBusy = busy
        busy = false
        val e = engine
        engine = null
        backend = ""
        if (old == null && e == null) return
        // Close off the caller's thread, after any running answer has had time to stop.
        val closer = Thread {
            if (wasBusy) runCatching { old?.cancelProcess() }
            Thread.sleep(SETTLE_MS)
            runCatching { old?.close() }
            runCatching { e?.close() }
        }
        synchronized(closing) { closing += closer }
        closer.start()
    }

    fun delete() {
        release()
        file.delete()
        nameFile.delete()
    }

    /** Readable name of the installed model, e.g. "GEMMA 4 E2B". */
    fun modelName(): String {
        val saved = runCatching { nameFile.readText() }.getOrDefault("")
        return if (saved.isNotBlank()) prettyName(saved) else guessFromSize(file.length() / (1024 * 1024))
    }

    @android.annotation.SuppressLint("Recycle") // closed by use {}
    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun text(m: Message): String =
        m.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }

    companion object {
        private const val MIN_BYTES = 50L * 1024 * 1024
        private const val MAX_CHARS = 900
        private const val SETTLE_MS = 400L
        /** Questions in one conversation before it starts afresh. */
        const val MAX_TURNS = 4
        /** Deep think depth range: most tokens of reasoning before an answer (set on the Ask screen). */
        /** Models being closed in the background, shared by both slots. */
        private val closing = mutableListOf<Thread>()
        /** Longest wait for a closing model before loading the next anyway. */
        private const val CLOSE_WAIT_MS = 10_000L

        const val MIN_THINK = 128
        const val MAX_THINK = 256
        const val THINK_STEP = 32

        /** Puts the operator's notes before the question, marked as background. */
        fun withFacts(question: String, facts: List<String>): String =
            if (facts.isEmpty()) question
            else "Background from your operator (use it only if it helps):\n" +
                facts.joinToString("\n") { "- $it" } + "\n\nQuestion: $question"

        fun persona(address: String) = """
            You are Aelina, an offline AI assistant running on a classroom smart panel. You speak to your operator,
            a biology teacher you address as "$address", and to his students.
            Answer in two or three short spoken sentences. Plain English only: no lists, no headings, no markdown, no emojis.
            Be calm, precise and slightly formal, but warm and friendly. Scientific accuracy matters most.
            If you are not sure of a fact, say so briefly instead of guessing.
            Questions may follow on from earlier ones; answer them in context.
        """.trimIndent().replace("\n", " ")

        /** "gemma-4-E2B-it.litertlm" → "GEMMA 4 E2B"; unknown files keep a tidied file name. */
        fun prettyName(fileName: String): String {
            val n = fileName.lowercase()
            KNOWN.forEach { (pattern, name) -> if (Regex(pattern).containsMatchIn(n)) return name }
            return fileName.substringBeforeLast('.').replace(Regex("[-_]+"), " ").uppercase().take(22)
        }

        /** Models installed before names were recorded: tell them apart by size. */
        fun guessFromSize(mb: Long) = when (mb) {
            in 450L..700L -> "GEMMA 3 1B"
            in 2200L..2800L -> "GEMMA 4 E2B"
            in 3200L..4200L -> "GEMMA 4 E4B"
            else -> "CUSTOM MODEL"
        }

        private val KNOWN = listOf(
            "gemma-?4-?e2b" to "GEMMA 4 E2B",
            "gemma-?4-?e4b" to "GEMMA 4 E4B",
            "gemma-?3-?1b" to "GEMMA 3 1B",
            "gemma-?3-?270m" to "GEMMA 3 270M",
            "lfm2\\.5-1\\.2b" to "LFM2.5 1.2B",
            "qwen3[-_]?0\\.6b" to "QWEN3 0.6B",
            "qwen3[-_]?1\\.7b" to "QWEN3 1.7B",
            "phi-?4-?mini" to "PHI-4 MINI",
            "smollm3" to "SMOLLM3 3B",
        )

        /** Makes model text fit to be spoken: no markdown, no lists, at most [sentences] sentences. */
        fun forSpeech(text: String, sentences: Int = 4): String {
            val plain = text
                .replace(Regex("```[\\s\\S]*?```"), " ")
                .replace(Regex("[*_#`>|]+"), "")
                .replace(Regex("(?m)^\\s*([-•]|\\d+[.)])\\s+"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
            val parts = Regex("(?<=[.!?])\\s+").split(plain).filter { it.isNotBlank() }
            return parts.take(sentences).joinToString(" ").trim()
        }
    }
}
