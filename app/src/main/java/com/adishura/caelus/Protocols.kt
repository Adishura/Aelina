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
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id).put("phrase", p.phrase).put("reply", p.reply).put("link", p.link)
                    .put("sayings", JSONArray(p.sayings)).put("pronounce", p.pronounce),
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    /** How Aelina addresses you: "sir", "ma'am", "Mr. E"… */
    var address: String
        get() = prefs.getString("address", "sir") ?: "sir"
        set(v) { prefs.edit().putString("address", v.trim().ifBlank { "sir" }).apply() }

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

        /** A new install starts with one example reply; everything else is added in the app. */
        val DEFAULTS = listOf(
            Protocol(phrase = "What do you say", reply = "I have indeed been uploaded, {you}. We are online and ready."),
        )
    }
}
