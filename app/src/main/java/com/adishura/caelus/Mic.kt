package com.adishura.caelus

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import org.vosk.Recognizer
import java.io.IOException
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Listens through the microphone and feeds Vosk, like Vosk's own SpeechService, but also measures
 * how loud each utterance was. With a [gateDb], anything quieter (chatter across the room) is
 * reported as ignored instead of heard, and listening simply carries on.
 *
 * The recognizer belongs to this object: it is closed on the audio thread once listening ends,
 * never while Vosk may still be using it.
 */
class Mic(private val rec: Recognizer, private val gateDb: Float?, private val listener: Listener) {
    interface Listener {
        fun partial(text: String)
        fun heard(text: String, db: Float)
        fun ignored(text: String, db: Float)
        fun level(db: Float)
        fun timeout()
        fun error(e: Exception)
    }

    private val main = Handler(Looper.getMainLooper())
    @Volatile private var alive = false

    /** Starts listening for up to [timeoutMs]. Throws if the microphone can't be opened. */
    @SuppressLint("MissingPermission") // Callers check RECORD_AUDIO first (MainActivity).
    fun start(timeoutMs: Int) {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        // VOICE_RECOGNITION: no automatic gain, so loud and quiet voices stay apart and the gate works.
        val audio = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, max(min, FRAME * 2 * 4),
        )
        if (audio.state != AudioRecord.STATE_INITIALIZED) {
            audio.release()
            rec.close()
            throw IOException("Microphone unavailable")
        }
        alive = true
        Thread({ run(audio, timeoutMs) }, "aelina-mic").start()
    }

    fun stop() { alive = false }

    private fun run(audio: AudioRecord, timeoutMs: Int) {
        val buf = ShortArray(FRAME)
        var remaining = timeoutMs.toLong() * RATE / 1000
        var loudest = SILENT
        var frames = 0
        try {
            audio.startRecording()
            if (audio.recordingState != AudioRecord.RECORDSTATE_RECORDING) throw IOException("Microphone is busy")
            while (alive) {
                val n = audio.read(buf, 0, buf.size)
                if (n < 0) throw IOException("Microphone read failed ($n)")
                if (n == 0) continue
                val db = dbfs(buf, n)
                loudest = max(loudest, db)
                if (++frames % 2 == 0) post { listener.level(db) }
                if (rec.acceptWaveForm(buf, n)) {
                    report(text(rec.result, "text"), loudest)
                    loudest = SILENT
                } else {
                    val p = text(rec.partialResult, "partial")
                    if (p.isNotEmpty() && passes(loudest)) post { listener.partial(p) }
                }
                remaining -= n
                if (remaining <= 0) {
                    // Time's up: whatever was being said counts, then listening ends.
                    val last = text(rec.finalResult, "text")
                    if (last.isNotEmpty() && passes(loudest)) post { listener.heard(last, loudest) }
                    else post { listener.timeout() }
                    break
                }
            }
        } catch (e: Exception) {
            post { listener.error(e) }
        } finally {
            runCatching { audio.stop() }
            audio.release()
            rec.close()
        }
    }

    private fun report(text: String, db: Float) {
        if (text.isEmpty()) return
        if (passes(db)) post { listener.heard(text, db) } else post { listener.ignored(text, db) }
    }

    private fun passes(db: Float) = gateDb == null || db >= gateDb

    /** Callbacks run on the main thread, and only while still listening. */
    private fun post(f: () -> Unit) { main.post { if (alive) f() } }

    companion object {
        const val RATE = 16000
        /** 0.1 s of audio per read. */
        const val FRAME = RATE / 10
        const val SILENT = -120f

        /** Loudness of a block of audio in dB below full scale (0 is the loudest possible). */
        fun dbfs(buf: ShortArray, n: Int): Float {
            if (n <= 0) return SILENT
            var sum = 0.0
            for (i in 0 until n) { val s = buf[i].toDouble(); sum += s * s }
            val rms = sqrt(sum / n)
            return if (rms < 1.0) SILENT else (20 * log10(rms / 32768.0)).toFloat()
        }

        private fun text(json: String?, key: String): String {
            val t = json?.let { runCatching { JSONObject(it).optString(key) }.getOrNull() }.orEmpty().trim()
            return if (t == "[unk]") "" else t
        }

        /** Noise gate levels: off, low, medium, high, as the quietest speech that still counts. */
        val GATES = listOf<Float?>(null, -50f, -42f, -34f)
        val GATE_NAMES = listOf("OFF", "LOW", "MEDIUM", "HIGH")
    }
}
