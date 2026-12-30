package com.manzouma.app.voice

import android.content.Context
import java.io.File

/**
 * What the voice did, in the app's own log and never in his conversation.
 *
 * His rule, 30 Dec: the chat is not a console. A spoken answer either arrives or it does not;
 * no "preparing the voice", no failure line under his message. What went wrong is written here,
 * in the app's folder, where it can be read when something needs explaining.
 */
object VoiceLog {

    private const val MAX_BYTES = 64 * 1024L

    fun file(context: Context): File =
        File(File(context.applicationContext.filesDir, "nora").apply { mkdirs() }, "voice.log")

    fun note(context: Context, line: String) {
        runCatching {
            val file = file(context)
            if (file.isFile && file.length() > MAX_BYTES) file.delete()
            file.appendText(stamp() + " " + line.replace("\n", " ").take(400) + "\n")
        }
    }

    private fun stamp(): String {
        val now = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)
            .format(java.util.Date())
        return now
    }

    /**
     * The last step the voice reached, written before it is taken.
     *
     * A native abort cannot be caught, so the only record of where it died is a line written and
     * flushed before the work starts. On the next launch [checkPrevious] turns a "start" with no
     * "done" into a sentence that names the step.
     */
    fun step(context: Context, name: String, phase: String) {
        note(context, "step " + name + " " + phase)
    }

    /** Called once at open: if the last line is a step that never finished, say so. */
    fun checkPrevious(context: Context) {
        runCatching {
            val file = file(context)
            if (!file.isFile) return@runCatching
            val last = file.readLines().lastOrNull { it.isNotBlank() } ?: return@runCatching
            val match = Regex("step (\\S+) start$").find(last.trim())
            if (match != null) note(context, "the previous attempt died during " + match.groupValues[1])
        }
    }
}
