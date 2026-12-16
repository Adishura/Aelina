package com.adishura.evie

import kotlin.math.log10
import kotlin.math.sqrt

/** Microphone loudness. */
object Level {
    const val SILENT = -120f

    /** Loudness of a block of audio in dB below full scale (0 is the loudest possible). */
    fun dbfs(buf: ShortArray, n: Int): Float {
        if (n <= 0) return SILENT
        var sum = 0.0
        for (i in 0 until n) { val s = buf[i].toDouble(); sum += s * s }
        val rms = sqrt(sum / n)
        return if (rms < 1.0) SILENT else (20 * log10(rms / 32768.0)).toFloat()
    }
}
