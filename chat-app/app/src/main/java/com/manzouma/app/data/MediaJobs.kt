package com.manzouma.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.manzouma.app.net.MediaApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * The wait for a job on the runner.
 *
 * One at a time, because the worker allows one at a time: a second job would only be refused.
 * It polls every ten seconds, gives up after three minutes, downloads the result into the
 * chat's own folder and tells the worker the file arrived so the copy on the server goes.
 *
 * Ten seconds rather than three: every poll is a KV write against the free daily allowance,
 * and a job that takes ninety seconds used to spend thirty of them on looking. The page shows
 * the quiet line either way, so nothing he sees changes.
 *
 * The result is a plain file in the chat folder, so the message that carries it is an
 * ordinary attachment and the media library reads it like anything else he sent.
 */
class MediaJobs(private val scope: CoroutineScope, private val folder: File) {

    data class Running(val id: String, val tool: String)

    /** The job being waited on, for the page to show a quiet line while it runs. */
    var running by mutableStateOf<Running?>(null)
        private set

    /** The last thing that went wrong, in his words, cleared on the next job. */
    var lastError by mutableStateOf<String?>(null)
        private set

    fun watch(
        job: MediaApi.Job,
        onDone: (File, MediaApi.Job) -> Unit,
        onFailed: (String) -> Unit
    ) {
        if (running != null) {
            onFailed("في شغل تاني عم ينعمل هلق، خلصني منه أول")
            return
        }
        running = Running(job.id, job.tool)
        lastError = null
        // A picture takes a minute; a whole Android build takes many. The wait is per tool,
        // and the line he sees when it runs out says which tool ran out of time.
        val (every, triesAllowed) = patienceFor(job.tool)
        scope.launch {
            try {
                var latest = job
                var tries = 0
                while (tries < triesAllowed) {
                    delay(every)
                    tries++
                    runCatching { MediaApi.status(job.id) }.onSuccess { latest = it }
                    when (latest.status) {
                        "done" -> {
                            val output = latest.outputs.firstOrNull()
                            if (output == null) {
                                fail("ما وصل ملف من السيرفر", onFailed)
                                return@launch
                            }
                            val dest = File(folder, job.id.take(8) + "-" + File(output.name).name.ifBlank { "output" })
                            val saved = try {
                                MediaApi.download(output.blobId, dest)
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                fail("ما نزل الملف", onFailed)
                                return@launch
                            }
                            MediaApi.ack(job.id)
                            onDone(saved, latest)
                            return@launch
                        }
                        "failed" -> {
                            fail(latest.error ?: "ما زبطت", onFailed)
                            return@launch
                        }
                    }
                }
                fail(overdue(job.tool), onFailed)
            } finally {
                running = null
            }
        }
    }

    /**
     * Is the file that came back really a file of the kind it says?
     *
     * A zero-byte download and a "picture" that will not decode both look like results until
     * someone opens them. This is the check before the message, not after.
     */
    fun usable(file: File): Boolean {
        if (!file.isFile || file.length() <= 0L) return false
        val kind = file.name.substringAfterLast('.', "").lowercase()
        return if (kind in setOf("jpg", "jpeg", "png", "webp", "heic", "heif")) {
            com.manzouma.app.data.ImageOps.sizeOf(file) != null
        } else {
            true
        }
    }

    /** How long to wait, and how many looks: a build gets twenty minutes, the rest three. */
    private fun patienceFor(tool: String): Pair<Long, Int> = when (tool) {
        "android_build" -> 15_000L to 80
        else -> 10_000L to 18
    }

    /** What he reads when the wait ran out, in the tool's own terms. */
    private fun overdue(tool: String): String = when (tool) {
        "android_build" -> "البناء خد أكتر من عشرين دقيقة، ولسه ما خلص. بجرّب تاني بعدين."
        else -> "الشغل طوّل أكتر من تلات دقايق"
    }

    private fun fail(message: String, onFailed: (String) -> Unit) {
        lastError = message
        onFailed(message)
    }

    /** What Nora says over the file when it lands. The work itself she already described. */
    fun caption(tool: String): BiText = when (tool) {
        "image_cutout" -> BiText("خلصت، الخلفية مشت. هيدي الصورة.", "Done, the background is gone. Here it is.")
        "image_upscale" -> BiText("خلصت، الصورة صارت أكبر وأوضح.", "Done, the picture is bigger and sharper.")
        "video_cut" -> BiText("خلصت، هيدا المقطع اللي طلبته.", "Done, here is the clip you asked for.")
        "video_join" -> BiText("خلصت، جمعت المقاطع بملف واحد.", "Done, the clips are joined into one file.")
        "video_compress" -> BiText("خلصت، صار الفيديو أصغر.", "Done, the video is smaller.")
        "video_convert" -> BiText("خلصت، حولت الصيغة.", "Done, the format is changed.")
        "video_extract_audio" -> BiText("خلصت، هيدا الصوت لحاله.", "Done, here is the audio on its own.")
        "video_burn_subtitles" -> BiText("خلصت، الترجمة صارت على الفيديو.", "Done, the subtitles are on the video.")
        "audio_transcribe" -> BiText("خلصت، هيدا التفريغ.", "Done, here is the transcript.")
        "android_build" -> BiText("خلص البناء، هيدا ملف التطبيق.", "The build is done. Here is the app file.")
        else -> BiText("خلصت.", "Done.")
    }
}
