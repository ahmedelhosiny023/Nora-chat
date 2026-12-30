package com.manzouma.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract

/**
 * The Drive copy of her memory.
 *
 * He picks one folder in his own Drive, once. From then on the same memory file is written
 * into it every time a fact is added or removed, and the app keeps the phone's permission to
 * that folder across restarts. Nothing here talks to Google: the phone's own Drive app does,
 * with his account, so there is no key, no sign-in and no service.
 *
 * The same folder is how memory comes back: on a new phone he picks it again and the file in
 * it is read into the phone.
 */
object DriveMirror {

    const val FILE_NAME = "nora-memory.json"
    private const val PREFS = "nora_drive"
    private const val KEY_TREE = "tree"
    private const val KEY_AT = "synced_at"

    /** The picker: a folder in Drive, chosen once. */
    fun chooseIntent(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
        addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )
    }

    /** Remembers the folder for good, so the mirror keeps working after a restart. */
    fun keep(context: Context, tree: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                tree,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        prefs(context).edit().putString(KEY_TREE, tree.toString()).apply()
    }

    fun tree(context: Context): Uri? =
        prefs(context).getString(KEY_TREE, null)?.let { runCatching { Uri.parse(it) }.getOrNull() }

    /** The folder's own name, for the line on the memory page. */
    fun folderName(context: Context): String? {
        val tree = tree(context) ?: return null
        return runCatching {
            DocumentsContract.getTreeDocumentId(tree).substringAfterLast(':').ifBlank { "Drive" }
        }.getOrNull()
    }

    fun syncedAt(context: Context): Long? = prefs(context).getLong(KEY_AT, 0L).takeIf { it > 0L }

    /**
     * Writes any file into the folder he chose, under its own name.
     *
     * The same route as the memory copy: the phone's own Drive app does the writing, so there
     * is no key and no account in the app. False when no folder was chosen.
     */
    fun writeFile(context: Context, fileName: String, bytes: ByteArray): Boolean {
        val tree = tree(context) ?: return false
        val resolver = context.contentResolver
        val document = existing(context, tree, fileName) ?: runCatching {
            DocumentsContract.createDocument(resolver, parent(tree), "application/octet-stream", fileName)
        }.getOrNull() ?: return false
        return runCatching {
            resolver.openOutputStream(document, "wt")?.use { stream -> stream.write(bytes) }
        }.getOrNull() != null
    }

    /** Writes the memory into the chosen folder. True when it landed. */
    fun write(context: Context, json: String): Boolean {
        val tree = tree(context) ?: return false
        val resolver = context.contentResolver
        val document = existing(context, tree) ?: runCatching {
            DocumentsContract.createDocument(resolver, parent(tree), "application/json", FILE_NAME)
        }.getOrNull() ?: return false
        val written = runCatching {
            resolver.openOutputStream(document, "wt")?.use { stream ->
                stream.write(json.toByteArray(Charsets.UTF_8))
            }
        }.getOrNull()
        if (written == null) return false
        prefs(context).edit().putLong(KEY_AT, System.currentTimeMillis()).apply()
        return true
    }

    /**
     * The copy as a document the phone can open: the Drive app takes it, with the permission
     * this app already holds for that folder.
     *
     * A web link is not something the folder route can give: Drive keeps the file's own id to
     * itself, and an app without Drive API access cannot build a real link to it. What this
     * returns is the file itself, for the Drive app to open.
     */
    fun document(context: Context): Uri? {
        val tree = tree(context) ?: return null
        return existing(context, tree)
    }

    /**
     * Opens the copy in his own Drive app: the file itself when it is there, the folder when
     * it is not. One tap, no link, and nothing of his leaves the phone to make it work.
     */
    fun open(context: Context): Boolean {
        val copy = document(context)
        val uri = copy ?: tree(context) ?: return false
        val type = if (copy != null) "application/json" else DocumentsContract.Document.MIME_TYPE_DIR
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, type)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /** Deletes the copy in Drive. The phone's own memory is untouched. */
    fun delete(context: Context): Boolean {
        val tree = tree(context) ?: return false
        val document = existing(context, tree) ?: return false
        val gone = runCatching { DocumentsContract.deleteDocument(context.contentResolver, document) }
            .getOrDefault(false)
        if (gone) prefs(context).edit().remove(KEY_AT).apply()
        return gone
    }

    /** The memory file as it is in Drive, or null when there is none yet. */
    fun read(context: Context): String? {
        val tree = tree(context) ?: return null
        val document = existing(context, tree) ?: return null
        return runCatching {
            context.contentResolver.openInputStream(document)?.use { stream ->
                String(stream.readBytes(), Charsets.UTF_8)
            }
        }.getOrNull()
    }

    private fun parent(tree: Uri): Uri = DocumentsContract.buildDocumentUriUsingTree(
        tree,
        DocumentsContract.getTreeDocumentId(tree)
    )

    private fun existing(context: Context, tree: Uri, name: String = FILE_NAME): Uri? {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(
            tree,
            DocumentsContract.getTreeDocumentId(tree)
        )
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        runCatching {
            context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
                while (cursor.moveToNext()) {
                    if (cursor.getString(1) == name) {
                        return DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0))
                    }
                }
            }
        }
        return null
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
