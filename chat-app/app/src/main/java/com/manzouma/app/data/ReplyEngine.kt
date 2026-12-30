package com.manzouma.app.data

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/**
 * The replies engine (plan item 69): a comment or a message comes in, and the answer is
 * written from the limits he set for that product (item 8) — the price he allows, the data he
 * lets it take, and the words he forbade.
 *
 * It is deterministic on purpose: the same comment and the same limits always give the same
 * reply, so it can be tested and so he can see why it said what it said. When the limits do
 * not cover the question it says so and hands the message back to him instead of inventing.
 */
object ReplyEngine {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    private fun file(): File? {
        val context = appContext ?: return null
        val dir = File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
        return File(dir, "reply-rules.json")
    }

    private fun load(): JSONObject = runCatching {
        val file = file() ?: return JSONObject()
        if (file.exists()) JSONObject(file.readText()) else JSONObject()
    }.getOrDefault(JSONObject())

    private fun save(data: JSONObject) {
        file()?.let { AtomicFile.write(it) { data.toString().toByteArray() } }
    }

    /** What he allows for one product: the price, the data it may take, what it may not say. */
    class Rules(
        val product: String,
        val price: String,
        val collect: List<String>,
        val forbidden: List<String>
    )

    fun rulesOf(product: String): Rules? {
        val item = load().optJSONObject(key(product)) ?: return null
        return Rules(
            product = product,
            price = item.optString("price"),
            collect = strings(item.optJSONArray("collect")),
            forbidden = strings(item.optJSONArray("forbidden"))
        )
    }

    /** Sets the limits for a product, in his own words. Empty fields clear that limit. */
    fun setRules(product: String, price: String, collect: String, forbidden: String): String {
        val name = product.trim()
        if (name.isBlank()) return "محتاجة اسم المنتج."
        val data = load()
        val item = JSONObject().apply {
            put("price", price.trim())
            put("collect", JSONArray(splitList(collect)))
            put("forbidden", JSONArray(splitList(forbidden)))
            put("at", System.currentTimeMillis())
        }
        data.put(key(name), item)
        save(data)
        val parts = ArrayList<String>()
        parts.add("حدود «" + name + "» اتسجلت.")
        parts.add(if (price.isBlank()) "مفيش سعر مسموح — أي سؤال عن السعر بيرجع لك." else "السعر المسموح: " + price.trim())
        parts.add(
            if (splitList(collect).isEmpty()) "مفيش بيانات بتتاخد."
            else "بيانات بتتاخد: " + splitList(collect).joinToString("، ")
        )
        if (splitList(forbidden).isNotEmpty()) parts.add("ممنوع: " + splitList(forbidden).joinToString("، "))
        val line = parts.joinToString(" ")
        return line
    }

    /** All the products he set limits for. */
    fun products(): List<String> = load().keys().asSequence().toList()

    /**
     * The reply, or the reason there is none: a question the limits do not cover goes back to
     * him, and a forbidden subject is refused in his own words rather than answered.
     */
    fun reply(product: String, message: String): BiText {
        val text = message.trim()
        if (text.isBlank()) {
            return BiText("محتاجة نص الرسالة.", "I need the message's words.")
        }
        val rules = rulesOf(product)
            ?: return BiText(
                "ما عندي حدود لـ«" + product + "» لسه، فمش هرد من عندي. قول لي السعر والبيانات المسموحة " +
                    "وأنا أرد.",
                "I have no limits for \"" + product + "\" yet, so I will not answer on my own. Tell me the " +
                    "price and the data you allow and I will answer."
            )

        val lower = text.lowercase()
        rules.forbidden.firstOrNull { it.isNotBlank() && lower.contains(it.lowercase()) }?.let { word ->
            return BiText(
                "الرسالة فيها «" + word + "» وده ممنوع عندك، فمش هرد عليها. راجعها إنت.",
                "The message carries \"" + word + "\" and you forbade that, so I will not answer it. " +
                    "It is yours to review."
            )
        }

        val asksPrice = PRICE_WORDS.any { lower.contains(it) }
        if (asksPrice) {
            if (rules.price.isBlank()) {
                return BiText(
                    "حدود «" + product + "» مفيهاش سعر، فمش هقول سعر من عندي. حدد السعر وأنا أرد.",
                    "The limits for \"" + product + "\" carry no price, so I will not name one. Set the price " +
                        "and I will answer."
                )
            }
            return BiText(
                "السعر " + rules.price + ".",
                "The price is " + rules.price + "."
            )
        }

        val asksData = DATA_WORDS.any { lower.contains(it) }
        if (asksData) {
            if (rules.collect.isEmpty()) {
                return BiText(
                    "مفيش بيانات مسموح آخدها لـ«" + product + "»، فمش هطلب من حد حاجة.",
                    "No data may be collected for \"" + product + "\", so I will not ask anyone for anything."
                )
            }
            return BiText(
                "أقدر آخد: " + rules.collect.joinToString("، ") + ".",
                "I can take: " + rules.collect.joinToString(", ") + "."
            )
        }

        return BiText(
            "الرسالة دي مش داخلة في الحدود اللي حددتها لـ«" + product + "»، فمش هرد من عندي. " +
                "الرسالة: " + text.take(200),
            "This message is outside the limits you set for \"" + product + "\", so I will not answer on my " +
                "own. The message: " + text.take(200)
        )
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "reply_rule", "حدود الردود",
            "بتسجّل حدود الرد لمنتج: السعر المسموح، البيانات اللي تتاخد، والكلام الممنوع",
            ToolKind.PHONE, "reply_rule",
            listOf(
                ToolInput("product", "text"),
                ToolInput("price", "text", required = false),
                ToolInput("collect", "text", required = false),
                ToolInput("forbidden", "text", required = false)
            ),
            returns = "text"
        ),
        ToolSpec(
            "reply_rules", "اعرض حدود الردود",
            "بتقول الحدود المسجلة لكل منتج",
            ToolKind.PHONE, "reply_rules", emptyList(), returns = "text"
        ),
        ToolSpec(
            "reply_draft", "اكتب رد",
            "بتقرا كومنت أو رسالة وبتكتب الرد من حدودك، ولو الحدود مش مغطية السؤال بترجّعه لك",
            ToolKind.PHONE, "reply_draft",
            listOf(ToolInput("product", "text"), ToolInput("message", "text")),
            returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText = when (target) {
        "reply_rule" -> {
            val line = setRules(
                values["product"].orEmpty(),
                values["price"].orEmpty(),
                values["collect"].orEmpty(),
                values["forbidden"].orEmpty()
            )
            BiText(line, line)
        }
        "reply_rules" -> {
            val all = products()
            if (all.isEmpty()) {
                BiText("مفيش حدود مسجلة لأي منتج لسه.", "No limits are set for any product yet.")
            } else {
                val lines = all.map { name ->
                    val rules = rulesOf(name)
                    name + " — سعر: " + (rules?.price?.ifBlank { "مش محدد" } ?: "مش محدد") +
                        " · بيانات: " + (rules?.collect?.joinToString("، ")?.ifBlank { "مفيش" } ?: "مفيش")
                }
                val text = lines.joinToString("\n")
                BiText(text, text)
            }
        }
        "reply_draft" -> reply(values["product"].orEmpty(), values["message"].orEmpty())
        else -> BiText("ما عندي أداة ردود بهذا الاسم.", "I have no reply tool by that name.")
    }

    private fun key(product: String): String = product.trim().lowercase()

    private fun strings(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return (0 until array.length()).mapNotNull { array.optString(it).ifBlank { null } }
    }

    private fun splitList(text: String): List<String> =
        text.split(',', '،', ';', '\n').map { it.trim() }.filter { it.isNotBlank() }

    private val PRICE_WORDS = listOf("سعر", "بكام", "كم", "price", "cost", "how much")
    private val DATA_WORDS = listOf("رقم", "عنوان", "اسم", "موبايل", "شحن", "phone", "address", "name", "deliver")
}
