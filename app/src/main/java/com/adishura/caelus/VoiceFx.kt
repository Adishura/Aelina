package com.adishura.caelus

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Turns plain synthesised speech into Aelina's AI voice: a natural human voice with a faint
 * digital edge:
 *
 *  1. a robotic copy of the voice (pitch movement flattened) mixed under the human voice,
 *  2. a slightly deeper double for weight,
 *  3. a metallic shimmer (short swept delay),
 *  4. a small room echo,
 *  5. gentle compression so soft words aren't lost,
 *  6. a clear tone curve: less boom, a little more presence and air,
 *  7. loudness evened out, with a soft limit so it never clips.
 *
 * Pure Kotlin, no Android, so it runs in unit tests too.
 */
object VoiceFx {
    // Tone curve in dB at these frequencies (matched to the chosen "Blend 1" sample).
    private val BANDS = doubleArrayOf(100.0, 160.0, 250.0, 400.0, 630.0, 1000.0, 1600.0, 2500.0, 4000.0, 6300.0, 8000.0, 10000.0)
    private val GAINS = doubleArrayOf(-6.6, -3.1, 0.1, -3.4, 0.6, 0.0, 0.2, 1.9, 0.4, -0.6, -0.4, -3.6)

    // Kokoro is already very human; only a faint digital edge is added on top.
    const val ROBOT = 0.07f
    const val LOW = 0.12f

    /** [skip] turns stages off by name; used only when tuning the effect. */
    fun process(input: FloatArray, sr: Int, skip: Set<String> = emptySet()): FloatArray {
        if (input.isEmpty()) return input
        // A little silence at the end lets the echo and shimmer ring out.
        val x = input.copyOf(input.size + sr / 4)
        val robot = if ("robot" in skip) FloatArray(x.size) else robotise(x, fftSizeFor(sr))
        val low = if ("low" in skip) FloatArray(x.size) else pitchShift(x, sr, 0.94)
        val mixed = FloatArray(x.size) { x[it] + ROBOT * robot[it] + LOW * low[it] }
        val shimmer = if ("flanger" in skip) mixed else flanger(mixed, sr, baseMs = 1.5, depthMs = 1.2, rateHz = 0.25, feedback = 0.1f, mix = 0.22f)
        val roomy = if ("echo" in skip) shimmer else echo(shimmer, sr, inGain = 0.8f, outGain = 0.45f, delaysMs = intArrayOf(28, 52), decays = floatArrayOf(0.16f, 0.09f))
        val squashed = if ("compress" in skip) roomy else compress(roomy, sr, thresholdDb = -18.0, ratio = 2.0, attackMs = 10.0, releaseMs = 150.0)
        val toned = if ("eq" in skip) squashed else equalise(squashed, sr)
        return normalise(toned, targetDb = -18.0, ceiling = 0.89f)
    }

    private fun fftSizeFor(sr: Int): Int = if (sr > 32000) 1024 else 512

    // ------------------------------------------------------------------ 1. robotic copy

    /** Keeps each frequency's strength but zeroes its phase: the voice loses its natural pitch glide. */
    fun robotise(x: FloatArray, n: Int): FloatArray {
        val hop = n / 4
        val win = DoubleArray(n) { 0.5 - 0.5 * cos(2 * PI * it / n) }
        val out = DoubleArray(x.size + n)
        val norm = DoubleArray(x.size + n)
        val re = DoubleArray(n)
        val im = DoubleArray(n)
        var start = 0
        while (start < x.size) {
            for (i in 0 until n) {
                val s = if (start + i < x.size) x[start + i].toDouble() else 0.0
                re[i] = s * win[i]; im[i] = 0.0
            }
            fft(re, im, inverse = false)
            for (k in 0 until n) { re[k] = sqrt(re[k] * re[k] + im[k] * im[k]); im[k] = 0.0 }
            fft(re, im, inverse = true)
            for (i in 0 until n) {
                out[start + i] += re[i] * win[i]
                norm[start + i] += win[i] * win[i]
            }
            start += hop
        }
        // Zero-phase frames put each frame's energy at its edges; overlapping frames smooth that
        // into the buzzy, monotone "robot" texture (same as the ffmpeg afftfilt effect).
        return FloatArray(x.size) { i -> if (norm[i] > 1e-6) (out[i] / norm[i]).toFloat() else 0f }
    }

    // ------------------------------------------------------------------ 2. deeper double

    /** Two crossfading delay-line readers moving at [ratio] speed: lowers pitch, keeps length. */
    fun pitchShift(x: FloatArray, sr: Int, ratio: Double): FloatArray {
        val window = (0.08 * sr).toInt() // 80 ms grains: smoother than short ones
        val out = FloatArray(x.size)
        var phase = 0.0
        val step = 1.0 - ratio // how fast the read point falls behind
        for (i in x.indices) {
            phase += step
            if (phase >= window) phase -= window
            for (g in 0..1) {
                val p = (phase + g * window / 2.0) % window
                val delay = p
                val idx = i - delay
                val gain = sin(PI * p / window) // smooth fade in and out of each grain
                out[i] += (gain * gain * sample(x, idx)).toFloat()
            }
        }
        return out
    }

    private fun sample(x: FloatArray, pos: Double): Double {
        if (pos < 0 || pos >= x.size - 1) return 0.0
        val i = pos.toInt()
        val f = pos - i
        return x[i] * (1 - f) + x[i + 1] * f
    }

    // ------------------------------------------------------------------ 3. metallic shimmer

    fun flanger(x: FloatArray, sr: Int, baseMs: Double, depthMs: Double, rateHz: Double, feedback: Float, mix: Float): FloatArray {
        val maxDelay = ((baseMs + depthMs) * sr / 1000).toInt() + 2
        val buf = FloatArray(maxDelay + 1)
        var w = 0
        val out = FloatArray(x.size)
        for (i in x.indices) {
            val lfo = (1 + sin(2 * PI * rateHz * i / sr)) / 2
            val d = (baseMs + depthMs * lfo) * sr / 1000
            var r = w - d
            while (r < 0) r += buf.size
            val i0 = r.toInt() % buf.size
            val i1 = (i0 + 1) % buf.size
            val f = r - r.toInt()
            val delayed = (buf[i0] * (1 - f) + buf[i1] * f).toFloat()
            buf[w] = x[i] + feedback * delayed
            w = (w + 1) % buf.size
            out[i] = x[i] + mix * delayed
        }
        return out
    }

    // ------------------------------------------------------------------ 4. room echo

    fun echo(x: FloatArray, sr: Int, inGain: Float, outGain: Float, delaysMs: IntArray, decays: FloatArray): FloatArray {
        val d = delaysMs.map { it * sr / 1000 }
        return FloatArray(x.size) { i ->
            var s = x[i] * inGain
            for (k in d.indices) if (i - d[k] >= 0) s += x[i - d[k]] * decays[k]
            s * outGain
        }
    }

    // ------------------------------------------------------------------ 5. compression

    /**
     * Evens out loudness. The level is measured over 10 ms (longer than one vocal pulse) and the
     * gain itself is smoothed, so the compressor never "chatters" inside a pulse, which sounds hoarse.
     */
    fun compress(x: FloatArray, sr: Int, thresholdDb: Double, ratio: Double, attackMs: Double, releaseMs: Double): FloatArray {
        val win = (0.010 * sr).toInt().coerceAtLeast(1)
        val peak = x.maxOf { abs(it) }.coerceAtLeast(1e-6f)
        // Running RMS over the window, relative to the loudest sample.
        val rms = DoubleArray(x.size)
        var sum = 0.0
        for (i in x.indices) {
            val v = x[i] / peak
            sum += v * v
            if (i >= win) { val o = x[i - win] / peak; sum -= o * o }
            rms[i] = sqrt(max(sum, 0.0) / win)
        }
        val att = exp(-1.0 / (attackMs * sr / 1000))
        val rel = exp(-1.0 / (releaseMs * sr / 1000))
        var gainDb = 0.0
        return FloatArray(x.size) { i ->
            val db = 20 * log10(rms[i] + 1e-9)
            val over = db - thresholdDb
            val target = if (over > 0) -over * (1 - 1 / ratio) else 0.0
            // Gain falls quickly (attack) and recovers slowly (release).
            gainDb = if (target < gainDb) att * gainDb + (1 - att) * target else rel * gainDb + (1 - rel) * target
            (x[i] * 10.0.pow(gainDb / 20)).toFloat()
        }
    }

    // ------------------------------------------------------------------ 6. tone curve

    /** Gain in dB at frequency [f], interpolated on a log scale between the bands. */
    fun gainAt(f: Double): Double {
        if (f <= BANDS.first()) return GAINS.first()
        if (f >= BANDS.last()) return GAINS.last()
        val i = BANDS.indexOfLast { it <= f }
        val t = (ln(f) - ln(BANDS[i])) / (ln(BANDS[i + 1]) - ln(BANDS[i]))
        val s = t * t * (3 - 2 * t) // smooth between bands
        return GAINS[i] + (GAINS[i + 1] - GAINS[i]) * s
    }

    /** Applies the tone curve with a linear-phase filter, done in one large FFT. */
    fun equalise(x: FloatArray, sr: Int): FloatArray {
        val taps = 511
        val kernel = designFilter(taps, sr)
        var n = 1
        while (n < x.size + taps) n = n shl 1
        val ar = DoubleArray(n); val ai = DoubleArray(n)
        val br = DoubleArray(n); val bi = DoubleArray(n)
        for (i in x.indices) ar[i] = x[i].toDouble()
        for (i in kernel.indices) br[i] = kernel[i]
        fft(ar, ai, false); fft(br, bi, false)
        for (k in 0 until n) {
            val r = ar[k] * br[k] - ai[k] * bi[k]
            val im = ar[k] * bi[k] + ai[k] * br[k]
            ar[k] = r; ai[k] = im
        }
        fft(ar, ai, true)
        val shift = taps / 2
        return FloatArray(x.size) { ar[it + shift].toFloat() }
    }

    private fun designFilter(taps: Int, sr: Int): DoubleArray {
        val n = 1024
        val re = DoubleArray(n); val im = DoubleArray(n)
        for (k in 0..n / 2) {
            val f = k.toDouble() * sr / n
            val g = 10.0.pow(gainAt(max(f, 20.0)) / 20)
            re[k] = g
            if (k in 1 until n / 2) re[n - k] = g
        }
        fft(re, im, true) // real, symmetric spectrum gives a zero-phase impulse response
        val h = DoubleArray(taps)
        val half = taps / 2
        for (i in 0 until taps) {
            val src = (i - half + n) % n
            val w = 0.54 - 0.46 * cos(2 * PI * i / (taps - 1))
            h[i] = re[src] * w
        }
        return h
    }

    // ------------------------------------------------------------------ 7. loudness

    fun normalise(x: FloatArray, targetDb: Double, ceiling: Float): FloatArray {
        // Loudness of the speech parts only (ignore silence).
        val frame = 512
        val levels = (0 until x.size / frame).map { f ->
            var s = 0.0
            for (i in f * frame until (f + 1) * frame) s += x[i] * x[i]
            sqrt(s / frame)
        }.filter { it > 1e-4 }.sorted()
        if (levels.isEmpty()) return x
        val loud = levels[(levels.size * 0.7).toInt().coerceAtMost(levels.size - 1)]
        val gain = 10.0.pow(targetDb / 20) / loud
        // Soft limit: smooth rather than harsh clipping on the loudest peaks.
        return FloatArray(x.size) { i ->
            val v = x[i] * gain
            (ceiling * tanh(v / ceiling)).toFloat()
        }
    }

    // ------------------------------------------------------------------ FFT

    /** In-place radix-2 FFT; [inverse] also divides by n. Size must be a power of two. */
    fun fft(re: DoubleArray, im: DoubleArray, inverse: Boolean) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                var t = re[i]; re[i] = re[j]; re[j] = t
                t = im[i]; im[i] = im[j]; im[j] = t
            }
        }
        var len = 2
        while (len <= n) {
            val ang = 2 * PI / len * if (inverse) 1 else -1
            val wr = cos(ang); val wi = sin(ang)
            var i = 0
            while (i < n) {
                var cr = 1.0; var ci = 0.0
                for (k in 0 until len / 2) {
                    val ur = re[i + k]; val ui = im[i + k]
                    val vr = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci
                    val vi = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr
                    re[i + k] = ur + vr; im[i + k] = ui + vi
                    re[i + k + len / 2] = ur - vr; im[i + k + len / 2] = ui - vi
                    val nr = cr * wr - ci * wi
                    ci = cr * wi + ci * wr; cr = nr
                }
                i += len
            }
            len = len shl 1
        }
        if (inverse) for (i in 0 until n) { re[i] /= n; im[i] /= n }
    }
}
