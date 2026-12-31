package com.manzouma.app.chat

import com.manzouma.app.net.NoraApi
import java.io.File

/**
 * A reply she spoke: the worker hands back a signed link, the phone downloads it once, and the
 * voice bubble that already plays his own notes plays this file the same way.
 *
 * Nothing here decides what she sounds like. It only turns a link into a file on disk.
 */
object VoiceReply {

    /** A spoken reply is short; anything past this is not a reply and is not kept. */
    private const val MAX_BYTES = 12L * 1024L * 1024L

    /**
     * Where a spoken reply for [key] is kept. The name is derived from the link so the same
     * reply is never downloaded twice, and the characters are narrowed so a link can never
     * write outside the chat folder.
     */
    fun cacheFile(dir: File, key: String): File {
        val safe = key.replace(Regex("[^A-Za-z0-9_-]"), "").takeLast(48)
        val name = if (safe.isBlank()) "voice-reply.wav" else "voice-$safe.wav"
        return File(File(dir, "chat"), name)
    }

    /** Downloads a spoken reply to [dest] and returns it. The token travels with the request. */
    suspend fun fetch(url: String, dest: File): File {
        dest.parentFile?.mkdirs()
        NoraApi.getToFile(url, dest, MAX_BYTES)
        return dest
    }
}
