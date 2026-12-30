package com.manzouma.app.data

import android.content.Context

/**
 * The vault, used from the chat.
 *
 * What is saved is listed by name and kind and nothing else: a secret is never written into the
 * thread, and it is never shown. It is opened on the phone with the key in the Android keystore
 * — the worker holds ciphertext it cannot read — and then typed into the site's own login field
 * inside the app's browser, which is where a password is supposed to go.
 *
 * If the site wants a check the app cannot pass, the answer names that step and stops there.
 */
object VaultTools {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "vault_list", "اللي في الخزنة",
            "بيسرد المحفوظ في الخزنة بالاسم والنوع والتاريخ، من غير ما يبان أي سر",
            ToolKind.PHONE, "vault_list", emptyList(), returns = "text"
        ),
        ToolSpec(
            "vault_add", "أضف للخزنة",
            "بيطلع صفحة آمنة تكتب فيها السر مرة واحدة، وبعدها يتخزن مشفّر ومحدش يشوفه تاني",
            ToolKind.PHONE, "vault_add",
            listOf(ToolInput("label", "text")), returns = "text"
        ),
        ToolSpec(
            "vault_remove", "شيل من الخزنة",
            "بيشيل سر محفوظ بالاسم. سجل الاستخدام بيفضل زي ما هو",
            ToolKind.PHONE, "vault_remove",
            listOf(ToolInput("label", "text")), returns = "text"
        ),
        ToolSpec(
            "vault_fill", "املأ السر في الموقع",
            "بيفتح الموقع في متصفح التطبيق ويكتب اليوزر والباسورد المحفوظ في خانة الدخول",
            ToolKind.PHONE, "vault_fill",
            listOf(ToolInput("label", "text"), ToolInput("site", "text"),
                ToolInput("user", "text", false)), returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText = kotlinx.coroutines.runBlocking {
        when (target) {
            "vault_list" -> list()
            "vault_add" -> add(values["label"].orEmpty())
            "vault_remove" -> remove(values["label"].orEmpty())
            "vault_fill" -> fill(
                values["label"].orEmpty(),
                values["site"].orEmpty(),
                values["user"].orEmpty()
            )
            else -> BiText("أداة خزنة مش معروفة: $target", "Unknown vault tool: $target")
        }
    }

    private suspend fun list(): BiText {
        val secrets = VaultClient.secrets()
        val uses = VaultClient.audit()
        val readable = VaultClient.readableOnWorker()
        if (secrets.isEmpty()) {
            return BiText(
                "الخزنة فاضية. أقدر أعملك صفحة آمنة تكتب فيها السر مرة واحدة: قول «ضيف في الخزنة <الاسم>».",
                "The vault is empty. I can make you a secure page to type a secret once: say \"add to the vault <name>\"."
            )
        }
        val lines = ArrayList<String>()
        lines.add("اللي في الخزنة (" + secrets.size + ") — بالاسم والنوع بس، من غير أي سر:")
        val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        for (item in secrets) {
            val at = item.optLong("updated")
            lines.add("- " + item.optString("label").ifBlank { "بدون اسم" } + " — " +
                item.optString("kind").ifBlank { "login" } +
                (if (at > 0) " — " + day.format(java.util.Date(at)) else ""))
        }
        lines.add(
            if (readable) "السيرفر بيقدر يفتح نسخته، فالمهام بتكمل والتلفون مقفول أو مقفول خالص."
            else "مفتاح السيرفر مش مضبوط، فالمهام اللي محتاجة سر مش هتشتغل والتلفون مقفول."
        )
        if (uses.isNotEmpty()) {
            lines.add("آخر استخدام (" + uses.size + "):")
            val time = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
            for (use in uses.take(5)) {
                val at = use.optLong("at")
                lines.add("- " + use.optString("label") + " — " +
                    (if (at > 0) time.format(java.util.Date(at)) else "") + " — " +
                    (if (use.optInt("ok") == 1) "تم" else "فشل") +
                    (use.optString("task").takeIf { it.isNotBlank() }?.let { " (" + it + ")" } ?: ""))
            }
        }
        lines.add("تقدر تقول «املأ <الاسم> في <الموقع>» وأنا أفتح الموقع وأكتبه في خانة الدخول.")
        return BiText(lines.joinToString("\n"), lines.joinToString("\n"))
    }

    private suspend fun add(label: String): BiText {
        if (label.isBlank()) return BiText(
            "عايز اسم إيه للسر ده؟",
            "What should this secret be called?"
        )
        val made = VaultClient.request(label, "login") ?: return BiText(
            "مقدرتش أعملك صفحة آمنة دلوقتي. جرّب تاني بعد شوية.",
            "I could not make a secure page right now. Try again in a little while."
        )
        return BiText(
            "دي صفحة آمنة لـ«" + label + "». اكتب السر فيها مرة واحدة، وأنا بخزنه مشفّر ومش بيرجع يبان تاني:\n" + made.second,
            "Here is a secure page for \"" + label + "\". Type the secret once; I store it encrypted and it is never shown again:\n" + made.second
        )
    }

    private suspend fun remove(label: String): BiText {
        if (label.isBlank()) return BiText(
            "عايز اسم السر اللي أشيله.",
            "Which saved secret should I remove?"
        )
        val gone = VaultClient.remove(label)
        return if (gone) BiText(
            "شلت «" + label + "» من الخزنة. سجل الاستخدام بيفضل زي ما هو.",
            "Removed \"" + label + "\" from the vault. The record of its uses stays as it was."
        ) else BiText(
            "مفيش سر في الخزنة اسمه «" + label + "»، أو مقدرتش أشيله دلوقتي.",
            "There is no saved secret called \"" + label + "\", or I could not remove it right now."
        )
    }

    private suspend fun fill(label: String, site: String, user: String): BiText {
        val context = appContext ?: return BiText(
            "محتاج التطبيق شغّال عشان أفتح الموقع.",
            "The app has to be running to open the site."
        )
        if (label.isBlank()) return BiText("عايز اسم السر اللي في الخزنة.", "Which saved secret?")
        if (site.isBlank()) return BiText("عايز الموقع اللي أكتب فيه.", "Which site should I fill?")
        // The worker opens its own copy for this one task and writes the use to the audit list.
        val used = VaultClient.use(label, "fill in the app's browser")
        if (used.needsSetup) return BiText(
            "مفتاح الخزنة على السيرفر مش مضبوط، فمفيش سر بيتفتح. ده إعداد ناقص عندي مش عندك.",
            "The vault key on the server is not set, so no secret can be opened. That is a gap in my setup, not yours."
        )
        if (used.broken) {
            // The credential is the thing that broke, so the fix is a fresh link, not a stall —
            // and the request waits in the app's own queue, with the secure page opened from
            // inside the app.
            val fresh = VaultClient.request(label, "login")
            DecisionQueue.add(
                kind = "credential",
                title = label,
                what = "الباسورد المحفوظ لـ«" + label + "» مش شغّال — اتغير أو الدخول رفضه",
                effect = "من غير باسورد جديد، أي مهمة محتاجة الحساب ده هتقف",
                onYes = "الصفحة الآمنة بتفتح وجواها تكتب الباسورد الجديد مرة واحدة، وأنا بكمّل لوحدي",
                onNo = "الحساب بيفضل واقف ومش هحاول أدخل بباسورد قديم",
                payload = fresh?.second.orEmpty(),
                id = "dec-cred-" + label
            )
            return BiText(
                "الباسورد المحفوظ لـ«" + label + "» مش شغّال — يا إما اتغير، يا إما الدخول رفضه. " +
                    (if (fresh != null) "دي صفحة جديدة تكتب فيها الباسورد الجديد مرة واحدة، وبعدها أكمل لوحدي:\n" + fresh.second
                    else "مقدرتش أعملك صفحة جديدة دلوقتي، جرّب تاني بعد شوية."),
                "The saved password for \"" + label + "\" does not work — it changed, or the login was refused. " +
                    (if (fresh != null) "Here is a fresh page to type the new password once, and I carry on by myself:\n" + fresh.second
                    else "I could not make a fresh page right now; try again in a little while.")
            )
        }
        val secret = used.value ?: return BiText(
            "مفيش سر في الخزنة اسمه «" + label + "» أقدر أستخدمه دلوقتي. " + list().ar,
            "There is no saved secret called \"" + label + "\" I can use right now. " + list().en
        )
        val browser = InAppBrowser.of(context)
        val opened = runCatching { browser.open(site) }.getOrNull()
        if (opened.isNullOrBlank()) return BiText(
            "مقدرتش أفتح " + site + ". لو الموقع عايز تحقق أو كابتشا، ده محتاجك إنت.",
            "I could not open " + site + ". If the site wants a check or a captcha, that step needs you."
        )
        val typed = runCatching { browser.fillLogin(user, secret) }.getOrNull()
        val line = typed ?: ""
        val said = when {
            line.contains("محتاج") || line.contains("مقدرت") || line.lowercase().contains("need") ->
                "فتحت " + site + " وكتبت الاسم، بس خانة كلمة السر مش ظاهرة. كمّل الخطوة اللي محتاجاك (تحقق أو كابتشا) وأنا بستنى."
            else -> "فتحت " + site + " وكتبت الاسم وكلمة السر في خانة الدخول. السر مطلعش في الشات ولا مرة."
        }
        return BiText(said, said)
    }
}
