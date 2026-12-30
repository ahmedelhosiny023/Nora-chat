package com.manzouma.app.data

import com.manzouma.app.net.MediaApi
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId

/**
 * What the phone does about one tool call from her.
 *
 * Every tool the registry advertises has to land somewhere here, or it is a tool that cannot
 * be reached — which is worse than no tool at all. The four kinds are decided apart: an API
 * tool is a call, a phone tool is something the phone already knows how to do, a screen tool
 * opens one of the app's own pages, and a runner tool is the machine's job, not the phone's.
 */
sealed interface ToolAct {
    data class Remember(val text: String) : ToolAct
    data class Remind(val text: String, val at: Long?) : ToolAct
    // The phone's own people: read here, never sent anywhere to be looked up.
    data class Contacts(val query: String) : ToolAct
    // The phone's own days.
    data class Agenda(val days: Int) : ToolAct
    // The vault: a secure page for a password he types himself, or a new one made for him.
    data class VaultAsk(val label: String, val kind: String) : ToolAct
    data class VaultNew(val label: String) : ToolAct
    data class WriteDocument(val text: String, val pdf: Boolean) : ToolAct
    // A presentation: the same words, as slides.
    data class WriteSlides(val text: String) : ToolAct
    data class OpenPage(val page: String) : ToolAct
    data class Images(val name: String, val args: JSONObject) : ToolAct
    data class CallApi(val spec: ToolSpec, val values: Map<String, String>) : ToolAct
    // A job on the machine: the file goes up, the result comes back as a message.
    data class RunJob(val spec: ToolSpec, val params: JSONObject) : ToolAct
    // The project she writes: one file at a time, read back before it is changed.
    data class ProjectWrite(val path: String, val text: String) : ToolAct
    data class ProjectRead(val path: String) : ToolAct
    object ProjectReviewAct : ToolAct
    object ImageTextAct : ToolAct
    data class VoiceTalk(val action: String) : ToolAct
    // Her answer, spoken: the words stay in the thread and the sound arrives beside them.
    data object SpeakReply : ToolAct
    data class ChannelStudyAct(val channel: String, val retention: String) : ToolAct
    data class AccountSetupAct(val platform: String) : ToolAct
    data class YouTubeUploadAct(val title: String, val privacy: String) : ToolAct
    data object ProjectList : ToolAct
    data object ProjectZip : ToolAct
    // The site: same files, its own tools, and a preview that is a picture of the page.
    data class SiteWrite(val path: String, val text: String) : ToolAct
    data class SiteRead(val path: String) : ToolAct
    data object SiteList : ToolAct
    data object SitePreview : ToolAct
    // A table written on the phone: no round trip, and the file is checked before it is sent.
    data class WriteSheet(val text: String) : ToolAct
    // A video he sent: frames plus words, so the model reads a picture instead of a download.
    data object VideoBriefAct : ToolAct
    // Her last answer, written into a file: the chain from words to code with no copy-paste.
    data class WriteAnswer(val path: String) : ToolAct
    data class Refused(val said: BiText) : ToolAct
}

object ToolActs {

    /** The pages the app can open for her. «close» shuts whichever one is open. */
    val PAGES = setOf("memory", "reminders", "media", "topics", "settings", "close")

    /** Decides what a call means, without doing any of it. */
    fun plan(
        registry: ToolRegistry,
        name: String,
        args: JSONObject,
        hasFile: Boolean = false
    ): ToolAct {
        val spec = ToolCalls.find(registry, name) ?: return ToolAct.Refused(
            // A connector that cannot work here is refused in its own words, not with a
            // missing-tool line that leaves him wondering why it will not run.
            ConnectorCatalog.refusalForTool(name)
                ?: BiText("ما عندي أداة اسمها «" + name + "».", "I have no tool called \"" + name + "\".")
        )
        if (spec.needs == ToolNeeds.HIS_WORD) return ToolAct.Refused(
            BiText(
                "أداة «" + spec.title + "» بتحتاج موافقتك قبل ما أشتغلها. أشتغّلها؟",
                "The tool \"" + spec.title + "\" needs your word before it runs. Shall I?"
            )
        )
        return when (spec.kind) {
            ToolKind.API -> {
                val values = ToolCalls.valuesOf(spec, args)
                val missing = ToolCalls.missing(spec, values)
                if (missing.isNotEmpty()) {
                    ToolAct.Refused(
                        BiText(
                            "لأداة «" + spec.title + "» ناقص: " + missing.joinToString("، ") + ".",
                            "The tool \"" + spec.title + "\" still needs: " + missing.joinToString(", ") + "."
                        )
                    )
                } else {
                    ToolAct.CallApi(spec, values)
                }
            }
            // A command runs where a program can actually run: the runner, not the phone.
            ToolKind.COMMAND -> ToolAct.CallApi(spec, values = ToolCalls.valuesOf(spec, args))
            ToolKind.PHONE -> phoneAct(spec, args)
            ToolKind.SCREEN -> if (ToolCalls.handles(spec.target)) {
                ToolAct.CallApi(spec, values = ToolCalls.valuesOf(spec, args))
            } else if (spec.target in PAGES) {
                ToolAct.OpenPage(spec.target)
            } else {
                ToolAct.Refused(
                    BiText(
                        "أداة «" + spec.title + "» بتشير لصفحة مش موجودة.",
                        "The tool \"" + spec.title + "\" points at a page that does not exist."
                    )
                )
            }
            ToolKind.RUNNER -> {
                // A runner tool takes a file up and gives a file back. Without the file there
                // is nothing to start, so it asks for it instead of starting an empty job.
                // A sheet written from words alone does not need the machine: the phone
                // writes it, checks it, and it arrives as a file straight away.
                if (spec.target == "sheet_write" && !hasFile) {
                    val text = args.optString("text")
                    if (text.isNotBlank()) return ToolAct.WriteSheet(text)
                }
                val wantsFile = spec.inputs.any { it.type == "file" || it.type == "files" }
                if (wantsFile && !hasFile) {
                    ToolAct.Refused(
                        BiText(
                            "أداة «" + spec.title + "» بتحتاج الملف معها. ابعتلي الملف وأنا بشتغلها.",
                            "The tool \"" + spec.title + "\" needs the file with it. Send it and I will run it."
                        )
                    )
                } else {
                    ToolAct.RunJob(spec, paramsOf(spec, args))
                }
            }
        }
    }

    /** The job's own settings: everything she gave that is not the file itself. */
    fun paramsOf(spec: ToolSpec, args: JSONObject): JSONObject = JSONObject().apply {
        args.keys().forEach { key ->
            val input = spec.inputs.firstOrNull { it.name == key }
            if (input == null || (input.type != "file" && input.type != "files")) {
                put(key, args.opt(key))
            }
        }
    }

    /** The phone's own tools: the picture ones, the memory, the reminder, the two documents. */
    private fun phoneAct(spec: ToolSpec, args: JSONObject): ToolAct {
        // The plans, the accounts, the registry and the vault are run by ToolCalls, not by a
        // screen: they go through the same call path as everything else.
        if (ToolCalls.handles(spec.target)) {
            return ToolAct.CallApi(spec, values = ToolCalls.valuesOf(spec, args))
        }
        return phoneActOf(spec, args)
    }

    private fun phoneActOf(spec: ToolSpec, args: JSONObject): ToolAct = when (spec.target) {
        in MediaApi.appTools -> ToolAct.Images(spec.target, args)
        "remember" -> {
            val text = args.optString("text").trim()
            if (text.isBlank()) {
                ToolAct.Refused(BiText("قولّي شو بدك أحفظ.", "Tell me what to keep."))
            } else {
                ToolAct.Remember(text)
            }
        }
        "remind" -> {
            val text = args.optString("text").trim()
            if (text.isBlank()) {
                ToolAct.Refused(BiText("فكّرتك بإيه؟", "Remind you of what?"))
            } else {
                ToolAct.Remind(text, momentOf(args.opt("at")))
            }
        }
        "contacts_search" -> {
            val query = args.optString("query").trim()
            if (query.isBlank()) {
                ToolAct.Refused(BiText("بدك أدوّر على مين؟", "Who should I look for?"))
            } else {
                ToolAct.Contacts(query)
            }
        }
        "vault_ask" -> {
            val label = args.optString("label").trim()
            if (label.isBlank()) {
                ToolAct.Refused(BiText("لأي حساب؟", "For which account?"))
            } else {
                ToolAct.VaultAsk(label, args.optString("kind", "login").ifBlank { "login" })
            }
        }
        "vault_new" -> {
            val label = args.optString("label").trim()
            if (label.isBlank()) {
                ToolAct.Refused(BiText("لأي حساب؟", "For which account?"))
            } else {
                ToolAct.VaultNew(label)
            }
        }
        "device_agenda" -> {
            val days = args.optInt("days", 7).let { if (it <= 0) 7 else it.coerceAtMost(31) }
            ToolAct.Agenda(days)
        }
        "project_write" -> {
            val path = args.optString("path").trim()
            if (path.isBlank()) {
                ToolAct.Refused(BiText("أي ملف بدك أكتبه؟", "Which file should I write?"))
            } else {
                ToolAct.ProjectWrite(path, args.optString("text"))
            }
        }
        "project_review" -> ToolAct.ProjectReviewAct
        "image_text" -> ToolAct.ImageTextAct
        // Live talk is its own tool now. «voice_talk» is the answer spoken, which is what he
        // means when he asks for a voice reply; the live loop keeps its own name.
        "voice_live" -> ToolAct.VoiceTalk(args.optString("action", "start").trim().lowercase())
        "voice_talk" -> ToolAct.SpeakReply
        "account_setup" -> {
            val platform = args.optString("platform").trim()
            if (platform.isBlank()) {
                ToolAct.Refused(BiText("أي منصة؟ اكتب اسمها وأنا أفتح صفحة التسجيل.", "Which platform? Name it and I open the sign-up page."))
            } else {
                ToolAct.AccountSetupAct(platform)
            }
        }
        "youtube_upload" -> ToolAct.YouTubeUploadAct(
            args.optString("title").trim(),
            args.optString("privacy", "private").trim().ifBlank { "private" }
        )
        "channel_study" -> {
            val channel = args.optString("channel").trim()
            if (channel.isBlank()) {
                ToolAct.Refused(BiText("أي قناة أدرس؟ اكتب اسمها أو لينكها.", "Which channel should I study? Give me its name or link."))
            } else {
                ToolAct.ChannelStudyAct(channel, args.optString("retention"))
            }
        }
        "project_read" -> {
            val path = args.optString("path").trim()
            if (path.isBlank()) {
                ToolAct.Refused(BiText("أي ملف بدك أقرأه؟", "Which file should I read?"))
            } else {
                ToolAct.ProjectRead(path)
            }
        }
        // The tools added tonight: a picture of a page, a project's pictures and checks, a
        // link done by the app, and the stage of a project. All of them run through ToolCalls.
        in setOf("web_shot", "project_shot", "project_checks", "pipeline") ->
            ToolAct.CallApi(spec, values = ToolCalls.valuesOf(spec, args))
        "site_write" -> {
            val path = args.optString("path").trim()
            if (path.isBlank()) {
                ToolAct.Refused(BiText("أي ملف بدك أكتبه؟", "Which file should I write?"))
            } else {
                ToolAct.SiteWrite(path, args.optString("text"))
            }
        }
        "site_read" -> {
            val path = args.optString("path").trim()
            if (path.isBlank()) {
                ToolAct.Refused(BiText("أي ملف بدك أقرأه؟", "Which file should I read?"))
            } else {
                ToolAct.SiteRead(path)
            }
        }
        "write_xlsx" -> {
            val text = args.optString("text")
            if (text.isBlank()) {
                ToolAct.Refused(BiText("أي جدول بدك أكتبه؟", "What should the sheet say?"))
            } else {
                ToolAct.WriteSheet(text)
            }
        }
        "write_answer" -> {
            val path = args.optString("path").trim()
            if (path.isBlank()) {
                ToolAct.Refused(BiText("أي ملف بدك أكتب فيه جوابي؟", "Which file should my answer go into?"))
            } else {
                ToolAct.WriteAnswer(path)
            }
        }
        "video_brief" -> ToolAct.VideoBriefAct
        "site_list" -> ToolAct.SiteList
        "site_preview" -> ToolAct.SitePreview
        "project_list" -> ToolAct.ProjectList
        "project_zip" -> ToolAct.ProjectZip
        "write_docx" -> ToolAct.WriteDocument(args.optString("text"), pdf = false)
        "write_pdf" -> ToolAct.WriteDocument(args.optString("text"), pdf = true)
        "write_pptx" -> ToolAct.WriteSlides(args.optString("text"))
        else -> ToolAct.Refused(
            BiText(
                "أداة «" + spec.title + "» مش مربوطة بشي بيعمله التلفون.",
                "The tool \"" + spec.title + "\" is not wired to anything the phone does."
            )
        )
    }

    /**
     * The moment she named, as milliseconds.
     *
     * Three shapes reach here: milliseconds, seconds (a model often sends seconds), and a
     * date written out. Anything else is null, and the app asks rather than guessing a time.
     */
    fun momentOf(value: Any?): Long? {
        if (value == null || value == JSONObject.NULL) return null
        if (value is Number) return normalise(value.toLong())
        val text = value.toString().trim()
        if (text.isEmpty()) return null
        text.toLongOrNull()?.let { return normalise(it) }
        return runCatching { OffsetDateTime.parse(text).toInstant().toEpochMilli() }.getOrNull()
            ?: runCatching {
                LocalDateTime.parse(text).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrNull()
            ?: runCatching {
                LocalDate.parse(text).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            }.getOrNull()
    }

    /** Seconds and milliseconds both arrive as plain numbers; a date is never below 10^12. */
    private fun normalise(raw: Long): Long = if (raw < 1_000_000_000_000L) raw * 1000 else raw
}
