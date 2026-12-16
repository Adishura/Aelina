package com.adishura.caelus

import com.adishura.design.*
import java.io.File
import java.io.RandomAccessFile

/** Splitting spoken text into short on-screen captions. Pure, so it is unit-tested. */
object Captions {
    /** Longest caption, in characters: about three lines on a phone. */
    const val MAX = 110

    /**
     * [text] in parts of at most [max] characters: whole sentences where they fit, otherwise split
     * after a comma or semicolon, and only as a last resort between words.
     */
    fun split(text: String, max: Int = MAX): List<String> {
        val t = text.trim()
        if (t.length <= max) return listOf(t)
        val out = mutableListOf<String>()
        var cur = ""
        fun push(piece: String) {
            val joined = if (cur.isEmpty()) piece else "$cur $piece"
            if (joined.length <= max) cur = joined else { if (cur.isNotEmpty()) out += cur; cur = piece }
        }
        for (sentence in t.split(Regex("(?<=[.!?])\\s+"))) {
            if (sentence.length <= max) { push(sentence); continue }
            for (clause in sentence.split(Regex("(?<=[,;:])\\s+"))) {
                if (clause.length <= max) { push(clause); continue }
                clause.split(' ').filter { it.isNotBlank() }.forEach { push(it) }
            }
        }
        if (cur.isNotEmpty()) out += cur
        return out
    }

    /** Length of a 16-bit mono WAV file in milliseconds, read from its header. 0 if unreadable. */
    fun wavMillis(file: File): Long = runCatching {
        RandomAccessFile(file, "r").use { f ->
            f.seek(24)
            val b = ByteArray(4).also { f.readFully(it) }
            val rate = (b[0].toInt() and 0xFF) or ((b[1].toInt() and 0xFF) shl 8) or ((b[2].toInt() and 0xFF) shl 16) or ((b[3].toInt() and 0xFF) shl 24)
            if (rate <= 0) 0L else (f.length() - 44).coerceAtLeast(0) * 1000 / (2L * rate)
        }
    }.getOrDefault(0L)
}

/**
 * What Aelina knows about her own screen. Given to the knowledge core only when a question seems to
 * be about the app, so other answers stay fast.
 */
object AppGuide {
    // Only words about the interface itself, so biology questions ("the first trophic level") don't match.
    private val CUES = Regex("""\b(options?|buttons?|icons?|tabs?|screens?|menus?|symbols?|settings?|deep think|interface|this app|your app)\b""")

    val FACTS = listOf(
        "Your screen has six icons along the top, left to right: four screens, then two buttons. First, Core (a ring with a dot): the main screen with your reactor rings; tap the core to listen once, hold it to switch conversation mode on or off.",
        "Second, Speak (a dot with sound waves): type any text and you say it aloud. Third, Ask (a question mark): ask the knowledge core questions, switch between the FAST and SMART models, and manage them in Model settings.",
        "Fourth, Protocols (three lines): the operator's voice commands, each with a reply, a link to open, or both, with search, categories and the Settings button.",
        "After a thin divider come two small buttons that work only when held: a moon or sun (hold it to switch between dark and light mode) and a power button (hold it to close Aelina safely).",
        "Deep think is on the Ask screen, with the SMART model: you think a question through before answering, slower but more careful. It is also in Settings.",
        "Settings, on the Protocols screen, has five groups: Audio (microphone, noise gate, voice test), Hardware (Vambrace buttons), Assistant (how you address the operator, knowledge core, deep think), Cloud protocols and Data.",
        "Cloud protocols come from a protocols file in a GitHub repo, set in Settings. They sync at start-up or when the operator says update protocols, are marked CLOUD on the Protocols screen, and are changed on GitHub, not here.",
    )

    fun facts(question: String): List<String> {
        val q = question.lowercase()
        return if (CUES.containsMatchIn(q)) FACTS else emptyList()
    }
}
