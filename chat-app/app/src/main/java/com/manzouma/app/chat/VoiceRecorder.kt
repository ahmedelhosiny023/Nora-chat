package com.manzouma.app.chat

import android.content.Context
import android.media.MediaRecorder
import android.os.SystemClock
import java.io.File

/**
 * One voice note: recorded to a file in the app's own cache, then handed over as a file.
 * Nothing here uploads or plays anything; it only captures.
 */
class VoiceRecorder(private val context: Context) {

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAt = 0L
    // آخر stop فشل (مفيش صوت اتسجل) — الشات بيستخدمه عشان يقول للمستخدم.
    var lastStopFailed = false
        private set

    val isRecording: Boolean get() = recorder != null

    /** Starts a new note. Returns false when the mic could not be opened. */
    fun start(): Boolean {
        stopInternal(discard = true)
        lastStopFailed = false
        val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
        // المصدر الأول MIC، ولو فشل الإعداد كله (مش بس الـ source) بنبني
        // MediaRecorder جديد من الصفر على DEFAULT — لأن الفشل عادةً بيحصل في
        // prepare()/start() بعد ما الـ source اتحط.
        fun build(source: Int): MediaRecorder? {
            // الـcontext مطلوب من API 31، والحد الأدنى للتطبيق 33، فمفيش فرع قديم.
            val r = MediaRecorder(context)
            return runCatching {
                r.setAudioSource(source)
                r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                r.setAudioSamplingRate(44100)
                r.setAudioEncodingBitRate(96000)
                r.setOutputFile(file.absolutePath)
                r.prepare()
                r.start()
                r
            }.getOrElse {
                runCatching { r.release() }
                .onFailure { android.util.Log.w("Manzouma", "VoiceRecorder.kt:build failed", it) }
                null
            }
        }
        val opened = build(MediaRecorder.AudioSource.MIC)
            ?: build(MediaRecorder.AudioSource.DEFAULT)
        if (opened == null) {
            // مفيش تسجيل، ومفيش ملف يتيم في الكاش.
            runCatching { file.delete() }
            .onFailure { android.util.Log.w("Manzouma", "VoiceRecorder.kt:build failed", it) }
            recorder = null
            outputFile = null
            return false
        }
        recorder = opened
        outputFile = file
        startedAt = SystemClock.elapsedRealtime()
        return true
    }

    /** مستوى الصوت دلوقتي (0..32767) — بترسم بيه الموجة الحيّة. */
    fun maxAmplitude(): Int = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)

    /** How long the current note has been running, in milliseconds. */
    fun elapsedMs(): Long =
        if (recorder == null) 0L else SystemClock.elapsedRealtime() - startedAt

    /**
     * Stops the note and returns the file, or null when it was too short to be a note
     * (a tap that lasted under half a second) or nothing was recording.
     */
    fun stopAndTake(): File? {
        val duration = elapsedMs()
        val file = outputFile
        val ok = stopInternal(discard = false)
        lastStopFailed = !ok
        if (!ok || file == null) return null
        // تليجرام بيسمح بنوتة قصيرة جدًا؛ الحد القديم ٦٠٠ مللي كان بيمسح تسجيل
        // كامل لو أحمد شال صباعه بسرعة.
        if (duration < 250L) {
            runCatching { file.delete() }
            .onFailure { android.util.Log.w("Manzouma", "VoiceRecorder.kt:stopAndTake failed", it) }
            return null
        }
        return file
    }

    fun cancel() {
        stopInternal(discard = true)
    }

    private fun stopInternal(discard: Boolean): Boolean {
        val r = recorder ?: return false
        recorder = null
        val ok = runCatching {
            r.stop()
            true
        }.getOrElse { false }
        runCatching { r.release() }
        .onFailure { android.util.Log.w("Manzouma", "VoiceRecorder.kt:stopInternal failed", it) }
        val file = outputFile
        outputFile = null
        if (discard || !ok) {
            if (file != null) runCatching { file.delete() }.onFailure { android.util.Log.w("Manzouma", "VoiceRecorder.kt: a guarded call failed", it) }
        }
        return ok
    }
}
