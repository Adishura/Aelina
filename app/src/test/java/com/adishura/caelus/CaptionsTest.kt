package com.adishura.caelus

import com.adishura.design.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptionsTest {
    @Test fun shortTextStaysWhole() = assertEquals(listOf("Yes, sir?"), Captions.split("Yes, sir?"))

    @Test fun longTextSplitsAtSentencesThenCommas() {
        val t = "Please provide me with the context or the list you are referring to, sir. I need that information to tell you what the fifth option is, and why it matters."
        val parts = Captions.split(t)
        assertTrue(parts.size >= 2)
        assertTrue(parts.all { it.length <= Captions.MAX })
        assertEquals(t, parts.joinToString(" "))
        assertTrue(parts[0].endsWith("sir."))
    }

    @Test fun veryLongSentenceWithoutCommasSplitsBetweenWords() {
        val t = (1..40).joinToString(" ") { "word$it" }
        val parts = Captions.split(t, max = 50)
        assertTrue(parts.all { it.length <= 50 })
        assertEquals(t, parts.joinToString(" "))
    }

    @Test fun appGuideOnlyForQuestionsAboutTheApp() {
        assertTrue(AppGuide.facts("What is that fifth option").isNotEmpty())
        assertTrue(AppGuide.facts("What does deep think do").isNotEmpty())
        assertTrue(AppGuide.facts("What are okazaki fragments").isEmpty())
        assertTrue(AppGuide.facts("What is the first trophic level").isEmpty())
    }
}
