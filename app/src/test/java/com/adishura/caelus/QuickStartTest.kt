package com.adishura.caelus

import com.adishura.design.*
import com.adishura.voice.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The first spoken piece starts early and never changes as the answer grows. */
@RunWith(RobolectricTestRunner::class)
class QuickStartTest {
    private val speech = Speech(RuntimeEnvironment.getApplication())
    private val answer = "Six legs give an insect a stable tripod, since three stay on the ground while three move. " +
        "This gait is steady on almost any surface. It also suits a small body with a hard exoskeleton."

    @Test fun firstPieceIsTheOpeningClause() {
        val parts = speech.sentences(answer, quickStart = true)
        assertEquals("Six legs give an insect a stable tripod,", parts.first())
    }

    @Test fun piecesStayStableWhileTheAnswerIsWritten() {
        val full = speech.sentences(answer, quickStart = true)
        for (n in 30..answer.length step 7) {
            val partial = speech.sentences(answer.take(n), quickStart = true)
            // Every finished piece (all but the last, which may still be growing) matches the final split.
            partial.dropLast(1).forEachIndexed { i, p -> assertEquals("at $n chars", full[i], p) }
        }
    }

    @Test fun shortLastSentenceIsStillSpoken() {
        val full = speech.sentences(answer, quickStart = true)
        assertTrue(full.last().endsWith("hard exoskeleton."))
        assertEquals(answer.replace(Regex("\\s+"), " "), full.joinToString(" "))
    }

    @Test fun withoutQuickStartTheSplitIsUnchanged() {
        val parts = speech.sentences(answer)
        assertTrue(parts.first().length >= 70)
    }
}
