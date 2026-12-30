package com.manzouma.app.data

import android.content.Context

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

    fun run(target: String, values: Map<String, String>): BiText = when (target) {
        "decisions" -> read()
        "decide" -> decide(values["id"].orEmpty(), values["answer"].orEmpty())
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

    private fun decide(id: String, answer: String): BiText {
        val wanted = id.trim()
        if (wanted.isBlank()) return BiText("عايز رقم القرار.", "Which decision number?")
        val yes = answer.trim().lowercase() in setOf("yes", "y", "آه", "اه", "أيوه", "ايوه", "نعم", "true", "1")
        val decided = DecisionQueue.resolve(wanted, yes)
            ?: return BiText(
                "مفيش قرار بالرقم «" + wanted + "» في القايمة.",
                "There is no decision with the number \"" + wanted + "\" in the queue."
            )
        return if (yes) BiText(
            "تم. «" + decided.title + "» اتقبل، وهنفّذ اللي مكتوب في القرار.",
            "Done. \"" + decided.title + "\" is approved, and what the decision says will run."
        ) else BiText(
            "تم. «" + decided.title + "» اترفض، ومش هنعمل حاجة.",
            "Done. \"" + decided.title + "\" is refused, and nothing will happen."
        )
    }
}
