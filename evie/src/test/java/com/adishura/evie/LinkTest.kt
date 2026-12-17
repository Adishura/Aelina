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

    @Test fun keepAliveCarriesTheName() {
        val msg = Link.named(Link.ALIVE, Link.VERONICA)
        assertTrue(Link.startsWith(msg, msg.size, Link.ALIVE))
        assertEquals("Veronica", Link.nameIn(msg, msg.size, Link.ALIVE))
    }

    @Test fun bareKeepAliveHasNoName() = assertEquals(null, Link.nameIn(Link.ALIVE, Link.ALIVE.size, Link.ALIVE))

    @Test fun namesAreCleanedAndShort() {
        val msg = Link.ALIVE + "Ve<r>on\nica!!\u0000 Mark II Extra Long".toByteArray()
        assertEquals("Veronica Mark II", Link.nameIn(msg, msg.size, Link.ALIVE))
        val junk = Link.ALIVE + "!!!".toByteArray()
        assertEquals(null, Link.nameIn(junk, junk.size, Link.ALIVE))
    }

    @Test fun busyIsItsOwnPacket() {
        val msg = Link.named(Link.BUSY, Link.EVIE)
        assertFalse(Link.startsWith(msg, msg.size, Link.BEACON))
        assertFalse(Link.startsWith(msg, msg.size, Link.ALIVE))
        assertEquals("Evie", Link.nameIn(msg, msg.size, Link.BUSY))
    }

    @Test fun silenceIsSilent() = assertEquals(Level.SILENT, Level.dbfs(ShortArray(320), 320))
}
