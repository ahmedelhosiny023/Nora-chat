package com.manzouma.app.data

import com.manzouma.app.chat.Intent

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Where a tool runs: on the runner, at an API, on the phone, or on the screen itself. */
enum class ToolKind(val wire: String) {
    RUNNER("runner"),
    API("api"),
    PHONE("phone"),
    SCREEN("screen"),
    // A program run with arguments, not an HTTP endpoint: yt-dlp, ffmpeg, a project script.
    COMMAND("command")
}

/** What a tool needs before it may be used without asking him first. */
enum class ToolNeeds(val wire: String) {
    NOTHING("nothing"),
    HIS_WORD("his_word")
}

/** One thing a tool takes: its name, what kind of value, and whether it is required. */
data class ToolInput(val name: String, val type: String, val required: Boolean = true)

/**
 * A tool, described once, in one file.
 *
 * The description is the same whether the tool is a call to the runner, an API on the web, an
 * action the phone performs, or an action on the screen itself: a name, what it takes, what it
 * gives back, what it needs, and where it goes. That is what lets the screen layer arrive later
 * without the app being rewritten around it.
 */
data class ToolSpec(
    val id: String,
    val title: String,
    val about: String,
    val kind: ToolKind,
    // For a runner tool the name of the tool there; for an API the method and the URL; for a
    // phone action the action's own name; for a screen action what it does on the screen.
    val target: String,
    val inputs: List<ToolInput> = emptyList(),
    val returns: String = "text",
    val needs: ToolNeeds = ToolNeeds.NOTHING,
    // True once the app has called it once and the answer was real.
    val tested: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("about", about)
        put("kind", kind.wire)
        put("target", target)
        put("returns", returns)
        put("needs", needs.wire)
        put("tested", tested)
        put(
            "inputs",
            JSONArray().apply {
                inputs.forEach { input ->
                    put(
                        JSONObject().apply {
                            put("name", input.name)
                            put("type", input.type)
                            put("required", input.required)
                        }
                    )
                }
            }
        )
    }

    companion object {
        fun from(json: JSONObject): ToolSpec? {
            val id = json.optString("id").trim()
            if (id.isBlank()) return null
            val kind = ToolKind.values().firstOrNull { it.wire == json.optString("kind") }
                ?: ToolKind.RUNNER
            val needs = ToolNeeds.values().firstOrNull { it.wire == json.optString("needs") }
                ?: ToolNeeds.NOTHING
            val inputs = json.optJSONArray("inputs")?.let { array ->
                (0 until array.length()).mapNotNull { index ->
                    array.optJSONObject(index)?.let { item ->
                        ToolInput(
                            name = item.optString("name"),
                            type = item.optString("type", "text"),
                            required = item.optBoolean("required", true)
                        )
                    }
                }
            }.orEmpty()
            return ToolSpec(
                id = id,
                title = json.optString("title", id),
                about = json.optString("about"),
                kind = kind,
                target = json.optString("target"),
                inputs = inputs,
                returns = json.optString("returns", "text"),
                needs = needs,
                tested = json.optBoolean("tested", false)
            )
        }
    }
}

/**
 * The tools the app knows, on the phone.
 *
 * One sealed file, the same way the thread, the memory and the reminders are kept. The list is
 * read at start and it is the only thing that decides what she can call: adding a tool is
 * adding its description here, and removing one is taking it out — no app update either way.
 */
class ToolRegistry(context: Context) {

    private val folder = File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
    private val file = File(folder, "tools.json")
    private val lock = Any()
    private var tools: MutableList<ToolSpec> = load()

    /** Everything she can call, the tested ones first. */
    fun all(): List<ToolSpec> = synchronized(lock) { tools.sortedByDescending { it.tested } }

    fun get(id: String): ToolSpec? = synchronized(lock) { tools.firstOrNull { it.id == id } }

    /** Adds or replaces one tool. Returns false when the description has no id. */
    fun put(spec: ToolSpec): Boolean = synchronized(lock) {
        if (spec.id.isBlank()) return false
        val index = tools.indexOfFirst { it.id == spec.id }
        if (index >= 0) tools[index] = spec else tools.add(spec)
        save()
        true
    }

    /** Marks a tool as tested, which is the only way it becomes "it works". */
    fun tested(id: String): Boolean = synchronized(lock) {
        val index = tools.indexOfFirst { it.id == id }
        if (index < 0) return false
        tools[index] = tools[index].copy(tested = true)
        save()
        true
    }

    /**
     * Brings the registry in line with the machine: anything the runner says it has and the
     * phone does not know is added as a runner tool. Nothing is ever removed here — the
     * machine's list is what it can do, not a reason to forget a tool he added himself.
     */
    fun mergeRemote(names: List<String>): Int = synchronized(lock) {
        var added = 0
        for (name in names.map { it.trim() }.filter { it.isNotBlank() }) {
            if (tools.any { it.id == name }) continue
            tools.add(
                ToolSpec(
                    id = name,
                    title = name,
                    about = "",
                    kind = ToolKind.RUNNER,
                    target = name
                )
            )
            added += 1
        }
        if (added > 0) save()
        added
    }

    fun remove(id: String): Boolean = synchronized(lock) {
        val gone = tools.removeAll { it.id == id }
        if (gone) save()
        gone
    }

    /** The tools as they go up with a message: name, what it does, what it takes. */
    /**
     * What travels with one message: only the tools this message could need. The full registry
     * stays on the phone - this is the description list, not the capability list.
     */
    fun forRequest(message: String, intent: Intent): List<String> =
        ToolChooser.choose(message, intent, all()).map { tool ->
            val inputs = tool.inputs.joinToString(", ") { it.name + ":" + it.type }
            tool.id + " — " + tool.about + (if (inputs.isBlank()) "" else " (" + inputs + ")")
        }

    fun forRequest(): List<String> = all().map { tool ->
        val inputs = tool.inputs.joinToString(", ") { it.name + ":" + it.type }
        tool.id + " — " + tool.about + (if (inputs.isBlank()) "" else " (" + inputs + ")")
    }

    /**
     * What the phone holds, with any built-in it has never seen added in.
     *
     * A registry saved before a built-in existed would otherwise never learn it: the file is
     * what is read, and a new tool in the code would stay invisible on that phone for good.
     */
    private fun load(): MutableList<ToolSpec> {
        if (!file.isFile) return builtIns()
        val text = runCatching {
            val bytes = file.readBytes()
            if (NoraCipher.isSealed(bytes)) String(NoraCipher.open(bytes), Charsets.UTF_8)
            else String(bytes, Charsets.UTF_8)
        }.getOrNull().orEmpty()
        if (text.isBlank()) return builtIns()
        val array = runCatching { JSONArray(text) }.getOrNull() ?: return builtIns()
        val saved = (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { ToolSpec.from(it) }
        }.toMutableList()
        val known = saved.map { it.id }.toSet()
        builtIns().filter { it.id !in known }.forEach { saved.add(it) }
        return saved
    }

    private fun save() {
        val array = JSONArray()
        tools.forEach { array.put(it.toJson()) }
        AtomicFile.write(file) { NoraCipher.seal(array.toString().toByteArray(Charsets.UTF_8)) }
    }

    private fun builtIns(): MutableList<ToolSpec> =
        (
            BUILT_INS + BrowserTools.SPECS + CallTools.SPECS +
                PlaceTools.SPECS + PaymentTools.SPECS + BackgroundTools.SPECS +
                SignTools.SPECS + VerifyLayer.SPECS + MotionTools.SPECS +
                QuranVideo.SPECS + ImageTools.SPECS + JobsTools.SPECS + HealthTools.SPECS +
                VoiceTools.SPECS + SoundTools.SPECS + AdVideo.SPECS + StyleTools.SPECS + VaultTools.SPECS + DecisionTools.SPECS + RegistryTools.SPECS + AccountTools.SPECS + PlanTools.SPECS + RenderTools.SPECS + Pipeline.SPECS + CommandTools.SPECS + ReplyEngine.SPECS + WebSearch.SPECS + GitHubRepos.SPECS + DepsTools.SPECS + ParallelJobs.SPECS + RepairTools.SPECS
            ).toMutableList()

    private companion object {
        /** The runner's registry, as the runner itself lists it, plus what the phone does alone. */
        val BUILT_INS: List<ToolSpec> = listOf(
            ToolSpec(
                "image_cutout", "قص الخلفية", "بيشيل الخلفية من الصورة ويطلّعها PNG شفافة",
                ToolKind.RUNNER, "image_cutout",
                listOf(ToolInput("image", "file")), returns = "image", tested = true
            ),
            ToolSpec(
                "image_upscale", "تكبير الصورة", "بيكبّر الصورة ٢× أو ٤×",
                ToolKind.RUNNER, "image_upscale",
                listOf(ToolInput("image", "file"), ToolInput("scale", "number", false)),
                returns = "image", tested = true
            ),
            ToolSpec(
                "video_cut", "قص الفيديو", "بيقص مقطع من الفيديو بمدة أو بنهاية",
                ToolKind.RUNNER, "video_cut",
                listOf(ToolInput("video", "file"), ToolInput("start", "text"), ToolInput("end", "text", false)),
                returns = "video"
            ),
            ToolSpec(
                "video_join", "ضم الفيديوهات", "بيضم ٢-٨ مقاطع في مقطع واحد",
                ToolKind.RUNNER, "video_join",
                listOf(ToolInput("videos", "files")), returns = "video"
            ),
            ToolSpec(
                "video_compress", "تصغير الفيديو", "بيصغّر حجم الفيديو بالجودة أو بالميجا",
                ToolKind.RUNNER, "video_compress",
                listOf(ToolInput("video", "file"), ToolInput("quality", "text", false)),
                returns = "video"
            ),
            ToolSpec(
                "video_convert", "تحويل صيغة الفيديو", "mp4 / webm / mov / mkv / gif",
                ToolKind.RUNNER, "video_convert",
                listOf(ToolInput("video", "file"), ToolInput("format", "text")), returns = "video"
            ),
            ToolSpec(
                "video_extract_audio", "سحب الصوت من الفيديو", "بيطلّع الصوت ملف لوحده",
                ToolKind.RUNNER, "video_extract_audio",
                listOf(ToolInput("video", "file"), ToolInput("format", "text", false)), returns = "audio"
            ),
            ToolSpec(
                "video_burn_subtitles", "حرق الترجمة", "بيحرق الترجمة على الفيديو بعربي متصل ومن اليمين",
                ToolKind.RUNNER, "video_burn_subtitles",
                listOf(ToolInput("video", "file"), ToolInput("subtitles", "file")), returns = "video"
            ),
            ToolSpec(
                "audio_transcribe", "تحويل صوت لنص", "تفريغ صوتي بالكلمة والتوقيت: SRT أو JSON أو نص",
                ToolKind.RUNNER, "audio_transcribe",
                listOf(ToolInput("audio", "file"), ToolInput("format", "text", false)),
                returns = "text", tested = true
            ),
            ToolSpec(
                "pdf_from_text", "نص لـ PDF", "بيكتب النص أو الماركداون PDF بعربي من اليمين",
                ToolKind.RUNNER, "pdf_from_text",
                listOf(ToolInput("text", "text")), returns = "file", tested = true
            ),
            ToolSpec(
                "image_to_pdf", "صور لـ PDF", "بيجمع صور في PDF، كل صورة صفحة",
                ToolKind.RUNNER, "image_to_pdf",
                listOf(ToolInput("images", "files")), returns = "file"
            ),
            ToolSpec(
                "pdf_merge", "ضم PDF", "بيضم أكتر من PDF في ملف واحد بالترتيب",
                ToolKind.RUNNER, "pdf_merge",
                listOf(ToolInput("pdfs", "files")), returns = "file"
            ),
            ToolSpec(
                "pdf_to_word", "PDF لـ Word", "بيحوّل الـ PDF لملف وورد قابل للتعديل",
                ToolKind.RUNNER, "pdf_to_word",
                listOf(ToolInput("pdf", "file")), returns = "file"
            ),
            ToolSpec(
                "word_to_pdf", "Word لـ PDF", "بيحوّل ملف وورد لـ PDF",
                ToolKind.RUNNER, "word_to_pdf",
                listOf(ToolInput("word", "file")), returns = "file"
            ),
            ToolSpec(
                "site_screenshot", "صورة من صفحة", "بيفتح صفحة عامة بمتصفح حقيقي وبياخد صورة",
                ToolKind.RUNNER, "site_screenshot",
                listOf(ToolInput("url", "text")), returns = "image"
            ),
            ToolSpec(
                "rife_interpolate", "تنعيم الحركة", "بيزيد الإطارات أو بيعمل سلو موشن ناعم",
                ToolKind.RUNNER, "rife_interpolate",
                listOf(ToolInput("video", "file")), returns = "video"
            ),
            ToolSpec(
                "auto_editor", "قص السكوت", "بيقصل السكوت والوقت الميت من مقطع كلام",
                ToolKind.RUNNER, "auto_editor",
                listOf(ToolInput("video", "file")), returns = "video"
            ),
            // What the phone does by itself, with no service at all.
            ToolSpec(
                "image_resize", "تصغير صورة", "بيصغّر الصورة على الجهاز بلا خدمة",
                ToolKind.PHONE, "image_resize",
                listOf(ToolInput("image", "file"), ToolInput("width", "number")),
                returns = "image", tested = true
            ),
            ToolSpec(
                "write_docx", "ملف وورد", "بيكتب الجواب ملف Word على الجهاز",
                ToolKind.PHONE, "write_docx",
                listOf(ToolInput("text", "text")), returns = "file", tested = true
            ),
            ToolSpec(
                "write_pdf", "ملف PDF", "بيكتب الجواب PDF على الجهاز",
                ToolKind.PHONE, "write_pdf",
                listOf(ToolInput("text", "text")), returns = "file", tested = true
            ),
            ToolSpec(
                "write_pptx", "عرض تقديمي", "بيكتب الجواب عرض تقديمي PowerPoint على الجهاز، شريحة لكل جزء",
                ToolKind.PHONE, "write_pptx",
                listOf(ToolInput("text", "text")), returns = "file", tested = true
            ),
            ToolSpec(
                "remember", "احفظ", "بتحفظ حقيقة عنك على التلفون وعلى الدريف",
                ToolKind.PHONE, "remember",
                listOf(ToolInput("text", "text")), returns = "text", tested = true
            ),
            ToolSpec(
                "remind", "فكّرني", "بتضبط منبّه على التلفون بالوقت اللي بتحدده",
                ToolKind.PHONE, "remind",
                listOf(ToolInput("text", "text"), ToolInput("at", "time")),
                returns = "text", tested = true
            ),
            // The phone's own data: no link, no key, no service. Just a permission.
            ToolSpec(
                "contacts_search", "دوّري بجهات الاتصال", "بتدوّر باسم أو رقم بين جهات الاتصال على التلفون",
                ToolKind.PHONE, "contacts_search",
                listOf(ToolInput("query", "text")), returns = "text", tested = true
            ),
            ToolSpec(
                "device_agenda", "شو عندي بالتقويم", "بترجّع مواعيد التقويم اللي على التلفون للأيام الجاية",
                ToolKind.PHONE, "device_agenda",
                listOf(ToolInput("days", "number", required = false)), returns = "text", tested = true
            ),
            // The vault: a password typed once on the worker's page, never in the chat.
            ToolSpec(
                "vault_ask", "اطلب كلمة سر", "بتبعت زر آمن للخزنة، وإنت بتكتب كلمة السر على صفحة المشغّل مرة وحدة",
                ToolKind.PHONE, "vault_ask",
                listOf(ToolInput("label", "text"), ToolInput("kind", "text", required = false)),
                returns = "text", tested = true
            ),
            ToolSpec(
                "vault_new", "كلمة سر جديدة", "بتولّد كلمة سر قوية وبتخزنها، وبتعطيك رابط نسخ مرة وحدة",
                ToolKind.PHONE, "vault_new",
                listOf(ToolInput("label", "text")), returns = "text", tested = true
            ),
            // The project she writes, file by file. No page, no control: it is all asking.
            ToolSpec(
                "project_write", "اكتبي ملف", "بتكتب أو بتستبدل ملف داخل المشروع",
                ToolKind.PHONE, "project_write",
                listOf(ToolInput("path", "text"), ToolInput("text", "text")),
                returns = "text", tested = true
            ),
            ToolSpec(
                "account_setup", "جهّز حساب أو صفحة",
                "بتفتح صفحة التسجيل الرسمية للمنصة وتملا اللي تعرفه، وبتوقف عند كود التحقق " +
                    "اللي بييجي على تليفونك أو إيميلك — ده بتكتبه إنت",
                ToolKind.PHONE, "account_setup", listOf(ToolInput("platform", "text")), returns = "text"
            ),
            ToolSpec(
                "youtube_upload", "ارفع فيديو على يوتيوب",
                "بترفع الفيديو على قناتك بموافقة جوجل بتاعتك، وبترجّع لينك الفيديو — ولو الصلاحية " +
                    "مش مغطية الرفع بتقول كده صريح بدل ما تقول اترفع",
                ToolKind.PHONE, "youtube_upload",
                listOf(ToolInput("title", "text"), ToolInput("privacy", "text", required = false)),
                returns = "text"
            ),
            ToolSpec(
                "channel_study", "درس القناة",
                "بتقرا بوستات القناة وأرقامها، وبتقيس كل فيديو على وسيط القناة نفسها مش على قناة تانية، " +
                    "وبتقول اللي عمل ضعف الوسيط واللي عمل نصه، والعناوين الطويلة والمتكررة، " +
                    "ولو أديتها تصدير الـretention بتقول الناس سابتك في أي ثانية",
                ToolKind.PHONE, "channel_study",
                listOf(ToolInput("channel", "text"), ToolInput("retention", "text", required = false)),
                returns = "text"
            ),
            ToolSpec(
                "voice_talk", "ابعت الجواب بصوت",
                "بتحوّل جوابها لرسالة صوتية تسمعها — الكلام بيفضل في المحادثة زي ما هو، والصوت بيوصل " +
                    "جنبه. دي اللي بتستخدمها لما يقول «بصوتك» أو «عايز أسمعك»",
                ToolKind.PHONE, "voice_talk", emptyList(), returns = "file"
            ),
            ToolSpec(
                "voice_live", "اتكلم معاها بصوتك",
                "بتفتح حلقة كلام حية: بتسمعك وأنت بتتكلم، بتحوّل صوتك لكلام، وبترد عليك بصوتها — " +
                    "من غير ما تسجّل وتقف وتستنى. لو قلت «قفل» بتقفل",
                ToolKind.PHONE, "voice_live", listOf(ToolInput("action", "text", required = false)), returns = "text"
            ),
            ToolSpec(
                "image_text", "اقرا النص من صورة",
                "بتقرا النص اللي في صورة على التلفون نفسه، من غير نت ومن غير مفتاح، " +
                    "وترجّع لك الكلام اللي فيها سطر ورا سطر",
                ToolKind.PHONE, "image_text", listOf(ToolInput("image", "file", required = false)), returns = "text"
            ),
            ToolSpec(
                "project_review", "مراجعة أمنية وكود",
                "بتقرا ملفات المشروع اللي على التلفون، وبتدوّر على مفاتيح مكتوبة وروابط من غير تشفير " +
                    "وأبواب مفتوحة، وبتكتب لك مراجعة مكتوبة: إيه اللي قريته، وإيه اللي لقيته وفي أي سطر، " +
                    "وإيه اللي مش بتقدر تفحصه من هنا",
                ToolKind.PHONE, "project_review", emptyList(), returns = "text"
            ),
            ToolSpec(
                "project_read", "اقرأي ملف", "بترجّع محتوى ملف من المشروع",
                ToolKind.PHONE, "project_read",
                listOf(ToolInput("path", "text")), returns = "text", tested = true
            ),
            ToolSpec(
                "project_list", "ملفات المشروع", "بتعدّد ملفات المشروع بمساراتها",
                ToolKind.PHONE, "project_list", returns = "text", tested = true
            ),
            ToolSpec(
                "project_zip", "جهّزي المشروع", "بتضغط المشروع بملف واحد جاهز للبناء",
                ToolKind.PHONE, "project_zip", returns = "file", tested = true
            ),
            // Her own answer becomes a file: the code she just wrote, written as it is.
            ToolSpec(
                "write_answer", "اكتبي جوابك بملف", "بتاخد آخر جواب كتبته وبتحطه بملف بالمشروع",
                ToolKind.PHONE, "write_answer",
                listOf(ToolInput("path", "text")), returns = "text", tested = true
            ),
            // A video he sends: frames plus words, not the video itself.
            ToolSpec(
                "video_brief", "ملخّص فيديو", "بتاخد لقطات من الفيديو ومعها الكلام بدل ما ترفع الفيديو",
                ToolKind.PHONE, "video_brief",
                listOf(ToolInput("video", "file")), returns = "image", tested = true
            ),
            // The screen, drawn off-device before it is built. Compose only: an activity
            // screen is refused honestly rather than faked.
            ToolSpec(
                "android_screenshots", "صورة من الشاشة", "بترسم شاشة Compose بصورة قبل البناء",
                ToolKind.RUNNER, "android_screenshots",
                listOf(
                    ToolInput("source", "file"),
                    ToolInput("composable", "text", required = false),
                    ToolInput("package", "text", required = false),
                    ToolInput("app_name", "text", required = false),
                    ToolInput("min_sdk", "number", required = false),
                    ToolInput("target_sdk", "number", required = false)
                ),
                returns = "image"
            ),
            // Sheets: a table she writes on the phone, and the machine's own spreadsheet tools.
            ToolSpec(
                "write_xlsx", "جدول Excel", "بتكتب جدول على التلفون بملف xlsx يفتح على أي حاسبة",
                ToolKind.PHONE, "write_xlsx",
                listOf(ToolInput("text", "text")), returns = "file", tested = true
            ),
            ToolSpec(
                "sheet_write", "جدول على المشغّل", "بتكتب جدول بمكتبة openpyxl على المشغّل",
                ToolKind.RUNNER, "sheet_write",
                listOf(ToolInput("source", "file", required = false), ToolInput("text", "text", required = false)),
                returns = "file"
            ),
            ToolSpec(
                "sheet_edit", "تعديل جدول", "بتعدّل خلايا جدول موجود",
                ToolKind.RUNNER, "sheet_edit",
                listOf(ToolInput("source", "file"), ToolInput("text", "text")), returns = "file"
            ),
            ToolSpec(
                "sheet_read", "قراءة جدول", "بتقرأ جدول وترجّع اللي فيه",
                ToolKind.RUNNER, "sheet_read",
                listOf(ToolInput("source", "file")), returns = "text"
            ),
            // The site she writes: files, then a picture of the page. Publishing is his word,
            // not a tool — there is no tool here that can put a link live.
            ToolSpec(
                "site_write", "اكتبي صفحة", "بتكتب أو بتستبدل ملف في الموقع",
                ToolKind.PHONE, "site_write",
                listOf(ToolInput("path", "text"), ToolInput("text", "text")),
                returns = "text", tested = true
            ),
            ToolSpec(
                "site_read", "اقرأي صفحة", "بترجّع محتوى ملف من الموقع",
                ToolKind.PHONE, "site_read",
                listOf(ToolInput("path", "text")), returns = "text", tested = true
            ),
            ToolSpec(
                "site_list", "ملفات الموقع", "بتعدّد ملفات الموقع",
                ToolKind.PHONE, "site_list", returns = "text", tested = true
            ),
            ToolSpec(
                "site_preview", "معاينة الموقع", "بتصوّر الصفحة بعرض تلفون وترجّع الصورة",
                ToolKind.RUNNER, "site_preview",
                listOf(ToolInput("source", "file")), returns = "image"
            ),
            // Building an app: the source tree goes up, the APK comes back as a file.
            ToolSpec(
                "android_build", "بناء تطبيق", "بياخد مجلد مشروع أندرويد ويرجّع APK جاهز للتركيب",
                ToolKind.RUNNER, "android_build",
                listOf(
                    ToolInput("source", "file"),
                    // Sent as the job's params, and only when he or she names them: the
                    // template decides the rest.
                    ToolInput("package", "text", required = false),
                    ToolInput("app_name", "text", required = false),
                    ToolInput("min_sdk", "number", required = false),
                    ToolInput("target_sdk", "number", required = false)
                ),
                returns = "file"
            ),
            // The app's own pages. She opens one by asking; there is no button for it.
            ToolSpec(
                "open_memory", "افتحي الذاكرة", "بتفتح صفحة الذاكرة",
                ToolKind.SCREEN, "memory", tested = true
            ),
            ToolSpec(
                "open_reminders", "افتحي التذكيرات", "بتفتح صفحة التذكيرات",
                ToolKind.SCREEN, "reminders", tested = true
            ),
            ToolSpec(
                "open_media", "افتحي الوسائط", "بتفتح مكتبة الوسائط",
                ToolKind.SCREEN, "media", tested = true
            ),
            ToolSpec(
                "open_topics", "افتحي المواضيع", "بتفتح صفحة المواضيع",
                ToolKind.SCREEN, "topics", tested = true
            ),
            ToolSpec(
                "open_settings", "افتحي الإعدادات", "بتفتح صفحة الإعدادات",
                ToolKind.SCREEN, "settings", tested = true
            ),
            ToolSpec(
                "close_page", "اقفلي الصفحة", "بتقفل الصفحة المفتوحة",
                ToolKind.SCREEN, "close", tested = true
            )
        )
    }
}
