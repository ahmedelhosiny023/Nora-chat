package com.manzouma.app.data

import com.manzouma.app.net.NoraApi
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject

/**
 * More than one account per provider, each one named and each one usable on its own.
 *
 * He links every account himself — nothing is pre-linked — and a second Google account, a Yahoo
 * mailbox or a second store is a second entry, not a replacement. The list lives on the worker
 * (which is where the tokens are), and the phone reads it to show him what is linked and to let
 * him choose which one an action uses or remove one without touching the others.
 */
object AccountTools {

    val PROVIDERS = listOf(
        "google", "youtube", "github", "facebook", "instagram", "tiktok", "spotify", "zoom"
    )

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "accounts_list", "الحسابات المربوطة",
            "بيسرد حسابات كل خدمة: كل حساب باسمه، ومين المختار اللي الشغل بيمشي عليه",
            ToolKind.PHONE, "accounts_list",
            listOf(ToolInput("provider", "text", false)), returns = "text"
        ),
        ToolSpec(
            "account_choose", "اختار حساب",
            "بيحدد حساب معيّن تشتغل عليه المهام، من غير ما يمسح باقي الحسابات",
            ToolKind.PHONE, "account_choose",
            listOf(ToolInput("provider", "text"), ToolInput("id", "text")), returns = "text"
        ),
        ToolSpec(
            "account_remove", "شيل حساب",
            "بيشيل حساب واحد بس، والباقي بيفضل زي ما هو",
            ToolKind.PHONE, "account_remove",
            listOf(ToolInput("provider", "text"), ToolInput("id", "text")), returns = "text"
        ),
        ToolSpec(
            "account_label", "سمّي الحساب",
            "بيسمّي الحساب اللي لسه مربوط، عشان تعرف تشاور عليه بعد كده",
            ToolKind.PHONE, "account_label",
            listOf(ToolInput("provider", "text"), ToolInput("label", "text")), returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText = runBlocking {
        when (target) {
            "accounts_list" -> list(values["provider"].orEmpty())
            "account_choose" -> choose(values["provider"].orEmpty(), values["id"].orEmpty())
            "account_remove" -> remove(values["provider"].orEmpty(), values["id"].orEmpty())
            "account_label" -> label(values["provider"].orEmpty(), values["label"].orEmpty())
            else -> BiText("أداة حسابات مش معروفة: $target", "Unknown accounts tool: $target")
        }
    }

    private fun rowsOf(answer: JSONObject): JSONArray = answer.optJSONArray("accounts") ?: JSONArray()

    private fun describe(provider: String, rows: JSONArray): String {
        if (rows.length() == 0) return "- " + provider + ": مفيش حساب مربوط"
        val out = StringBuilder("- " + provider + ":")
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            out.append("\n  • ").append(row.optString("label").ifBlank { row.optString("account", row.optString("id")) })
                .append(if (row.optInt("chosen") == 1) " (المختار)" else "")
                .append(" — ").append(row.optString("id"))
        }
        return out.toString()
    }

    private suspend fun list(provider: String): BiText {
        val wanted = if (provider.isBlank()) PROVIDERS else listOf(provider.trim().lowercase())
        val lines = ArrayList<String>()
        for (one in wanted) {
            val answer = runCatching { NoraApi.get("/accounts/" + one + "/list") }.getOrNull()
            if (answer == null) {
                lines.add("- " + one + ": مقدرتش أقرا حساباتها دلوقتي")
                continue
            }
            lines.add(describe(one, rowsOf(answer)))
        }
        val head = "الحسابات المربوطة — كل حساب باسمه، والمختار هو اللي الشغل بيمشي عليه:"
        val body = head + "\n" + lines.joinToString("\n")
        return BiText(body, body)
    }

    private suspend fun choose(provider: String, id: String): BiText {
        if (provider.isBlank() || id.isBlank()) return BiText(
            "عايز الخدمة ورقم الحساب.",
            "I need the service and the account id."
        )
        val answer = runCatching {
            NoraApi.post("/accounts/" + provider + "/choose", JSONObject().apply { put("id", id) })
        }.getOrNull() ?: return BiText(
            "مقدرتش أختار الحساب دلوقتي.",
            "I could not choose that account right now."
        )
        val chosen = answer.optString("chosen").ifBlank { id }
        return BiText(
            "بقى الشغل على «" + chosen + "» في " + provider + ". باقي الحسابات زي ما هي.",
            "Work now runs on \"" + chosen + "\" for " + provider + ". The other accounts are untouched."
        )
    }

    private suspend fun remove(provider: String, id: String): BiText {
        if (provider.isBlank() || id.isBlank()) return BiText(
            "عايز الخدمة ورقم الحساب.",
            "I need the service and the account id."
        )
        val answer = runCatching {
            NoraApi.post("/accounts/" + provider + "/remove", JSONObject().apply { put("id", id) })
        }.getOrNull() ?: return BiText(
            "مقدرتش أشيل الحساب دلوقتي.",
            "I could not remove that account right now."
        )
        val left = rowsOf(answer)
        return BiText(
            "شلت «" + id + "» من " + provider + ". الباقي: " + (left.length()) + " حساب.",
            "Removed \"" + id + "\" from " + provider + ". " + left.length() + " account(s) left."
        )
    }

    private suspend fun label(provider: String, label: String): BiText {
        if (provider.isBlank() || label.isBlank()) return BiText(
            "عايز الخدمة والاسم.",
            "I need the service and the name."
        )
        val answer = runCatching {
            NoraApi.post("/accounts/" + provider + "/label", JSONObject().apply { put("label", label) })
        }.getOrNull() ?: return BiText(
            "مقدرتش أسمّي الحساب دلوقتي.",
            "I could not name that account right now."
        )
        return if (answer.optString("id").isBlank()) BiText(
            "مفيش حساب مربوط في " + provider + " عشان أسمّيه.",
            "Nothing is linked for " + provider + " to name."
        ) else BiText(
            "الحساب بقى اسمه «" + label + "» في " + provider + ".",
            "The account is now called \"" + label + "\" for " + provider + "."
        )
    }
}
