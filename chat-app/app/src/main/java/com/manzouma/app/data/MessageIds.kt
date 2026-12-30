package com.manzouma.app.data

/**
 * Ids for the messages the app makes itself.
 *
 * The clock alone is not enough: two files from one job, or a line and its answer, are added
 * back to back inside the same millisecond, and two messages with one id make a delete, a retry
 * or a reaction land on the wrong one. A counter after the time makes each id unique without
 * giving up the time it was made at.
 */
class MessageIds {

    private val lock = Any()
    private var counter = 0

    fun next(prefix: String): String = synchronized(lock) {
        counter += 1
        prefix + "-" + System.currentTimeMillis() + "-" + counter
    }
}
