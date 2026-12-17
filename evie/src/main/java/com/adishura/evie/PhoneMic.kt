package com.adishura.evie

import com.adishura.link.Link

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.NoiseSuppressor
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** What the phone mic screen shows. */
data class PhoneMicState(
    val running: Boolean = false,
    /** The panel's address once its announcement has been heard, else null. */
    val panel: String? = null,
    /** The panel is listening right now, so the phone is sending its audio. */
    val sending: Boolean = false,
    /** Current microphone level in dB below full scale. */
    val level: Float = Level.SILENT,
    /** The phone's own noise suppression is switched on. */
    val suppressor: Boolean = false,
    val error: String = "",
    /** Phone battery in percent (-1 until known), and whether it is charging. */
    val battery: Int = -1,
    val charging: Boolean = false,
    /** Evie is speaking a line. */
    val speaking: Boolean = false,
    /** The panel is connected to another remote (its name, such as "Veronica"); Evie waits. */
    val busyWith: String? = null,
)

/**
 * Evie: keeps the microphone open while the screen is off (a foreground service, so Android
 * allows it) and streams to the panel whenever the panel listens. See [Link].
 */
class PhoneMicService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this, NOTE_ID, notification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0,
        )
        if (engine == null) {
            engine = Engine(this).also { it.start() }
            ContextCompat.registerReceiver(this, battery, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(battery) }
        engine?.stop()
        engine = null
        super.onDestroy()
    }

    /** The phone's battery, live: the POWER readout and the low-power warnings. */
    private val battery = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { engine?.battery(intent) }
    }

    private fun notification(): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, getString(R.string.phone_mic_channel), NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(this, 1, Intent(this, PhoneMicService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_launcher_mono)
            .setContentTitle(getString(R.string.phone_mic_title))
            .setContentText(getString(R.string.phone_mic_text))
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_launcher_mono), getString(R.string.phone_mic_stop), stop).build())
            .build()
    }

    /** The phone side of [Link]: finds the panel, records, sends. */
    private class Engine(private val context: Context) {
        @Volatile private var running = true
        @Volatile private var panel: InetAddress? = null
        @Volatile private var listeningAt = 0L
        @Volatile private var beaconAt = 0L
        @Volatile private var busyAt = 0L
        /** The other remote the panel is using, or null. */
        @Volatile private var busyWith: String? = null
        private val voice = EvieVoice(context)
        private val settings = EvieSettings(context)
        /** Warnings already given since the phone last charged (see [Lines.WARN_AT]). */
        private val warned = mutableSetOf<Int>()
        private var greeted = false
        @Volatile private var wasSending = false
        private var socket: DatagramSocket? = null
        private var lock: WifiManager.MulticastLock? = null

        fun start() {
            _state.value = PhoneMicState(running = true)
            voice.onSpeaking = { on -> _state.update { it.copy(speaking = on) } }
            voice.load()
            // The greeting waits for the first battery reading, so it can say the power level.
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { battery(it) }
            // Many phones drop broadcast packets unless an app asks for them.
            lock = context.applicationContext.getSystemService(WifiManager::class.java)
                ?.createMulticastLock("evie-mic")?.apply { setReferenceCounted(false); acquire() }
            val s = runCatching {
                DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress(Link.BEACON_PORT))
                    soTimeout = 500
                }
            }.getOrElse {
                _state.update { it.copy(error = "Network unavailable. Is Wi-Fi on?") }
                return
            }
            socket = s
            Thread(::receive, "evie-rx").start()
            Thread(::record, "evie-mic").start()
        }

        /** A battery update: shown live, greets on the first, warns at 20 and 10 percent. */
        fun battery(intent: Intent) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            if (level < 0 || scale <= 0) return
            val pct = level * 100 / scale
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            _state.update { it.copy(battery = pct, charging = charging) }
            val you = settings.you
            if (!greeted) {
                greeted = true
                val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                voice.say(Lines.greeting(hour, you) + " " + Lines.power(pct, charging) + " " + Lines.connecting(you))
                // Already below a warning level at start: the power level just said covers it.
                Lines.WARN_AT.filter { pct <= it }.let { warned += it }
                return
            }
            if (charging) { warned.clear(); return }
            val due = Lines.WARN_AT.filter { pct <= it && it !in warned }
            if (due.isNotEmpty()) { warned += due; voice.say(Lines.lowPower(pct, you)) }
        }

        fun stop() {
            voice.release()
            running = false
            runCatching { socket?.close() }
            runCatching { lock?.release() }
            _state.value = PhoneMicState()
        }

        /** Hears the panel's announcements: where it is and whether it is listening. */
        private fun receive() {
            val buf = ByteArray(64)
            val packet = DatagramPacket(buf, buf.size)
            while (running) {
                try {
                    packet.length = buf.size
                    socket?.receive(packet) ?: break
                } catch (_: java.net.SocketTimeoutException) {
                    lostCheck()
                    continue
                } catch (_: Exception) {
                    if (!running) break else continue
                }
                if (Link.startsWith(buf, packet.length, Link.BUSY)) {
                    busy(Link.nameIn(buf, packet.length, Link.BUSY) ?: "another remote")
                    continue
                }
                if (!Link.startsWith(buf, packet.length, Link.BEACON)) { lostCheck(); continue }
                beaconAt = System.currentTimeMillis()
                // The panel answers each keep-alive with BUSY while another remote is in use; silence means it is free.
                if (busyWith != null && beaconAt - busyAt > BUSY_MS) {
                    busyWith = null
                    _state.update { it.copy(busyWith = null) }
                }
                if (panel != packet.address) {
                    val first = panel == null
                    panel = packet.address
                    _state.update { it.copy(panel = packet.address.hostAddress) }
                    if (first) voice.say(Lines.established(settings.you))
                }
                if (packet.length > Link.BEACON.size && buf[Link.BEACON.size].toInt() == 1) listeningAt = System.currentTimeMillis()
            }
        }

        /** The panel is using another remote: Evie says so once, then waits quietly. */
        private fun busy(name: String) {
            busyAt = System.currentTimeMillis()
            if (busyWith == name) return
            val first = busyWith == null
            busyWith = name
            _state.update { it.copy(busyWith = name) }
            if (first) voice.say(Lines.busy(name, settings.you))
        }

        /** No announcement from the panel for a while: the connection is lost. */
        private fun lostCheck() {
            if (panel != null && System.currentTimeMillis() - beaconAt > LOST_MS) {
                panel = null
                busyWith = null
                _state.update { it.copy(panel = null, sending = false, busyWith = null) }
                voice.setListening(false)
                voice.say(Lines.lost(settings.you))
            }
        }

        @SuppressLint("MissingPermission") // MainActivity asks for RECORD_AUDIO before starting.
        private fun record() {
            val min = AudioRecord.getMinBufferSize(Link.RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val audio = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION, Link.RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, maxOf(min, Link.BLOCK * 2 * 8),
                )
            }.getOrNull()
            if (audio == null || audio.state != AudioRecord.STATE_INITIALIZED) {
                audio?.release()
                _state.update { it.copy(error = "Microphone unavailable") }
                return
            }
            // The phone's own noise suppression cleans up the room before the audio leaves the phone.
            val ns = if (NoiseSuppressor.isAvailable()) runCatching { NoiseSuppressor.create(audio.audioSessionId)?.apply { enabled = true } }.getOrNull() else null
            _state.update { it.copy(suppressor = ns?.enabled == true) }
            val block = ShortArray(Link.BLOCK)
            val packet = ByteBuffer.allocate(Link.AUDIO.size + Link.BLOCK * 2).order(ByteOrder.LITTLE_ENDIAN)
            var aliveAt = 0L
            val alive = Link.named(Link.ALIVE, Link.EVIE)
            var shownAt = 0L
            var loudest = Level.SILENT
            try {
                audio.startRecording()
                while (running) {
                    val n = audio.read(block, 0, block.size)
                    if (n <= 0) continue
                    val now = System.currentTimeMillis()
                    val to = panel
                    // While the panel uses another remote, its "listening" is for that remote, not Evie.
                    val sending = to != null && busyWith == null && now - listeningAt < LISTENING_MS
                    // Evie falls silent the moment the panel listens, so her voice never reaches it.
                    if (sending != wasSending) { wasSending = sending; voice.setListening(sending) }
                    if (sending && to != null) {
                        packet.clear()
                        packet.put(Link.AUDIO)
                        for (i in 0 until n) packet.putShort(block[i])
                        send(packet.array(), packet.position(), to)
                    }
                    if (to != null && now - aliveAt > 1000) {
                        aliveAt = now
                        send(alive, alive.size, to)
                    }
                    loudest = maxOf(loudest, Level.dbfs(block, n))
                    if (now - shownAt > 100) {
                        val level = loudest
                        _state.update { it.copy(sending = sending, level = level) }
                        shownAt = now
                        loudest = Level.SILENT
                    }
                }
            } catch (e: Exception) {
                _state.update { it.copy(error = "Microphone stopped: ${e.message}") }
            } finally {
                runCatching { audio.stop() }
                ns?.release()
                audio.release()
            }
        }

        fun command(cmd: Link.Cmd) {
            val to = panel ?: return
            if (busyWith != null) return
            val msg = Link.COMMAND + byteArrayOf(cmd.ordinal.toByte())
            // Sent three times: a lost button press would be confusing.
            Thread({ repeat(3) { send(msg, msg.size, to); Thread.sleep(30) } }, "evie-cmd").start()
        }

        private fun send(data: ByteArray, len: Int, to: InetAddress) {
            runCatching { socket?.send(DatagramPacket(data, len, to, Link.AUDIO_PORT)) }
        }
    }

    companion object {
        const val ACTION_STOP = "evie.stop"
        private const val CHANNEL = "phone_mic"
        private const val NOTE_ID = 47
        /** No announcement from the panel for this long: the connection counts as lost. */
        private const val LOST_MS = 5000L
        /** The panel counts as listening for this long after its last announcement saying so. */
        private const val LISTENING_MS = 700L
        /** No BUSY from the panel for this long (it answers every keep-alive): the other remote has gone. */
        private const val BUSY_MS = 2500L

        @Volatile private var engine: Engine? = null
        private val _state = MutableStateFlow(PhoneMicState())
        val state: StateFlow<PhoneMicState> = _state

        fun start(context: Context) = ContextCompat.startForegroundService(context, Intent(context, PhoneMicService::class.java))
        fun stop(context: Context) { context.stopService(Intent(context, PhoneMicService::class.java)) }
        /** LISTEN / CONVERSE / STOP on the phone. */
        fun command(cmd: Link.Cmd) { engine?.command(cmd) }
    }
}
