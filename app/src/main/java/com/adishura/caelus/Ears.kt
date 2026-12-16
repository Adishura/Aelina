package com.adishura.caelus

import com.adishura.design.*
import android.content.res.AssetManager
import com.k2fsa.sherpa.onnx.EndpointConfig
import com.k2fsa.sherpa.onnx.EndpointRule
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import org.vosk.Recognizer

/**
 * One listening pass of a speech recognizer, fed 16 kHz audio by [Mic].
 * Two kinds: Vosk with a fixed phrase list (protocols, teaching), and the Kroko streaming
 * model for free speech (questions, conversation), which understands far more.
 */
interface Ear {
    /** Feeds [n] samples; true when a finished utterance is ready in [result]. */
    fun accept(buf: ShortArray, n: Int): Boolean
    fun result(): String
    /** What has been heard so far of the current utterance. */
    fun partial(): String
    /** Flushes and returns whatever was being said when listening stops. */
    fun finish(): String
    fun close()
}

class VoskEar(private val rec: Recognizer) : Ear {
    override fun accept(buf: ShortArray, n: Int) = rec.acceptWaveForm(buf, n)
    override fun result() = Mic.text(rec.result, "text")
    override fun partial() = Mic.text(rec.partialResult, "partial")
    override fun finish() = Mic.text(rec.finalResult, "text")
    override fun close() = rec.close()
}

class KrokoEar(private val r: OnlineRecognizer) : Ear {
    private val s = r.createStream()
    private var last = ""
    private var f = FloatArray(Mic.FRAME)

    override fun accept(buf: ShortArray, n: Int): Boolean {
        if (f.size != n) f = FloatArray(n)
        for (i in 0 until n) f[i] = buf[i] / 32768f
        s.acceptWaveform(f, Mic.RATE)
        while (r.isReady(s)) r.decode(s)
        if (!r.isEndpoint(s)) return false
        last = tidy(r.getResult(s).text)
        r.reset(s)
        return last.isNotEmpty()
    }

    override fun result() = last
    override fun partial() = tidy(r.getResult(s).text)
    override fun finish(): String {
        s.inputFinished()
        while (r.isReady(s)) r.decode(s)
        return tidy(r.getResult(s).text)
    }
    override fun close() = s.release()

    companion object {
        /** Model files in assets/asr (Kroko community English, CC BY-SA 4.0, Banafo). */
        fun load(assets: AssetManager): OnlineRecognizer = OnlineRecognizer(
            assets,
            OnlineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = Mic.RATE, featureDim = 80),
                modelConfig = OnlineModelConfig(
                    transducer = OnlineTransducerModelConfig("asr/encoder.onnx", "asr/decoder.onnx", "asr/joiner.onnx"),
                    tokens = "asr/tokens.txt", numThreads = 2,
                ),
                // Ends an utterance 0.8 s after the last word; long pauses before speaking are allowed.
                endpointConfig = EndpointConfig(
                    rule1 = EndpointRule(false, 3.0f, 0.0f),
                    rule2 = EndpointRule(true, 0.8f, 0.0f),
                    rule3 = EndpointRule(false, 0.0f, 20.0f),
                ),
                enableEndpoint = true,
                decodingMethod = "greedy_search",
            ),
        )

        /** Drops the final full stop the model adds, and odd spacing. */
        fun tidy(t: String) = t.trim().trimEnd('.').trim()
    }
}
