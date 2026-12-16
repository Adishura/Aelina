package com.adishura.caelus

import com.adishura.design.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationTest {
    private val cmds = listOf(
        Protocol(id = "z", phrase = "Zeus Cyclonix", link = "https://x/zeus", sayings = listOf("zeus cyclone nix")),
        Protocol(id = "h", phrase = "Phyto Helios", link = "https://x/helios", sayings = listOf("fighter helios")),
        Protocol(id = "w", phrase = "What do you say", reply = "I have indeed been uploaded, {you}."),
    )

    private fun turn(heard: String) = Matcher.conversationTurn(heard, cmds)

    @Test fun protocolRuns() = assertEquals(Matcher.Turn.Run(cmds[0]), turn("initiate zeus cyclone nix"))
    @Test fun replyProtocolRuns() = assertEquals(Matcher.Turn.Run(cmds[2]), turn("what do you say"))
    @Test fun questionGoesToKnowledge() = assertEquals(Matcher.Turn.Ask, turn("what is photosynthesis in plants"))
    @Test fun longQuestionNotTakenForProtocol() = assertEquals(Matcher.Turn.Ask, turn("why do plants like the helios simulation bend towards light"))
    @Test fun goodbyeEnds() = assertEquals(Matcher.Turn.End, turn("okay goodbye"))
    @Test fun stopEnds() = assertEquals(Matcher.Turn.End, turn("stop"))
    @Test fun strayWordIgnored() = assertEquals(Matcher.Turn.Noise, turn("the"))
    @Test fun silenceIgnored() = assertEquals(Matcher.Turn.Noise, turn("  "))

    private val notes = listOf(
        Protocol(id = "1", phrase = "Zeus Cyclonix", link = "https://x/zeus"),
        Protocol(id = "2", phrase = "School motto", reply = "Knowledge is light, {you}."),
        Protocol(id = "3", phrase = "Lab rules", reply = "Goggles on, no food, wash hands."),
        Protocol(id = "4", phrase = "Phyto Helios", link = "https://x/helios"),
        Protocol(id = "5", phrase = "Exam date", reply = "The biology exam is on the fourth of March."),
    )

    @Test fun fewNotesAlwaysGiven() = assertEquals(3, Notes.relevant("anything", notes.take(3)).size)

    @Test fun relevantNoteChosen() {
        val r = Notes.relevant("When is the biology exam?", notes)
        assertEquals("5", r.first().id)
    }

    @Test fun unrelatedNotesLeftOut() = assertTrue(Notes.relevant("How do fish breathe?", notes).isEmpty())

    @Test fun factUsesAddress() =
        assertEquals("When asked \"School motto\", you answer: \"Knowledge is light, sir.\"", Notes.fact(notes[1], "sir"))

    @Test fun factForSimulation() = assertTrue(Notes.fact(notes[0], "sir").contains("https://x/zeus"))

    @Test fun questionWithFacts() {
        val m = Brain.withFacts("When is the exam?", listOf("The exam is in March."))
        assertTrue(m.startsWith("Background from your operator"))
        assertTrue(m.endsWith("Question: When is the exam?"))
    }

    @Test fun questionWithoutFacts() = assertEquals("Hi", Brain.withFacts("Hi", emptyList()))
}
