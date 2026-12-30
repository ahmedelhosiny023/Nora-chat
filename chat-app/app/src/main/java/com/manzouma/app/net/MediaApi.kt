package com.manzouma.app.net

import com.manzouma.app.data.AppConfig
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * The media jobs: the file goes up, the worker hands it to the free runner, and the result
 * comes back as a file.
 *
 * Nothing here decides what a tool does. It carries a tool name and its parameters up, and
 * brings a status and a file back. The worker holds the only keys that can start a job; the
 * app proves itself with the same token it uses for the chat and nothing else.
 */
object MediaApi {

    /** The most either side will carry. The worker enforces the same number. */
    const val MAX_BYTES: Long = 90L * 1024 * 1024

    /**
     * Above this a file goes up as itself rather than base64 in JSON: a third less body, and
     * the only way a long video fits through the worker's request cap at all.
     */
    const val RAW_ABOVE_BYTES: Long = 12L * 1024 * 1024

    /** The tools that run on the runner, one to three minutes each. */
    val remoteTools: Set<String> = setOf(
        "image_cutout", "image_upscale", "video_cut", "video_join", "video_compress",
        "video_convert", "video_extract_audio", "video_burn_subtitles", "audio_transcribe"
    )

    /** The tools the phone runs itself, instantly and for free. */
    val appTools: Set<String> = setOf("image_resize", "image_crop", "image_compress", "image_convert")

    data class Output(val blobId: String, val name: String, val mime: String, val size: Long)

    data class Job(
        val id: String,
        val tool: String,
        val status: String,
        val error: String?,
        val outputs: List<Output>
    ) {
        val finished: Boolean get() = status == "done" || status == "failed"
    }

    /** Puts a file in the worker's hands and returns its id. */
    suspend fun upload(file: File, mime: String = "application/octet-stream"): String {
        if (!file.isFile) throw IOException("no such file")
        if (file.length() > MAX_BYTES) throw IOException("file too large")
        return try {
            if (file.length() > RAW_ABOVE_BYTES) uploadRaw(file, mime) else uploadInline(file, mime)
        } catch (e: NoraApi.HttpException) {
            // The worker answers 413 with the limit it applies; that is the line to show.
            if (e.code == 413) throw IOException(refusal(e.body)) else throw e
        }
    }

    /** Base64 in the JSON body: small files only, so the body stays small too. */
    private suspend fun uploadInline(file: File, mime: String): String =
        withContext(Dispatchers.IO) {
            val body = JSONObject().apply {
                put("name", file.name)
                put("mime", mime)
                put("base64", Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
            }
            val answer = NoraApi.post("/media/blob", body)
            answer.optString("blob_id").takeIf { it.isNotBlank() } ?: throw IOException("no blob id")
        }

    /** The file itself, streamed: the path a 90 MB video has to take. */
    private suspend fun uploadRaw(file: File, mime: String): String {
        val answer = NoraApi.postFile("/media/blob/raw", file, mime, file.name)
        return answer.optString("blob_id").takeIf { it.isNotBlank() } ?: throw IOException("no blob id")
    }

    /** What the worker said about a refusal, in one short line. */
    private fun refusal(body: String): String {
        val said = runCatching {
            val json = JSONObject(body)
            json.optString("error").ifBlank { json.optString("message") }
        }.getOrDefault("")
        return said.ifBlank { "file too large" }
    }

    /** What the runner says it can do right now. */
    suspend fun tools(): List<String> {
        val answer = NoraApi.get("/media/tools")
        val array = answer.optJSONArray("tools")
            ?: answer.optJSONArray("available")
            ?: answer.optJSONArray("names")
            ?: org.json.JSONArray()
        return (0 until array.length()).mapNotNull { index ->
            when (val item = array.opt(index)) {
                is String -> item
                is JSONObject -> item.optString("name")
                    .ifBlank { item.optString("id") }
                    .ifBlank { item.optString("tool") }
                else -> null
            }?.trim()?.takeIf { it.isNotBlank() }
        }
    }

    /** Starts a job. [blobs] are ids from [upload], in the order the tool expects them. */
    suspend fun start(tool: String, params: JSONObject, blobs: List<String>): Job {
        if (blobs.isEmpty()) throw IOException("no input file")
        val body = JSONObject().apply {
            put("tool", tool)
            put("params", params)
            put(
                "inputs",
                JSONArray().apply { blobs.forEach { put(JSONObject().put("blob_id", it)) } }
            )
        }
        return read(NoraApi.post("/media/job", body))
    }

    suspend fun status(jobId: String): Job = read(NoraApi.get("/media/job/" + jobId))

    /** Downloads a result straight to disk: a video is far past the JSON reply cap. */
    suspend fun download(blobId: String, dest: File): File {
        dest.parentFile?.mkdirs()
        NoraApi.getToFile("/media/blob/" + blobId, dest, MAX_BYTES)
        return dest
    }

    /**
     * Puts a site live: the zip goes to `/site/<slug>`, and the link comes back.
     *
     * Publishing is never called by itself. It is called when he says the word, and the app
     * treats the answer's url as the link he opens — falling back to the route's own address
     * only when the worker does not send one.
     */
    suspend fun publishSite(slug: String, zip: File): String {
        val answer = NoraApi.postFile("/site/" + slug, zip, "application/zip", slug + ".zip")
        return answer.optString("url").ifBlank {
            AppConfig.baseUrl.trimEnd('/') + "/site/" + slug + "/"
        }
    }

    /** Takes the site down. The files stay on the phone. */
    suspend fun unpublishSite(slug: String) {
        NoraApi.delete("/site/" + slug)
    }

    /** Tells the worker the file arrived, so it can drop its copy. */
    suspend fun ack(jobId: String) {
        try {
            NoraApi.post("/media/job/" + jobId + "/ack", JSONObject())
        } catch (e: Exception) {
            // The file is already on the phone: a failed ack only leaves the copy on the server.
        }
    }

    suspend fun cancel(jobId: String): Job = read(NoraApi.post("/media/job/" + jobId + "/cancel", JSONObject()))

    private fun read(json: JSONObject): Job {
        val outputs = json.optJSONArray("outputs")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { item ->
                    Output(
                        blobId = item.optString("blob_id"),
                        name = item.optString("name"),
                        mime = item.optString("mime"),
                        size = item.optLong("size", 0L)
                    )
                }
            }
        }.orEmpty()
        return Job(
            id = json.optString("job_id"),
            tool = json.optString("tool"),
            status = json.optString("status", "queued"),
            error = json.optString("error").takeIf { it.isNotBlank() && it != "null" },
            outputs = outputs
        )
    }
}
