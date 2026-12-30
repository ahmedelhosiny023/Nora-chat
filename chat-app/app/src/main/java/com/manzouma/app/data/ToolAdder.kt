package com.manzouma.app.data

import org.json.JSONObject

/**
 * Adding a tool by asking: the manifest is drafted, called once with something harmless, and
 * only a real answer puts it in the registry.
 *
 * A tool that would spend money, sign in somewhere, or send anything on his behalf is refused
 * before it is even tested — that is his rule, and it is checked here rather than trusted to
 * the model.
 */
object ToolAdder {

    data class Outcome(val installed: Boolean, val spec: ToolSpec?, val said: BiText)

    /** The words that mark a tool as needing his word before anything happens. */
    private val NEEDS_HIS_WORD = listOf(
        "pay", "payment", "purchase", "checkout", "order", "subscribe", "billing",
        "login", "sign in", "signin", "oauth", "password", "send", "email", "post a message",
        "دفع", "اشتري", "طلب", "اشتراك", "تسجيل دخول", "كلمة سر", "ابعت", "ارسل"
    )

    /** The manifest out of what the model wrote: the first JSON object in the answer. */
    fun manifestFrom(reply: String): ToolSpec? {
        val start = reply.indexOf('{')
        if (start < 0) return null
        var depth = 0
        var end = -1
        for (index in start until reply.length) {
            when (reply[index]) {
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        end = index
                        break
                    }
                }
            }
        }
        if (end < 0) return null
        val json = runCatching { JSONObject(reply.substring(start, end + 1)) }.getOrNull() ?: return null
        val spec = ToolSpec.from(json) ?: return null
        return if (spec.kind == ToolKind.RUNNER || spec.kind == ToolKind.PHONE) {
            // Only an API tool can be added from the phone; the rest needs the machine.
            spec.copy(kind = ToolKind.API)
        } else {
            spec
        }
    }

    /** True when the description itself says it spends, signs in, or sends. */
    fun needsHisWord(spec: ToolSpec): Boolean {
        val text = (spec.about + " " + spec.title + " " + spec.target).lowercase()
        return spec.needs == ToolNeeds.HIS_WORD || NEEDS_HIS_WORD.any { text.contains(it) }
    }

    /**
     * Tests one candidate and registers it only if the answer is real. [call] is passed in so
     * the decision can be tested without a network.
     */
    suspend fun install(
        registry: ToolRegistry,
        spec: ToolSpec,
        call: suspend (ToolSpec) -> String = { ToolRunner.call(it) }
    ): Outcome {
        if (needsHisWord(spec)) {
            return Outcome(
                installed = false,
                spec = null,
                said = BiText(
                    "الأداة دي بتصرف أو بتسجّل دخول أو بتبعت شي، فمش بضيفها بلا كلمتك.",
                    "That tool spends, signs in, or sends something, so I will not add it without your word."
                )
            )
        }
        val answer = runCatching { call(spec) }.getOrNull()
        if (answer == null || !ToolRunner.looksReal(answer)) {
            return Outcome(
                installed = false,
                spec = null,
                said = BiText(
                    "جربتها وما زبطت، فما ضفتها.",
                    "I tested it and it did not work, so I did not add it."
                )
            )
        }
        registry.put(spec.copy(tested = true))
        val short = answer.trim().replace(Regex("\\s+"), " ").take(120)
        return Outcome(
            installed = true,
            spec = spec,
            said = BiText(
                "جربتها وضفتها وبتشتغل. أول جواب رجع: " + short,
                "I tested it, added it, and it works. Its first answer: " + short
            )
        )
    }

    /**
     * Installing a tool that lives on GitHub — only on his word.
     *
     * The proposal is made without touching anything. This is the step after it: the machine is
     * asked to fetch a pinned commit, install it in its own environment, run it once, and report
     * what happened. It refuses on a licence that is not clearly allowed, and it refuses when
     * he has not said yes, whatever the reason.
     */
    suspend fun installFromGitHub(
        registry: ToolRegistry,
        found: ToolProposal.Found,
        saidYes: Boolean,
        commit: String,
        run: suspend (String) -> String
    ): Outcome {
        if (!saidYes) {
            return Outcome(
                installed = false,
                spec = null,
                said = BiText(
                    "ما رح أنزّلها بلا كلمتك.",
                    "It does not install without your word."
                )
            )
        }
        if (!found.licenceOk) {
            return Outcome(
                installed = false,
                spec = null,
                said = BiText(
                    "ترخيصها مش مسموح بوضوح، فما بنزّلها.",
                    "Its licence is not clearly allowed, so it does not install."
                )
            )
        }
        val answer = runCatching { run(commit) }.getOrNull()
        if (answer == null || !ToolRunner.looksReal(answer)) {
            return Outcome(
                installed = false,
                spec = null,
                said = BiText(
                    "جرّبت أنزّلها وما زبطت، فما ضفتها.",
                    "I tried to install it and it did not work, so it is not added."
                )
            )
        }
        val spec = ToolSpec(
            id = found.name.lowercase().replace(Regex("[^a-z0-9_]+"), "_").trim('_'),
            title = found.name,
            about = found.description.ifBlank { found.repo },
            kind = ToolKind.RUNNER,
            target = found.name.lowercase(),
            tested = true
        )
        registry.put(spec)
        return Outcome(installed = true, spec = spec, said = BiText("تم التنزيل وصارت أداة.", "Installed and it works."))
    }
}
