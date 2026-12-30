package com.manzouma.app.data

import android.content.Context
import com.manzouma.app.net.NoraApi
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Why a send did not go through, in plain words he can act on.
 *
 * This is a fact the app knows for certain, so it is stated as a fact - on his own message,
 * as a system line beside the retry. It is not a reply from her: she never speaks a canned
 * sentence, and this one is not in her voice at all. No codes, no English, nothing he has to
 * translate.
 *
 * The sentence is what he sees. The reason the server actually gave - the status code and the
 * body - is written to nora/send.log first, because a line that says "the server refused it"
 * and keeps nothing else leaves nobody able to say why. 30 Dec: the first voice note of the
 * evening was refused with a 400 and the body was received, read, and thrown away.
 */
object SendFailure {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    /** The file the reasons are kept in, on his phone, beside the other logs. */
    fun logFile(context: Context): File = File(File(context.filesDir, "nora"), "send.log")

    fun reason(error: Throwable): String {
        val raw = (error.message ?: "").trim()
        val lower = raw.lowercase()
        note(error, raw)
        return when {
            error is java.io.IOException && lower.contains("no server configured") -> "مفيش مفتاح متسجل"
            lower.contains("401") || lower.contains("403") || lower.contains("unauthorized") -> "السيرفر رفض المفتاح"
            lower.contains("unknownhost") || lower.contains("unable to resolve") ||
                lower.contains("connect") || lower.contains("network") -> "مفيش اتصال بالنت"
            lower.contains("timeout") || lower.contains("timed out") -> "السيرفر خد وقت أطول من المسموح"
            lower.contains("http 5") || lower.contains("internal") -> "خطأ من السيرفر"
            // The four the app used to fold into one unknown sentence, each said as it is:
            // a send the server is still working on, a file too big to send, a server that is
            // busy, and a request it refused outright.
            lower.contains("409") || lower.contains("still_working") ->
                "السيرفر لسه بيعالج الرسالة، جرّب تاني بعد لحظة"
            lower.contains("413") || lower.contains("too large") || lower.contains("too long") ->
                "الملف أكبر من المسموح"
            lower.contains("429") || lower.contains("rate limit") -> "السيرفر مشغول، جرّب تاني بعد شوية"
            lower.contains("http 400") -> "الرسالة مش مقبولة من السيرفر"
            raw.isBlank() -> "السبب مش معروف"
            else -> "حصل خطأ في الإرسال"
        }
    }

    /**
     * The code and the body, kept. One line per failure, and the file is trimmed so a bad
     * afternoon cannot fill the phone.
     */
    private fun note(error: Throwable, raw: String) {
        val context = appContext ?: return
        runCatching {
            val file = logFile(context)
            file.parentFile?.mkdirs()
            val at = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
            val code = (error as? NoraApi.HttpException)?.code
            val body = (error as? NoraApi.HttpException)?.body?.trim().orEmpty()
            val line = StringBuilder().apply {
                append(at).append("  ")
                if (code != null) append("HTTP ").append(code).append("  ")
                else append(error.javaClass.simpleName).append("  ")
                append(raw.take(200))
                if (body.isNotEmpty()) append("  body: ").append(body.take(800))
            }.toString()
            file.appendText(line + "\n")
            if (file.length() > 64 * 1024) {
                val kept = file.readLines().takeLast(200)
                file.writeText(kept.joinToString("\n") + "\n")
            }
        }
    }
}
