package com.manzouma.app.data

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Repositories on GitHub (plan items 24 and 46): the app makes the repository he asks for,
 * private or public as he says, and hands back its address. Nothing is pushed to it here and
 * no build is started: the repository is made, and what goes into it is a separate word from
 * him.
 *
 * The token comes from the vault. No token, no call, and that is said plainly.
 */
object GitHubRepos {

    @Volatile
    private var vault: VaultStore? = null

    @Volatile
    private var base = "https://api.github.com"

    fun attachVault(store: VaultStore) {
        vault = store
    }

    /** For a test: point the calls at a local server instead of GitHub. */
    fun useBase(url: String) {
        base = url.trimEnd('/')
    }

    /** What one call ended with: the address, or the reason there is none. */
    class Made(val ok: Boolean, val url: String, val said: BiText)

    suspend fun create(name: String, isPrivate: Boolean, description: String = ""): Made =
        withContext(Dispatchers.IO) {
            val clean = name.trim()
            if (clean.isBlank()) {
                return@withContext Made(
                    false, "",
                    BiText("محتاجة اسم للمستودع.", "I need a name for the repository.")
                )
            }
            val token = vault?.get("github")
            if (token.isNullOrBlank()) {
                return@withContext Made(
                    false, "",
                    BiText(
                        "بدي توكن جيت هاب عشان أعمل المستودع. خزّنه بالخزنة باسم «github» وقول لي تاني.",
                        "I need a GitHub token to make the repository. Store it in the vault as \"github\" " +
                            "and tell me again."
                    )
                )
            }
            val body = payload(clean, isPrivate, description)
            val call = runCatching { post(token, body) }.getOrNull()
                ?: return@withContext Made(
                    false, "",
                    BiText("ما قدرت أوصل لجيت هاب.", "I could not reach GitHub.")
                )
            when (call.first) {
                201 -> {
                    val url = runCatching { JSONObject(call.second).optString("html_url") }.getOrDefault("")
                    Made(
                        true, url,
                        BiText(
                            "عملت المستودع " + clean + (if (isPrivate) " (خاص)" else " (عام)") +
                                (if (url.isBlank()) "." else ": " + url) +
                                ". مفيش حاجة اترفعت فيه لسه.",
                            "The repository " + clean + (if (isPrivate) " (private)" else " (public)") +
                                " is made" + (if (url.isBlank()) "." else ": " + url) +
                                ". Nothing has been pushed to it yet."
                        )
                    )
                }
                401, 403 -> Made(
                    false, "",
                    BiText(
                        "جيت هاب رفض التوكن (" + call.first + "). يمكن ما عنده صلاحية إنشاء مستودعات.",
                        "GitHub refused the token (" + call.first + "). It may not be allowed to create " +
                            "repositories."
                    )
                )
                422 -> Made(
                    false, "",
                    BiText(
                        "جيت هاب قال إن الاسم «" + clean + "» مش متاح أو مستخدم عندك.",
                        "GitHub says the name \"" + clean + "\" is not available or already yours."
                    )
                )
                else -> Made(
                    false, "",
                    BiText(
                        "جيت هاب رجّع " + call.first + ": " + call.second.take(200),
                        "GitHub answered " + call.first + ": " + call.second.take(200)
                    )
                )
            }
        }

    /**
     * Removing a repository (plan item 23): he says which one goes, and it goes. The name is
     * checked and the answer is his words either way — removed, not found, or refused.
     */
    suspend fun remove(fullName: String): BiText = withContext(Dispatchers.IO) {
        val clean = fullName.trim().removePrefix("https://github.com/").trimEnd('/')
        if (clean.count { it == '/' } != 1) {
            return@withContext BiText(
                "لازم اسم المستودع بالشكل owner/name.",
                "I need the repository as owner/name."
            )
        }
        val token = vault?.get("github")
        if (token.isNullOrBlank()) {
            return@withContext BiText(
                "بدي توكن جيت هاب عشان أمسح المستودع. خزّنه بالخزنة باسم «github» وقول لي تاني.",
                "I need a GitHub token to remove the repository. Store it in the vault as \"github\" and " +
                    "tell me again."
            )
        }
        val code = runCatching { delete(token, clean) }.getOrNull()
            ?: return@withContext BiText("ما قدرت أوصل لجيت هاب.", "I could not reach GitHub.")
        when (code) {
            204 -> BiText("المستودع " + clean + " اتمسح.", "The repository " + clean + " is removed.")
            404 -> BiText(
                "ما لقيت مستودع بالاسم " + clean + "، فما مسحت شي.",
                "I found no repository called " + clean + ", so nothing was removed."
            )
            403 -> BiText(
                "جيت هاب رفض المسح (403). يمكن التوكن ما عنده صلاحية الحذف.",
                "GitHub refused the delete (403). The token may not be allowed to delete."
            )
            else -> BiText(
                "جيت هاب رجّع " + code + "، فما اتمسحش حاجة.",
                "GitHub answered " + code + ", so nothing was removed."
            )
        }
    }

    private fun delete(token: String, fullName: String): Int {
        val connection = (URL(base + "/repos/" + fullName).openConnection() as HttpURLConnection).apply {
            requestMethod = "DELETE"
            setRequestProperty("Authorization", "Bearer " + token)
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "nora-app")
            connectTimeout = 20_000
            readTimeout = 30_000
        }
        return try {
            connection.responseCode
        } finally {
            connection.disconnect()
        }
    }

    /**
     * Putting one file into a repository (plan item 46): the file goes up on its own, and the
     * answer is his words — written, or the reason it was not. Nothing else is touched.
     */
    suspend fun pushFile(
        repo: String,
        path: String,
        content: String,
        message: String = "nora: a file"
    ): BiText = withContext(Dispatchers.IO) {
        val clean = repo.trim().removePrefix("https://github.com/").trimEnd('/')
        val target = path.trim().trimStart('/')
        if (clean.count { it == '/' } != 1 || target.isBlank()) {
            return@withContext BiText(
                "لازم اسم المستودع بالشكل owner/name ومسار ملف.",
                "I need the repository as owner/name and a file path."
            )
        }
        val token = vault?.get("github")
        if (token.isNullOrBlank()) {
            return@withContext BiText(
                "بدي توكن جيت هاب عشان أرفع الملف. خزّنه بالخزنة باسم «github» وقول لي تاني.",
                "I need a GitHub token to put the file up. Store it in the vault as \"github\" and tell me again."
            )
        }
        val body = JSONObject().apply {
            put("message", message.take(200))
            put(
                "content",
                android.util.Base64.encodeToString(
                    content.toByteArray(Charsets.UTF_8),
                    android.util.Base64.NO_WRAP
                )
            )
        }.toString()
        val call = runCatching { put(token, clean + "/contents/" + target, body) }.getOrNull()
            ?: return@withContext BiText("ما قدرت أوصل لجيت هاب.", "I could not reach GitHub.")
        when (call.first) {
            200, 201 -> BiText(
                "الملف " + target + " اترفع على " + clean + ".",
                "The file " + target + " is up on " + clean + "."
            )
            403, 401 -> BiText(
                "جيت هاب رفض الرفع (" + call.first + "). يمكن التوكن ما عنده صلاحية كتابة.",
                "GitHub refused the push (" + call.first + "). The token may have no write access."
            )
            else -> BiText(
                "جيت هاب رجّع " + call.first + ": " + call.second.take(200),
                "GitHub answered " + call.first + ": " + call.second.take(200)
            )
        }
    }

    private fun put(token: String, path: String, body: String): Pair<Int, String> {
        val connection = (URL(base + "/repos/" + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            setRequestProperty("Authorization", "Bearer " + token)
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", "nora-app")
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
        }
        return try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            code to stream?.bufferedReader()?.readText().orEmpty()
        } finally {
            connection.disconnect()
        }
    }

    /** The body GitHub wants, on its own so a test can read it without a network. */
    fun payload(name: String, isPrivate: Boolean, description: String): String =
        JSONObject().apply {
            put("name", name)
            put("private", isPrivate)
            if (description.isNotBlank()) put("description", description.take(200))
            put("auto_init", true)
        }.toString()

    private fun post(token: String, body: String): Pair<Int, String> {
        val connection = (URL(base + "/user/repos").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            setRequestProperty("Authorization", "Bearer " + token)
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "nora-app")
            setRequestProperty("Content-Type", "application/json")
            connectTimeout = 20_000
            readTimeout = 30_000
            doOutput = true
        }
        return try {
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.readText().orEmpty()
            code to text
        } finally {
            connection.disconnect()
        }
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "github_repo_new", "اعمل مستودع",
            "بيعمل مستودع على جيت هاب خاص أو عام زي ما تقول، ويرجّع رابطه — من غير ما يرفع فيه حاجة",
            ToolKind.PHONE, "github_repo_new",
            listOf(
                ToolInput("name", "text"),
                ToolInput("private", "text", required = false),
                ToolInput("description", "text", required = false)
            ),
            returns = "text"
        ),
        ToolSpec(
            "github_push", "ارفع ملف",
            "بيرفع ملف واحد على مستودع عندك، وبيقوا لو التوكن ممنوع من الكتابة",
            ToolKind.PHONE, "github_push",
            listOf(
                ToolInput("repo", "text"),
                ToolInput("path", "text"),
                ToolInput("content", "text"),
                ToolInput("message", "text", required = false)
            ),
            returns = "text"
        ),
        ToolSpec(
            "github_repo_remove", "امسح مستودع",
            "بيمسح مستودع من جيت هاب بكلمتك، وبيقوا لو الاسم مش موجود أو التوكن ممنوع من الحذف",
            ToolKind.PHONE, "github_repo_remove",
            listOf(ToolInput("repo", "text")),
            returns = "text", needs = ToolNeeds.HIS_WORD
        )
    )

    suspend fun run(target: String, values: Map<String, String>): BiText = when (target) {
        "github_repo_remove" -> remove(values["repo"].orEmpty())
        "github_push" -> pushFile(
            values["repo"].orEmpty(),
            values["path"].orEmpty(),
            values["content"].orEmpty(),
            values["message"].orEmpty().ifBlank { "nora: a file" }
        )
        "github_repo_new" -> {
            val isPrivate = values["private"]?.trim()?.lowercase() in setOf("1", "true", "نعم", "خاص", "private")
            create(values["name"].orEmpty(), isPrivate, values["description"].orEmpty()).said
        }
        else -> BiText("ما عندي أداة جيت هاب بهذا الاسم.", "I have no GitHub tool by that name.")
    }
}
