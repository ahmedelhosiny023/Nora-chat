package com.manzouma.app.data

import com.manzouma.app.net.NoraApi
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import java.io.File

/**
 * The plan document, used from the chat: write it, read it, take the next step, mark it, change
 * it. Every one of those rewrites the document and pushes it to the server, so the file and the
 * task never disagree about where the work actually is.
 */
object PlanTools {

    /** Where the PDF goes when it is made: the chat itself, through the host. */
    @Volatile
    var onPdf: ((File, String) -> Unit)? = null

    @Volatile
    private var appContext: android.content.Context? = null

    fun attach(context: android.content.Context) {
        appContext = context.applicationContext
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "plan_new", "اكتب خطة",
            "بيكتب خطة الشغل كملف: مراحل، وكل مرحلة خطوات، وكل خطوة حالتها",
            ToolKind.PHONE, "plan_new",
            listOf(ToolInput("title", "text"), ToolInput("kind", "text", false),
                ToolInput("brief", "text", false), ToolInput("phases", "text")),
            returns = "text"
        ),
        ToolSpec(
            "plan_list", "الخطط",
            "بيسرد خطط الشغل اللي مكتوبة وفين كل واحدة واقفة",
            ToolKind.PHONE, "plan_list", emptyList(), returns = "text"
        ),
        ToolSpec(
            "plan_show", "اعرض الخطة",
            "بيقرا الخطة كلها بمراحلها وخطواتها وحالتها",
            ToolKind.PHONE, "plan_show",
            listOf(ToolInput("plan", "text")), returns = "text"
        ),
        ToolSpec(
            "plan_next", "الخطوة اللي بعدها",
            "بيرجّع الخطوة اللي المفروض تتنفذ دلوقتي من الخطة، ويعلّمها إنها شغالة",
            ToolKind.PHONE, "plan_next",
            listOf(ToolInput("plan", "text")), returns = "text"
        ),
        ToolSpec(
            "plan_done", "خلصت الخطوة",
            "بيعلّم الخطوة إنها خلصت ويكتب فيها هي عملت إيه، والملف بيتحدث",
            ToolKind.PHONE, "plan_done",
            listOf(ToolInput("plan", "text"), ToolInput("step", "text"),
                ToolInput("note", "text", false)), returns = "text"
        ),
        ToolSpec(
            "plan_failed", "الخطوة فشلت",
            "بيعلّم الخطوة إنها فشلت ويكتب السبب، والملف بيتحدث",
            ToolKind.PHONE, "plan_failed",
            listOf(ToolInput("plan", "text"), ToolInput("step", "text"),
                ToolInput("note", "text", false)), returns = "text"
        ),
        ToolSpec(
            "plan_revise", "غيّر الخطة",
            "بيكتب التغيير اللي طلبته، والخطوات اللي بعده بتتعاد اشتقاقها بدل ما تشتغل على القديم",
            ToolKind.PHONE, "plan_revise",
            listOf(ToolInput("plan", "text"), ToolInput("change", "text")), returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText = runBlocking {
        when (target) {
            "plan_new" -> create(values)
            "plan_list" -> list()
            "plan_show" -> show(values["plan"].orEmpty())
            "plan_next" -> next(values["plan"].orEmpty())
            "plan_done" -> mark(values["plan"].orEmpty(), values["step"].orEmpty(), "done", values["note"].orEmpty())
            "plan_failed" -> mark(values["plan"].orEmpty(), values["step"].orEmpty(), "failed", values["note"].orEmpty())
            "plan_revise" -> revise(values["plan"].orEmpty(), values["change"].orEmpty())
            else -> BiText("أداة خطة مش معروفة: $target", "Unknown plan tool: $target")
        }
    }

    /** "phase: step; step | phase: step" — plain enough to write from the chat. */
    private fun parsePhases(text: String): List<Pair<String, List<String>>> {
        val out = ArrayList<Pair<String, List<String>>>()
        text.split("|").forEach { phaseText ->
            val parts = phaseText.split(":")
            if (parts.size < 2) return@forEach
            val title = parts[0].trim()
            val steps = parts[1].split(";").map { it.trim() }.filter { it.isNotBlank() }
            if (title.isNotBlank() && steps.isNotEmpty()) out.add(title to steps)
        }
        return out
    }

    private suspend fun create(values: Map<String, String>): BiText {
        val title = values["title"].orEmpty()
        val phases = parsePhases(values["phases"].orEmpty())
        if (title.isBlank()) return BiText("عايز اسم الخطة.", "The plan needs a name.")
        if (phases.isEmpty()) return BiText(
            "عايز المراحل وخطواتها بالشكل ده: مرحلة: خطوة؛ خطوة | مرحلة: خطوة.",
            "I need the phases and their steps like this: phase: step; step | phase: step."
        )
        val plan = PlanDoc.create(title, values["kind"].orEmpty(), values["brief"].orEmpty(), phases)
            ?: return BiText("مقدرتش أكتب الخطة.", "I could not write the plan.")
        val pushed = push(plan)
        val line = deliverPdf(
            plan,
            "الخطة «" + plan.title + "» اتكتبت: " + plan.phases.size + " مرحلة، " +
                plan.steps.size + " خطوة. " + (if (pushed) "والملف مرفوع للسيرفر." else "والملف على التلفون، والرفع فشل دلوقتي.")
        )
        return BiText(line, line)
    }

    private fun list(): BiText {
        val plans = PlanDoc.list()
        if (plans.isEmpty()) return BiText(
            "مفيش خطط مكتوبة. قول «اكتب خطة <الاسم>» وأنا أقسّمها مراحل وخطوات.",
            "No plans written yet. Say \"write a plan <name>\" and I split it into phases and steps."
        )
        val lines = ArrayList<String>()
        lines.add("الخطط (" + plans.size + "):")
        plans.forEach { plan ->
            lines.add(
                "- " + plan.title + " (" + plan.kind + ") — خلص " + plan.done + "/" + plan.steps.size +
                    (if (plan.failed > 0) " وفشل " + plan.failed else "") +
                    " — نسخة " + plan.revision
            )
        }
        return BiText(lines.joinToString("\n"), lines.joinToString("\n"))
    }

    private fun show(name: String): BiText {
        val plan = find(name) ?: return BiText("مفيش خطة اسمها «" + name + "».", "No plan called \"" + name + "\".")
        val text = PlanDoc.render(plan)
        return BiText(text, text)
    }

    private suspend fun next(name: String): BiText {
        val plan = find(name) ?: return BiText("مفيش خطة اسمها «" + name + "\".", "No plan called \"" + name + "\".")
        val step = plan.next ?: return BiText(
            "الخطة «" + plan.title + "» خلصت كل خطواتها.",
            "Every step of \"" + plan.title + "\" is finished."
        )
        val marked = PlanDoc.mark(plan.id, step.id, PlanDoc.RUNNING, step.note)
        marked?.let { push(it) }
        val line = "الخطوة اللي بعدها في «" + plan.title + "»: " + step.title +
            " (" + step.id + ") — علّمتها شغالة في الملف."
        return BiText(line, line)
    }

    private suspend fun mark(name: String, stepId: String, status: String, note: String): BiText {
        val plan = find(name) ?: return BiText("مفيش خطة اسمها «" + name + "\".", "No plan called \"" + name + "\".")
        val target = plan.steps.firstOrNull { it.id == stepId }
            ?: plan.steps.firstOrNull { it.title.contains(stepId, ignoreCase = true) }
            ?: return BiText("مفيش خطوة بالرقم «" + stepId + "» في الخطة.", "There is no step \"" + stepId + "\" in the plan.")
        val updated = PlanDoc.mark(plan.id, target.id, status, note)
            ?: return BiText("مقدرتش أعدّل الخطوة.", "I could not update the step.")
        val pushed = push(updated)
        val line = deliverPdf(
            updated,
            "«" + target.title + "» بقت " + status + "، والملف اتحدّث" +
                (if (pushed) " ومرفوع للسيرفر." else " (الرفع فشل دلوقتي).") +
                " خلص " + updated.done + " من " + updated.steps.size + "."
        )
        return BiText(line, line)
    }

    private suspend fun revise(name: String, change: String): BiText {
        val plan = find(name) ?: return BiText("مفيش خطة اسمها «" + name + "\".", "No plan called \"" + name + "\".")
        if (change.isBlank()) return BiText("عايز أعرف التغيير إيه.", "What is the change?")
        val updated = PlanDoc.revise(plan.id, change)
            ?: return BiText("مقدرتش أعدّل الخطة.", "I could not revise the plan.")
        val pushed = push(updated)
        val line = deliverPdf(
            updated,
            "التغيير اتكتب في «" + updated.title + "» (نسخة " + updated.revision + ")، والخطوات اللي بعده اتعادت اشتقاقها" +
                (if (pushed) " والملف مرفوع للسيرفر." else " والملف على التلفون (الرفع فشل دلوقتي).")
        )
        return BiText(line, line)
    }

    private fun deliverPdf(plan: PlanDoc.Plan, caption: String): String {
        val context = appContext ?: return caption
        val pdf = PlanPdf.render(plan, context) ?: return caption + " (مقدرتش أطلع نسخة PDF سليمة دلوقتي.)"
        val sink = onPdf
        if (sink == null) return caption + " (نسخة PDF اتعملت على التلفون: " + pdf.name + ")"
        runCatching { sink(pdf, caption) }
        return caption + " ونسخة PDF في الشات."
    }

    private fun find(name: String): PlanDoc.Plan? {
        val wanted = name.trim()
        val plans = PlanDoc.list()
        if (plans.isEmpty()) return null
        return plans.firstOrNull { it.id.equals(wanted, ignoreCase = true) }
            ?: plans.firstOrNull { it.title.equals(wanted, ignoreCase = true) }
            ?: plans.firstOrNull { it.title.contains(wanted, ignoreCase = true) }
            ?: plans.firstOrNull()
    }

    /** The document goes to the server, so the file and the task agree even with the phone off. */
    private suspend fun push(plan: PlanDoc.Plan): Boolean {
        val body = JSONObject().apply {
            put("id", plan.id)
            put("title", plan.title)
            put("kind", plan.kind)
            put("markdown", PlanDoc.render(plan))
            put("updated", plan.updatedAt)
        }
        val reply = runCatching { NoraApi.post("/plans/save", body) }.getOrNull() ?: return false
        return reply.optBoolean("ok", false)
    }
}
