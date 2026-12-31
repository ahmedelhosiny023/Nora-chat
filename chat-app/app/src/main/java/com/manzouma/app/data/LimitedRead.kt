package com.manzouma.app.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

/** Reads a stream with a hard cap enforced while reading, not after allocation. */
object LimitedRead {
    fun bytes(input: InputStream, maxBytes: Long): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) throw IOException("reply too large")
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    fun text(input: InputStream, maxBytes: Long): String =
        bytes(input, maxBytes).toString(Charsets.UTF_8)
}
