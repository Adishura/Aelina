package com.adishura.caelus

import com.adishura.design.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** A hidden protocol is saved as hidden and still matches when said. */
@RunWith(RobolectricTestRunner::class)
class HiddenProtocolTest {
    private val store = ProtocolStore(RuntimeEnvironment.getApplication())

    @Test fun hiddenSurvivesSaveAndLoad() {
        val p = Protocol(phrase = "What do you say", reply = "I have indeed been uploaded, {you}.", hidden = true)
        store.save(listOf(p, Protocol(phrase = "Zeus Cyclonix", link = "https://example.org")))
        val back = store.load()
        assertEquals(2, back.size)
        assertTrue(back.first { it.phrase == "What do you say" }.hidden)
        assertFalse(back.first { it.phrase == "Zeus Cyclonix" }.hidden)
    }

    @Test fun olderSavesLoadAsShown() {
        store.save(listOf(Protocol(phrase = "Phyto Helios", link = "https://example.org")))
        assertFalse(store.load().single().hidden)
    }
}
