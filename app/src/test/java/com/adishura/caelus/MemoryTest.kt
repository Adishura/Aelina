package com.adishura.caelus

import com.adishura.design.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryTest {
    @Test fun dotAtTheEndRemembers() {
        assertEquals(Memory.Command.Remember("Insects have six legs."), Memory.command("insects have six legs dot"))
        assertEquals(Memory.Command.Remember("Tomorrow we study the honey bee."), Memory.command("tomorrow we study the honey bee. Dot."))
        assertEquals(Memory.Command.Remember("Class nine test on Friday."), Memory.command("class nine test on Friday full stop"))
    }

    @Test fun dotElsewhereOrAloneDoesNot() {
        assertNull(Memory.command("what is a dot plot"))
        assertNull(Memory.command("dot"))
        assertNull(Memory.command("what is a ladybird"))
        assertNull(Memory.command("polka dots on the wing"))
    }

    @Test fun forgetThat() {
        assertEquals(Memory.Command.ForgetLast, Memory.command("forget that"))
        assertEquals(Memory.Command.ForgetLast, Memory.command("Aelina, forget the last one."))
        assertNull(Memory.command("why do we forget things"))
    }

    @Test fun recallFindsRelatedMemories() {
        val legs = MemoryItem(text = "Insects have six legs.", time = 1)
        val test = MemoryItem(text = "Class nine test on Friday.", time = 2)
        val bees = MemoryItem(text = "Honey bees dance to show where food is.", time = 3)
        val all = listOf(bees, test, legs)
        assertEquals(listOf(legs), Memory.relevant("how many legs does a bug have", all))
        assertEquals(listOf(bees), Memory.relevant("what did I tell you about bees", all))
        assertTrue(Memory.relevant("what is photosynthesis", all).isEmpty())
        assertEquals(3, Memory.relevant("what do you remember", all).size)
    }

    @Test fun sameMemoryTwiceKeepsOne() {
        val a = MemoryItem(text = "Insects have six legs.", time = 1)
        val b = MemoryItem(text = "insects have six legs.", time = 2)
        assertEquals(listOf(b), Memory.add(listOf(a), b))
    }
}
