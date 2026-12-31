package com.manzouma.app.data

import android.content.Context
import org.json.JSONObject

/**
 * The decision queue, used from the chat.
 *
 * `decisions` reads what is waiting, and `decide` answers one by its number. Nothing else can
 * answer it: a request leaves the queue only when he says yes or no, and both answers are kept
 * in the record.
 */
object DecisionTools {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "decisions", "اللي مستني قرارك",
            "بيسرد كل موافقة أو دفعة أو توقيع أو باسورد محتاج قرارك، ومعاه بيلزم إيه ونتيجة كل إجابة",
            ToolKind.PHONE, "decisions", emptyList(), returns = "text"
        ),
        ToolSpec(
            "decide", "قراري في طلب",
            "بيرد على طلب في القايمة: آه أو لأ، بالرقم اللي في القايمة",
            ToolKind.PHONE, "decide",
            listOf(ToolInput("id", "text"), ToolInput("answer", "text")), returns = "text"
        )
    )

    suspend fun run(registry: ToolRegistry, target: String, values: Map<String, String>): BiText = when (target) {
        "decisions" -> read()
        "decide" -> decide(registry, values["id"].orEmpty(), values["answer"].orEmpty())
        else -> BiText("أداة قرارات مش معروفة: $target", "Unknown decision tool: $target")
    }

    private fun read(): BiText {
        val lines = DecisionQueue.lines()
        if (lines.isEmpty()) {
            return BiText(
                "مفيش حاجة مستنية قرارك. الشغل اللي مش محتاج قرار بيمشي لوحده.",
                "Nothing is waiting for your decision. Work that needs no decision runs on its own."
            )
        }
        return BiText(lines.joinToString("\n"), lines.joinToString("\n"))
    }

    private suspend fun decide(registry: ToolRegistry, id: String, answer: String): BiText {
        val wanted = id.trim()
        if (wanted.isBlank()) return BiText("عايز رقم القرار.", "Which decision number?")
        val said = answer.trim().lowercase()
        val yesWords = setOf("yes", "y", "آه", "اه", "أيوه", "ايوه", "نعم", "true", "1", "وافق", "موافق")
        val noWords = setOf("no", "n", "لأ", "لا", "false", "0", "ارفض", "رفض", "مش موافق")
        if (said !in yesWords && said !in noWords) return BiText(
            "ما فهمتش الإجابة «" + answer + "». قول آه أو لأ، والقرار لسه مستني زي ما هو.",
            "I did not understand \"" + answer + "\". Say yes or no; the decision is still waiting unchanged."
        )
        val pending = DecisionQueue.get(wanted)?.takeIf { !it.resolved }
            ?: return BiText(
                "مفيش قرار بالرقم «" + wanted + "» في القايمة.",
                "There is no decision with the number \"" + wanted + "\" in the queue."
            )
        if (said in noWords) {
            DecisionQueue.resolve(wanted, false)
            return BiText(
                "تم. «" + pending.title + "» اترفض، ومش هنعمل حاجة.",
                "Done. \"" + pending.title + "\" is refused, and nothing will happen."
            )
        }
        // Yes: execute for real when the payload carries a tool invocation.
        val payload = runCatching { JSONObject(pending.payload) }.getOrNull()
        val tool = payload?.optString("tool").orEmpty()
        if (tool.isBlank()) {
            DecisionQueue.markApproved(wanted)
            return BiText(
                "سجّلت موافقتك على «" + pending.title + "»، بس الطلب ده ما فيهوش أداة أقدر أنفّذها لوحدي، فهو لسه في القايمة ومتنفّذش.",
                "I recorded your approval of \"" + pending.title + "\", but this request carries no tool I can execute myself, so it is still queued and not done."
            )
        }
        DecisionQueue.markApproved(wanted)
        val args = payload?.optJSONObject("args") ?: JSONObject()
        val result = runCatching { ToolCalls.run(registry, tool, args, approved = true) }
            .getOrElse { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                DecisionQueue.finish(wanted, false, error.message.orEmpty())
                return BiText(
                    "وافقت على «" + pending.title + "» وحاولت أنفّذ، بس التنفيذ فشل: " + (error.message ?: "خطأ") + ". القرار لسه في القايمة تقدر تعيد المحاولة.",
                    "You approved \"" + pending.title + "\" and I tried to run it, but execution failed: " + (error.message ?: "error") + ". It stays queued so you can retry."
                )
            }
        DecisionQueue.finish(wanted, true, result.ar)
        return BiText(
            "اتنفّذ فعلًا. " + result.ar,
            "Actually executed. " + result.en
        )
    }
}
