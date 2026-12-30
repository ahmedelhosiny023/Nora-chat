package com.manzouma.app.data

import android.content.Context
import com.manzouma.app.net.NoraApi
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Jobs, in the app: his CV, a search, and an application that only goes out on his word.
 *
 * The CV is his, so it lives on the phone: the file he gave, kept in the app's own folder, and
 * sent with an application. The search returns real listings with their links. Nothing is
 * submitted anywhere until he approves the exact job.
 */
object JobsTools {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    private fun cvFile(context: Context): File =
        File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
            .let { File(it, "cv.txt") }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "job_cv", "احفظ الـCV",
            "بيحفظ نص الـCV على التلفون عشان يتقدّم بيه لما تقول",
            ToolKind.PHONE, "job_cv",
            listOf(ToolInput("text", "text")), returns = "text"
        ),
        ToolSpec(
            "job_search", "دوّر على وظايف",
            "بيدوّر على وظايف عن بُعد ويرجّع الشركة والوظيفة واللينك",
            ToolKind.PHONE, "job_search",
            listOf(ToolInput("query", "text"), ToolInput("remote", "text", false)), returns = "text"
        ),
        ToolSpec(
            "job_apply", "قدّم على وظيفة",
            "بيقدّم نيابة عنك على وظيفة بعينها — مايقدّمش غير لما توافق",
            ToolKind.PHONE, "job_apply",
            listOf(ToolInput("job", "text")), returns = "text",
            needs = ToolNeeds.HIS_WORD
        ),
        ToolSpec(
            "job_applied", "فين قدّمت",
            "بيوريك الوظايف اللي اتبعت فيها",
            ToolKind.PHONE, "job_applied", emptyList(), returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText = kotlinx.coroutines.runBlocking {
        val context = appContext ?: return@runBlocking BiText("محتاج سياق التطبيق.", "I need the app context.")
        when (target) {
            "job_cv" -> {
                val text = values["text"].orEmpty()
                if (text.length < 40) {
                    BiText("الـCV قصير أو فاضي — ابعت نصه كامل.", "The CV is too short or empty — send the full text.")
                } else {
                    val saved = AtomicFile.write(cvFile(context)) { text.toByteArray() }
                    if (saved) {
                        BiText(
                            "حفظت الـCV على التلفون (" + text.length + " حرف). مش هيتقدّم بيه لأي مكان من غير موافقتك.",
                            "CV saved on the phone (" + text.length + " characters). It will not be sent anywhere without your word."
                        )
                    } else {
                        BiText("ما قدرتش أحفظ الـCV على التلفون.", "I could not save the CV on the phone.")
                    }
                }
            }
            "job_search" -> {
                val query = values["query"].orEmpty().ifBlank { "remote" }
                val body = JSONObject().apply {
                    put("query", query)
                    put("remote", values["remote"]?.equals("no", true) != true)
                }
                runCatching {
                    val answer = NoraApi.post("/jobs/search", body)
                    val list = answer.optJSONArray("listings") ?: JSONArray()
                    if (list.length() == 0) {
                        BiText("مفيش نتايج للبحث «$query» دلوقتي.", "No listings for \"" + query + "\" right now.")
                    } else {
                        val lines = ArrayList<String>()
                        for (i in 0 until minOf(list.length(), 8)) {
                            val job = list.optJSONObject(i) ?: continue
                            lines.add(
                                "• " + job.optString("title") + " — " + job.optString("company") +
                                    " (" + job.optString("source") + ")\n  " + job.optString("url")
                            )
                        }
                        val text = "لقيت " + list.length() + " وظيفة، دول أول " + lines.size + ":\n" + lines.joinToString("\n")
                        BiText(text, text)
                    }
                }.getOrElse { error ->
                    BiText("البحث ما رجعش: " + (error.message ?: "سبب غير معروف"), "The search failed: " + (error.message ?: "unknown reason"))
                }
            }
            "job_apply" -> {
                val job = values["job"].orEmpty()
                val cv = cvFile(context)
                if (job.isBlank()) {
                    BiText("محتاج رقم الوظيفة.", "I need the job id.")
                } else if (!cv.exists() || cv.length() < 40) {
                    BiText("محتاج الـCV الأول — ابعتهولي وأنا أحفظه.", "I need the CV first — send it and I will keep it.")
                } else {
                    val body = JSONObject().apply {
                        put("job_id", job)
                        put("approved", true)
                        put("cv", JSONObject().apply { put("text", cv.readText()) })
                    }
                    runCatching {
                        val answer = NoraApi.post("/jobs/apply", body)
                        val error = answer.optString("error")
                        if (error.isNotBlank()) {
                            BiText("التقديم ما تمّش: $error", "The application was not sent: $error")
                        } else {
                            BiText(
                                "التقديم اتبعت على الوظيفة $job — رقم الطلب " + answer.optString("application_id", "-"),
                                "Application sent for job " + job + " — id " + answer.optString("application_id", "-")
                            )
                        }
                    }.getOrElse { failure ->
                        BiText("التقديم ما تمّش: " + (failure.message ?: "سبب غير معروف"), "The application failed: " + (failure.message ?: "unknown reason"))
                    }
                }
            }
            "job_applied" -> {
                runCatching {
                    val answer = NoraApi.get("/jobs/applied")
                    val list = answer.optJSONArray("applications") ?: JSONArray()
                    if (list.length() == 0) {
                        BiText("لسه مفيش تقديمات.", "No applications yet.")
                    } else {
                        val lines = ArrayList<String>()
                        for (i in 0 until minOf(list.length(), 10)) {
                            val item = list.optJSONObject(i) ?: continue
                            lines.add("• " + item.optString("title") + " — " + item.optString("status"))
                        }
                        val text = "قدّمت في " + list.length() + ":\n" + lines.joinToString("\n")
                        BiText(text, text)
                    }
                }.getOrElse { error ->
                    BiText("ما قدرتش أجيب قايمة التقديمات: " + (error.message ?: "سبب غير معروف"), "Could not read the applications: " + (error.message ?: "unknown reason"))
                }
            }
            else -> BiText("أداة وظايف مش معروفة: $target", "Unknown jobs tool: $target")
        }
    }
}
