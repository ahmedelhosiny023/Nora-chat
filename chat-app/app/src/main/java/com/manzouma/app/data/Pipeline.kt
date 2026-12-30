package com.manzouma.app.data

import android.content.Context
import java.io.File
import org.json.JSONObject

/**
 * Where a project has got to, in his own five stages: design, functions, tests, built.
 *
 * The stage is never a claim, it is a record: a picture drawn moves it to design, a file
 * written moves it to functions, a test run moves it on only when it passed, and "built"
 * is set by his word alone. He can ask at any moment instead of remembering.
 */
object Pipeline {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    private fun file(): File? {
        val context = appContext ?: return null
        val dir = File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
        return File(dir, "pipeline.json")
    }

    private fun load(): JSONObject = runCatching {
        val file = file() ?: return JSONObject()
        if (file.exists()) JSONObject(file.readText()) else JSONObject()
    }.getOrDefault(JSONObject())

    private fun save(data: JSONObject) {
        file()?.let { AtomicFile.write(it) { data.toString().toByteArray() } }
    }

    private fun entry(data: JSONObject, project: String): JSONObject =
        data.optJSONObject(project) ?: JSONObject().also { data.put(project, it) }

    /** A picture of the project was drawn: the design stage is where it is. */
    fun rendered(project: String) {
        val data = load()
        val item = entry(data, project)
        item.put("renders", item.optInt("renders") + 1)
        item.put("stage", later(item.optString("stage"), STAGE_DESIGN))
        item.put("at", System.currentTimeMillis())
        save(data)
    }

    /** A file of the project was written: the functions are being built. */
    fun wrote(project: String) {
        val data = load()
        val item = entry(data, project)
        item.put("files", item.optInt("files") + 1)
        item.put("stage", later(item.optString("stage"), STAGE_FUNCTIONS))
        item.put("at", System.currentTimeMillis())
        save(data)
    }

    /** A test run: the stage only moves when it passed. */
    fun tested(project: String, passed: Boolean, note: String) {
        val data = load()
        val item = entry(data, project)
        item.put("tests", item.optInt("tests") + 1)
        item.put("passed", passed)
        item.put("note", note.take(200))
        if (passed) item.put("stage", later(item.optString("stage"), STAGE_TESTS))
        item.put("at", System.currentTimeMillis())
        save(data)
    }

    /** Only his word puts a project here, and only after every test passed. */
    fun built(project: String): BiText {
        val data = load()
        val item = entry(data, project)
        if (item.optString("stage") != STAGE_TESTS || !item.optBoolean("passed")) {
            return BiText(
                "البناء بيتسجّل بس لما كل الاختبارات تنجح. المشروع لسه على مرحلة «" +
                    stageName(item.optString("stage")) + "».",
                "A build is only recorded once every test passes. This project is still at \"" +
                    stageName(item.optString("stage")) + "\"."
            )
        }
        item.put("stage", STAGE_BUILT)
        item.put("at", System.currentTimeMillis())
        save(data)
        return BiText(
            "اتسجّل إن المشروع وصل للبناء بكلمتك إنت.",
            "The project is recorded as built, on your word."
        )
    }

    /** The stage in one line, with what actually happened to put it there. */
    fun state(project: String): BiText {
        val item = load().optJSONObject(project)
        if (item == null) {
            return BiText(
                "ما في شي مسجّل عن «" + project + "» لسه. أول صورة أو أول ملف بيرجّع الخبر.",
                "Nothing is recorded for \"" + project + "\" yet. The first picture or the first file changes that."
            )
        }
        val stage = item.optString("stage")
        val lines = ArrayList<String>()
        lines.add("المرحلة: " + stageName(stage))
        lines.add("صور: " + item.optInt("renders") + " — ملفات: " + item.optInt("files"))
        if (item.optInt("tests") > 0) {
            lines.add(
                "اختبارات: " + item.optInt("tests") + " — آخر واحد " +
                    (if (item.optBoolean("passed")) "نجح" else "فشل") +
                    (item.optString("note").ifBlank { "" }.let { if (it.isBlank()) "" else ": " + it })
            )
        } else {
            lines.add("اختبارات: لسه ما اشتغلت")
        }
        lines.add(
            when (stage) {
                STAGE_DESIGN -> "التالي: تعديلاتك على الصورة، وبعدها الوظايف."
                STAGE_FUNCTIONS -> "التالي: نشغّل الاختبارات."
                STAGE_TESTS -> "التالي: كلمتك إنت للبناء — مفيش بناء قبلها."
                STAGE_BUILT -> "خلص وبكلمتك."
                else -> "لسه في الأول."
            }
        )
        val text = lines.joinToString("\n")
        return BiText(text, text)
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "pipeline", "وين وصلنا",
            "بتقول مرحلة المشروع: تصميم، وظايف، اختبارات، بناء — من غير ما تسأل حد",
            ToolKind.PHONE, "pipeline",
            listOf(ToolInput("project", "text", required = false)),
            returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText = when (target) {
        "pipeline" -> state(values["project"].orEmpty().trim().ifBlank { "app" })
        else -> BiText("ما عندي أداة مراحل بهذا الاسم.", "I have no stage tool by that name.")
    }

    private fun later(current: String, candidate: String): String =
        if (rank(candidate) >= rank(current)) candidate else current

    private fun rank(stage: String): Int = when (stage) {
        STAGE_DESIGN -> 1
        STAGE_FUNCTIONS -> 2
        STAGE_TESTS -> 3
        STAGE_BUILT -> 4
        else -> 0
    }

    private fun stageName(stage: String): String = when (stage) {
        STAGE_DESIGN -> "تصميم"
        STAGE_FUNCTIONS -> "وظايف"
        STAGE_TESTS -> "اختبارات"
        STAGE_BUILT -> "بناء"
        else -> "ما بدأنا"
    }

    private const val STAGE_DESIGN = "design"
    private const val STAGE_FUNCTIONS = "functions"
    private const val STAGE_TESTS = "tests"
    private const val STAGE_BUILT = "built"
}
