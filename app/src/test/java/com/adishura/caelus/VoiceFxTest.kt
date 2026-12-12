package com.adishura.caelus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class VoiceFxTest {
    @Test fun fftRoundTrip() {
        val re = DoubleArray(64) { sin(it * 0.3) }
        val orig = re.copyOf()
        val im = DoubleArray(64)
        VoiceFx.fft(re, im, false)
        VoiceFx.fft(re, im, true)
        for (i in re.indices) assertEquals(orig[i], re[i], 1e-9)
    }

    @Test fun toneCurveHitsBands() {
        assertEquals(0.0, VoiceFx.gainAt(1000.0), 1e-9)
        // Less boom, more presence: low end cut, 2–4 kHz lifted, smooth between bands.
        assertTrue(VoiceFx.gainAt(100.0) < -6)
        assertTrue(VoiceFx.gainAt(3000.0) > 1)
        val between = VoiceFx.gainAt(1250.0)
        assertTrue(between in VoiceFx.gainAt(1000.0)..VoiceFx.gainAt(1600.0))
    }

    @Test fun outputIsSafeAndSameLength() {
        val sr = 22050
        val tone = FloatArray(sr) { (0.3 * sin(2 * PI * 220 * it / sr)).toFloat() }
        val out = VoiceFx.process(tone, sr)
        assertEquals(tone.size + sr / 4, out.size)
        assertTrue(out.all { !it.isNaN() && abs(it) <= 0.89f })
        assertTrue(out.maxOf { abs(it) } > 0.05f)
    }

    @Test fun silenceStaysSilent() {
        val out = VoiceFx.process(FloatArray(4000), 22050)
        assertTrue(out.all { it == 0f })
    }

    /** Processes a real recording when one is provided (used to compare with the reference chain). */
    @Test fun processFile() {
        val src = File(System.getProperty("fx.in") ?: "")
        assumeTrue(src.isFile)
        val (samples, sr) = readWav(src)
        val skip = System.getProperty("fx.skip").orEmpty().split(',').filter { it.isNotBlank() }.toSet()
        writeWav(File(System.getProperty("fx.out")), VoiceFx.process(samples, sr, skip), sr)
    }

    private fun readWav(f: File): Pair<FloatArray, Int> {
        val b = ByteBuffer.wrap(f.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val sr = b.getInt(24)
        var p = 12
        while (p < b.limit() - 8) {
            val id = String(ByteArray(4) { b.get(p + it) })
            val len = b.getInt(p + 4)
            if (id == "data") {
                val n = len / 2
                return FloatArray(n) { b.getShort(p + 8 + it * 2) / 32768f } to sr
            }
            p += 8 + len
        }
        error("no data")
    }

    private fun writeWav(f: File, x: FloatArray, sr: Int) {
        val b = ByteBuffer.allocate(44 + x.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + x.size * 2).put("WAVEfmt ".toByteArray())
            .putInt(16).putShort(1).putShort(1).putInt(sr).putInt(sr * 2).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(x.size * 2)
        x.forEach { b.putShort((it.coerceIn(-1f, 1f) * 32767).toInt().toShort()) }
        RandomAccessFile(f, "rw").use { it.setLength(0); it.write(b.array()) }
    }
}
