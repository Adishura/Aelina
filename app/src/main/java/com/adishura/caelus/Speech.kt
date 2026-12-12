package com.adishura.caelus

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
                    // Calm, steady delivery, as in the chosen sample G.
                    noiseScale = 0.5f,
                    noiseScaleW = 0.6f,
                    lengthScale = 1.05f,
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
        val processed = VoiceFx.process(audio.samples, audio.sampleRate)
        val tmp = File(cacheDir, file.name + ".tmp")
        writeWav(tmp, processed, audio.sampleRate)
        tmp.renameTo(file)
        return file
    }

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
    fun sentences(text: String): List<String> {
        val raw = Regex("(?<=[.!?])\\s+").split(text.trim()).filter { it.isNotBlank() }
        val out = mutableListOf<String>()
        var carry = ""
        for (p in raw) {
            val joined = if (carry.isEmpty()) p else "$carry $p"
            if (joined.length < MIN_PART) carry = joined else { out += joined; carry = "" }
        }
        if (carry.isNotEmpty()) { if (out.isEmpty()) out += carry else out[out.size - 1] = out.last() + " " + carry }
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
        const val FX_VERSION = 4
        private const val DATA_VERSION = 3
        private const val MIN_PART = 24

        // "Aelina" needs no respelling: the voice already says it "Ay-LEE-nuh" (eɪˈliːnə).
        // The old respelling "Ayleena" added an extra syllable ("ay-uh-LEE-na").
        val FIXES = mapOf("Phyto" to "Fyto", "Oekos" to "Eekos", "ApolloX" to "Apollo X")
    }
}
