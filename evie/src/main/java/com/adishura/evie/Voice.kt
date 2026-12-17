package com.adishura.evie

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import com.adishura.voice.Speech
import java.util.concurrent.Executors

/** Evie's settings, kept on the phone. */
class EvieSettings(context: Context) {
    private val prefs = context.getSharedPreferences("evie", Context.MODE_PRIVATE)

    /** How Evie addresses you, as Aelina does: "sir", "ma'am" or a name. */
    var you: String
        get() = prefs.getString("you", "sir")?.ifBlank { "sir" } ?: "sir"
        set(v) { prefs.edit().putString("you", v.trim().take(30)).apply() }

    /** Quiet mode: no voice at all, only the screen (for exams). */
    var quiet: Boolean
        get() = prefs.getBoolean("quiet", false)
        set(v) { prefs.edit().putBoolean("quiet", v).apply() }

    /** Speak only through earphones; silent on the phone's own speaker. */
    var earOnly: Boolean
        get() = prefs.getBoolean("ear_only", false)
        set(v) { prefs.edit().putBoolean("ear_only", v).apply() }

    var light: Boolean
        get() = prefs.getBoolean("light", false)
        set(v) { prefs.edit().putBoolean("light", v).apply() }
}

/**
 * Evie's voice: Aelina's own Jenny voice and effect, fully offline. Lines wait in a queue and are
 * spoken one after another. Evie never speaks while the panel listens, so her voice is never sent
 * to the panel through the phone's mic: a line playing then is cut, and queued lines wait.
 */
class EvieVoice(private val context: Context) {
    private val speech = Speech(context)
    private val settings = EvieSettings(context)
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val queue = ArrayDeque<String>()
    private var playing = false
    private var listening = false
    @Volatile private var closed = false

    /** Called with true while a line is being spoken. */
    var onSpeaking: (Boolean) -> Unit = {}
    /** Called once the voice has loaded (or failed to). */
    var onReady: (Boolean) -> Unit = {}

    /** Loads Jenny (a few seconds, off the main thread); queued lines start once she is ready. */
    fun load() = worker.execute {
        val ok = runCatching { speech.load() }.isSuccess
        main.post { onReady(ok); drain() }
    }

    fun say(line: String) = main.post {
        if (closed || !allowed()) return@post
        queue.addLast(line)
        drain()
    }

    /** The panel started or stopped listening. */
    fun setListening(on: Boolean) = main.post {
        if (listening == on) return@post
        listening = on
        if (on && playing) { speech.stop(); finished() } else drain()
    }

    fun release() {
        closed = true
        main.post { speech.stop(); queue.clear() }
        worker.execute { speech.release() }
        worker.shutdown()
    }

    private fun drain() {
        if (closed || playing || listening || !speech.ready) return
        val line = queue.removeFirstOrNull() ?: return
        if (!allowed()) { queue.clear(); return }
        playing = true
        onSpeaking(true)
        worker.execute {
            val file = speech.render(speech.spoken(line))
            main.post {
                if (closed || file == null || listening || !allowed()) { finished(); return@post }
                if (!speech.play(file) { finished() }) finished()
            }
        }
    }

    private fun finished() {
        playing = false
        onSpeaking(false)
        drain()
    }

    /** Quiet mode is off, and earphones are in if Evie may only speak through them. */
    private fun allowed() = !settings.quiet && (!settings.earOnly || earphones())

    private fun earphones(): Boolean {
        val am = context.getSystemService(AudioManager::class.java) ?: return false
        return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in EARPHONES }
    }

    companion object {
        private val EARPHONES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
            AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_BLE_HEADSET,
        )
    }
}

/** What Evie says. */
object Lines {
    /** Good morning / afternoon / evening, or a night line after nine. */
    fun greeting(hour: Int, you: String) = when (hour) {
        in 5..11 -> "Good morning, $you."
        in 12..16 -> "Good afternoon, $you."
        in 17..20 -> "Good evening, $you."
        else -> "Good evening, $you. Working late, I see."
    }

    fun power(percent: Int, charging: Boolean) =
        "Power level is $percent percent" + if (charging) ", and charging." else "."

    fun connecting(you: String) = "Initiating and establishing connection, $you."
    fun established(you: String) = "Connection established, $you. Aelina is online."
    fun lost(you: String) = "Connection lost, $you."
    fun busy(other: String, you: String) = "Aelina is connected to $other, $you. I'll wait until $other disconnects."

    fun lowPower(percent: Int, you: String) =
        if (percent <= 10) "Power at $percent percent, $you. Please charge me soon." else "Power at $percent percent, $you."

    /** Warnings at 20 and 10 percent; each is spoken once until the phone charges. */
    val WARN_AT = listOf(20, 10)
}
