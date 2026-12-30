package com.manzouma.app.voice

import android.app.ActivityManager
import android.content.Context

/**
 * Is there room to load a model, before anything is loaded?
 *
 * The 30 Dec crash: the app held three ONNX sessions (120 MB of weights) from the moment it
 * opened, and then a spoken sentence allocated native buffers one letter at a time. When the
 * allocation failed the process died - a native abort, which Kotlin cannot catch. The answer is
 * not a bigger try/catch: it is to refuse before loading, and to say why in the app's own log.
 */
object VoiceMemory {

    /** The largest single model the voice opens, with room for its working memory. */
    const val FLOOR_BYTES = 700L * 1024 * 1024

    fun availableBytes(context: Context): Long {
        val manager = context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return Long.MAX_VALUE
        val info = ActivityManager.MemoryInfo()
        return runCatching { manager.getMemoryInfo(info); info.availMem }.getOrDefault(Long.MAX_VALUE)
    }

    fun isLowMemory(context: Context): Boolean {
        val manager = context.applicationContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return false
        val info = ActivityManager.MemoryInfo()
        return runCatching { manager.getMemoryInfo(info); info.lowMemory }.getOrDefault(false)
    }

    /** Null when there is room; otherwise the sentence that goes to the log. */
    fun refuseReason(context: Context): String? {
        if (isLowMemory(context)) return "the phone says memory is low"
        val available = availableBytes(context)
        if (available < FLOOR_BYTES) {
            val mb = available / (1024 * 1024)
            return "only " + mb + " MB of memory is free, and the voice needs " + (FLOOR_BYTES / (1024 * 1024)) + " MB"
        }
        return null
    }
}
