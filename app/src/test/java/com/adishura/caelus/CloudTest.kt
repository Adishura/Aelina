package com.adishura.caelus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Cloud protocols: the GitHub file is read, merged over local protocols, kept offline and heard. */
@RunWith(RobolectricTestRunner::class)
class CloudTest {
    private val sample = """
        [
          { "say": "Engage Sunshine", "open": "https://leonidas-adi.github.io/Phyto-Helios/", "reply": "Engaging Sunshine" },
          { "say": "Engage Photosynthesis", "open": "https://example.org/p", "hidden": true, "category": "Botany" },
          { "phrase": "Zeus Cyclonix", "link": "https://example.org/z" },
          { "say": "engage sunshine", "open": "https://example.org/duplicate" },
          { "open": "https://example.org/no-phrase" }
        ]
    """.trimIndent()

    @Test fun readsTheFile() {
        val list = Cloud.parse(sample)!!
        assertEquals(listOf("Engage Sunshine", "Engage Photosynthesis", "Zeus Cyclonix"), list.map { it.phrase })
        assertTrue(list.all { it.cloud })
        assertEquals("Engaging Sunshine", list[0].reply)
        assertEquals("https://leonidas-adi.github.io/Phyto-Helios/", list[0].link)
        assertTrue(list[1].hidden)
        assertEquals("Botany", list[1].category)
        assertEquals("https://example.org/z", list[2].link)
        // Ids depend only on the phrase, so RECENT survives a sync.
        assertEquals(Cloud.parse(sample)!!.map { it.id }, list.map { it.id })
    }

    @Test fun nameMakesTheReply() {
        val list = Cloud.parse("""[ { "say": "Groot", "name": "Phyto Morphix", "open": "https://phyto-morphix.adishura-05.workers.dev/" } ]""")!!
        assertEquals("Opening Phyto Morphix, {you}.", list[0].reply)
        val own = Cloud.parse("""[ { "say": "Groot", "name": "Phyto Morphix", "reply": "Here it is" } ]""")!!
        assertEquals("Here it is", own[0].reply)
    }

    @Test fun acceptsAnObjectWrapper() {
        assertEquals(1, Cloud.parse("""{ "protocols": [ { "say": "Engage Sunshine" } ] }""")!!.size)
    }

    @Test fun rejectsABadFile() {
        assertNull(Cloud.parse("[ { \"say\": \"Engage\" "))
        assertNull(Cloud.parse("<html>Not found</html>"))
    }

    @Test fun buildsTheAddress() {
        val raw = "https://raw.githubusercontent.com/Leonidas-Adi/Aelina-Protocols/main/protocols.json"
        assertEquals(raw, Cloud.url("Leonidas-Adi/Aelina-Protocols"))
        assertEquals(raw, Cloud.url("https://github.com/Leonidas-Adi/Aelina-Protocols"))
        assertEquals(raw, Cloud.url(" https://github.com/Leonidas-Adi/Aelina-Protocols.git/ "))
        assertEquals("https://example.org/p.json", Cloud.url("https://example.org/p.json"))
        assertNull(Cloud.url(""))
        assertNull(Cloud.url("just-a-name"))
    }

    @Test fun cloudWinsOverTheSamePhrase() {
        val local = listOf(
            Protocol(phrase = "Engage Sunshine", link = "https://old.example.org"),
            Protocol(phrase = "Phyto Helios", link = "https://example.org/h"),
        )
        val merged = Cloud.merge(local, Cloud.parse(sample)!!)
        assertEquals(4, merged.size)
        assertEquals(1, merged.count { it.phrase.equals("engage sunshine", true) })
        assertTrue(merged.first { it.phrase == "Engage Sunshine" }.cloud)
        assertTrue(merged.any { it.phrase == "Phyto Helios" && !it.cloud })
    }

    @Test fun savedCopyWorksOffline() {
        val store = ProtocolStore(RuntimeEnvironment.getApplication())
        store.cloud = Cloud.parse(sample)!!
        val back = ProtocolStore(RuntimeEnvironment.getApplication()).cloud
        assertEquals(3, back.size)
        assertTrue(back.all { it.cloud })
    }

    @Test fun cloudProtocolsAreHeard() {
        val list = Cloud.merge(emptyList(), Cloud.parse(sample)!!)
        val r = Matcher.match("aelina engage sunshine", list)
        assertTrue(r is Matcher.Result.Match && r.protocol.phrase == "Engage Sunshine")
        assertTrue(Matcher.isSync("Aelina, update protocols"))
        assertTrue(Matcher.isSync("sync protocols"))
        assertTrue(!Matcher.isSync("engage sunshine"))
        assertTrue(Matcher.grammar(list).contains("update protocols"))
    }
}
