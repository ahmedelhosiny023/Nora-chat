package com.manzouma.app.data

/**
 * What the app knows about itself, as facts it can be asked about.
 *
 * His rule, twice tonight: nothing about its own abilities may be described unless it comes
 * from real state. So the numbers travel with the message - how many tools the registry really
 * holds, whether the voice can actually speak right now, how many facts it remembers - and an
 * answer about itself is built from these instead of from a guess.
 *
 * This is a block of facts, not a sentence: the wording is hers, the numbers are ours.
 */
object SelfFacts {

    fun of(
        toolCount: Int,
        voiceReady: Boolean,
        memoryCount: Int,
        connected: List<String>,
        // The three facts that stop her guessing about the voice: whether the model files are
        // on the phone at all, which voice he has selected, and whether the engine is loaded.
        voiceModel: String = "",
        voiceSelected: String = "",
        voiceEngine: String = ""
    ): Map<String, String> = linkedMapOf(
        "tools_total" to toolCount.toString(),
        "voice_ready" to if (voiceReady) "true" else "false",
        "voice_note" to if (voiceReady) "" else "الصوت مش جاهز على الموبايل دلوقتي",
        "voice_model" to voiceModel,
        "voice_selected" to voiceSelected,
        "voice_engine" to voiceEngine,
        "memory_facts" to memoryCount.toString(),
        "accounts_connected" to if (connected.isEmpty()) "none" else connected.joinToString(",")
    )
}
