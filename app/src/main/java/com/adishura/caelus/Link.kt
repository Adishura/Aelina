package com.adishura.caelus

import com.adishura.link.Link
import android.os.Handler
import android.os.Looper
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/**
 * Which remote the panel is connected to. The first remote heard is taken; any other is refused
 * until the first has been silent for [holdMs]. The remote counts as connected once its name has
 * arrived (its keep-alive), so the panel never announces the wrong name.
 */
internal class Gate(private val holdMs: Long) {
    private var owner: InetAddress? = null
    private var ownerName: String? = null
    private var seenAt = 0L

    /** A packet from [from] at [now]; [name] if it was a keep-alive. True if it may be used. */
    @Synchronized fun admit(from: InetAddress, now: Long, name: String?): Boolean {
        val free = owner == null || now - seenAt >= holdMs
        if (!free && from != owner) return false
        if (from != owner) { owner = from; ownerName = null }
        if (name != null) ownerName = name
        seenAt = now
        return true
    }

    /** The connected remote's address, or null. */
    @Synchronized fun address(now: Long): InetAddress? = if (owner != null && now - seenAt < holdMs) owner else null

    /** The connected remote's name, or null while none is connected or its name has not arrived yet. */
    @Synchronized fun name(now: Long): String? = if (address(now) != null) ownerName else null
}

/**
 * Panel side: announces the panel, receives the remote's audio and buttons.
 * [source] feeds the audio to [Mic] in place of the panel's own microphone.
 */
class PanelLink {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var running = true
    @Volatile private var listening = false
    private val gate = Gate(CONNECTED_MS)
    // Remotes refused while another is connected (receive thread only): when each was last heard,
    // when it was last told BUSY, and whether Aelina has already said so.
    private val heardAt = HashMap<InetAddress, Long>()
    private val toldAt = HashMap<InetAddress, Long>()
    private val announced = HashSet<InetAddress>()
    private val _refused = MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** A second remote tried to connect while one is in use; its name. Once per attempt. */
    val refused: SharedFlow<String> = _refused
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

    /** A remote is connected and has said its name. */
    val connected get() = gate.name(System.currentTimeMillis()) != null

    /** The connected remote: "Evie" or "Veronica", or null. */
    val device: String? get() = gate.name(System.currentTimeMillis())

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
            val from = packet.address ?: continue
            val now = System.currentTimeMillis()
            val name = if (Link.startsWith(buf, n, Link.ALIVE)) Link.nameIn(buf, n, Link.ALIVE) ?: Link.EVIE else null
            if (!gate.admit(from, now, name)) { refuse(from, now, name); continue }
            if (heardAt.remove(from) != null) { toldAt.remove(from); announced.remove(from) }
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

    /**
     * A second remote while one is in use: told so at most once a second, and Aelina says so once
     * per attempt (a remote silent for half a minute is forgotten, so trying again later counts anew).
     */
    private fun refuse(from: InetAddress, now: Long, name: String?) {
        heardAt.entries.removeAll { (addr, at) ->
            (now - at > REFUSED_MS).also { if (it) { toldAt.remove(addr); announced.remove(addr) } }
        }
        heardAt[from] = now
        if (name != null && announced.add(from)) main.post { _refused.tryEmit(name) }
        if (now - (toldAt[from] ?: 0L) >= 1000) {
            toldAt[from] = now
            val inUse = gate.name(now) ?: Link.EVIE
            runCatching { val m = Link.named(Link.BUSY, inUse); socket.send(DatagramPacket(m, m.size, from, Link.BEACON_PORT)) }
        }
    }

    private fun announce() {
        while (running) {
            val msg = Link.BEACON + byteArrayOf(if (listening) 1 else 0)
            val targets = Link.broadcasts() + listOfNotNull(gate.address(System.currentTimeMillis()))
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
        /** A refused remote silent this long is forgotten; trying again is a new attempt. */
        const val REFUSED_MS = 30_000L
    }
}
