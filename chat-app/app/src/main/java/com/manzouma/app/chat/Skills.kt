package com.manzouma.app.chat

/**
 * The routines the app has learned to run without asking the model.
 *
 * His instruction (30 Dec, from the video he sent): writing a routine costs tokens once, running
 * it costs nothing, and the model is kept for understanding and judgement. So a skill is a named
 * routine with the words that should trigger it and the command it runs; when a message matches,
 * the loop runs it instead of thinking.
 *
 * A skill never runs anything that needs his decision: money, publishing or his accounts stay
 * his. And a skill that fails is reported as a fact, not retried silently.
 */
data class Skill(
    val name: String,
    /** The words that should bring this routine up, normalized and lowercased. */
    val triggers: List<String>,
    /** The program and its arguments, exactly as it would run on this phone. */
    val command: String,
    val args: List<String> = emptyList(),
    /** How many times the same kind of task was seen before the routine was written. */
    val learnedFrom: Int = 2
)

object Skills {

    /** The routine for this message, or null when the message needs thinking. */
    fun match(text: String, skills: List<Skill>): Skill? {
        val normalized = RecordLookup.normalize(text)
        if (normalized.isBlank()) return null
        val words = normalized.split(' ').filter { it.length >= 3 }.toSet()
        return skills.firstOrNull { skill ->
            skill.triggers.any { trigger ->
                val t = RecordLookup.normalize(trigger)
                t.isNotBlank() && (normalized.contains(t) || words.containsAll(t.split(' ')))
            }
        }
    }

    /**
     * When the same kind of task has been seen enough times to be worth a routine. The app uses
     * this to decide to write one, and it says what it wrote and what it will now do without
     * asking - never silently.
     */
    fun worthLearning(seen: Int): Boolean = seen >= 2
}
