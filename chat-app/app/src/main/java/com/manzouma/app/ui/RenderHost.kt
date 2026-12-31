package com.manzouma.app.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.CountDownLatch
import kotlinx.coroutines.delay

/**
 * Pictures of real pages, made on the phone with no emulator and no computer.
 *
 * The page is loaded in a real [WebView], laid out at the phone's size, drawn into a bitmap
 * and saved. It is never put on the screen.
 *
 * What it cannot do is said plainly where it is asked for, never drawn as if it were real:
 * only the first screen is drawn, signed out and without scrolling, and another project's
 * code cannot run inside this app at all.
 */
object RenderHost {

    /** The application context, set once by the screen that starts the app. */
    @Volatile
    lateinit var context: Context

    /**
     * A real render of a real web page: the page loads, then it is drawn and saved. The page
     * is never put on the screen; it is laid out and drawn while it sits out of sight.
     */
    @SuppressLint("ThreadConstraint") // drawing runs inside onMain { }
    suspend fun shootUrl(activity: Activity?, url: String): File? {
        if (activity == null) return null
        if (!url.startsWith("https://")) return null
        val metrics = activity.resources.displayMetrics
        val width = metrics.widthPixels.coerceAtLeast(360)
        val height = metrics.heightPixels.coerceAtLeast(640)

        var finished = false
        val web = onMain {
            val view = WebView(activity)
            val holder = FrameLayout(activity)
            holder.addView(view, FrameLayout.LayoutParams(width, height))
            view.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    finished = true
                }
            }
            view.settings.javaScriptEnabled = true
            holder.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
            )
            holder.layout(0, 0, width, height)
            view.loadUrl(url)
            view to holder
        }
        val view = web.first
        val holder = web.second

        var waited = 0
        while (!finished && waited < 15_000) {
            delay(150)
            waited += 150
        }
        // A page paints after it finishes loading: one more quiet moment.
        delay(450)

        return onMain {
            val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            out.eraseColor(0xFFFFFFFF.toInt())
            holder.draw(Canvas(out))
            runCatching { holder.removeAllViews(); view.destroy() }
            save(out)
        }
    }

    private fun save(bitmap: Bitmap): File {
        val dir = File(context.filesDir, "chat/media").apply { mkdirs() }
        val file = File(dir, "shot-" + System.currentTimeMillis() + ".png")
        FileOutputStream(file).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        return file
    }

    private fun <T> onMain(block: () -> T): T {
        val looper = Looper.getMainLooper()
        if (Looper.myLooper() == looper) return block()
        var result: T? = null
        val latch = CountDownLatch(1)
        Handler(looper).post {
            result = block()
            latch.countDown()
        }
        latch.await()
        @Suppress("UNCHECKED_CAST")
        return result as T
    }
}
