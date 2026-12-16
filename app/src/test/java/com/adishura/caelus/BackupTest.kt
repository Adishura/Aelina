package com.adishura.caelus

import com.adishura.design.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Data settings → Export and Import: everything comes back exactly as it went out. */
@RunWith(RobolectricTestRunner::class)
class BackupTest {
    private val store = ProtocolStore(RuntimeEnvironment.getApplication())

    @Test fun roundTrip() {
        val protocols = listOf(
            Protocol(phrase = "What do you say", reply = "I have indeed been uploaded, {you}.", hidden = true),
            Protocol(phrase = "Phyto Helios", link = "https://example.org/helios", sayings = listOf("photo helios"), pronounce = "Fyto Helios", category = "Botany"),
        )
        val notes = listOf(Protocol(phrase = "Oekos Matrix", link = "https://example.org/oekos"))
        val back = store.readBackup(store.backupJson(protocols, notes, "sir"))!!
        assertEquals(protocols, back.protocols)
        assertEquals(notes, back.notes)
        assertEquals("sir", back.address)
    }

    @Test fun otherFilesAreRefused() {
        assertNull(store.readBackup("""{"hello": "world"}"""))
        assertNull(store.readBackup("not json"))
        assertNull(store.readBackup(""))
    }

    @Test fun fileSaysWhatItIs() {
        val json = store.backupJson(emptyList(), emptyList(), "madam")
        assertTrue(json.contains("\"app\": \"Aelina\""))
    }
}
