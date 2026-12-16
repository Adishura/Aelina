package com.adishura.caelus

import com.adishura.design.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MatcherTest {
    private val cmds = listOf(
        Protocol(id = "z", phrase = "Zeus Cyclonix", sayings = listOf("zeus cyclone nix")),
        Protocol(id = "h", phrase = "Phyto Helios", sayings = listOf("fighter helios")),
        Protocol(id = "p", phrase = "Phyto Poseidon", sayings = listOf("fighter poseidon")),
        Protocol(id = "t", phrase = "Themis Endocris", sayings = listOf("themes endocrine")),
        Protocol(id = "o", phrase = "Oekos Matrix", sayings = listOf("echoes matrix")),
        Protocol(id = "a", phrase = "Amniotix Nexus", sayings = listOf("amniotic nexus")),
        Protocol(id = "n", phrase = "Anthropix Nexus", sayings = listOf("and throw picks nexus")),
        Protocol(id = "w", phrase = "What do you say", reply = "I have indeed been uploaded, {you}."),
        Protocol(id = "g", phrase = "Good morning class", reply = "Good morning, everyone."),
    )

    private fun pick(heard: String) = (Matcher.match(heard, cmds) as? Matcher.Result.Match)?.protocol?.id

    @Test fun exactPhrase() = assertEquals("z", pick("initiate zeus cyclone nix"))
    @Test fun withoutVerb() = assertEquals("h", pick("fighter helios"))
    @Test fun partialName() = assertEquals("t", pick("initiate themes"))
    @Test fun soundAlike() = assertEquals("o", pick("launch echo matrix"))
    @Test fun anotherVerb() = assertEquals("p", pick("open fighter poseidon"))

    @Test fun wakeWordFirst() = assertEquals("z", pick("elena initiate zeus cyclone nix"))
    @Test fun wakeWordAlien() = assertEquals("h", pick("alien open fighter helios"))

    @Test fun chat() = assertEquals("w", pick("what do you say"))
    @Test fun chatAfterName() = assertEquals("w", pick("elena what do you say"))
    @Test fun chatLastWordDropped() = assertEquals("w", pick("less what do you"))
    @Test fun anotherReply() = assertEquals("g", pick("good morning class"))
    @Test fun chatNotTriggeredByCommand() = assertEquals("z", pick("initiate zeus cyclone nix"))

    @Test fun onlyVerbIsNothing() = assertEquals(Matcher.Result.Nothing, Matcher.match("initiate", cmds))
    @Test fun unrelatedIsNothing() = assertEquals(Matcher.Result.Nothing, Matcher.match("what time is it", cmds))

    @Test fun ambiguousAsks() = assertTrue(Matcher.match("open fighter", cmds) is Matcher.Result.Unsure)
    @Test fun nexusAloneAsks() = assertTrue(Matcher.match("nexus", cmds) is Matcher.Result.Unsure)

    @Test fun soundKeys() {
        assertEquals(Matcher.soundKey("phyto"), Matcher.soundKey("fyto"))
        assertEquals(Matcher.soundKey("cyclonix"), Matcher.soundKey("syclonics"))
    }

    @Test fun grammarHasVerbsAndUnknown() {
        val g = Matcher.grammar(cmds.take(1))
        assertTrue("initiate zeus cyclone nix" in g)
        assertTrue("[unk]" in g)
    }
}
