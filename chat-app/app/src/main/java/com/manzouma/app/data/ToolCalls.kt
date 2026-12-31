package com.manzouma.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * A tool she named in her answer, run with the inputs she gave.
 *
 * The registry knows what a tool is; this turns her call into the one line he reads back. A
 * tool that needs his word is never run from here — it comes back as a question instead — and
 * a tool the phone does not run (the runner's jobs, the screen's actions) says so plainly
 * rather than pretending it did something.
 */
object ToolCalls {

    /** The tool she means: its own id first, then any of its names. */
    fun find(registry: ToolRegistry, name: String): ToolSpec? =
        registry.get(name.trim()) ?: ToolAsks.find(registry.all(), name)

    /**
     * True when this target has a place to run: every one of these is dispatched by [run]
     * below. A tool with no place here is the one thing the registry must never advertise.
     */
    fun handles(target: String): Boolean {
        val prefixes = listOf(
            "plan_", "accounts_", "account_", "registry_", "vault_", "style_", "sfx_",
            "voice_", "health_", "job_", "motion_", "quran_", "bg_", "pay_", "place_",
            "sign_", "call_", "browser_", "reply_", "web_search", "github_repo_", "github_push", "deps_", "jobs_parallel"
        )
        val exact = setOf(
            "pipeline", "web_shot", "project_shot", "project_checks", "project_review", "image_text", "channel_study", "account_setup", "youtube_upload",
            "decisions", "decide", "verify_claim", "ad_video", "image_generate",
            "messenger_call", "repair_start"
        )
        // These run as screen actions in ChatHost (buttons, attached file), not here.
        // Claiming them shadowed their real handlers and made them dead tools.
        val screenActions = setOf(
            "vault_ask", "vault_new", "account_setup", "youtube_upload",
            "channel_study", "image_text", "project_review"
        )
        if (target in screenActions) return false
        return target in exact || prefixes.any { target.startsWith(it) }
    }

    /** The values she gave, keyed by the tool's own input names, blanks dropped. */
    fun valuesOf(spec: ToolSpec, args: JSONObject): Map<String, String> =
        spec.inputs.mapNotNull { input ->
            val raw = args.opt(input.name) ?: return@mapNotNull null
            if (raw == JSONObject.NULL) return@mapNotNull null
            val text = if (raw is String) raw else raw.toString()
            text.takeIf { it.isNotBlank() }?.let { input.name to it }
        }.toMap()

    /** What the tool cannot run without, by name. */
    fun missing(spec: ToolSpec, values: Map<String, String>): List<String> =
        spec.inputs.filter { it.required && values[it.name].isNullOrBlank() }.map { it.name }


    /** The one missing-input line every dispatch branch shares, or null when complete. */
    private fun missingLine(spec: ToolSpec, values: Map<String, String>): BiText? {
        val missing = missing(spec, values)
        if (missing.isEmpty()) return null
        return BiText(
            "لأداة «" + spec.title + "» ناقص: " + missing.joinToString("، ") + ".",
            "The tool \"" + spec.title + "\" still needs: " + missing.joinToString(", ") + "."
        )
    }

    /** Runs the call and gives the line for him. */
    suspend fun run(
        registry: ToolRegistry,
        name: String,
        args: JSONObject,
        callKey: String = "",
        approved: Boolean = false
    ): BiText {
        val spec = find(registry, name) ?: return BiText(
            "ما عندي أداة اسمها «" + name + "».",
            "I have no tool called \"" + name + "\"."
        )
        if (spec.needs == ToolNeeds.HIS_WORD && !approved) {
            // It does not just ask in passing: the request goes into the app's own queue, so it
            // is still there when he opens the app later, with what it does and what each answer
            // means. Nothing is asked outside the app.
            val queued = DecisionQueue.add(
                kind = "approval",
                title = spec.title,
                what = spec.about,
                effect = "تشغيل أداة " + spec.id + " على جهازك أو بحسابك",
                onYes = "أشغّلها وأرجّع لك النتيجة",
                onNo = "مش هتشتغل ومفيش حاجة هتتغير",
                // Store the full invocation so approval can actually execute it later.
                payload = JSONObject()
                    .put("tool", spec.id)
                    .put("args", JSONObject(valuesOf(spec, args)))
                    .toString(),
                id = "dec-tool-" + spec.id + "-" + System.currentTimeMillis()
            )
            if (queued == null) return BiText(
                "أداة «" + spec.title + "» بتحتاج موافقتك، بس ما قدرتش أحط الطلب في قايمة قراراتك، فما اتشغّلتش.",
                "The tool \"" + spec.title + "\" needs your word, but I could not queue the request, so it did not run."
            )
            val number = queued.id
            return BiText(
                "أداة «" + spec.title + "» بتحتاج موافقتك. حطيتها في قايمة قراراتك برقم " + number +
                    " — وافقت أو رفضت من هناك، والطلب بيفضل مستنيك لحد ما تقرر.",
                "The tool \"" + spec.title + "\" needs your word. It is in your decision queue as " + number +
                    " — approve or refuse it there, and it waits for you until you decide."
            )
        }
        if (spec.kind == ToolKind.PHONE && spec.target.startsWith("plan_")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return PlanTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && (spec.target.startsWith("accounts_") || spec.target.startsWith("account_"))) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return AccountTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target.startsWith("registry_")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return RegistryTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.COMMAND) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return CommandTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target.startsWith("jobs_parallel")) {
            return ParallelJobs.run(spec.target, valuesOf(spec, args))
        }
        if (spec.kind == ToolKind.PHONE && spec.target == "deps_check") {
            return DepsTools.run(spec.target, valuesOf(spec, args))
        }
        if (spec.kind == ToolKind.PHONE && spec.target in setOf("github_repo_new", "github_push", "github_repo_remove")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return GitHubRepos.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target == "web_search") {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return WebSearch.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target.startsWith("reply_")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return ReplyEngine.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target == "pipeline") {
            return Pipeline.run(spec.target, valuesOf(spec, args))
        }
        if (spec.kind == ToolKind.PHONE &&
            (spec.target == "web_shot" || spec.target == "project_shot" || spec.target == "project_checks")
        ) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return RenderTools.run(spec.target, values, callKey)
        }
        if (spec.kind == ToolKind.PHONE && (spec.target == "decisions" || spec.target == "decide")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return DecisionTools.run(registry, spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target.startsWith("vault_")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return VaultTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target.startsWith("style_")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return StyleTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && (spec.target.startsWith("sfx_") || spec.target == "ad_video")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return if (spec.target == "ad_video") AdVideo.run(spec.target, values)
            else SoundTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target.startsWith("health_")) {
            val values = valuesOf(spec, args)
            return HealthTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target.startsWith("job_")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return JobsTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && (spec.target.startsWith("motion_") ||
                spec.target.startsWith("quran_") || spec.target == "image_generate")
        ) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return if (spec.target == "image_generate") ImageTools.run(spec.target, values)
            else if (spec.target.startsWith("quran_")) QuranVideo.run(spec.target, values)
            else MotionTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.SCREEN && spec.target.startsWith("sign_")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return SignTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target == "verify_claim") {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return VerifyLayer.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target.startsWith("bg_")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return BackgroundTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target.startsWith("pay_")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return PaymentTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.PHONE && spec.target.startsWith("place_")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return PlaceTools.run(spec.target, values)
        }
        if (spec.kind == ToolKind.SCREEN && spec.target.startsWith("browser_")) {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return BrowserTools.run(spec.target, values)
        }
        if (spec.target.startsWith("call_") || spec.target == "messenger_call") {
            val values = valuesOf(spec, args)
            missingLine(spec, values)?.let { return it }
            return CallTools.run(spec.target, values)
        }
        if (spec.kind != ToolKind.API) return BiText(
            "أداة «" + spec.title + "» مش من النوع اللي بشغّله من هون.",
            "The tool \"" + spec.title + "\" is not one I run from here."
        )
        val values = valuesOf(spec, args)
        missingLine(spec, values)?.let { return it }
        val answer = runCatching { ToolRunner.call(spec, values) }.getOrElse {
            return failureOf(spec, it)
        }
        if (!ToolRunner.looksReal(answer)) return BiText(
            "أداة «" + spec.title + "» ردّت بخطأ.",
            "The tool \"" + spec.title + "\" answered with an error."
        )
        val line = asLine(answer)
        return BiText(line, line)
    }

    /**
     * What a tool's failure says, and what it must not say.
     *
     * Leaving the screen cancels the call; that is not the tool failing, and turning it into
     * "did not answer" puts a failure line in his conversation for something he did himself.
     * Cancellation is rethrown and says nothing.
     */
    internal fun failureOf(spec: ToolSpec, error: Throwable): BiText {
        if (error is kotlinx.coroutines.CancellationException) throw error
        return BiText(
            "أداة «" + spec.title + "» ما ردّت. جرّب تاني.",
            "The tool \"" + spec.title + "\" did not answer. Try again."
        )
    }

    /**
     * The answer as a chat line.
     *
     * A JSON answer becomes key: value lines, because a brace in the thread is noise; anything
     * longer than a bubble is cut, with the cut marked rather than hidden.
     */
    fun asLine(answer: String, limit: Int = 900): String {
        val trimmed = answer.trim()
        val pretty = runCatching {
            when {
                trimmed.startsWith("{") -> {
                    val obj = JSONObject(trimmed)
                    obj.keys().asSequence().joinToString("\n") { key ->
                        key + ": " + flatten(obj.opt(key))
                    }
                }
                trimmed.startsWith("[") -> {
                    val array = JSONArray(trimmed)
                    (0 until array.length()).joinToString("\n") { flatten(array.opt(it)) }
                }
                else -> trimmed
            }
        }.getOrDefault(trimmed)
        return if (pretty.length <= limit) pretty else pretty.take(limit - 1) + "…"
    }

    private fun flatten(value: Any?): String = when (value) {
        null, JSONObject.NULL -> ""
        else -> value.toString()
    }
}
