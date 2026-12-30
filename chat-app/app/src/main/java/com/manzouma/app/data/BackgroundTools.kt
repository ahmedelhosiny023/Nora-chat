package com.manzouma.app.data

import android.content.Context

/**
 * The background tools: what he can set to run on its own, and what the last loop actually did.
 *
 * Everything is answered in words, including "nothing was due" and the reason a task could not
 * run. A loop that did nothing says so; it never goes quiet.
 */
object BackgroundTools {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "bg_start", "شغّل الشغل في الخلفية",
            "بيشغّل حلقة في الخلفية كل ربع ساعة: بتنفّذ المهام المستحقة وترجّع نتيجة كل واحدة",
            ToolKind.PHONE, "bg_start", emptyList(), returns = "text"
        ),
        ToolSpec(
            "bg_stop", "وقّف الشغل في الخلفية",
            "بيوقّف حلقة الخلفية",
            ToolKind.PHONE, "bg_stop", emptyList(), returns = "text"
        ),
        ToolSpec(
            "bg_task", "مهمة في الخلفية",
            "بيسجّل مهمة تتنفّذ في الخلفية من غير ما تسيب الشات",
            ToolKind.PHONE, "bg_task",
            listOf(ToolInput("title", "text"), ToolInput("kind", "text", false)), returns = "text"
        ),
        ToolSpec(
            "bg_report", "آخر اللي اتعمل",
            "بيقول آخر اللي اتعمل في الخلفية، أو إن مفيش حاجة اتعملت وليه",
            ToolKind.PHONE, "bg_report", emptyList(), returns = "text"
        ),
        ToolSpec(
            "bg_state", "حالة الخلفية",
            "بيقول الحلقة شغالة ولا لأ",
            ToolKind.PHONE, "bg_state", emptyList(), returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText {
        val context = appContext ?: return BiText("محتاج سياق التطبيق.", "I need the app context.")
        return when (target) {
            "bg_start" -> {
                NoraBackgroundWorker.start(context)
                val line = "شغّلت الحلقة: كل ربع ساعة، وبتحتاج نت. لو الموبايل قفل، الوركر بيكمّل المهمة."
                BiText(line, line)
            }
            "bg_stop" -> {
                NoraBackgroundWorker.stop(context)
                val line = "وقفت حلقة الخلفية."
                BiText(line, line)
            }
            "bg_task" -> {
                val title = values["title"].orEmpty()
                val kind = values["kind"].orEmpty()
                val line = NoraTasks.add(context, title, kind)
                BiText(line, line)
            }
            "bg_report" -> {
                val line = OutcomeStore.recent(context, 10)
                BiText(line, line)
            }
            "bg_state" -> {
                val on = runCatching { NoraBackgroundWorker.running(context) }.getOrDefault(false)
                val line = if (on) "حلقة الخلفية شغالة." else "حلقة الخلفية واقفة."
                BiText(line, line)
            }
            else -> BiText("أداة خلفية مش معروفة: $target", "Unknown background tool: $target")
        }
    }
}
