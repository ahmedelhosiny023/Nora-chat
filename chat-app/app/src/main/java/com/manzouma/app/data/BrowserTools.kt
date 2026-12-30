package com.manzouma.app.data

import android.content.Context
import com.manzouma.app.net.NoraApi
import org.json.JSONObject

/**
 * The browser, described as tools she can call.
 *
 * These are the app's own tools, not the worker's: the page loads on the phone, the table is
 * read off the phone's own WebView, and the tap happens there. That is the difference that
 * matters to him — a site that needs his session keeps it on his phone, in a profile that
 * survives a restart, instead of being driven by a browser somewhere else.
 *
 * Every one of these returns words, including when it fails: "ما فتحتش الصفحة" with the
 * address, "الهدف اتغيّر" instead of a blind tap. Nothing here ends in silence.
 */
object BrowserTools {

    @Volatile
    private var appContext: Context? = null

    /** True while he is looking at the browser. Off by default: it works in the background. */
    val visible = androidx.compose.runtime.mutableStateOf(false)

    fun show() { visible.value = true }

    fun hide() { visible.value = false }

    /** Called once from the activity, so a tool call has a context without threading one in. */
    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    private fun browser(): InAppBrowser {
        val context = appContext ?: error("browser tools used before the app attached a context")
        return InAppBrowser.of(context)
    }

    /** The tools, in the same shape as every other tool on the phone. */
    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "browser_open", "افتح موقع في متصفح التطبيق",
            "بيفتح أي موقع في متصفح جوه التطبيق، بجلسة محفوظة تفضل بعد إعادة التشغيل",
            ToolKind.SCREEN, "browser_open",
            listOf(ToolInput("url", "text"), ToolInput("show", "text", false)), returns = "text"
        ),
        ToolSpec(
            "browser_read", "اقرا الصفحة",
            "بيقرا اللي على الصفحة دلوقتي: جدول عناصر مرقّم بالأسماء والأماكن، والباسورد متقنّع",
            ToolKind.SCREEN, "browser_read", emptyList(), returns = "text"
        ),
        ToolSpec(
            "browser_tap", "دوس على عنصر",
            "بيدوس على عنصر برقمه، بعد ما يتأكد إنه لسه موجود ومش متغيّر، ومابيدوسش على فعل مايرجعش من غير موافقة",
            ToolKind.SCREEN, "browser_tap",
            listOf(ToolInput("n", "number"), ToolInput("approved", "text", false)), returns = "text"
        ),
        ToolSpec(
            "browser_type", "اكتب في خانة",
            "بيكتب نص في خانة برقمها. خانة الباسورد بتاخد قيمتها من الخزنة بس",
            ToolKind.SCREEN, "browser_type",
            listOf(ToolInput("n", "number"), ToolInput("text", "text")), returns = "text"
        ),
        ToolSpec(
            "browser_scroll", "نزّل الصفحة",
            "بينزل أو بيطلع شاشة في الصفحة",
            ToolKind.SCREEN, "browser_scroll",
            listOf(ToolInput("dir", "text", false)), returns = "text"
        ),
        ToolSpec(
            "browser_back", "رجوع في المتصفح",
            "بيرجع صفحة ورا في تاريخ المتصفح",
            ToolKind.SCREEN, "browser_back", emptyList(), returns = "text"
        ),
        ToolSpec(
            "browser_screenshot", "صورة من الصفحة",
            "بياخد صورة من اللي ظاهر على الصفحة ويحفظها",
            ToolKind.SCREEN, "browser_screenshot", emptyList(), returns = "image"
        ),
        ToolSpec(
            "browser_login", "دخول من الخزنة",
            "بيملا خانة الدخول من الخزنة: اسم المستخدم والباسورد، من غير ما الباسورد يتكتب في أي سجل",
            ToolKind.SCREEN, "browser_login",
            listOf(ToolInput("user", "text"), ToolInput("password", "text")), returns = "text",
            needs = ToolNeeds.HIS_WORD
        ),
        ToolSpec(
            "browser_session_save", "احفظ جلستي في السحابة",
            "بعد ما تسجّل دخولك بإيدك، بترفع الكوكيز اللي على التلفون للسيرفر عشان الشغل " +
                "يكمل هناك حتى لو التلفون مقفول — وبتقول لك اتحفظ كام كوكي",
            ToolKind.SCREEN, "browser_session_save",
            listOf(ToolInput("url", "text", required = false)), returns = "text"
        )
    )

    /** Runs one browser tool. Always answers with words, never with a silent success. */
    suspend fun run(target: String, values: Map<String, String>): BiText {
        val browser = browser()
        return when (target) {
            "browser_open" -> {
                val url = values["url"].orEmpty()
                if (url.isBlank()) BiText("عايز عنوان الموقع.", "I need the address.")
                else {
                    if (values["show"]?.equals("yes", ignoreCase = true) == true) show()
                    BiText(browser.open(url), browser.where())
                }
            }
            "browser_session_save" -> {
                val address = values["url"].orEmpty().ifBlank { browser.where() }
                saveSession(address)
            }
            "browser_read" -> {
                // The cloud first: a plain read of a page happens on the worker's browserless key,
                // so it works with the phone asleep. Anything the cloud cannot do (a page it
                // cannot reach, a missing key) falls through to the app's own browser below.
                val address = values["url"].orEmpty().ifBlank { browser.where() }
                cloudText(address)?.let { text ->
                    return BiText(text, text)
                }
                val result = browser.read()
                val table = result.table
                if (table == null) {
                    val why = result.error ?: "ما قدرتش أقرا الصفحة."
                    BiText(why, why)
                } else if (table.elements.isEmpty()) {
                    BiText(
                        "الصفحة فيها " + table.elements.size + " عنصر ظاهر. " + table.url,
                        "The page has " + table.elements.size + " visible controls. " + table.url
                    )
                } else {
                    BiText(table.lines(), table.lines())
                }
            }
            "browser_tap" -> {
                val n = values["n"]?.toIntOrNull() ?: 0
                if (n <= 0) BiText("محتاج رقم العنصر.", "I need the element number.")
                else {
                    val approved = values["approved"]?.equals("yes", ignoreCase = true) == true
                    val line = browser.tap(n, approved)
                    BiText(line, line)
                }
            }
            "browser_type" -> {
                val n = values["n"]?.toIntOrNull() ?: 0
                val text = values["text"].orEmpty()
                if (n <= 0 || text.isBlank()) BiText("محتاج رقم الخانة والنص.", "I need the field number and the text.")
                else {
                    val line = browser.type(n, text)
                    BiText(line, line)
                }
            }
            "browser_scroll" -> {
                val down = !values["dir"].equals("up", ignoreCase = true)
                val line = browser.scroll(down)
                BiText(line, line)
            }
            "browser_back" -> {
                val line = browser.back()
                BiText(line, line)
            }
            "browser_screenshot" -> {
                val file = browser.screenshot()
                if (file == null) BiText("ما قدرتش آخد صورة من الصفحة.", "I could not take a picture of the page.")
                else BiText("صورة الصفحة اتحفظت: " + file.absolutePath, "Page picture saved: " + file.absolutePath)
            }
            "browser_login" -> {
                val user = values["user"].orEmpty()
                val password = values["password"].orEmpty()
                if (user.isBlank() || password.isBlank()) {
                    BiText("محتاج اسم المستخدم والباسورد من الخزنة.", "I need the user name and the password from the vault.")
                } else {
                    val line = browser.fillLoginFromVault(user, password)
                    BiText(line, line)
                }
            }
            else -> BiText("أداة المتصفح «" + target + "» مش معروفة.", "Unknown browser tool \"" + target + "\".")
        }
    }
    /**
     * A page read on the worker instead of on the phone. Null means "not from the cloud": no key
     * on the worker, an address that is not https, or a job that came back waiting for the app.
     */
    private suspend fun cloudText(url: String): String? {
        if (!url.startsWith("https://")) return null
        // The worker's own act route: it loads the saved session for this host, opens the page,
        // and hands back the text. A plain read is an act with no actions.
        val answer = runCatching {
            NoraApi.post(
                "/browser/act",
                JSONObject().apply {
                    put("url", url)
                    put("actions", org.json.JSONArray())
                    put("save_cookies", true)
                }
            )
        }.getOrNull() ?: return null
        if (!answer.optBoolean("ok", false)) return null
        val text = answer.optString("text")
        if (text.isBlank()) return null
        // He should know when a platform page was read signed out: it is the difference between
        // his own page and a login wall that looks like a page.
        val host = answer.optString("host")
        val cookieSource = answer.optString("cookie_source")
        val signedOut = cookieSource == "none" || cookieSource.isBlank()
        val note = if (signedOut && (host.contains("facebook") || host.contains("instagram") ||
                host.contains("tiktok") || host.contains("youtube"))
        ) {
            "\n\n(الصفحة دي من " + host + " ومقروءة من غير تسجيل دخول: اللي فوق هو اللي أي حد يشوفه.)"
        } else ""
        return text + note
    }

    /**
     * His sign-in, carried to the cloud. The cookies the phone's browser holds for a host are
     * sent to the worker's session store, so the reads and posts that happen with his phone off
     * are his own session and not a login wall. The cookies never go anywhere but his worker.
     */
    private suspend fun saveSession(url: String): BiText {
        if (!url.startsWith("https://")) {
            return BiText(
                "لازم صفحة https عشان أحفظ جلستها. افتح الموقع الأول.",
                "I need an https page to save its session. Open the site first."
            )
        }
        val host = runCatching { java.net.URI(url).host.lowercase() }.getOrNull().orEmpty()
        if (host.isBlank()) {
            return BiText("ما قدرت أقرا عنوان الموقع من الرابط ده.", "I could not read the site's address from that link.")
        }
        val jar = runCatching {
            android.webkit.CookieManager.getInstance().getCookie(url).orEmpty()
        }.getOrElse { "" }
        if (jar.isBlank()) {
            return BiText(
                "ما فيش كوكيز محفوظة لـ" + host + " على التلفون. سجّل دخولك في المتصفح الأول وبعدها قول لي.",
                "There are no saved cookies for " + host + " on the phone. Sign in in the browser first, then tell me."
            )
        }
        val cookies = jar.split(";").mapNotNull { pair ->
            val clean = pair.trim()
            if (clean.isBlank()) return@mapNotNull null
            val at = clean.indexOf('=')
            if (at <= 0) return@mapNotNull null
            JSONObject().apply {
                put("name", clean.substring(0, at).trim())
                put("value", clean.substring(at + 1).trim())
                put("path", "/")
                put("secure", true)
            }
        }
        if (cookies.isEmpty()) {
            return BiText("الكوكيز اللي على التلفون مش مقروءة.", "The cookies on the phone could not be read.")
        }
        val body = JSONObject().apply {
            put("host", host)
            put("cookies", org.json.JSONArray().also { array -> cookies.forEach { array.put(it) } })
        }
        val answer = runCatching { NoraApi.post("/browser/cookies", body) }.getOrNull()
            ?: return BiText(
                "ما وصلتش للسيرفر عشان أحفظ الجلسة. جرّب تاني.",
                "I could not reach the server to save the session. Try again."
            )
        return if (answer.optBoolean("ok", false)) {
            BiText(
                "حفظت جلستك لـ" + host + " في السحابة (" + answer.optInt("cookies", cookies.size) +
                    " كوكي). من هنا الشغل بيكمل حتى لو التلفون مقفول.",
                "I saved your " + host + " session in the cloud (" + answer.optInt("cookies", cookies.size) +
                    " cookies). From here the work carries on even with your phone off."
            )
        } else {
            BiText(
                "السيرفر ما حفظش الجلسة: " + answer.optString("error").ifBlank { "سبب غير معروف" },
                "The server did not save the session: " + answer.optString("error").ifBlank { "unknown reason" }
            )
        }
    }

}
