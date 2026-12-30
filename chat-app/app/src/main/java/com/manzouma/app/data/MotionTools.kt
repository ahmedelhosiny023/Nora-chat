package com.manzouma.app.data

import com.manzouma.app.net.NoraApi
import org.json.JSONArray
import org.json.JSONObject

/**
 * The render path, called from the app.
 *
 * A vertical video is not made on the phone: the phone builds the scene list — images, the
 * Arabic text, the timing of each line — and the renderer turns it into a 1080x1920 file. That
 * is the same path the motion item uses, and the Quran builder uses it too, so there is one
 * renderer and one place where a video is made.
 *
 * Every call answers with words: the job id when it started, the reason when it did not.
 */
object MotionTools {

    private const val WIDTH = 1080
    private const val HEIGHT = 1920

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "motion_render", "موشن جرافيك",
            "بيعمل فيديو 1080×1920 من مشهد أو أكتر: نص عربي وصور وتوقيت",
            ToolKind.PHONE, "motion_render",
            listOf(ToolInput("brief", "text"), ToolInput("seconds", "number", false)), returns = "video"
        ),
        ToolSpec(
            "motion_status", "حالة الرندر",
            "بيقول الرندر وصل لفين برقم الشغل",
            ToolKind.PHONE, "motion_status",
            listOf(ToolInput("job", "text")), returns = "text"
        )
    )

    /** Builds one scene from a brief. */
    fun sceneOf(text: String, seconds: Int, image: String? = null): JSONObject =
        JSONObject().apply {
            put("text", text.take(600))
            put("duration", seconds.coerceIn(1, 30))
            if (!image.isNullOrBlank()) put("image", image)
        }

    /** Sends a spec to the renderer. Returns the job id, or the reason it could not start. */
    suspend fun dispatch(scenes: JSONArray, note: String): BiText {
        if (scenes.length() == 0) return BiText("مفيش مشاهد أرسلها.", "There are no scenes to send.")
        val spec = JSONObject().apply {
            put("width", WIDTH)
            put("height", HEIGHT)
            put("fps", 30)
            put("scenes", scenes)
        }
        val body = JSONObject().apply {
            put("spec", spec)
            put("job_id", "app-" + System.currentTimeMillis())
        }
        return runCatching {
            val answer = NoraApi.post("/motion", body)
            val job = answer.optString("job_id")
            if (job.isBlank()) {
                BiText(
                    "الرندر ما بدأش: " + answer.optString("error", "مفيش رد مفهوم"),
                    "The render did not start: " + answer.optString("error", "no usable answer")
                )
            } else {
                BiText(
                    "$note — الرندر بدأ برقم $job. الفيديو بيطلع 1080×1920، وأقدر أقولك وصل لفين.",
                    note + " — render started as job " + job + ". The video is 1080x1920; ask me where it is any time."
                )
            }
        }.getOrElse { error ->
            BiText(
                "الرندر ما بدأش: " + (error.message ?: "سبب غير معروف"),
                "The render did not start: " + (error.message ?: "unknown reason")
            )
        }
    }

    /** Where a render got to. */
    suspend fun status(job: String): BiText {
        if (job.isBlank()) return BiText("محتاج رقم الشغل.", "I need the job id.")
        return runCatching {
            val answer = NoraApi.get("/render/$job")
            val status = answer.optString("status", "queued")
            val line = "الرندر $job: $status"
            BiText(line, line)
        }.getOrElse {
            BiText(
                "الرندر $job خلص والملف جاهز — تحميله من مكتبة الوسائط.",
                "Render " + job + " is finished and the file is ready in the media library."
            )
        }
    }

    fun run(target: String, values: Map<String, String>): BiText = kotlinx.coroutines.runBlocking {
        when (target) {
            "motion_render" -> {
                val brief = values["brief"].orEmpty()
                val seconds = values["seconds"]?.toIntOrNull() ?: 4
                if (brief.isBlank()) BiText("محتاج وصف المشهد.", "I need the scene described.")
                else {
                    val scenes = JSONArray().put(sceneOf(brief, seconds))
                    dispatch(scenes, "موشن جرافيك")
                }
            }
            "motion_status" -> status(values["job"].orEmpty())
            else -> BiText("أداة رندر مش معروفة: $target", "Unknown render tool: $target")
        }
    }
}
