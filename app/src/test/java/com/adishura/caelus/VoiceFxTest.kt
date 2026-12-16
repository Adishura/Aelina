package com.adishura.caelus

import com.adishura.design.*
import com.adishura.voice.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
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
}
