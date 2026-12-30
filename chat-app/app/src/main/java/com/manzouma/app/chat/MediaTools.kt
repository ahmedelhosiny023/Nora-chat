package com.manzouma.app.chat

import com.manzouma.app.data.BiText
import com.manzouma.app.data.ImageOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * The four tools the phone runs itself, reached from the model.
 *
 * When she calls one of these, the worker stops and hands the call back instead of running
 * it, because only the phone has the picture. This is where it runs: one function per tool,
 * a file in and a file out, and one short line for her to read back so the conversation
 * carries on as a conversation and not as a job queue.
 */
object MediaTools {

    /** One call from the model: a tool name and its arguments. */
    data class Call(val name: String, val args: JSONObject)

    /**
     * Runs [call] against [source] and returns the line to send back to her, with the file.
     * Throws [ImageOps.Failed] with something he can read when the picture is the wrong kind.
     */
    suspend fun run(call: Call, source: File?, outFolder: File): Pair<BiText, File> =
        withContext(Dispatchers.IO) {
            if (source == null || !source.isFile) throw ImageOps.Failed("ما في صورة مرفقة")
            outFolder.mkdirs()
            val stamp = System.currentTimeMillis()
            val result = when (call.name) {
                "image_resize" -> ImageOps.resize(
                    src = source,
                    dst = File(outFolder, "resized-" + stamp + ".jpg"),
                    width = call.args.optInt("width", 0),
                    height = call.args.optInt("height", 0).takeIf { it > 0 },
                    keepAspect = call.args.optBoolean("keep_aspect", true)
                )
                "image_crop" -> ImageOps.crop(
                    src = source,
                    dst = File(outFolder, "cropped-" + stamp + ".jpg"),
                    x = call.args.optInt("x", 0),
                    y = call.args.optInt("y", 0),
                    width = call.args.optInt("width", 0),
                    height = call.args.optInt("height", 0)
                )
                "image_compress" -> ImageOps.compress(
                    src = source,
                    dst = File(outFolder, "small-" + stamp + ".jpg"),
                    targetKb = call.args.optInt("target_kb", 0).takeIf { it > 0 },
                    quality = call.args.optInt("quality", 82)
                )
                "image_convert" -> {
                    val format = call.args.optString("format", "jpeg").lowercase()
                    val ext = when (format) {
                        "png" -> "png"
                        "webp" -> "webp"
                        else -> "jpg"
                    }
                    ImageOps.convert(source, File(outFolder, "converted-" + stamp + "." + ext), format)
                }
                else -> throw ImageOps.Failed("ما بعرف هالأداة")
            }
            val line = when (call.name) {
                "image_resize" -> BiText(
                    "نفّذت التصغير: " + result.width + "×" + result.height + "، " + result.kilobytes + " كيلوبايت.",
                    "Resized: " + result.width + "×" + result.height + ", " + result.kilobytes + " KB."
                )
                "image_crop" -> BiText(
                    "نفّذت القص: " + result.width + "×" + result.height + "، " + result.kilobytes + " كيلوبايت.",
                    "Cropped: " + result.width + "×" + result.height + ", " + result.kilobytes + " KB."
                )
                "image_compress" -> BiText(
                    "ضغطت الصورة: " + result.kilobytes + " كيلوبايت.",
                    "Compressed: " + result.kilobytes + " KB."
                )
                else -> BiText(
                    "حولت الصيغة: " + result.kilobytes + " كيلوبايت.",
                    "Converted: " + result.kilobytes + " KB."
                )
            }
            line to result.file
        }
}
