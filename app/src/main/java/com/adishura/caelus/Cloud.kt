package com.adishura.caelus

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Cloud protocols: a protocols.json file in a GitHub repo, edited from anywhere (Octavia, the
 * GitHub website) and fetched by Aelina at start-up or on "update protocols". The last good copy is
 * kept on the device, so Aelina works the same with no internet.
 *
 * The file is a list of entries:
 * ```
 * [ { "say": "Engage Sunshine", "open": "https://…", "reply": "Engaging Sunshine" } ]
 * ```
 * Optional per entry: "name" (the simulation's full name: with no "reply", Aelina says
 * "Opening <name>, sir."), "category", "sayings" (other ways the phrase is heard), "pronounce".
 * "phrase" and "link" work as names for "say" and "open".
 */
object Cloud {
    const val DEFAULT_REPO = "https://raw.githubusercontent.com/Leonidas-Adi/Aelina/protocols/protocols.json"
    const val FILE = "protocols.json"
    /** More than this many entries are ignored. */
    const val MAX = 100
    private const val TIMEOUT_MS = 8000
    /** How often Aelina checks GitHub for new protocols while she runs. */
    const val EVERY_MS = 10 * 60 * 1000L
    /** Coming back to Aelina syncs again if the last sync is older than this. */
    const val STALE_MS = 2 * 60 * 1000L

    sealed interface Result {
        data class Ok(val protocols: List<Protocol>) : Result
        /** The repo or file isn't there (404). */
        data object NotFound : Result
        /** The file is there but isn't a valid list. */
        data object BadFile : Result
        /** No connection, timeout or server error. */
        data class Offline(val why: String) : Result
    }

    /** The raw file address for "owner/repo", a github.com link, or any full link. Null if blank. */
    fun url(repo: String): String? {
        val r = repo.trim().removeSuffix("/")
        if (r.isBlank()) return null
        if (r.startsWith("http")) {
            // A github.com repo page becomes its raw file; any other link is used as it is.
            val m = Regex("^https?://github\\.com/([^/]+)/([^/]+)/?$").find(r)
            return if (m != null) raw(m.groupValues[1], m.groupValues[2].removeSuffix(".git")) else r
        }
        val parts = r.split('/').filter { it.isNotBlank() }
        return if (parts.size == 2) raw(parts[0], parts[1]) else null
    }

    private fun raw(owner: String, name: String) = "https://raw.githubusercontent.com/$owner/$name/main/$FILE"

    /** Downloads and reads the file. Call off the main thread. */
    fun fetch(url: String): Result {
        val c = runCatching { URL(url).openConnection() as HttpURLConnection }.getOrElse { return Result.Offline("bad address") }
        return try {
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            c.setRequestProperty("Cache-Control", "no-cache")
            c.setRequestProperty("Accept", "application/json, text/plain")
            when (val code = c.responseCode) {
                200 -> parse(c.inputStream.bufferedReader().use { it.readText() })?.let { Result.Ok(it) } ?: Result.BadFile
                404 -> Result.NotFound
                else -> Result.Offline("server said $code")
            }
        } catch (e: Exception) {
            Result.Offline(if (e is java.net.SocketTimeoutException) "timed out" else "no connection")
        } finally {
            c.disconnect()
        }
    }

    /** Reads the file's text: a list of entries, or an object holding one under "protocols". Null if invalid. */
    fun parse(text: String): List<Protocol>? = runCatching {
        val t = text.trim().trimStart(Char(0xFEFF))
        val arr = if (t.startsWith("{")) JSONObject(t).getJSONArray("protocols") else JSONArray(t)
        val seen = HashSet<String>()
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val phrase = o.optString("say").ifBlank { o.optString("phrase") }.trim()
            val key = Matcher.clean(phrase)
            if (key.isBlank() || !seen.add(key)) return@mapNotNull null
            val s = o.optJSONArray("sayings") ?: JSONArray()
            Protocol(
                // Stable across syncs, so RECENT keeps working.
                id = "cloud:$key",
                phrase = phrase.take(60),
                // No reply but a name: "Opening Phyto Morphix, sir."
                reply = o.optString("reply").trim().ifBlank {
                    o.optString("name").trim().takeIf { it.isNotBlank() }?.let { "Opening $it, {you}." }.orEmpty()
                },
                link = o.optString("open").ifBlank { o.optString("link") }.trim(),
                sayings = (0 until s.length()).map { s.optString(it).trim() }.filter { it.isNotBlank() },
                pronounce = o.optString("pronounce").trim(),
                category = o.optString("category").trim(),
                hidden = o.optBoolean("hidden", false),
                cloud = true,
            )
        }.take(MAX)
    }.getOrNull()

    /**
     * The list Aelina uses: the local protocols, then the cloud ones. A cloud protocol with the same
     * phrase as a local one wins; the local one is kept on the device, just not used while it does.
     */
    fun merge(local: List<Protocol>, cloud: List<Protocol>): List<Protocol> {
        val keys = cloud.map { Matcher.clean(it.phrase) }.toSet()
        return local.filterNot { Matcher.clean(it.phrase) in keys } + cloud
    }
}
