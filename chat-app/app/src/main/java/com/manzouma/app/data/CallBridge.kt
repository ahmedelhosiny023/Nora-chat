package com.manzouma.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import com.manzouma.app.chat.VoiceRecorder
import com.manzouma.app.voice.NoraVoice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The acoustic bridge: she calls, asks out loud, and hears the answer.
 *
 * Android does not let an app take the audio of a phone call — that is deliberate and it is
 * not something to work around. So the bridge is what is actually possible: the call goes out
 * on the phone's own line, the speaker is on, her question is spoken into the microphone, and
 * the phone's microphone picks up the other side's answer out of the air and transcribes it.
 * It is the same trick he already uses with the third-party recorders on his phone.
 *
 * Everything here reports: whether the call was placed, whether the speaker came on, what was
 * said, and what was heard — or the exact reason it could not be done.
 */
class CallBridge(private val context: Context) {

    private val audio: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /** Where the bridge is in its cycle, in words he can read. */
    @Volatile
    var state: String = "مفيش مكالمة"
        private set

    /** True once a call has been placed from here and not ended. */
    @Volatile
    var inCall: Boolean = false
        private set

    /** Places a call on the phone's own line. Needs the call permission. */
    fun place(number: String): String {
        val clean = number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        if (clean.length < 3) return "الرقم مش مفهوم: «$number»."
        if (context.checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            return "محتاج إذن المكالمات الأول — دوست على «اسمح» مرة واحدة وخلاص."
        }
        val telecom = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
        return runCatching {
            val extras = Bundle().apply {
                putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true)
            }
            telecom.placeCall(Uri.fromParts("tel", clean, null), extras)
            inCall = true
            state = "المكالمة طلعت على $clean — السماعة شغالة"
            "المكالمة طلعت على $clean، والسماعة شغالة. أقول له إيه؟"
        }.getOrElse { error ->
            inCall = false
            state = "المكالمة ما طلعتش"
            "المكالمة ما طلعتش: " + (error.message ?: "سبب غير معروف") + ". لو السبب الإذن، لازم تسمح بالمكالمات للتطبيق."
        }
    }

    /** Turns the speaker on, which is what makes the bridge possible at all. */
    fun speakerOn(): String = runCatching {
        audio.mode = AudioManager.MODE_IN_CALL
        audio.isSpeakerphoneOn = true
        "السماعة شغالة."
    }.getOrElse { error ->
        "ما قدرتش أشغّل السماعة: " + (error.message ?: "سبب غير معروف")
    }

    /** Says one sentence out loud into the call. */
    suspend fun say(text: String): String = withContext(Dispatchers.IO) {
        if (text.isBlank()) return@withContext "مفيش كلام أقوله."
        val out = File(context.cacheDir, "call-ask.wav")
        val spoken = runCatching { NoraVoice(context, kotlinx.coroutines.GlobalScope).speak(text, out) }
            .getOrElse { error ->
                return@withContext "ما قدرتش أجهّز الكلام: " + (error.message ?: "سبب غير معروف")
            }
        val played = play(spoken)
        if (played) "قلت: «" + text + "»" else "جهّزت الكلام بس ما اتشغّلش على السماعة."
    }

    /** Records the room for a few seconds and gives back what was heard. */
    suspend fun listen(seconds: Int, transcribe: suspend (File) -> String): String =
        withContext(Dispatchers.IO) {
            val recorder = VoiceRecorder(context)
            if (!recorder.start()) return@withContext "ما قدرتش أفتح المايك — يمكن الإذن مش ممنوح."
            Thread.sleep((seconds.coerceIn(2, 30) * 1000).toLong())
            val file = recorder.stopAndTake()
                ?: return@withContext "التسجيل طلع فاضي — مفيش صوت وصلي."
            val heard = runCatching { transcribe(file) }.getOrElse { error ->
                return@withContext "سجّلت الصوت بس ما قدرتش أفرّغه: " + (error.message ?: "سبب غير معروف")
            }
            if (heard.isBlank()) "سجّلت " + seconds + " ثانية بس مفيش كلام مفهوم."
            else "سمعت: «" + heard + "»"
        }

    /** Ends the call the way the phone's own dialer would. */
    fun end(): String = runCatching {
        val telecom = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
        if (context.checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED) {
            telecom.endCall()
            inCall = false
            state = "المكالمة قفلت"
            "قفلت المكالمة."
        } else {
            audio.isSpeakerphoneOn = false
            "ما قدرتش أقفل من هنا — اقفلها من شاشة المكالمة. السماعة رجعت زي ما كانت."
        }
    }.getOrElse { error ->
        "ما قدرتش أقفل المكالمة: " + (error.message ?: "سبب غير معروف")
    }

    private fun play(file: File): Boolean = runCatching {
        val bytes = file.readBytes()
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(24_000)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(bytes.size.coerceAtLeast(4096))
            .build()
        track.write(bytes, 0, bytes.size)
        track.play()
        Thread.sleep((bytes.size / 48).toLong().coerceAtMost(20_000))
        track.stop()
        track.release()
        true
    }.getOrDefault(false)

    companion object {
        @Volatile
        private var shared: CallBridge? = null

        fun of(context: Context): CallBridge =
            shared ?: synchronized(this) {
                shared ?: CallBridge(context.applicationContext).also { shared = it }
            }
    }
}
