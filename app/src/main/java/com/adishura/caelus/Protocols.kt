package com.adishura.caelus

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * One protocol: when you say [phrase] (or anything in [sayings]), Aelina says [reply], opens [link],
 * or both. A simulation is just a protocol with a link and no reply.
 */
data class Protocol(
    val id: String = UUID.randomUUID().toString(),
    /** What you say, e.g. "Zeus Cyclonix" or "What do you say". Also its title. */
    val phrase: String,
    /** Aelina's answer. "{you}" becomes how you like to be addressed. Blank: no reply. */
    val reply: String = "",
    /** Link to open. Blank: no action. */
    val link: String = "",
    /** Real words that sound like the phrase, or taught with "Teach my voice". */
    val sayings: List<String> = emptyList(),
    /** How Aelina pronounces the name when opening it, e.g. "Fyto Helios". Blank: as written. */
    val pronounce: String = "",
) {
    fun allPhrases(): List<String> = (listOf(phrase) + sayings).filter { it.isNotBlank() }
    val hasReply get() = reply.isNotBlank()
    val hasLink get() = link.isNotBlank()
}

/** Saves protocols and settings on the device. */
class ProtocolStore(context: Context) {
    private val prefs = context.getSharedPreferences("caelus", Context.MODE_PRIVATE)

    fun load(): List<Protocol> =
        prefs.getString(KEY, null)?.let { parse(it) } ?: DEFAULTS

    /**
     * Protocols moved into the knowledge core instead of being deleted. They are kept whole, so they
     * can be restored, and the knowledge core reads them as background when it answers.
     */
    var notes: List<Protocol>
        get() = prefs.getString(NOTES_KEY, null)?.let { parse(it) }.orEmpty()
        // commit(), not apply(): the notes are on disk before the app can be closed.
        set(v) { prefs.edit().putString(NOTES_KEY, toJson(v)).commit() }

    private fun parse(raw: String): List<Protocol>? = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val s = o.optJSONArray("sayings") ?: JSONArray()
            Protocol(
                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                phrase = o.getString("phrase"),
                reply = o.optString("reply"),
                link = o.optString("link"),
                sayings = (0 until s.length()).map { s.getString(it) },
                pronounce = o.optString("pronounce"),
            )
        }
    }.getOrNull()

    fun save(list: List<Protocol>) {
        prefs.edit().putString(KEY, toJson(list)).commit()
    }

    private fun toJson(list: List<Protocol>): String {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id).put("phrase", p.phrase).put("reply", p.reply).put("link", p.link)
                    .put("sayings", JSONArray(p.sayings)).put("pronounce", p.pronounce),
            )
        }
        return arr.toString()
    }

    /** How Aelina addresses you: "sir", "ma'am", "Mr. E"… */
    var address: String
        get() = prefs.getString("address", "sir") ?: "sir"
        set(v) { prefs.edit().putString("address", v.trim().ifBlank { "sir" }).apply() }

    /** Noise gate level, 0 (off) to 3 (high). */
    var gate: Int
        get() = prefs.getInt("gate", 0).coerceIn(0, Mic.GATES.lastIndex)
        set(v) { prefs.edit().putInt("gate", v.coerceIn(0, Mic.GATES.lastIndex)).apply() }

    /** Listen through the phone mic (a phone in phone-mic mode) instead of the panel's microphone. */
    var phoneMic: Boolean
        get() = prefs.getBoolean("phone_mic", false)
        set(v) { prefs.edit().putBoolean("phone_mic", v).apply() }

    /** This device is a phone mic for the panel: Aelina opens straight into phone-mic mode. */
    var phoneMode: Boolean
        get() = prefs.getBoolean("phone_mode", false)
        set(v) { prefs.edit().putBoolean("phone_mode", v).apply() }

    /** Deep think: the knowledge core reasons before answering. */
    var deepThink: Boolean
        get() = prefs.getBoolean("deep_think", false)
        set(v) { prefs.edit().putBoolean("deep_think", v).apply() }

    /** Knowledge core switched on (the model still has to be installed). */
    var brainOn: Boolean
        get() = prefs.getBoolean("brain_on", true)
        set(v) { prefs.edit().putBoolean("brain_on", v).apply() }

    /** Time of the last crash already reported, so each is shown once. */
    var lastCrashSeen: Long
        get() = prefs.getLong("last_crash_seen", 0L)
        set(v) { prefs.edit().putLong("last_crash_seen", v).apply() }

    /** Lines typed on the Speak screen, newest first. Only the last few are kept, so the list stays tidy. */
    var spoken: List<String>
        get() = prefs.getString("spoken", null)?.let { raw ->
            runCatching { JSONArray(raw).let { a -> (0 until a.length()).map { a.getString(it) } } }.getOrNull()
        }.orEmpty().take(MAX_SPOKEN)
        set(v) { prefs.edit().putString("spoken", JSONArray(v.take(MAX_SPOKEN)).toString()).apply() }

    companion object {
        const val MAX = 50
        const val MAX_SPOKEN = 6
        // A fresh list: nothing from earlier versions is carried over.
        private const val KEY = "protocols_v2"
        private const val NOTES_KEY = "knowledge_notes"
        /** Most knowledge-core notes kept. */
        const val MAX_NOTES = 200

        /** A new install starts with one example reply; everything else is added in the app. */
        val DEFAULTS = listOf(
            Protocol(phrase = "What do you say", reply = "I have indeed been uploaded, {you}. We are online and ready."),
        )
    }
}

/** How protocols kept in the knowledge core are put to the language model. Pure, so it is unit-tested. */
object Notes {
    private val STOP = setOf(
        "the", "and", "you", "your", "for", "with", "what", "who", "how", "why", "when", "where", "which", "this", "that",
        "are", "was", "were", "is", "does", "did", "can", "could", "would", "should", "about", "tell", "me", "please",
        "have", "has", "from", "into", "its", "it's", "our", "their", "there", "then", "than", "also", "just", "some",
    ) + Matcher.WAKE + Matcher.VERBS

    private fun words(s: String) = Matcher.clean(s).split(' ').filter { it.length >= 3 && it !in STOP }.toSet()

    /** One plain sentence the model can use, e.g. a taught reply or where a simulation lives. */
    fun fact(p: Protocol, address: String): String {
        val reply = p.reply.replace("{you}", address).trim()
        return when {
            p.hasReply && p.hasLink -> "When asked \"${p.phrase}\", you answer: \"$reply\" The related teaching simulation is at ${p.link}."
            p.hasReply -> "When asked \"${p.phrase}\", you answer: \"$reply\""
            p.hasLink -> "\"${p.phrase}\" is a teaching simulation the operator uses, at ${p.link}."
            else -> "\"${p.phrase}\" is a phrase the operator taught you."
        }
    }

    /**
     * The notes that matter for [question]: shared words with the phrase or reply, or a phrase that
     * sounds alike. A few notes are always all included; a long list is cut to the best [max].
     */
    fun relevant(question: String, notes: List<Protocol>, max: Int = 6): List<Protocol> {
        if (notes.size <= ALWAYS) return notes
        val q = words(question)
        return notes
            .map { n ->
                val shared = (q intersect words(n.phrase + " " + n.reply + " " + n.sayings.joinToString(" "))).size
                val sound = if (Matcher.score(question, n.phrase) >= 0.75) 2 else 0
                n to shared + sound
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(max)
            .map { it.first }
    }

    /** Up to this many notes are always given to the model in full. */
    const val ALWAYS = 4
}
