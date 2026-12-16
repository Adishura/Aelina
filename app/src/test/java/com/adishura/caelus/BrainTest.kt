package com.adishura.caelus

import com.adishura.design.*
import com.adishura.voice.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The knowledge core's pure parts: the "question" trigger and making answers fit to speak. */
class BrainTest {
    @Test fun questionTrigger() = assertTrue(Matcher.isQuestion("question"))
    @Test fun questionAfterName() = assertTrue(Matcher.isQuestion("elena question"))
    @Test fun haveAQuestion() = assertTrue(Matcher.isQuestion("i have a question"))
    @Test fun notAQuestion() = assertFalse(Matcher.isQuestion("initiate zeus cyclone nix"))
    @Test fun unknownOnly() = assertFalse(Matcher.isQuestion("[unk]"))
    @Test fun inGrammar() = assertTrue("question" in Matcher.grammar(emptyList()))

    @Test fun stripsMarkdown() = assertEquals(
        "Photosynthesis makes sugar from light. It happens in chloroplasts.",
        Brain.forSpeech("**Photosynthesis** makes sugar from light.\n\n- It happens in *chloroplasts*."),
    )

    @Test fun capsSentences() = assertEquals("One. Two. Three. Four.", Brain.forSpeech("One. Two. Three. Four. Five. Six."))

    @Test fun personaUsesAddress() = assertTrue("\"Mr. E\"" in Brain.persona("Mr. E"))

    @Test fun nameGemma4() = assertEquals("GEMMA 4 E2B", Brain.prettyName("gemma-4-E2B-it.litertlm"))
    @Test fun nameGemma3() = assertEquals("GEMMA 3 1B", Brain.prettyName("gemma3-1b-it-int4.litertlm"))
    @Test fun nameUnknown() = assertEquals("MY TINY MODEL", Brain.prettyName("my_tiny-model.litertlm"))
    @Test fun sizeGuess() = assertEquals("GEMMA 4 E2B", Brain.guessFromSize(2468))
}
