package com.adishura.caelus

import com.adishura.design.*
/**
 * Finds which protocol was asked for in what the speech model heard.
 *
 * Made-up names (Cyclonix, Regnatrix…) aren't real English words, so the model hears them as
 * sound-alike words ("cyclone nix"). We compare by sound, not spelling, word by word, and pick
 * the closest protocol. If two protocols are almost equally close, we ask again instead of guessing.
 */
object Matcher {
    /** Words that start a command; ignored when matching. */
    val VERBS = listOf("initiate", "open", "launch", "start", "run", "show", "load", "begin")

    /**
     * "Aelina" isn't in the speech dictionary; these are how the model hears it.
     * Saying "Aelina, initiate …" works: the name is skipped like a verb.
     */
    val WAKE = listOf("aelina", "elena", "alien", "ariana", "irina", "hey", "okay")
    private val SKIP = (VERBS + WAKE).toSet()

    /** Saying one of these asks the knowledge core: Aelina then listens for any question. */
    val QUESTION = listOf("question", "i have a question", "query", "ask")

    /** True when [heard] is just a question trigger, e.g. "Aelina, question". */
    fun isQuestion(heard: String): Boolean {
        val words = clean(heard).split(' ').filter { it.isNotBlank() && it !in SKIP && it != "unk" }
        return words.isNotEmpty() && words.joinToString(" ") in QUESTION
    }

    /** Saying one of these fetches the cloud protocols again from GitHub. */
    val SYNC = listOf("sync protocols", "update protocols", "refresh protocols")

    /** True when [heard] is just a sync command, e.g. "Aelina, update protocols". */
    fun isSync(heard: String): Boolean {
        val words = clean(heard).split(' ').filter { it.isNotBlank() && it !in SKIP && it != "unk" }
        return words.isNotEmpty() && words.joinToString(" ") in SYNC
    }

    /** How the speech model hears "Aelina" (tested with synthesised voices): mostly "elena". */
    val NAME_HEARD = listOf("elena", "alien", "ariana", "irina")

    const val MIN_SCORE = 0.55
    const val MIN_MARGIN = 0.10

    sealed interface Result {
        data class Match(val protocol: Protocol, val score: Double) : Result
        data class Unsure(val first: Protocol, val second: Protocol) : Result
        data object Nothing : Result
    }

    fun match(heard: String, protocols: List<Protocol>): Result {
        val words = clean(heard).split(' ').filter { it.isNotBlank() && it !in SKIP }
        if (words.isEmpty() || protocols.isEmpty()) return Result.Nothing
        val text = words.joinToString(" ")
        val ranked = protocols
            .map { c -> c to c.allPhrases().maxOf { score(text, it) } }
            .sortedByDescending { it.second }
        val (best, bestScore) = ranked[0]
        if (bestScore < MIN_SCORE) return Result.Nothing
        val second = ranked.getOrNull(1)
        if (second != null && bestScore - second.second < MIN_MARGIN) return Result.Unsure(best, second.first)
        return Result.Match(best, bestScore)
    }

    /** How alike two phrases sound, 0 to 1. Pure, so it is unit-tested. */
    fun score(heard: String, phrase: String): Double {
        val h = clean(heard).split(' ').filter { it.isNotBlank() }
        val p = clean(phrase).split(' ').filter { it.isNotBlank() }
        if (h.isEmpty() || p.isEmpty()) return 0.0
        // How well each heard word fits the phrase, and how much of the phrase was heard.
        val fit = h.sumOf { w -> p.maxOf { similar(w, it) } } / h.size
        val cover = p.sumOf { w -> h.maxOf { similar(w, it) } } / p.size
        val whole = similar(h.joinToString(""), p.joinToString(""))
        return maxOf(0.6 * fit + 0.4 * cover, whole)
    }

    fun similar(a: String, b: String): Double {
        val x = soundKey(a)
        val y = soundKey(b)
        if (x.isEmpty() || y.isEmpty()) return 0.0
        return 1.0 - distance(x, y).toDouble() / maxOf(x.length, y.length)
    }

    /** Spells a word the way it sounds, so "phyto" and "fighto", "cyclonix" and "cyclone nix" line up. */
    fun soundKey(word: String): String {
        var s = clean(word).replace(" ", "")
        for ((from, to) in RULES) s = s.replace(from, to)
        return s.replace(Regex("(.)\\1+"), "$1")
    }

    fun clean(s: String): String =
        s.lowercase().replace(Regex("[^a-z ]"), " ").replace(Regex("\\s+"), " ").trim()

    private val RULES = listOf(
        "ph" to "f", "ck" to "k", "x" to "ks", "qu" to "kw", "q" to "k",
        "ce" to "se", "ci" to "si", "cy" to "si", "c" to "k", "z" to "s", "y" to "i",
        "ee" to "i", "ea" to "i", "oo" to "u", "th" to "t", "gh" to "g", "wh" to "w",
    )

    private fun distance(a: String, b: String): Int {
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            prev = cur
        }
        return prev[b.length]
    }

    /** Saying one of these in conversation mode ends it. */
    val END = listOf(
        "stop", "goodbye", "good bye", "bye", "bye bye", "that is all", "that s all", "thats all",
        "end conversation", "stop conversation", "stop listening", "thank you that s all",
    )

    /** In conversation mode a protocol must sound this close, so ordinary questions aren't taken for one. */
    const val CONVERSE_MIN = 0.75

    /** What to do with one thing heard in conversation mode. */
    sealed interface Turn {
        data object End : Turn
        data object Noise : Turn
        data class Run(val protocol: Protocol) : Turn
        data object Ask : Turn
    }

    /**
     * Conversation mode hears any words. A clear protocol runs it; "goodbye" or "stop" ends the
     * conversation; stray single words are ignored; anything else is a question for the knowledge core.
     */
    fun conversationTurn(heard: String, protocols: List<Protocol>): Turn {
        val words = clean(heard).split(' ').filter { it.isNotBlank() && it != "unk" }
        if (words.isEmpty()) return Turn.Noise
        val core = words.filter { it !in WAKE }.joinToString(" ")
        if (core in END) return Turn.End
        val r = match(heard, protocols)
        if (r is Result.Match && r.score >= CONVERSE_MIN) {
            val said = words.count { it !in SKIP }
            val shortest = r.protocol.allPhrases().minOf { clean(it).split(' ').count { w -> w.isNotBlank() } }
            if (said <= shortest + 1) return Turn.Run(r.protocol)
        }
        if (words.size < 2) return Turn.Noise
        return Turn.Ask
    }

    /** Everything the recognizer may hear: each phrase on its own and after each verb. */
    fun grammar(protocols: List<Protocol>): List<String> {
        val phrases = (protocols.flatMap { it.allPhrases() } + QUESTION + SYNC).map(::clean).filter { it.isNotBlank() }.distinct()
        val withVerb = VERBS.flatMap { v -> phrases.map { "$v $it" } }
        val withName = NAME_HEARD.flatMap { n -> (phrases + withVerb).map { "$n $it" } }
        return phrases + withVerb + withName + "[unk]"
    }
}
