package com.adishura.caelus

import com.adishura.design.*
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
    /** Group shown as a filter on the Protocols screen, e.g. "Botany". Blank: General. */
    val category: String = "",
    /** Kept and still answers when said, but not shown on the Core screen. */
    val hidden: Boolean = false,
    /** Comes from the cloud protocols file on GitHub: read-only here, changed on GitHub. */
    val cloud: Boolean = false,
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
        @android.annotation.SuppressLint("ApplySharedPref")
        set(v) { prefs.edit().putString(NOTES_KEY, toJson(v)).commit() }

    /** A backup file: protocols, knowledge notes and how Aelina addresses you. */
    data class Backup(val protocols: List<Protocol>, val notes: List<Protocol>, val address: String)

    /** Everything worth keeping, as one JSON file (Data settings → Export). */
    fun backupJson(protocols: List<Protocol>, notes: List<Protocol>, address: String): String =
        JSONObject()
            .put("app", "Aelina").put("format", BACKUP_FORMAT).put("exported", System.currentTimeMillis())
            .put("address", address)
            .put("protocols", JSONArray(toJson(protocols)))
            .put("notes", JSONArray(toJson(notes)))
            .toString(2)

    /** Reads a file made by [backupJson]; null if it isn't one. */
    fun readBackup(text: String): Backup? = runCatching {
        val o = JSONObject(text)
        if (o.optString("app") != "Aelina") return null
        Backup(
            protocols = parse(o.getJSONArray("protocols").toString()).orEmpty(),
            notes = o.optJSONArray("notes")?.let { parse(it.toString()) }.orEmpty(),
            address = o.optString("address"),
        )
    }.getOrNull()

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
                category = o.optString("category"),
                hidden = o.optBoolean("hidden", false),
            )
        }
    }.getOrNull()

    /** Cloud protocols from the last good sync, kept so they work offline. */
    var cloud: List<Protocol>
        get() = prefs.getString(CLOUD_KEY, null)?.let { parse(it) }.orEmpty().map { it.copy(cloud = true) }
        @android.annotation.SuppressLint("ApplySharedPref")
        set(v) { prefs.edit().putString(CLOUD_KEY, toJson(v)).commit() }

    /** Where the cloud protocols live: "owner/repo" (its protocols.json on main) or a full link. Blank: off. */
    var cloudRepo: String
        get() = prefs.getString("cloud_repo", Cloud.DEFAULT_REPO) ?: Cloud.DEFAULT_REPO
        set(v) { prefs.edit().putString("cloud_repo", v.trim()).apply() }

    /** When the cloud protocols were last fetched, 0 if never. */
    var cloudSynced: Long
        get() = prefs.getLong("cloud_synced", 0L)
        set(v) { prefs.edit().putLong("cloud_synced", v).apply() }

    // commit(), not apply(): protocols are on disk before the app can be closed.
    @android.annotation.SuppressLint("ApplySharedPref")
    fun save(list: List<Protocol>) {
        prefs.edit().putString(KEY, toJson(list)).commit()
    }

    private fun toJson(list: List<Protocol>): String {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id).put("phrase", p.phrase).put("reply", p.reply).put("link", p.link)
                    .put("sayings", JSONArray(p.sayings)).put("pronounce", p.pronounce)
                    .put("category", p.category).put("hidden", p.hidden),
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

    /**
     * Microphone on Auto (the default): Aelina listens through Evie whenever Evie is connected,
     * and through the panel's own microphone otherwise. Off: always the panel's microphone.
     */
    var evieAuto: Boolean
        get() = prefs.getBoolean("evie_auto", true)
        set(v) { prefs.edit().putBoolean("evie_auto", v).apply() }

    /** Deep think: the knowledge core reasons before answering. */
    var deepThink: Boolean
        get() = prefs.getBoolean("deep_think", false)
        set(v) { prefs.edit().putBoolean("deep_think", v).apply() }

    /** Deep think depth: most tokens of reasoning before an answer, [Brain.MIN_THINK]..[Brain.MAX_THINK]. */
    var thinkBudget: Int
        get() = prefs.getInt("think_budget", Brain.MAX_THINK).coerceIn(Brain.MIN_THINK, Brain.MAX_THINK)
        set(v) { prefs.edit().putInt("think_budget", v).apply() }

    /** Set while the knowledge core is starting on the GPU; still set at the next start means it crashed there. */
    var gpuTrying: Boolean
        get() = prefs.getBoolean("gpu_trying", false)
        // commit(), not apply(): it must be on disk before a native crash can happen.
        @android.annotation.SuppressLint("ApplySharedPref")
        set(v) { prefs.edit().putBoolean("gpu_trying", v).commit() }

    /** The GPU failed once: the knowledge core stays on the CPU. */
    var gpuBroken: Boolean
        get() = prefs.getBoolean("gpu_broken", false)
        set(v) { prefs.edit().putBoolean("gpu_broken", v).apply() }

    /** Light mode (else dark). */
    var lightMode: Boolean
        get() = prefs.getBoolean("light_mode", false)
        set(v) { prefs.edit().putBoolean("light_mode", v).apply() }

    /** The FAST model slot is in use (else SMART). */
    var fastModel: Boolean
        get() = prefs.getBoolean("fast_model", false)
        set(v) { prefs.edit().putBoolean("fast_model", v).apply() }

    /** The operator allows the GPU (Model settings). */
    var gpuOn: Boolean
        get() = prefs.getBoolean("gpu_on", true)
        set(v) { prefs.edit().putBoolean("gpu_on", v).apply() }

    /** Why the GPU last failed, shown in Model settings. */
    var gpuNote: String
        get() = prefs.getString("gpu_note", "") ?: ""
        set(v) { prefs.edit().putString("gpu_note", v).apply() }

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

    /** Protocols run lately, newest first: protocol id and when it ran (milliseconds). */
    var recent: List<Pair<String, Long>>
        get() = prefs.getString("recent", null)?.let { raw ->
            runCatching {
                JSONArray(raw).let { a -> (0 until a.length()).map { a.getJSONObject(it).let { o -> o.getString("id") to o.getLong("t") } } }
            }.getOrNull()
        }.orEmpty()
        set(v) {
            val a = JSONArray()
            v.take(ProtocolTools.MAX_RECENT).forEach { (id, t) -> a.put(JSONObject().put("id", id).put("t", t)) }
            prefs.edit().putString("recent", a.toString()).apply()
        }

    companion object {
        /** Backup file format version, for future changes. */
        const val BACKUP_FORMAT = 1
        const val CLOUD_KEY = "cloud"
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

/** Searching, grouping and copying protocols. Pure, so it is unit-tested. */
object ProtocolTools {
    const val GENERAL = "General"
    const val MAX_RECENT = 8

    fun categoryOf(p: Protocol) = p.category.trim().ifBlank { GENERAL }

    /** Categories in use, General last, the rest A to Z. */
    fun categories(list: List<Protocol>): List<String> =
        list.map(::categoryOf).distinct().sortedWith(compareBy<String> { it == GENERAL }.thenBy { it.lowercase() })

    /** Protocols whose phrase, sound-alikes, reply, link or category contain every word of [query]. */
    fun search(list: List<Protocol>, query: String): List<Protocol> {
        val words = query.lowercase().split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return list
        return list.filter { p ->
            val hay = (listOf(p.phrase, p.reply, p.link, categoryOf(p)) + p.sayings).joinToString(" ").lowercase()
            words.all { it in hay }
        }
    }

    /** Records that [id] just ran: it moves to the front, the list stays short. */
    fun ran(recent: List<Pair<String, Long>>, id: String, now: Long): List<Pair<String, Long>> =
        (listOf(id to now) + recent.filterNot { it.first == id }).take(MAX_RECENT)

    /** The recently run protocols that still exist, newest first. */
    fun recentOf(list: List<Protocol>, recent: List<Pair<String, Long>>): List<Protocol> {
        val byId = list.associateBy { it.id }
        return recent.mapNotNull { byId[it.first] }
    }

    /** A copy of [p] with a new id and a phrase no other protocol uses ("Zeus Cyclonix 2", "… 3"). */
    fun duplicate(p: Protocol, list: List<Protocol>): Protocol {
        val taken = list.map { it.phrase.trim().lowercase() }.toSet()
        val base = p.phrase.trim().replace(Regex("""\s+\d+$"""), "")
        var n = 2
        while ("$base $n".lowercase() in taken) n++
        // Sound-alikes belong to the original phrase, so the copy starts without them.
        return p.copy(id = java.util.UUID.randomUUID().toString(), phrase = "$base $n".take(60), sayings = emptyList())
    }

    /** "just now", "5 min ago", "3 h ago", "2 d ago". */
    fun ago(t: Long, now: Long): String {
        val m = ((now - t) / 60_000).coerceAtLeast(0)
        return when {
            m < 1 -> "just now"
            m < 60 -> "$m min ago"
            m < 60 * 24 -> "${m / 60} h ago"
            else -> "${m / (60 * 24)} d ago"
        }
    }
}
