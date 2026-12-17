package com.adishura.link

import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

/**
 * The Wi-Fi link between Evie (the phone) and Aelina (the panel). Both apps compile this same file,
 * so ports, packet types and the command order always match.
 *
 * The panel announces itself on the local network a few times a second ([BEACON_PORT]) and says
 * whether it is listening. The phone sends 20 ms blocks of 16 kHz audio to the panel ([AUDIO_PORT])
 * only while the panel listens, plus a keep-alive every second ([ALIVE]) and the LISTEN / CONVERSE /
 * STOP buttons. Nothing leaves the local network.
 *
 * One remote at a time: Evie (the phone) or Veronica (the gauntlet). Each keep-alive carries the
 * remote's name. The panel takes the first remote it hears and ignores any other until the first
 * one leaves; the other gets [BUSY] with the name of the remote in use.
 */
object Link {
    const val BEACON_PORT = 47810
    const val AUDIO_PORT = 47811
    const val RATE = 16000
    /** 20 ms of audio per packet. */
    const val BLOCK = RATE / 50

    val BEACON = "AELB".toByteArray()
    val AUDIO = "AELA".toByteArray()
    val COMMAND = "AELC".toByteArray()
    /** Evie's 1 s keep-alive; the panel only uses it to mark the phone as connected. */
    val ALIVE = "AELK".toByteArray()
    /** Panel to a second remote: another remote is connected. Followed by that remote's name. */
    val BUSY = "AELN".toByteArray()

    const val EVIE = "Evie"
    const val VERONICA = "Veronica"

    enum class Cmd { Listen, Converse, Stop }

    fun startsWith(data: ByteArray, len: Int, magic: ByteArray) =
        len >= magic.size && magic.indices.all { data[it] == magic[it] }

    /** [magic] followed by a remote's name. */
    fun named(magic: ByteArray, name: String) = magic + name.toByteArray(Charsets.UTF_8)

    /**
     * The name after [magic]: letters, digits and spaces only, at most 16 characters, or null if
     * there is none (an older Evie sends a bare keep-alive and counts as Evie).
     */
    fun nameIn(data: ByteArray, len: Int, magic: ByteArray): String? {
        if (len <= magic.size) return null
        val raw = String(data, magic.size, len - magic.size, Charsets.UTF_8)
        return raw.filter { it.isLetterOrDigit() || it == ' ' }.trim().take(16).ifEmpty { null }
    }

    /** Broadcast addresses of this device's IPv4 networks (Wi-Fi, hotspot), plus the general one. */
    fun broadcasts(): List<InetAddress> {
        val out = mutableListOf<InetAddress>()
        runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.interfaceAddresses }
                .filter { it.address is Inet4Address }
                .mapNotNullTo(out) { it.broadcast }
        }
        out += InetAddress.getByName("255.255.255.255")
        return out.distinct()
    }
}
