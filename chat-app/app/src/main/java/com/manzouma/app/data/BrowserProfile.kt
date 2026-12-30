package com.manzouma.app.data

import android.content.Context
import java.io.File

/**
 * The browser's own profile, kept between runs.
 *
 * The point of this file is the thing that makes a browser useful to him: the session stays
 * signed in. Android's WebView already keeps its cookie store on disk, so what is needed here
 * is to make that explicit, to keep one directory that belongs to the browser and nothing else,
 * and to be able to say plainly where the profile lives when he asks.
 *
 * Nothing in this file signs in for him. A login either comes from the vault through
 * [VaultStore] on a page that asks for it, or it happens once by his own hand inside the
 * browser, and the profile is what keeps it.
 */
class BrowserProfile(private val context: Context) {

    /** The one directory the browser keeps its state in. */
    val dir: File by lazy {
        File(context.filesDir, "browser-profile").apply { if (!exists()) mkdirs() }
    }

    /** Where downloaded files land before they are handed to the media library. */
    val downloads: File by lazy {
        File(context.cacheDir, "browser-downloads").apply { if (!exists()) mkdirs() }
    }

    /** A phone-width user agent: sites serve their mobile layout, which is the one he sees. */
    val userAgent: String =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/126.0.0.0 Mobile Safari/537.36"

    /** True once a page has actually been opened in this profile. */
    fun hasRun(): Boolean = File(dir, "opened").exists()

    /** Marks that the profile has been used, so a later run knows the cookies are not fresh. */
    fun markOpened() {
        runCatching { File(dir, "opened").writeText(System.currentTimeMillis().toString()) }
    }

    /** What the profile holds, in words he can read back to himself. */
    fun describe(): String =
        if (hasRun()) "البروفايل محفوظ في " + dir.absolutePath + " — الجلسات بتفضل بعد إعادة التشغيل."
        else "البروفايل جديد — أول ما تفتح موقع، الجلسة بتتحفظ فيه."

    companion object {
        /** One profile for the whole app: a second one would split the sessions in two. */
        @Volatile
        private var shared: BrowserProfile? = null

        fun of(context: Context): BrowserProfile =
            shared ?: synchronized(this) {
                shared ?: BrowserProfile(context.applicationContext).also { shared = it }
            }
    }
}
