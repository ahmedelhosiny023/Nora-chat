package com.manzouma.app.data

/**
 * Her voices, in one list.
 *
 * Two of them live on the phone, in the model that ships inside the app: lv_female, which is
 * the default he chose, and lv_male. Seven more are the Gemini voices, and they need the
 * network. There is no second list and no separate "voice-over" voice: his correction, 30 Dec,
 * «مفيش تقسيم» - one list, one setting, and what each one needs said plainly beside it.
 */
data class VoiceChoice(
    val id: String,
    // "local" for the phone's own model, "cloud" for a Gemini voice.
    val engine: String,
    val needs: BiText
)

object VoiceCatalog {

    const val LOCAL = "local"
    const val CLOUD = "cloud"

    /** The one default: the voice he chose, on the phone, working with no network. */
    const val DEFAULT = "lv_female"

    fun all(): List<VoiceChoice> {
        val onThePhone = BiText("على التلفون، من غير نت", "On the phone, no network")
        val needsNetwork = BiText("بيحتاج نت", "Needs the network")
        return listOf(
            VoiceChoice("lv_female", LOCAL, onThePhone),
            VoiceChoice("lv_male", LOCAL, onThePhone),
            VoiceChoice("Kore", CLOUD, needsNetwork),
            VoiceChoice("Leda", CLOUD, needsNetwork),
            VoiceChoice("Aoede", CLOUD, needsNetwork),
            VoiceChoice("Sulafat", CLOUD, needsNetwork),
            VoiceChoice("Charon", CLOUD, needsNetwork),
            VoiceChoice("Puck", CLOUD, needsNetwork),
            VoiceChoice("Fenrir", CLOUD, needsNetwork)
        )
    }

    fun find(id: String): VoiceChoice? = all().firstOrNull { it.id == id }

    /** What a voice needs, or null when it is one of the two that work offline. */
    fun needs(id: String): BiText? = find(id)?.needs?.takeIf { find(id)?.engine == CLOUD }
}
