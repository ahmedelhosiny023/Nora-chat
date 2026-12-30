package com.manzouma.app.data

import android.content.Context
import com.manzouma.app.net.NoraApi
import org.json.JSONObject
import java.io.File
import java.util.Base64

/**
 * The call tools: place a call, speak into it, hear the answer, end it — and the Messenger path
 * through the app's own browser.
 *
 * Every one of them answers with words, including the failures: no permission, no microphone,
 * nothing understood, no call button found on the page. A call that could not be placed says
 * why instead of going quiet.
 */
object CallTools {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    private fun bridge(): CallBridge {
        val context = appContext ?: error("call tools used before the app attached a context")
        return CallBridge.of(context)
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "call_place", "اتصل برقم",
            "بيطلّع مكالمة على خط التلفون نفسه وبيشغّل السماعة، عشان تكلّم حد بصوتها وتسمع الرد",
            ToolKind.SCREEN, "call_place",
            listOf(ToolInput("number", "text")), returns = "text",
            needs = ToolNeeds.HIS_WORD
        ),
        ToolSpec(
            "call_say", "قول في المكالمة",
            "بيقول جملة بصوتها في المكالمة الشغالة",
            ToolKind.SCREEN, "call_say",
            listOf(ToolInput("text", "text")), returns = "text"
        ),
        ToolSpec(
            "call_listen", "اسمع الرد",
            "بيسجّل من المايك شوية ثواني ويفرّغ اللي اتقال",
            ToolKind.SCREEN, "call_listen",
            listOf(ToolInput("seconds", "number", false)), returns = "text"
        ),
        ToolSpec(
            "call_end", "اقفل المكالمة",
            "بيقفل المكالمة اللي طلعت من التطبيق",
            ToolKind.SCREEN, "call_end", emptyList(), returns = "text"
        ),
        ToolSpec(
            "call_state", "حالة المكالمة",
            "بيقول المكالمة شغالة ولا لأ، وهي في أنهي خطوة",
            ToolKind.SCREEN, "call_state", emptyList(), returns = "text"
        ),
        ToolSpec(
            "messenger_call", "مكالمة ماسنجر",
            "بيفتح ماسنجر في متصفح التطبيق ويدوس على زر المكالمة في المحادثة",
            ToolKind.SCREEN, "messenger_call",
            listOf(ToolInput("who", "text", false)), returns = "text",
            needs = ToolNeeds.HIS_WORD
        )
    )

    /** Runs one call tool. */
    suspend fun run(target: String, values: Map<String, String>): BiText {
        val calls = bridge()
        return when (target) {
            "call_place" -> {
                val number = values["number"].orEmpty()
                if (number.isBlank()) BiText("محتاج الرقم.", "I need the number.")
                else {
                    val line = calls.place(number)
                    BiText(line, line)
                }
            }
            "call_say" -> {
                val text = values["text"].orEmpty()
                if (text.isBlank()) BiText("محتاج الكلام اللي أقوله.", "I need the words to say.")
                else {
                    val line = calls.say(text)
                    BiText(line, line)
                }
            }
            "call_listen" -> {
                val seconds = values["seconds"]?.toIntOrNull() ?: 6
                val line = calls.listen(seconds) { file -> transcribe(file) }
                BiText(line, line)
            }
            "call_end" -> {
                val line = calls.end()
                BiText(line, line)
            }
            "call_state" -> {
                val line = calls.state + if (calls.inCall) " — شغالة" else " — مفيش"
                BiText(line, line)
            }
            "messenger_call" -> {
                val who = values["who"].orEmpty()
                val line = messengerCall(who)
                BiText(line, line)
            }
            else -> BiText("أداة مكالمات مش معروفة: $target", "Unknown call tool: $target")
        }
    }

    /** Opens Messenger in the app's own browser and presses the call button it finds. */
    private suspend fun messengerCall(who: String): String {
        val browser = InAppBrowser.of(appContext ?: return "محتاج سياق التطبيق.")
        val opened = browser.open("https://www.messenger.com/")
        if (opened.contains("ما فتحتش")) return opened
        val table = browser.read().table ?: return "فتحت ماسنجر بس ما قدرتش أقرا الصفحة."
        if (who.isNotBlank()) {
            val search = table.elements.firstOrNull {
                it.role.contains("input") || it.label.contains("بحث") || it.label.contains("search", true)
            }
            if (search != null) {
                browser.type(search.n, who)
            }
        }
        val fresh = browser.read().table ?: table
        val callButton = fresh.elements.firstOrNull {
            val label = it.label.lowercase()
            label.contains("call") || label.contains("اتصال") || label.contains("مكالمة")
        } ?: return "فتحت ماسنجر بس مالقيتش زر مكالمة في الصفحة. لو المحادثة مقفولة، افتحها بإيدك مرة واحدة والباقي عليه."
        val line = browser.tap(callButton.n, approved = true)
        return "ماسنجر: " + line
    }

    /** Sends the recorded file to the worker for transcription. */
    private suspend fun transcribe(file: File): String {
        val bytes = file.readBytes()
        if (bytes.isEmpty()) return ""
        val encoded = Base64.getEncoder().encodeToString(bytes)
        val body = JSONObject().apply {
            put("media_base64", encoded)
            put("mime", "audio/mp4")
            put("name", file.name)
        }
        val answer = NoraApi.post("/transcribe", body)
        return answer.optString("text").ifBlank {
            val segments = answer.optJSONArray("segments")
            if (segments == null) "" else buildString {
                for (i in 0 until segments.length()) {
                    val seg = segments.optJSONObject(i) ?: continue
                    append(seg.optString("text")).append(' ')
                }
            }.trim()
        }
    }
}
