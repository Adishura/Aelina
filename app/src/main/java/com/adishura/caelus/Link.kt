package com.adishura.caelus

import android.os.Handler
import android.os.Looper
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Phone mic: Stacy (a separate phone app, branch "stacy") streams the phone's microphone to the panel over Wi-Fi.
 * Ports, packet types and the command order must match Stacy's Link.kt.
 *
 * The panel announces itself on the local network a few times a second ([Link.BEACON_PORT]) and says
 * whether it is listening. The phone sends 20 ms blocks of 16 kHz audio to the panel
 * ([Link.AUDIO_PORT]) only while the panel listens, plus a keep-alive every second and the
 * LISTEN / CONVERSE / STOP buttons. Nothing leaves the local network.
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
    val ALIVE = "AELK".toByteArray()

    enum class Cmd { Listen, Converse, Stop }

    fun startsWith(data: ByteArray, len: Int, magic: ByteArray) =
        len >= magic.size && magic.indices.all { data[it] == magic[it] }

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

/**
 * Panel side: announces the panel, receives the phone's audio and buttons.
 * [source] feeds the audio to [Mic] in place of the panel's own microphone.
 */
class PanelLink {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var running = true
    @Volatile private var listening = false
    @Volatile private var lastHeardAt = 0L
    @Volatile private var phone: InetAddress? = null
    private val queue = ArrayBlockingQueue<ShortArray>(QUEUE)
    private val socket = DatagramSocket(null).apply {
        reuseAddress = true
        broadcast = true
        bind(InetSocketAddress(Link.AUDIO_PORT))
        soTimeout = 500
    }
    private val _commands = MutableSharedFlow<Link.Cmd>(extraBufferCapacity = 8)
    /** Buttons pressed on the phone. */
    val commands: SharedFlow<Link.Cmd> = _commands

    /** A phone has been heard from in the last few seconds. */
    val connected get() = System.currentTimeMillis() - lastHeardAt < CONNECTED_MS

    init {
        Thread(::receive, "aelina-link-rx").start()
        Thread(::announce, "aelina-link-beacon").start()
    }

    private fun receive() {
        val buf = ByteArray(2048)
        val packet = DatagramPacket(buf, buf.size)
        while (running) {
            try {
                packet.length = buf.size
                socket.receive(packet)
            } catch (_: java.net.SocketTimeoutException) {
                continue
            } catch (_: Exception) {
                if (!running) break else continue
            }
            val n = packet.length
            lastHeardAt = System.currentTimeMillis()
            phone = packet.address
            when {
                Link.startsWith(buf, n, Link.AUDIO) -> if (listening) {
                    val samples = (n - Link.AUDIO.size) / 2
                    if (samples <= 0) continue
                    val b = ByteBuffer.wrap(buf, Link.AUDIO.size, samples * 2).order(ByteOrder.LITTLE_ENDIAN)
                    val block = ShortArray(samples) { b.short }
                    // Never fall behind: drop the oldest block if the queue is full.
                    if (!queue.offer(block)) { queue.poll(); queue.offer(block) }
                }
                Link.startsWith(buf, n, Link.COMMAND) && n > Link.COMMAND.size -> {
                    val cmd = Link.Cmd.entries.getOrNull(buf[Link.COMMAND.size].toInt()) ?: continue
                    main.post { _commands.tryEmit(cmd) }
                }
            }
        }
    }

    private fun announce() {
        while (running) {
            val msg = Link.BEACON + byteArrayOf(if (listening) 1 else 0)
            val targets = Link.broadcasts() + listOfNotNull(phone)
            for (to in targets) runCatching { socket.send(DatagramPacket(msg, msg.size, to, Link.BEACON_PORT)) }
            try { Thread.sleep(if (listening) 150 else 500) } catch (_: InterruptedException) { }
        }
    }

    /** The phone's audio, read like a microphone. */
    fun source(): Mic.Source = object : Mic.Source {
        private var pending: ShortArray? = null
        private var pos = 0

        override fun open() {
            queue.clear()
            listening = true
        }

        /** Fills [buf] in real time: blocks until [n] samples arrive, or pads with silence if the phone goes quiet. */
        override fun read(buf: ShortArray, n: Int): Int {
            var filled = 0
            val deadline = System.nanoTime() + n * 1_000_000_000L / Link.RATE + 80_000_000L
            while (filled < n) {
                var p = pending
                if (p == null || pos >= p.size) {
                    val wait = deadline - System.nanoTime()
                    if (wait <= 0) break
                    p = queue.poll(wait, TimeUnit.NANOSECONDS) ?: break
                    pending = p; pos = 0
                }
                val k = minOf(n - filled, p.size - pos)
                System.arraycopy(p, pos, buf, filled, k)
                pos += k; filled += k
            }
            for (i in filled until n) buf[i] = 0
            return n
        }

        override fun close() {
            listening = false
            queue.clear()
        }
    }

    fun close() {
        running = false
        listening = false
        runCatching { socket.close() }
    }

    private companion object {
        /** Half a second of audio. */
        const val QUEUE = 25
        const val CONNECTED_MS = 3500L
    }
}
