package com.manzouma.app.data

import android.content.Context
import java.io.File

/**
 * The site she writes, as files on the phone.
 *
 * A site is a project — the same folder the app tools write, under its own id — so nothing
 * new stores anything. What is new is the slug: the name the link carries, kept on the phone
 * so a re-publish replaces the same site instead of making a second one.
 *
 * Static only. A server file is refused by name rather than quietly dropped, because a site
 * that looks published and does nothing is worse than a plain no.
 */
class SiteStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The files: same store, its own id. */
    val project = ProjectStore(context.applicationContext, "site")

    /** The name in the link. Empty until the first publish names it. */
    var slug: String
        get() = prefs.getString(KEY_SLUG, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_SLUG, clean(value)).apply()
        }

    /** The link as it will read once published, or null when there is no slug yet. */
    fun url(baseUrl: String): String? =
        slug.takeIf { it.isNotBlank() }?.let { baseUrl.trimEnd('/') + "/site/" + it + "/" }

    fun files(): List<String> = project.list()

    /** The files a static host cannot run: named, not ignored. */
    fun serverFiles(): List<String> = files().filter { path ->
        path.substringAfterLast('.', "").lowercase() in SERVER_EXTENSIONS
    }

    fun hasPage(): Boolean = files().any { it.endsWith("index.html", ignoreCase = true) }

    fun zip(dest: File): File? = project.zip(dest)

    /** The slug a name turns into: letters, digits and dashes, and never empty. */
    fun slugFor(name: String): String {
        val cleaned = clean(name)
        return cleaned.ifBlank { DEFAULT_SLUG }
    }

    companion object {
        private const val PREFS = "nora_site"
        private const val KEY_SLUG = "slug"
        const val DEFAULT_SLUG = "nora-site"

        /** Everything a static host cannot serve as a page. */
        val SERVER_EXTENSIONS = setOf(
            "php", "phtml", "py", "rb", "jsp", "asp", "aspx", "cgi", "pl", "sh", "exe", "dll"
        )

        /** «محل قطع غيار» becomes «mhl-qt-ghyar» only if it was Latin; Arabic is kept as is. */
        fun clean(value: String): String = value.trim().lowercase()
            .map { character ->
                when {
                    character.isLetterOrDigit() -> character
                    character == '-' || character == '_' -> '-'
                    else -> '-'
                }
            }
            .joinToString("")
            .replace(Regex("-+"), "-")
            .trim('-')
            .take(48)
    }
}
