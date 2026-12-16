package com.adishura.caelus

import com.adishura.design.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class MicTest {
    private fun tone(amplitude: Double) = ShortArray(1600) { (amplitude * 32767 * sin(2 * PI * 440 * it / 16000.0)).toInt().toShort() }

    @Test fun silenceIsSilent() = assertEquals(Mic.SILENT, Mic.dbfs(ShortArray(1600), 1600))

    // A full-scale sine wave has an RMS of 1/√2, about −3 dB.
    @Test fun fullScaleSine() = assertEquals(-3f, Mic.dbfs(tone(1.0), 1600), 0.2f)

    @Test fun tenTimesQuieterIsTwentyDbLower() = assertEquals(-23f, Mic.dbfs(tone(0.1), 1600), 0.3f)

    @Test fun gatesGetStricter() {
        val levels = Mic.GATES.drop(1).map { it!! }
        assertTrue(levels.zipWithNext().all { (a, b) -> a < b })
        assertEquals(Mic.GATES.size, Mic.GATE_NAMES.size)
    }

    @Test fun roomIsTheQuietEnd() {
        // Mostly quiet room (−60 dB) with a few loud words (−25 dB): the room level stays quiet.
        val levels = FloatArray(30) { if (it % 4 == 0) -25f else -60f }
        assertEquals(-60f, Mic.roomLevel(levels, 30))
    }

    @Test fun noisyRoomIsNoisy() = assertEquals(-40f, Mic.roomLevel(FloatArray(30) { -40f }, 30))

    @Test fun roomBeforeAnySound() = assertEquals(Mic.SILENT, Mic.roomLevel(FloatArray(30), 0))
}
