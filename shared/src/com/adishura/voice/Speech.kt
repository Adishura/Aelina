package com.adishura.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Aelina's voice, fully offline: the Piper voice "Jenny (Dioco)", British female, run by sherpa-onnx,
 * then a light touch of [VoiceFx]. Fast enough to start speaking almost at once. Every sentence is
 * saved once and replayed instantly.
 */
class Speech(private val context: Context) {
    private var tts: OfflineTts? = null
    private var player: MediaPlayer? = null
    private val cacheDir = File(context.cacheDir, "speech").apply { mkdirs() }
    // One line at a time through the model; fair, so a line you're waiting for isn't stuck behind warm-up.
    private val lock = ReentrantLock(true)

    val ready get() = tts != null

    /** Loads the voice model. Slow (a few seconds): call off the main thread. */
    fun load() {
        if (tts != null) return
        val data = copyAssetDir("tts/espeak-ng-data", File(context.filesDir, "espeak-ng-data"))
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = "tts/en_GB-jenny_dioco-medium.onnx",
                    tokens = "tts/tokens.txt",
                    dataDir = data.absolutePath,
                    // Calm delivery with a little more natural rise and fall and a relaxed,
                    // even rhythm: slightly more expressive, never faster.
                    noiseScale = 0.6f,
                    noiseScaleW = 0.72f,
                    lengthScale = 1.08f,
                ),
                numThreads = 2,
                debug = false,
                provider = "cpu",
            ),
        )
        tts = OfflineTts(context.assets, config)
    }

    /** Words the model can't pronounce well, spelled the way they sound. */
    fun spoken(text: String, extra: Map<String, String> = emptyMap()): String {
        var t = text
        (FIXES + extra).forEach { (from, to) -> t = t.replace(Regex("\\b${Regex.escape(from)}\\b", RegexOption.IGNORE_CASE), to) }
        return t
    }

    /** The audio file for [text], generating and caching it first if needed. Call off the main thread. */
    fun render(text: String): File? = lock.withLock {
        val engine = tts ?: return null
        val file = File(cacheDir, key(text) + ".wav")
        if (file.isFile && file.length() > 44) return file
        val audio = runCatching { engine.generate(text, sid = SPEAKER, speed = SPEED) }.getOrNull() ?: return null
        if (audio.samples.isEmpty()) return null
        val processed = fadeEdges(VoiceFx.process(audio.samples, audio.sampleRate), audio.sampleRate)
        val tmp = File(cacheDir, file.name + ".tmp")
        writeWav(tmp, processed, audio.sampleRate)
        tmp.renameTo(file)
        return file
    }

    /** Number of cached voice lines and their total size in bytes. */
    fun cacheStats(): Pair<Int, Long> {
        val files = cacheDir.listFiles { f -> f.name.endsWith(".wav") }.orEmpty()
        return files.size to files.sumOf { it.length() }
    }

    /** Deletes every cached voice line. Waits for any line being made, so none is half-written. */
    fun clearCache() = lock.withLock { cacheDir.listFiles().orEmpty().forEach { it.delete() } }

    /** Plays [file], then calls [then]. Must be called on the main thread. */
    fun play(file: File, then: () -> Unit): Boolean {
        stop()
        val mp = MediaPlayer()
        return runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
            )
            mp.setDataSource(file.absolutePath)
            mp.setOnCompletionListener { stop(); then() }
            mp.setOnErrorListener { _, _, _ -> stop(); then(); true }
            mp.prepare()
            mp.start()
            player = mp
            true
        }.getOrElse { runCatching { mp.release() }; false }
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; runCatching { it.release() } }
        player = null
    }

    fun release() {
        stop()
        tts?.release()
        tts = null
    }

    /**
     * Splits [text] into sentences so a long answer can start playing while the rest is made.
     * Very short pieces are joined to the next so the voice keeps its flow.
     */
    fun sentences(text: String, quickStart: Boolean = false): List<String> {
        var rest = text.trim()
        val out = mutableListOf<String>()
        // Quick start: the opening clause (up to the first comma or full stop after a few words) is
        // its own piece, so it can be voiced while the model is still writing the rest.
        if (quickStart) {
            val cut = Regex("[,;:.!?](?=\\s)").findAll(rest).firstOrNull { it.range.first + 1 >= FIRST_PART }
            if (cut != null && cut.range.first + 1 <= MAX_FIRST) {
                out += rest.substring(0, cut.range.first + 1).trim()
                rest = rest.substring(cut.range.first + 1).trim()
            }
        }
        val fixed = out.size // the quick-start piece never changes once made, so later text never joins it
        val raw = Regex("(?<=[.!?])\\s+").split(rest).filter { it.isNotBlank() }
        var carry = ""
        for (p in raw) {
            val joined = if (carry.isEmpty()) p else "$carry $p"
            if (joined.length < MIN_PART) carry = joined else { out += joined; carry = "" }
        }
        // A short tail joins the piece before it, except while streaming: that piece may already be
        // spoken, so joining would leave the tail unsaid. Then the tail is a piece of its own.
        if (carry.isNotEmpty()) { if (quickStart || out.size == fixed) out += carry else out[out.size - 1] = out.last() + " " + carry }
        return out
    }

    private fun key(text: String): String {
        val d = MessageDigest.getInstance("SHA-1").digest("$FX_VERSION|$SPEAKER|$text".toByteArray())
        return d.joinToString("") { "%02x".format(it) }
    }

    /** espeak reads its data from files, so it is copied out of the APK once. */
    private fun copyAssetDir(asset: String, dest: File): File {
        val marker = File(dest, ".v$DATA_VERSION")
        if (marker.exists()) return dest
        dest.deleteRecursively()
        fun copy(path: String, out: File) {
            val children = context.assets.list(path).orEmpty()
            if (children.isEmpty()) {
                out.parentFile?.mkdirs()
                context.assets.open(path).use { i -> out.outputStream().use { i.copyTo(it) } }
            } else {
                out.mkdirs()
                children.forEach { copy("$path/$it", File(out, it)) }
            }
        }
        copy(asset, dest)
        marker.createNewFile()
        return dest
    }

    /** Short fade at both ends so a clip never starts or stops on a jump (heard as a click). */
    private fun fadeEdges(x: FloatArray, sr: Int): FloatArray {
        val n = minOf(sr / 100 * FADE_MS / 10, x.size / 2)
        for (i in 0 until n) { val g = i.toFloat() / n; x[i] *= g; x[x.size - 1 - i] *= g }
        return x
    }

    private fun writeWav(f: File, x: FloatArray, sr: Int) {
        val b = ByteBuffer.allocate(44 + x.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + x.size * 2).put("WAVEfmt ".toByteArray())
            .putInt(16).putShort(1).putShort(1).putInt(sr).putInt(sr * 2).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(x.size * 2)
        x.forEach { b.putShort((it.coerceIn(-1f, 1f) * 32767).toInt().toShort()) }
        RandomAccessFile(f, "rw").use { it.setLength(0); it.write(b.array()) }
    }

    companion object {
        /** Jenny has a single speaker. */
        const val SPEAKER = 0
        const val SPEED = 1.0f
        /** Bump when the voice or effect changes, so old cached lines are regenerated. */
        const val FX_VERSION = 6
        private const val DATA_VERSION = 3
        private const val MIN_PART = 70
        /** Quick start: the first piece is at least this long, and is split only if the clause ends by [MAX_FIRST]. */
        private const val FIRST_PART = 20
        private const val MAX_FIRST = 120
        /** Fade length at each end of a clip, in milliseconds. */
        private const val FADE_MS = 15

        // "Aelina" needs no respelling: the voice already says it "Ay-LEE-nuh" (eɪˈliːnə).
        // The old respelling "Ayleena" added an extra syllable ("ay-uh-LEE-na").
        // Spelling stays as written on screen; only the voice changes. "Evie" is said "Eeeviee".
        val FIXES = mapOf("Phyto" to "Fyto", "Oekos" to "Eekos", "ApolloX" to "Apollo X", "Evie" to "Eeevee")
    }
}
