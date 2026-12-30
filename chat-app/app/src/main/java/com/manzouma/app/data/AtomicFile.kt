package com.manzouma.app.data

import java.io.File

/**
 * A file replaced in one step.
 *
 * Every store here writes its whole file on each change: the thread, the memory, the persona,
 * the reminders, the decisions, the plans, the registry. The old shape wrote a temporary file,
 * deleted the real one, then renamed - and a crash, a full disk or a rename that fails in
 * between leaves nothing behind at all. On this filesystem a rename onto an existing file
 * replaces it in one step, so the delete was not only unnecessary: it was the window in which
 * his data disappears.
 */
object AtomicFile {

    /**
     * Writes [content] to [target] through a temporary file beside it. False when it did not land.
     *
     * The bytes are made inside the same guarded step as the write, because making them can fail
     * too: sealing a file needs the phone's keystore, and a keystore that will not answer must
     * leave the last good file in place, not take the store down with it.
     */
    fun write(target: File, content: () -> ByteArray): Boolean = runCatching {
        val bytes = content()
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".tmp")
        temp.writeBytes(bytes)
        if (temp.renameTo(target)) return@runCatching true
        // A rename the filesystem refused: write in place and drop the temporary, rather than
        // leave him with a temporary file and no data.
        target.writeBytes(bytes)
        temp.delete()
        true
    }.getOrDefault(false)
}
