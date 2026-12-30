package com.manzouma.app.data

/**
 * A chain: one step's answer becomes the next step's input, with nobody copying and pasting.
 *
 * The steps are the things the app already does — ask a model, write the answer to a file,
 * zip it, build it, render it, publish it. What is new is only the wiring between them: the
 * text a model returns is the text the next step is given, and the file a step writes is the
 * file the next step reads.
 *
 * The rules that keep a chain honest are the same as everywhere else in the app: a step that
 * says it worked is checked, a publish is never a step that runs by itself, and a chain that
 * fails stops where it failed instead of continuing on a broken input.
 */
object Chain {

    /** One step. [input] is what the step before it produced. */
    sealed interface Step {
        data class Ask(val prompt: String) : Step
        data class Write(val path: String) : Step
        data object Zip : Step
        data object Build : Step
        data object Preview : Step
    }

    data class Plan(val steps: List<Step>) {
        val asks: Int get() = steps.count { it is Step.Ask }
        val writes: Int get() = steps.count { it is Step.Write }
        val builds: Int get() = steps.count { it is Step.Build }
    }

    /** A prompt with the previous answer in it. «{input}» is where the answer goes. */
    fun fill(template: String, input: String): String =
        if (template.contains("{input}")) template.replace("{input}", input) else template + "\n\n" + input

    /**
     * A plan is only valid when every step has something to receive.
     *
     * The first step must be an ask — there is nothing before it to write or build — and a
     * plan with no build, no preview and no write does nothing at all.
     */
    fun valid(plan: Plan): Boolean {
        if (plan.steps.isEmpty()) return false
        if (plan.steps.first() !is Step.Ask) return false
        return plan.steps.any { it is Step.Write || it is Step.Build || it is Step.Preview }
    }

    /** What a chain says when it is not runnable, so the failure is readable. */
    fun why(plan: Plan): BiText? = when {
        plan.steps.isEmpty() -> BiText("ما في خطوات.", "There are no steps.")
        plan.steps.first() !is Step.Ask -> BiText(
            "أول خطوة لازم تكون سؤال لموديل، ما في شي قبلها.",
            "The first step has to be a question to a model; there is nothing before it."
        )
        !valid(plan) -> BiText(
            "الخطوات ما بتعمل شي: ما في كتابة ولا بناء ولا معاينة.",
            "The steps do nothing: no write, no build, no preview."
        )
        else -> null
    }

    /** The models a step may ask. The worker holds one key; the phone only names them. */
    enum class Model(val wire: String) {
        MAIN(Council.MAIN),
        VISION(Council.VISION),
        SMALL(Council.SMALL),
        SAFETY(Council.SAFETY)
    }

    /**
     * A step whose model is not there stops the chain, and says which one.
     *
     * A silent fallback would hand him an answer he believes came from one model when it came
     * from another. That is worse than stopping, so there is no fallback at all.
     */
    fun stoppedFor(model: Model, answer: Council.Answer): BiText? = when (answer) {
        is Council.Answer.Said -> null
        is Council.Answer.Missing -> Council.missingText(model.wire)
        is Council.Answer.Busy -> Council.busyText(model.wire)
        is Council.Answer.NotFree -> Council.notFreeText(model.wire)
    }

    /**
     * A code answer arrives inside prose and fences. This takes the code out of it, so what
     * gets written to a file is code and not a paragraph about code.
     */
    fun codeOf(answer: String): String {
        val fences = Regex("```[a-zA-Z0-9+#]*\\n([\\s\\S]*?)```").findAll(answer).toList()
        if (fences.isEmpty()) return answer.trim()
        return fences.joinToString("\n") { it.groupValues[1].trimEnd() }.trim()
    }
}
