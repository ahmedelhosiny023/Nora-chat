package com.manzouma.app.voice

import com.manzouma.app.data.BiText

/**
 * Why the voice did not play, in one line he can act on.
 *
 * His rule: a failure says what failed. "ما قدرت أقرأه" alone told him nothing while the real
 * cause was a model file that answered 404, so the reason is named here, and the answer itself
 * is never replaced by it.
 */
object VoiceFailure {

    /**
     * What he hears when he asked for a voice and the voice did not come.
     *
     * His decision, 30 Dec, after a build answered him in text with no voice note and no word
     * about it: silence after a request is the bug. One short sentence, in his dialect, and
     * nothing else - no reason, no error text, no step names, and nothing at all when it works.
     * The reason still goes to `nora/voice.log` through [line], which is for the log, not the chat.
     */
    val NOT_THIS_TIME: BiText = BiText(
        "ما قدرتُ طلّع الصوت هالمرة.",
        "I could not make the voice this time."
    )

    fun line(error: Throwable): BiText {
        val raw = (error.message ?: "").trim()
        val lower = raw.lowercase()
        val why = when {
            lower.contains("404") || lower.contains("not found") ->
                BiText(
                    "ملفات الصوت مش موجودة على السيرفر (404)",
                    "the voice files are not on the server (404)"
                )
            lower.contains("unknownhost") || lower.contains("unable to resolve") ->
                BiText("مفيش اتصال بالنت وقت تحميل الصوت", "no connection while fetching the voice")
            lower.contains("timeout") || lower.contains("timed out") ->
                BiText("تحميل الصوت خد وقت أطول من المسموح", "fetching the voice took too long")
            // The stage that failed is named by NoraVoice, so the line says which part gave up
            // instead of "the voice did not work".
            lower.contains("did not load") ->
                BiText("ملفات الصوت موجودة بس المحرك ما قدرش يفتحها", "the files are there but the engine could not open them")
            lower.contains("while speaking") ->
                BiText("المحرك فتح بس وقف وهو بيتكلم", "the engine opened but stopped while speaking")
            lower.contains("vowelled") ->
                BiText("الكلام ما قدرش يتظبط قبل النطق", "the words could not be prepared for speaking")
            lower.contains("onnx") || lower.contains("ort") || lower.contains("session") ->
                BiText("ملف الصوت اتحمّل بس المحرك ما قدرش يفتحه", "the voice file loaded but the engine could not open it")
            lower.contains("space") || lower.contains("no space") ->
                BiText("مفيش مساحة على الموبايل لملفات الصوت", "there is no space on the phone for the voice files")
            raw.isBlank() ->
                BiText("الصوت ما اشتغل والسبب مش معروف", "the voice did not work and the reason is unknown")
            else ->
                BiText("الصوت ما اشتغل: " + raw.take(80), "the voice did not work: " + raw.take(80))
        }
        return BiText(
            "الصوت ما اشتغل — " + why.ar + ".",
            "The voice did not play - " + why.en + "."
        )
    }
}
