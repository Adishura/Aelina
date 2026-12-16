package com.adishura.caelus

import com.adishura.design.*
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Something the operator asked Aelina to remember, by ending a line with "dot". */
data class MemoryItem(val id: String = UUID.randomUUID().toString(), val text: String, val time: Long)

/** One question to the knowledge core and its answer, kept as a log the operator can review. */
data class Exchange(val id: String = UUID.randomUUID().toString(), val question: String, val answer: String, val time: Long)

/** Saves memories and the conversation log on the panel, separate from protocols and settings. */
class MemoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("aelina_memory", Context.MODE_PRIVATE)

    var memories: List<MemoryItem>
        get() = read("memories") { MemoryItem(it.getString("id"), it.getString("text"), it.getLong("t")) }
        set(v) = write("memories", v.take(Memory.MAX)) { JSONObject().put("id", it.id).put("text", it.text).put("t", it.time) }

    var conversations: List<Exchange>
        get() = read("conversations") { Exchange(it.getString("id"), it.getString("q"), it.getString("a"), it.getLong("t")) }
        set(v) = write("conversations", v.take(Memory.MAX_LOG)) { JSONObject().put("id", it.id).put("q", it.question).put("a", it.answer).put("t", it.time) }

    private fun <T> read(key: String, f: (JSONObject) -> T): List<T> =
        prefs.getString(key, null)?.let { raw ->
            runCatching { JSONArray(raw).let { a -> (0 until a.length()).map { f(a.getJSONObject(it)) } } }.getOrNull()
        }.orEmpty()

    // commit(), not apply(): a memory is on disk before the app can be closed.
    @android.annotation.SuppressLint("ApplySharedPref")
    private fun <T> write(key: String, list: List<T>, f: (T) -> JSONObject) {
        val a = JSONArray()
        list.forEach { a.put(f(it)) }
        prefs.edit().putString(key, a.toString()).commit()
    }
}

/** Saying, finding and wording memories. Pure, so it is unit-tested. */
object Memory {
    /** Most memories kept; the oldest go first. */
    const val MAX = 300
    /** Most question-and-answer pairs kept in the conversation log. */
    const val MAX_LOG = 100

    sealed interface Command {
        /** "insects have six legs dot": remember the words before "dot". */
        data class Remember(val text: String) : Command
        /** "forget that": remove the last memory. */
        data object ForgetLast : Command
    }

    // Speech recognisers sometimes hear "dot" as these. "Full stop" works too.
    private val TRIGGER = Regex("""[\s,.]*\b(dot|dott|dut|full stop)[\s.!?]*$""", RegexOption.IGNORE_CASE)
    private val FORGET = Regex("""^\s*(aelina[\s,]+)?forget (that|it|the last (one|thing|memory))[\s.!?]*$""", RegexOption.IGNORE_CASE)

    fun command(heard: String): Command? {
        if (FORGET.matches(heard)) return Command.ForgetLast
        if (!TRIGGER.containsMatchIn(heard)) return null
        val text = heard.replace(TRIGGER, "").trim().trimEnd(',', '.').trim()
        return if (text.split(' ').count { it.isNotBlank() } >= 2) Command.Remember(tidy(text)) else null
    }

    /** First letter capital, ends with a full stop. */
    fun tidy(t: String) = t.replaceFirstChar { it.uppercase() }.let { if (it.last() in ".!?") it else "$it." }

    /** A new memory goes first; the same words again replace the older copy. */
    fun add(list: List<MemoryItem>, item: MemoryItem): List<MemoryItem> =
        (listOf(item) + list.filterNot { it.text.equals(item.text, ignoreCase = true) }).take(MAX)

    // A few everyday words mapped to the word a memory is likely to use.
    private val SAME = mapOf(
        "bug" to "insect", "bugs" to "insect", "insects" to "insect", "leaves" to "leaf", "children" to "child",
        "kids" to "student", "pupils" to "student", "students" to "student", "class" to "student",
    )
    private val STOP = setOf(
        "the", "and", "you", "your", "for", "with", "what", "who", "how", "why", "when", "where", "which", "this", "that",
        "are", "was", "were", "is", "does", "did", "can", "could", "would", "should", "about", "tell", "me", "please",
        "have", "has", "from", "into", "its", "our", "their", "there", "then", "than", "also", "just", "some", "remember",
        "yesterday", "today", "earlier", "said", "told", "talked", "discussed", "aelina", "they", "them", "these", "those",
    )

    /** Content words, lightly reduced to a common form ("insects" → "insect", "feeding" → "feed"). */
    fun words(s: String): Set<String> = s.lowercase().split(Regex("[^a-z0-9]+"))
        .filter { it.length >= 3 && it !in STOP }
        .map { w ->
            SAME[w] ?: when {
                w.endsWith("ies") && w.length > 4 -> w.dropLast(3) + "y"
                w.endsWith("ing") && w.length > 5 -> w.dropLast(3)
                w.endsWith("es") && w.length > 4 && w[w.length - 3] in "sxz" -> w.dropLast(2)
                w.endsWith("s") && !w.endsWith("ss") && w.length > 3 -> w.dropLast(1)
                else -> w
            }
        }.toSet()

    /**
     * The memories that matter for [question], best first. A question that asks what Aelina
     * remembers gets the newest ones even without shared words.
     */
    fun relevant(question: String, list: List<MemoryItem>, max: Int = 4): List<MemoryItem> {
        if (list.isEmpty()) return emptyList()
        val q = words(question)
        val scored = list.map { m -> m to (q intersect words(m.text)).size }.filter { it.second > 0 }
        if (scored.isEmpty() && Regex("""\bremember\b""", RegexOption.IGNORE_CASE).containsMatchIn(question)) return list.take(max)
        return scored.sortedWith(compareByDescending<Pair<MemoryItem, Int>> { it.second }.thenByDescending { it.first.time }).take(max).map { it.first }
    }

    /** How a memory is given to the knowledge core. */
    fun fact(m: MemoryItem): String = "On ${day(m.time)} the operator asked you to remember: \"${m.text}\""

    fun day(t: Long): String = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date(t))
}
