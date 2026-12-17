package com.adishura.caelus

import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One remote at a time: Evie or Veronica, whichever connects first. */
class RemoteTest {
    private val phone = InetAddress.getByAddress(byteArrayOf(192.toByte(), 168.toByte(), 43, 20))
    private val wrist = InetAddress.getByAddress(byteArrayOf(192.toByte(), 168.toByte(), 43, 21))

    @Test fun firstRemoteIsTaken() {
        val g = Gate(3500)
        assertTrue(g.admit(wrist, 0, "Veronica"))
        assertEquals("Veronica", g.name(100))
        assertEquals(wrist, g.address(100))
    }

    @Test fun secondRemoteIsRefusedWhileTheFirstIsThere() {
        val g = Gate(3500)
        g.admit(phone, 0, "Evie")
        assertFalse(g.admit(wrist, 500, "Veronica"))
        assertTrue(g.admit(phone, 1000, null))
        assertFalse(g.admit(wrist, 3000, "Veronica"))
        assertEquals("Evie", g.name(3000))
    }

    @Test fun secondRemoteTakesOverOnceTheFirstLeaves() {
        val g = Gate(3500)
        g.admit(phone, 0, "Evie")
        assertNull(g.name(3500))
        assertTrue(g.admit(wrist, 3600, "Veronica"))
        assertEquals("Veronica", g.name(3700))
        assertFalse(g.admit(phone, 3800, "Evie"))
    }

    @Test fun nameWaitsForTheKeepAlive() {
        val g = Gate(3500)
        assertTrue(g.admit(wrist, 0, null))
        assertNull(g.name(10))
        g.admit(wrist, 400, "Veronica")
        assertEquals("Veronica", g.name(500))
    }

    @Test fun newOwnerNeverKeepsTheOldName() {
        val g = Gate(3500)
        g.admit(phone, 0, "Evie")
        g.admit(wrist, 5000, null)
        assertNull(g.name(5000))
    }

    @Test fun announcements() {
        assertEquals("Veronica connected, sir. I'm listening through Veronica.", remoteLine(true, "Veronica", "sir"))
        assertEquals("Evie disconnected, ma'am. Back to the panel microphone.", remoteLine(false, "Evie", "ma'am"))
        assertEquals("Evie is already connected, sir. Disconnect Evie to use Veronica.", busyLine("Evie", "Veronica", "sir"))
        assertEquals("Another Evie is trying to connect, sir. Evie is already connected.", busyLine("Evie", "Evie", "sir"))
    }
}
