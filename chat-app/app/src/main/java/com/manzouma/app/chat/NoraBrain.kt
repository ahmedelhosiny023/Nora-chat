package com.manzouma.app.chat

import android.util.Base64
import com.manzouma.app.data.ChatMessage
import com.manzouma.app.data.ImageOps
import com.manzouma.app.data.Persona
import com.manzouma.app.net.NoraApi
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

/**
 * The model call, in one place.
 *
 * It sends what the phone knows (this topic's last few lines, who she is, what is remembered
 * about him) and brings back what she said. Deep thinking is one flag on the same call: the
 * server decides which model answers it and how much of today's allowance is left.
 *
 * No retries here. A failed send leaves the message marked and the page offers the retry,
 * which is the only place a second attempt should come from.
 */
object NoraBrain {

    /** What goes up with one message. */
    data class Request(
        val text: String,
        val topicId: String?,
        val history: List<ChatMessage>,
        val persona: Persona,
        val memory: List<String>,
        // What she can call, described once on the phone: the runner's tools, the phone's own,
        // and (later) actions on the screen, in the same words.
        val tools: List<String> = emptyList(),
        val deep: Boolean,
        val attachment: File? = null,
        val attachmentKind: String? = null,
        // Everything the app already holds: what she remembers about him, the lines of his
        // conversations, his notes. It is searched before the answer is asked for, so an
        // answer comes from his own record or says the record does not have it.
        val records: List<RecordLookup.Record> = emptyList(),
        // Called the moment the request has left the phone, so the chat can say what is
        // actually happening instead of guessing with a timer.
        val onSent: (() -> Unit)? = null,
        // Called before each wait on a server that still has the request. The bubble says it
        // is still being worked on, which is the truth, instead of being marked failed.
        val onWaiting: ((Int) -> Unit)? = null,
        // What the app knows about itself: real counts and real readiness, so an answer about
        // its own abilities is built from state instead of invented.
        val selfFacts: Map<String, String> = emptyMap(),
        // The id of his message: the same id on a retry, so the worker answers once and never
        // runs the same reminder or send twice.
        val requestId: String? = null,
        // Words as they arrive. When this is set and [useStream] is on, the answer is read from
        // the worker's stream and each piece is handed here as it lands, so the bubble fills
        // in instead of waiting for the whole reply.
        val onDelta: ((String) -> Unit)? = null,
        // Off until the streamed lane can do everything the plain one does. The worker's
        // /chat/stream answers a plain turn today; it does not run tools yet, and a turn that
        // silently loses its tools is worse than a turn that waits.
        val useStream: Boolean = false
    )

    /** A tool the phone runs itself: she asked for it, and only the phone has the picture. */
    data class AppToolCall(val name: String, val args: JSONObject)

    /** A job on the free runner that the phone is waiting for. */
    data class RemoteJob(val id: String, val tool: String)

    /** What comes back. */
    data class Reply(
        val text: String,
        val sources: List<String> = emptyList(),
        val deepUsed: Boolean = false,
        val deepRemaining: Int? = null,
        val reminderAt: Long? = null,
        val reminderText: String? = null,
        // Facts she asked the phone to keep: the memory is the phone's, so she hands them
        // here and the phone stores them with everything else.
        val memory: List<String> = emptyList(),
        // Set when she called one of the phone-side image tools: the app runs it and sends
        // the result back as the next message, so the conversation carries on normally.
        val appToolCall: AppToolCall? = null,
        // Jobs started on the runner for this answer. The app watches them and adds the file.
        val jobs: List<RemoteJob> = emptyList(),
        // A picture made for this answer, base64, to be written to a file and shown. It
        // arrives inside the reply, which is why the whole body must be read.
        val imageBase64: String? = null,
        val imageMime: String? = null,
        // A spoken version of this reply, as a signed link the phone downloads once. The
        // voice bubble that plays his own notes plays this file the same way.
        val audioUrl: String? = null
    )

    /**
     * The one place the model is called from. It is a property rather than a direct call so a
     * test can stand in front of it and count the calls: the promise that a question with
     * nothing in the record never reaches the model is only worth something if it is counted.
     */
    internal var poster: suspend (JSONObject, (() -> Unit)?) -> JSONObject = { body, onSent ->
        NoraApi.post("/chat", body, onSent)
    }

    /**
     * The same call, answered as it is written. A property for the same reason as [poster]: a
     * test can stand in front of it and count what was asked for.
     */
    internal var streamer: suspend (JSONObject, (() -> Unit)?, (String) -> Unit) -> JSONObject =
        { body, onSent, onDelta ->
            NoraApi.postStream("/chat/stream", body, onDelta)
        }

    /**
     * The answer to one message. Everything that costs work - the record search, the picture
     * resize, base64, building the JSON - runs off the caller's thread, so a big attachment or
     * a long history can never freeze the screen (Claude's review, defect 1).
     */
    suspend fun reply(request: Request): Reply =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { replyInner(request) }

    private suspend fun replyInner(request: Request): Reply {
        // Look in his own record first. A question whose words appear nowhere in it is
        // answered here, in words, without the model: that is what stops an answer from
        // being invented from what the model happens to know.
        // What his own records hold that bears on this message. It travels with the request as
        // material the answer can use; it is not a gate, and nothing is refused when it is
        // empty. His rule (30 Dec): she decides when to look and what to say, so the app hands
        // her the facts and lets her answer - no canned line, no mandatory search.
        val found = RecordLookup.search(request.text, request.records)
        val body = JSONObject().apply {
            put("topic_id", request.topicId ?: JSONObject.NULL)
            request.requestId?.let { put("request_id", it) }
            put("text", request.text)
            put("deep", request.deep)
            put("history", JSONArray().apply {
                request.history.forEach { message ->
                    put(
                        JSONObject().apply {
                            put("role", if (message.isFromNora) "nora" else "user")
                            put("text", message.text.ar.ifBlank { message.text.en })
                        }
                    )
                }
            })
            put("persona", JSONObject().apply {
                put("name", request.persona.name)
                put("dialect", request.persona.dialect.wire)
                put("mood", request.persona.mood)
                put("voice", request.persona.voice)
            })
            put("memory", JSONArray(request.memory + found.records.map { it.text }))
            // What the search found travels named, so the answer can point at it, and the
            // instruction to answer from it travels beside it.
            put("grounded", found.records.isNotEmpty())
            put("grounded_note", RecordLookup.groundingNote())
            put("grounded_sources", JSONArray(found.records.map { it.source }.distinct()))
            put("self_facts", JSONObject(request.selfFacts))
            put("tools", JSONArray(request.tools))
            // The app can run the phone-side image tools and wait on the runner.
            put("media_v2", true)
            request.attachment?.let { original ->
                if (original.length() > MAX_ATTACHMENT_BYTES) {
                    throw java.io.IOException("attachment too large: " + original.length())
                }
                // A phone photo is many times the size the model needs: it goes down to 511
                // pixels on its long side first. The name and the mime stay his file's, so
                // she still knows what he sent; only the bytes are smaller.
                val sent = forTheModel(original)
                val bytes = sent.readBytes()
                // The smaller copy exists only for this request. Left behind, every photo he
                // sends leaves a copy in the cache and the phone fills up with them.
                if (sent !== original) runCatching { sent.delete() }
                put("attachment", JSONObject().apply {
                    put("kind", request.attachmentKind ?: "file")
                    put("name", original.name)
                    put("mime", mimeOf(original.name))
                    put("data", Base64.encodeToString(bytes, Base64.NO_WRAP))
                })
            }
        }
        // A 409 is the worker saying "the same request is still being answered": the claim it
        // took a moment ago has not been filled in yet. That is not a failure, it is a wait -
        // so the same request is tried once more after the delay the worker asked for, instead
        // of putting a failure line under his message for something that is still running.
        // A 409 is the worker saying "the same request is still being answered"; a 429 or a
        // dropped connection says the same kind of thing. That is a wait, not a failure, so
        // the same request id is tried again with growing waits before he is told anything.
        // Every try carries the same id: the worker answers that id once, and the second try
        // reads the one answer instead of running the whole pipeline a second time.
        var attempt = 0
        var answer: JSONObject
        while (true) {
            try {
                val delta = request.onDelta
                answer = if (request.useStream && delta != null && request.attachment == null) {
                    streamer(body, request.onSent, delta)
                } else {
                    poster(body, request.onSent)
                }
                break
            } catch (error: Exception) {
                if (attempt >= retryWaitsMs.size || !worthAnotherTry(error)) throw error
                runCatching { request.onWaiting?.invoke(attempt + 1) }
                kotlinx.coroutines.delay(retryWaitsMs[attempt])
                attempt += 1
            }
        }
        val reminder = answer.optJSONObject("reminder")
        val call = answer.optJSONObject("app_tool_call")?.let { item ->
            val name = item.text("name")
            if (name.isBlank()) null else AppToolCall(name, item.optJSONObject("args") ?: JSONObject())
        }
        val jobs = answer.optJSONArray("media_jobs")?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                array.optJSONObject(index)?.let { item ->
                    val id = item.text("job_id")
                    if (id.isBlank()) null else RemoteJob(id, item.optString("tool"))
                }
            }
        }.orEmpty()
        return Reply(
            text = answer.text("reply").trim(),
            sources = answer.optJSONArray("sources")?.let { array ->
                (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
            }.orEmpty(),
            deepUsed = answer.optBoolean("deep", false),
            deepRemaining = answer.optInt("deep_remaining", -1).takeIf { it >= 0 },
            reminderAt = reminder?.optLong("at", 0L)?.takeIf { it > 0L },
            reminderText = reminder?.text("text")?.takeIf { it.isNotBlank() },
            memory = answer.optJSONArray("remember")?.let { array ->
                (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
            }.orEmpty(),
            appToolCall = call,
            jobs = jobs,
            imageBase64 = answer.optJSONObject("image")
                ?.text("image_base64")
                ?.takeIf { it.isNotBlank() },
            imageMime = answer.optJSONObject("image")?.text("mime")?.takeIf { it.isNotBlank() },
            audioUrl = answer.text("audio_url").takeIf { it.isNotBlank() }
        )
    }

    /** Android's optString turns a JSON null into the text "null"; this never does. */
    private fun JSONObject.text(key: String): String =
        if (isNull(key)) "" else optString(key).orEmpty()

    /** The mime the model reads. A PDF is the one file kind it opens as itself. */
    private fun mimeOf(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "application/pdf"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "heic", "heif" -> "image/heic"
        "jpg", "jpeg" -> "image/jpeg"
        "txt", "md" -> "text/plain"
        else -> "application/octet-stream"
    }

    /** The longest side a picture keeps on its way to the model. */
    private const val SEND_MAX_SIDE = 511

    /** The most of a file that may travel inside a JSON reply. Above this it goes as a file. */
    private const val MAX_ATTACHMENT_BYTES = 8L * 1024 * 1024

    /**
     * The picture as the model should receive it: 511 pixels on the long side, which is all
     * it reads anyway. Anything that is not a picture, or is already small enough, goes as
     * it is. A file that cannot be opened goes as it is too, rather than stopping the send.
     * The copy is made in the app's own cache, so it never shows up in his media library.
     */
    /**
     * The waits before each retry of a send that was refused for "not now": two waits, so
     * three tries in all. A test sets them to zero.
     */
    /**
     * How long the app waits on a request the server still holds.
     *
     * The worker keeps a claimed request id for 180 seconds before a retry may take it over,
     * so the waits add up to a little more than that (194s in all): the whole time the server
     * can still be working, the bubble stays pending and says so. Only past the window is a
     * message called failed - and by then the claim is stale, so his retry gets answered.
     */
    internal var retryWaitsMs: List<Long> = listOf(
        2_000L, 4_000L, 8_000L, 15_000L, 20_000L, 30_000L, 30_000L, 30_000L, 30_000L, 25_000L
    )

    /**
     * "Not now" and not "no". The claim is still held, the server is throttling, the gateway
     * hiccuped, or the connection dropped on the way: all of those are worth the same try
     * again. Anything else - a 4xx the server meant, a 500 it answered with - stands as it is.
     */
    private fun worthAnotherTry(error: Exception): Boolean = when (error) {
        is com.manzouma.app.net.NoraApi.HttpException ->
            error.code == 409 || error.code == 425 || error.code == 429 ||
                error.code == 502 || error.code == 503 || error.code == 504
        is java.net.SocketTimeoutException -> true
        is java.net.ConnectException -> true
        is java.net.UnknownHostException -> true
        is java.io.IOException -> !(error.message ?: "").contains("HTTP", ignoreCase = true)
        else -> false
    }

    private fun forTheModel(file: File): File {
        val kind = file.name.substringAfterLast('.', "").lowercase()
        if (kind !in setOf("jpg", "jpeg", "png", "webp", "heic", "heif")) return file
        val size = ImageOps.sizeOf(file) ?: return file
        val longest = maxOf(size.first, size.second)
        if (longest <= SEND_MAX_SIDE) return file
        val width = (size.first.toDouble() * SEND_MAX_SIDE / longest).roundToInt().coerceAtLeast(1)
        return runCatching {
            ImageOps.resize(file, File.createTempFile("nora-send-", ".jpg"), width = width, height = null)
                .file
        }.getOrDefault(file)
    }
}
