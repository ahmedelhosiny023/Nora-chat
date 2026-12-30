package com.manzouma.app.data

import android.content.Context

/**
 * Signing a document, in the app's own browser.
 *
 * The page is opened in the app's WebView, the fields are read off it like any other page, and
 * the signature or the initials are written into the field he points at. Completing the
 * signature is an irreversible action on someone else's system, so it never happens without his
 * word — and the answer says which field was filled and what is still missing.
 */
object SignTools {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    private fun browser(): InAppBrowser? = appContext?.let { InAppBrowser.of(it) }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "sign_open", "افتح صفحة توقيع",
            "بيفتح صفحة التوقيع في متصفح التطبيق ويوريك الحقول اللي فيها",
            ToolKind.SCREEN, "sign_open",
            listOf(ToolInput("url", "text")), returns = "text"
        ),
        ToolSpec(
            "sign_fill", "املا خانة توقيع",
            "بيكتب اسمك أو الحروف الأولى في خانة التوقيع اللي تحددها",
            ToolKind.SCREEN, "sign_fill",
            listOf(ToolInput("n", "number"), ToolInput("value", "text", false)), returns = "text",
            needs = ToolNeeds.HIS_WORD
        ),
        ToolSpec(
            "sign_submit", "كمّل التوقيع",
            "بيدوس على زر الإنهاء في صفحة التوقيع — مايحدثش غير لما تقول",
            ToolKind.SCREEN, "sign_submit",
            listOf(ToolInput("n", "number", false)), returns = "text",
            needs = ToolNeeds.HIS_WORD
        )
    )

    suspend fun run(target: String, values: Map<String, String>): BiText {
        val browser = browser() ?: return BiText("محتاج سياق التطبيق.", "I need the app context.")
        return when (target) {
            "sign_open" -> {
                val url = values["url"].orEmpty()
                if (url.isBlank()) BiText("محتاج لينك صفحة التوقيع.", "I need the signing page link.")
                else {
                    val opened = browser.open(url)
                    val table = browser.read().table
                    val fields = table?.elements?.filter {
                        it.role.contains("input") || it.role.contains("field") ||
                            it.label.contains("sign", true) || it.label.contains("توقيع") ||
                            it.label.contains("initial", true) || it.label.contains("اسم")
                    } ?: emptyList()
                    val line = if (fields.isEmpty()) {
                        opened + " — ما لقيتش خانات توقيع في الصفحة."
                    } else {
                        opened + "\n" + fields.take(10).joinToString("\n") {
                            "#" + it.n + " «" + it.label + "» (" + it.role + ")"
                        }
                    }
                    BiText(line, line)
                }
            }
            "sign_fill" -> {
                val n = values["n"]?.toIntOrNull() ?: 0
                val value = values["value"].orEmpty()
                if (n <= 0) BiText("محتاج رقم الخانة.", "I need the field number.")
                else {
                    val line = browser.type(n, value)
                    BiText(line, line)
                }
            }
            "sign_submit" -> {
                val table = browser.read().table
                val button = values["n"]?.toIntOrNull()?.let { n -> table?.elements?.getOrNull(n - 1) }
                    ?: table?.elements?.firstOrNull {
                        val label = it.label.lowercase()
                        label.contains("finish") || label.contains("submit") || label.contains("إنهاء") ||
                            label.contains("توقيع") || label.contains("done")
                    }
                if (button == null) {
                    BiText("ما لقيتش زر الإنهاء في الصفحة.", "I could not find the finish button on the page.")
                } else {
                    val line = browser.tap(button.n, approved = true)
                    BiText(line, line)
                }
            }
            else -> BiText("أداة توقيع مش معروفة: $target", "Unknown signing tool: $target")
        }
    }
}

/**
 * The verification step: nothing is called done without something to back it.
 *
 * The app asks the worker whether a claim has a real call behind it. When the answer is no, the
 * claim is reported as unproven in the same sentence — the app never upgrades a guess into a
 * result.
 */
object VerifyLayer {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "verify_claim", "تحقق من دعوى",
            "بيسأل: الدعوى دي وراها نداء حقيقي؟ وبيرجّع الرد بالدليل أو بيرفضها",
            ToolKind.PHONE, "verify_claim",
            listOf(ToolInput("claim", "text"), ToolInput("path", "text")), returns = "text"
        )
    )

    /** Asks the worker about one claim. */
    suspend fun check(claim: String, path: String): BiText {
        if (claim.isBlank() || path.isBlank()) {
            return BiText("محتاج الدعوى والمسار اللي وراها.", "I need the claim and the path behind it.")
        }
        val body = org.json.JSONObject().apply {
            put("claim", claim.take(300))
            put("path", path.take(200))
        }
        return runCatching {
            val answer = com.manzouma.app.net.NoraApi.post("/verify/claim", body)
            val accepted = answer.optBoolean("accepted", false)
            if (accepted) {
                BiText(
                    "الدعوى مؤكدة: «$claim» وراها نداء حقيقي على $path.",
                    "Verified: \"" + claim + "\" has a real call behind it on " + path + "."
                )
            } else {
                val reason = answer.optString("reason", "no_backing_call")
                BiText(
                    "الدعوى «$claim» مش مؤكدة — الوركر رد بـ$reason، يعني مفيش نداء حقيقي على $path.",
                    "The claim \"" + claim + "\" is not verified: the worker answered " + reason +
                        ", meaning there is no real call on " + path + "."
                )
            }
        }.getOrElse { error ->
            BiText(
                "ما قدرتش أتحقق من «$claim»: " + (error.message ?: "سبب غير معروف") + " — فمش هقول إنها خلصت.",
                "Could not verify \"" + claim + "\": " + (error.message ?: "unknown reason") +
                    " — so I will not call it done."
            )
        }
    }

    fun run(target: String, values: Map<String, String>): BiText = runBlockingCheck(
        values["claim"].orEmpty(),
        values["path"].orEmpty()
    )

    private fun runBlockingCheck(claim: String, path: String): BiText =
        kotlinx.coroutines.runBlocking { check(claim, path) }
}
