package com.manzouma.app.data

import com.manzouma.app.net.NoraApi
import org.json.JSONObject

/**
 * The council: several models behind one door.
 *
 * The worker holds one OpenRouter key and answers `/council` with `{model, prompt}` in and
 * `{reply}` out. The app names the model by its OpenRouter id and never holds a provider key.
 *
 * The rule that matters: a model that is not reachable is said out loud, by name, and the
 * chain stops. Falling back to another model would hand him an answer he believes came from
 * Claude when it did not.
 */
object Council {

    const val PATH = "/council"

    /**
     * The free seats, as the route actually answered them.
     *
     * Every id ends in `:free` or is the safety seat, and the app refuses anything else before
     * a call is made — the server refuses them too, so a paid model cannot be charged by
     * accident. Two ids are deliberately absent: they 429 on free capacity, and one is listed
     * but not served.
     */
    const val MAIN = "nvidia/nemotron-3.5-lightning:free"      // 1M context
    const val VISION = "google/gemma-4-31b-it:free"             // 1M, takes images
    const val FLINT = "recursive/flint-v1.1:free"
    const val VISION_BIG = "nvidia/nemotron-3.5-super-vl:free"  // takes images
    const val SMALL = "liquid/lfm-3-1.7b:free"                  // small and fast
    const val INTELLECT = "prime-intellect/intellect-4:free"
    const val SAFETY = "openrouter/free"                        // always resolves to something free

    /** The seats, in the order a chain falls back through them when a seat is busy. */
    val SEATS = listOf(MAIN, FLINT, INTELLECT, VISION, VISION_BIG, SMALL, SAFETY)

    /** A model the app is allowed to ask: free, by its own id. */
    fun isFree(model: String): Boolean =
        model == SAFETY || model.endsWith(":free")

    sealed interface Answer {
        data class Said(val reply: String) : Answer
        data class Missing(val model: String, val why: String) : Answer
        // Free capacity is busy: normal, and not something to retry in a loop.
        data class Busy(val model: String) : Answer
        // A paid id never gets as far as a call.
        data class NotFree(val model: String) : Answer
    }

    /** Asks one model. Never invents a reply: a refusal comes back as a refusal. */
    suspend fun ask(model: String, prompt: String): Answer {
        if (!isFree(model)) return Answer.NotFree(model)
        if (!AppConfig.isConfigured) {
            return Answer.Missing(model, "no server configured")
        }
        val body = JSONObject().apply {
            put("model", model)
            put("prompt", prompt)
        }
        val reply = runCatching { NoraApi.post(PATH, body) }.getOrElse { error ->
            // 429 on a free seat is capacity, not a fault: one sentence, and no retry.
            val code = (error as? NoraApi.HttpException)?.code
            return if (code == 429) Answer.Busy(model) else Answer.Missing(model, error.message ?: "no answer")
        }
        val said = reply.optString("reply").trim()
        if (said.isNotBlank()) return Answer.Said(said)
        val why = reply.optString("error").ifBlank { "model_unavailable" }
        return Answer.Missing(model, why)
    }

    /** What he reads when a free seat is busy. No loop, no second try behind his back. */
    fun busyText(model: String): BiText = BiText(
        "الموديل «" + model + "» مشغول دلوقتي — النسخة المجانية عليها طلبات كتير. جرّب بعد شوية.",
        "The model \"" + model + "\" is busy right now — the free capacity is in demand. Try again in a little while."
    )

    /** What he reads when an id is not free: the app never asks it, so nothing is charged. */
    fun notFreeText(model: String): BiText = BiText(
        "الموديل «" + model + "» مش من النسخ المجانية، فما بستخدمه.",
        "The model \"" + model + "\" is not one of the free seats, so I do not use it."
    )

    /** What he reads when the model he named is not there. The name is in the sentence. */
    fun missingText(model: String): BiText = BiText(
        "الموديل «" + model + "» مش متاح دلوقتي، فما رح أكمل بموديل تاني من غير ما تقول.",
        "The model \"" + model + "\" is not available right now, so I will not carry on with another one without telling you."
    )
}
