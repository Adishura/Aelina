package com.adishura.caelus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The knowledge core's pure parts: the "question" trigger and making answers fit to speak. */
class BrainTest {
    @Test fun questionTrigger() = assertTrue(Matcher.isQuestion("question"))
    @Test fun questionAfterName() = assertTrue(Matcher.isQuestion("callous question"))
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
}
