package com.manzouma.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * What a tool is, before anything is installed.
 *
 * A name he gives is turned into facts: does the repository exist, who owns it, when it was
 * last touched, what licence it carries, how big it is. Those are the questions that decide
 * whether it may run on a machine that holds his tokens — and the answers are checked against
 * GitHub itself, not against a page that says so.
 */
object ToolProposal {

    /** Licences that may be installed without a question. */
    val ALLOWED = setOf("Apache-2.0", "MIT", "BSD-2-Clause", "BSD-3-Clause", "ISC", "MPL-2.0")

    /** Licences that are usable because we only run it, but he should decide. */
    val FLAGGED = setOf("GPL-2.0", "GPL-3.0", "AGPL-3.0", "LGPL-2.1", "LGPL-3.0")

    data class Found(
        val repo: String,
        val owner: String,
        val name: String,
        val description: String,
        val licence: String,
        val stars: Int,
        val pushedAt: String,
        val sizeKb: Int,
        val branch: String
    ) {
        /** May it be installed without a licence question? */
        val licenceOk: Boolean get() = licence in ALLOWED
        val licenceFlagged: Boolean get() = licence in FLAGGED
        val licenceUnknown: Boolean get() = licence.isBlank() || licence == "NOASSERTION"
    }

    /** «owner/repo» out of whatever he typed. */
    fun repoOf(text: String): String? {
        val cleaned = text.trim().removePrefix("https://").removePrefix("http://")
            .removePrefix("github.com/").removeSuffix(".git").trim('/')
        val parts = cleaned.split("/").filter { it.isNotBlank() }
        if (parts.size < 2) return null
        if (!Regex("""^[A-Za-z0-9._-]+$""").matches(parts[0])) return null
        if (!Regex("""^[A-Za-z0-9._-]+$""").matches(parts[1])) return null
        return parts[0] + "/" + parts[1]
    }

    /** GitHub's own answer about a repository. No key: the public endpoint is enough. */
    suspend fun lookUp(repo: String, baseUrl: String = "https://api.github.com"): Found? =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = URL(baseUrl.trimEnd('/') + "/repos/" + repo)
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "nora-app")
                }
                try {
                    if (connection.responseCode !in 200..299) return@runCatching null
                    val text = connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
                    val json = JSONObject(text)
                    Found(
                        repo = repo,
                        owner = json.optJSONObject("owner")?.optString("login").orEmpty(),
                        name = json.optString("name"),
                        description = json.optString("description"),
                        licence = json.optJSONObject("license")?.optString("spdx_id").orEmpty(),
                        stars = json.optInt("stargazers_count"),
                        pushedAt = json.optString("pushed_at").take(10),
                        sizeKb = json.optInt("size"),
                        branch = json.optString("default_branch").ifBlank { "main" }
                    )
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }

    /**
     * The proposal he reads: what it is, what it costs, and whether it may run at all.
     *
     * It never says "installed". It says what would be installed, from which commit, under
     * which licence, and what happens next.
     */
    fun describe(found: Found): BiText {
        val licence = when {
            found.licenceOk -> found.licence + " — مسموح"
            found.licenceFlagged -> found.licence + " — مسموح بس قرارك"
            found.licenceUnknown -> "ما في ترخيص واضح — ممنوع"
            else -> found.licence + " — ترخيص مش معروف، ممنوع"
        }
        val size = if (found.sizeKb >= 1024) (found.sizeKb / 1024).toString() + " ميجا" else found.sizeKb.toString() + " كيلو"
        return BiText(
            "لقيتها: " + found.repo + "\n" +
                "شو هي: " + found.description.ifBlank { "ما في وصف" } + "\n" +
                "الترخيص: " + licence + "\n" +
                "آخر تحديث: " + found.pushedAt + " · " + found.stars + " نجمة · " + size + "\n" +
                if (found.licenceOk) {
                    "بقدر أنزّلها وأجرّبها. قول «نزّلها» وبتبقى أداة عندي."
                } else {
                    "مش بتنزّل بلا كلمتك، ولو ترخيصها مش واضح ما بتنزّل أبداً."
                },
            "Found it: " + found.repo + "\n" +
                "What it is: " + found.description.ifBlank { "no description" } + "\n" +
                "Licence: " + licence + "\n" +
                "Last push: " + found.pushedAt + " · " + found.stars + " stars · " + size + "\n" +
                if (found.licenceOk) {
                    "I can fetch and test it. Say install and it becomes a tool of mine."
                } else {
                    "It does not install without your word, and an unclear licence never installs."
                }
        )
    }
}
