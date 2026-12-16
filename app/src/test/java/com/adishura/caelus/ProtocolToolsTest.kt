package com.adishura.caelus

import com.adishura.design.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolToolsTest {
    private val zeus = Protocol(phrase = "Zeus Cyclonix", link = "https://x/zeus", category = "Physics")
    private val helios = Protocol(phrase = "Phyto Helios", link = "https://x/helios", category = "Botany", sayings = listOf("photo helios"))
    private val hello = Protocol(phrase = "What do you say", reply = "I have been uploaded")
    private val all = listOf(zeus, helios, hello)

    @Test fun categoriesSortedWithGeneralLast() =
        assertEquals(listOf("Botany", "Physics", "General"), ProtocolTools.categories(all))

    @Test fun searchMatchesPhraseReplySayingsAndCategory() {
        assertEquals(listOf(zeus), ProtocolTools.search(all, "zeus"))
        assertEquals(listOf(hello), ProtocolTools.search(all, "uploaded"))
        assertEquals(listOf(helios), ProtocolTools.search(all, "photo"))
        assertEquals(listOf(helios), ProtocolTools.search(all, "botany"))
        assertEquals(all, ProtocolTools.search(all, "  "))
        assertTrue(ProtocolTools.search(all, "zeus botany").isEmpty())
    }

    @Test fun recentMovesToFrontAndDropsDeleted() {
        var r = ProtocolTools.ran(emptyList(), zeus.id, 1)
        r = ProtocolTools.ran(r, helios.id, 2)
        r = ProtocolTools.ran(r, zeus.id, 3)
        assertEquals(listOf(zeus.id, helios.id), r.map { it.first })
        assertEquals(listOf(helios), ProtocolTools.recentOf(listOf(helios, hello), r))
        val many = (1..20).fold(emptyList<Pair<String, Long>>()) { acc, i -> ProtocolTools.ran(acc, "id$i", i.toLong()) }
        assertEquals(ProtocolTools.MAX_RECENT, many.size)
    }

    @Test fun duplicateGetsNewIdAndFreePhrase() {
        val c = ProtocolTools.duplicate(helios, all)
        assertNotEquals(helios.id, c.id)
        assertEquals("Phyto Helios 2", c.phrase)
        assertTrue(c.sayings.isEmpty())
        assertEquals(helios.link, c.link)
        assertEquals("Phyto Helios 3", ProtocolTools.duplicate(c, all + c).phrase)
    }

    @Test fun ago() {
        assertEquals("just now", ProtocolTools.ago(0, 30_000))
        assertEquals("5 min ago", ProtocolTools.ago(0, 5 * 60_000))
        assertEquals("3 h ago", ProtocolTools.ago(0, 3 * 3_600_000))
        assertEquals("2 d ago", ProtocolTools.ago(0, 2 * 86_400_000L))
    }
}
