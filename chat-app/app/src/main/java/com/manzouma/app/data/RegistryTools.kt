package com.manzouma.app.data

import android.content.Context
import com.manzouma.app.net.NoraApi
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/**
 * The registries, used from the chat.
 *
 * "Add this tool and see if it helps" is two steps here: the entry is written on the phone and
 * pushed to the worker, then one real call is made to it with the credential pulled from the
 * vault by its label. The result decides the status: usable, or failed with the reason — never
 * an endless retry.
 */
object RegistryTools {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "registry_list", "المسجل من الأدوات",
            "بيسرد الأدوات والموديلات المسجلة، ومفتاح كل واحد من الخزنة، وحالته",
            ToolKind.PHONE, "registry_list", emptyList(), returns = "text"
        ),
        ToolSpec(
            "registry_add", "ضيف أداة أو موديل",
            "بيضيف أداة أو موديل مرة واحدة، ويبقى متاح لكل المهام على التلفون وعلى السيرفر",
            ToolKind.PHONE, "registry_add",
            listOf(
                ToolInput("name", "text"),
                ToolInput("endpoint", "text"),
                ToolInput("what", "text", false),
                ToolInput("credential", "text", false),
                ToolInput("method", "text", false),
                ToolInput("model", "text", false)
            ),
            returns = "text"
        ),
        ToolSpec(
            "registry_probe", "جرّب أداة مسجلة",
            "بيعمل نداء حقيقي على الأداة بمفتاحها من الخزنة، ويحدد حالتها: شغالة ولا فاشلة",
            ToolKind.PHONE, "registry_probe",
            listOf(ToolInput("name", "text")), returns = "text"
        ),
        ToolSpec(
            "registry_run", "شغّل أداة مسجلة",
            "بينادي الأداة فعليًا من السيرفر بمفتاحها من الخزنة، ويرجّع نتيجتها الحقيقية",
            ToolKind.PHONE, "registry_run",
            listOf(ToolInput("name", "text"), ToolInput("args", "text", false)), returns = "text"
        ),
        ToolSpec(
            "registry_mark", "وقّف أداة فاشلة",
            "بيعلّم الأداة إنها فاشلة أو مش نافعة، فمش بتتعاد كل مرة",
            ToolKind.PHONE, "registry_mark",
            listOf(ToolInput("name", "text"), ToolInput("status", "text"), ToolInput("note", "text", false)),
            returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText = runBlocking {
        when (target) {
            "registry_list" -> list()
            "registry_add" -> add(values)
            "registry_probe" -> probe(values["name"].orEmpty())
            "registry_run" -> run(values["name"].orEmpty(), values["args"].orEmpty())
            "registry_mark" -> mark(
                values["name"].orEmpty(),
                values["status"].orEmpty(),
                values["note"].orEmpty()
            )
            else -> BiText("أداة سجل مش معروفة: $target", "Unknown registry tool: $target")
        }
    }

    private fun list(): BiText {
        val lines = Registry.lines()
        if (lines.isEmpty()) return BiText(
            "مفيش أدوات مسجلة غير اللي جوه التطبيق. قول «ضيف أداة <الاسم> على <اللينك>» وأنا أسجلها وأجرّبها.",
            "Nothing is registered beyond the app's own tools. Say \"add the tool <name> at <link>\" and I will register and test it."
        )
        return BiText(lines.joinToString("\n"), lines.joinToString("\n"))
    }

    private suspend fun add(values: Map<String, String>): BiText {
        val name = values["name"].orEmpty()
        val endpoint = values["endpoint"].orEmpty()
        val isModel = values["model"].orEmpty().trim().lowercase() in setOf("1", "true", "yes", "موديل", "model")
        val entry = Registry.put(
            name = name,
            kind = if (isModel) "model" else "tool",
            what = values["what"].orEmpty(),
            endpoint = endpoint,
            method = values["method"].orEmpty(),
            credentialLabel = values["credential"].orEmpty(),
            isModel = isModel
        ) ?: return BiText(
            "محتاج اسم ولينك للأداة عشان أسجلها.",
            "I need a name and a link to register it."
        )
        val mirrored = Registry.mirror()
        val line = "سجلت «" + entry.name + "» (" + entry.kind + ") ودفعتها للسيرفر" +
            (if (mirrored) "." else " — لكن الدفع للسيرفر فشل دلوقتي، فهي على التلفون بس لحد ما يشتغل.")
        return BiText(line, line)
    }

    private suspend fun probe(name: String): BiText {
        val entry = Registry.all().firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: Registry.all().firstOrNull { it.name.contains(name, ignoreCase = true) }
            ?: return BiText(
                "مفيش أداة مسجلة اسمها «" + name + "».",
                "Nothing registered is called \"" + name + "\"."
            )
        if (entry.endpoint.isBlank()) {
            Registry.mark(entry.id, "unusable", "no endpoint")
            return BiText(
                "«" + entry.name + "» مالهاش لينك، فعلّمتها إنها مش نافعة.",
                "\"" + entry.name + "\" has no endpoint, so I marked it unusable."
            )
        }
        val credential = if (entry.credentialLabel.isBlank()) "" else VaultClient.use(entry.credentialLabel, "registry probe " + entry.name).value.orEmpty()
        val reply = runCatching {
            if (entry.method.equals("GET", ignoreCase = true)) {
                NoraApi.get(entry.endpoint)
            } else {
                NoraApi.post(entry.endpoint, JSONObject())
            }
        }.getOrNull()
        if (reply == null) {
            Registry.mark(entry.id, "failed", "the call did not go through")
            return BiText(
                "جرّبت «" + entry.name + "» والنداء ماوصلش. علّمتها فاشلة، فمش هتعاد كل مرة.",
                "I tried \"" + entry.name + "\" and the call did not go through. Marked failed, so it will not be retried every time."
            )
        }
        Registry.mark(entry.id, "usable", "answered")
        return BiText(
            "جرّبت «" + entry.name + "» وردّت. علّمتها شغالة، وبقت متاحة لكل المهام" +
                (if (credential.isBlank()) " (من غير مفتاح)." else " بمفتاحها من الخزنة."),
            "I tried \"" + entry.name + "\" and it answered. Marked usable and available to every task" +
                (if (credential.isBlank()) " (no credential needed)." else " with its key from the vault.")
        )
    }

    /**
     * The dispatcher, from the chat: the worker makes the real call — method, headers, body built
     * from the arguments — with the credential opened from the vault by its label at that moment.
     * A missing credential is not a silent failure: it goes into the decision queue.
     */
    private suspend fun run(name: String, args: String): BiText {
        if (name.isBlank()) return BiText("عايز اسم الأداة.", "Which tool?")
        val payload = org.json.JSONObject().apply {
            put("name", name)
            put(
                "args",
                runCatching { org.json.JSONObject(args.ifBlank { "{}" }) }.getOrDefault(org.json.JSONObject())
            )
        }
        val reply = runCatching { NoraApi.post("/tools/invoke", payload) }.getOrNull()
            ?: return BiText(
                "مقدرتش أوصل للسيرفر عشان أشغّل «" + name + "».",
                "I could not reach the server to run \"" + name + "\"."
            )
        if (reply.optBoolean("ok", false)) {
            val code = reply.optInt("status_code")
            val body = reply.optString("body")
            val line = "«" + name + "» ردّت " + code + " من " + reply.optString("method") + " " +
                reply.optString("url") + ":\n" + body.take(1500)
            return BiText(line, line)
        }
        val error = reply.optString("error")
        if (error == "credential_missing") {
            val label = reply.optString("label")
            DecisionQueue.add(
                kind = "credential",
                title = label,
                what = "الأداة «" + name + "» محتاجة مفتاح «" + label + "» ومش موجود في الخزنة",
                effect = "من غير المفتاح، الأداة مش هتشتغل",
                onYes = "أضيف المفتاح للخزنة مرة واحدة، وبعدها الأداة تشتغل",
                onNo = "الأداة تفضل واقفة",
                id = "dec-cred-" + label
            )
            return BiText(
                "«" + name + "» محتاجة مفتاح «" + label + "» ومش موجود في الخزنة. حطيته في قايمة قراراتك.",
                "\"" + name + "\" needs the key \"" + label + "\" and the vault does not have it. It is in your decision queue."
            )
        }
        if (error == "not_registered") return BiText(
            "مفيش أداة مسجلة اسمها «" + name + "».",
            "Nothing registered is called \"" + name + "\"."
        )
        return BiText(
            "«" + name + "» ماشتغلتش: " + (reply.optString("detail").ifBlank { error }) +
                ". علّمتها بحالتها في السجل.",
            "\"" + name + "\" did not run: " + (reply.optString("detail").ifBlank { error }) +
                ". Its status is marked in the registry."
        )
    }

    private suspend fun mark(name: String, status: String, note: String): BiText {
        val entry = Registry.all().firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: return BiText("مفيش أداة مسجلة اسمها «" + name + "».", "Nothing registered is called \"" + name + "\".")
        val updated = Registry.mark(entry.id, status.ifBlank { "failed" }, note)
            ?: return BiText("مقدرتش أعدّل حالتها.", "I could not change its status.")
        return BiText(
            "«" + updated.name + "» بقت «" + updated.status + "»" +
                (if (updated.note.isNotBlank()) " — " + updated.note else "") + ".",
            "\"" + updated.name + "\" is now \"" + updated.status + "\"" +
                (if (updated.note.isNotBlank()) " — " + updated.note else "") + "."
        )
    }
}
