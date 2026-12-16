package com.adishura.evie

import com.adishura.link.Link

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkTest {
    // These must match Aelina's PanelLink on the panel (main branch, Link.kt).
    @Test fun portsMatchAelina() {
        assertEquals(47810, Link.BEACON_PORT)
        assertEquals(47811, Link.AUDIO_PORT)
    }

    @Test fun twentyMsBlocksAt16kHz() = assertEquals(320, Link.BLOCK)

    @Test fun commandOrderMatchesAelina() =
        assertEquals(listOf("Listen", "Converse", "Stop"), Link.Cmd.entries.map { it.name })

    @Test fun recognisesBeacon() {
        val msg = Link.BEACON + byteArrayOf(1)
        assertTrue(Link.startsWith(msg, msg.size, Link.BEACON))
        assertFalse(Link.startsWith(msg, msg.size, Link.AUDIO))
        assertFalse(Link.startsWith(msg, 2, Link.BEACON))
    }

    @Test fun silenceIsSilent() = assertEquals(Level.SILENT, Level.dbfs(ShortArray(320), 320))
}
