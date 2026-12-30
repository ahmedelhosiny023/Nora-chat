package com.manzouma.app.perf

/**
 * The one performance switch the chat reads. It is a plain object here: the standalone app
 * has no perf harness and no adb flags. The default matches the real app, so the thread
 * draws the same way it does on his phone.
 */
object PerfFlags {
    @JvmField var scrollFade: Boolean = true
}
