package com.manzouma.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Paying, in the app, with his word on the exact amount.
 *
 * Three rules and nothing else:
 *  - the card lives in the vault. What is kept here is a name for it, never the number.
 *  - nothing is charged without an approval of the exact amount. A different amount is refused,
 *    not rounded, not negotiated.
 *  - he sets a ceiling, and an amount above it is refused before anything else happens.
 *
 * When there is no payment provider wired in, a charge says exactly that and charges nothing.
 * A refusal is never silent and never dressed up as success.
 */
class PaymentKeeper(private val context: Context) {

    private val file: File by lazy {
        File(context.filesDir, "nora").apply { if (!exists()) mkdirs() }
            .let { File(it, "payments.json") }
    }

    private fun load(): JSONObject = runCatching {
        if (file.exists()) JSONObject(file.readText()) else JSONObject()
    }.getOrDefault(JSONObject())

    private fun save(data: JSONObject) {
        AtomicFile.write(file) { data.toString().toByteArray() }
    }

    /** Sets the ceiling he chose. Zero means no ceiling was set. */
    fun setCeiling(amount: Double, currency: String): String {
        if (amount < 0) return "السقف ما ينفعش يكون بالسالب."
        val data = load()
        data.put("ceiling", amount)
        data.put("currency", currency.ifBlank { "EGP" })
        save(data)
        return if (amount == 0.0) "شلت السقف. مفيش مبلغ بيتخصم من غير موافقتك على المبلغ بالظبط."
        else "السقف بقى " + money(amount, currency) + ". أي مبلغ أكبر منه بيترفض قبل أي حاجة."
    }

    /** Names the card that is kept in the vault. The number itself never comes here. */
    fun saveCardName(name: String): String {
        if (name.isBlank()) return "محتاج اسم للكارت."
        val data = load()
        data.put("card", name.trim())
        save(data)
        return "الكارت «" + name.trim() + "» متسجّل. الرقم نفسه في الخزنة، ومش بيتكتب في أي مكان تاني."
    }

    /** What is set up right now. */
    fun state(): String {
        val data = load()
        val ceiling = data.optDouble("ceiling", 0.0)
        val currency = data.optString("currency", "EGP")
        val card = data.optString("card", "")
        val parts = ArrayList<String>()
        // A card is his choice, never a requirement: nothing here waits for one.
        parts.add(if (card.isBlank()) "وسيلة دفع متوصلة: مفيش (اختياري)" else "الكارت: $card (في الخزنة)")
        parts.add(if (ceiling <= 0.0) "مفيش سقف محدد" else "السقف: " + money(ceiling, currency))
        val intents = data.optJSONArray("intents") ?: JSONArray()
        parts.add("طلبات دفع: " + intents.length())
        return parts.joinToString(" — ")
    }

    /** Opens a request for an exact amount. Nothing is charged here. */
    fun intent(amount: Double, currency: String, merchant: String, reason: String): String {
        if (amount <= 0.0) return "المبلغ لازم يكون أكبر من صفر."
        val data = load()
        val cur = currency.ifBlank { data.optString("currency", "EGP") }
        val ceiling = data.optDouble("ceiling", 0.0)
        if (ceiling > 0.0 && amount > ceiling) {
            return "المبلغ " + money(amount, cur) + " أكبر من السقف اللي إنت حددته (" + money(ceiling, cur) + "). ما فتحتش أي طلب."
        }
        val intents = data.optJSONArray("intents") ?: JSONArray()
        val id = "pay-" + System.currentTimeMillis()
        intents.put(
            JSONObject().apply {
                put("id", id)
                put("amount", amount)
                put("currency", cur)
                put("merchant", merchant.take(120))
                put("reason", reason.take(240))
                put("status", "awaiting_approval")
                put("at", System.currentTimeMillis())
            }
        )
        data.put("intents", intents)
        save(data)
        return "باللي قلته إنت: طلب دفع " + id + " بمبلغ " + money(amount, cur) +
            (if (merchant.isBlank()) "" else " لـ" + merchant) +
            ". محتاج موافقتك على المبلغ ده بالظبط قبل أي خصم."
    }

    /** His approval, for the exact amount only. */
    fun approve(id: String, amount: Double): String {
        val data = load()
        val intents = data.optJSONArray("intents") ?: return "مفيش طلبات دفع."
        for (i in 0 until intents.length()) {
            val item = intents.optJSONObject(i) ?: continue
            if (item.optString("id") != id) continue
            val wanted = item.optDouble("amount")
            if (kotlin.math.abs(wanted - amount) > 0.009) {
                return "المبلغ اللي وافقت عليه (" + money(amount, item.optString("currency")) +
                    ") مش نفس مبلغ الطلب (" + money(wanted, item.optString("currency")) + "). ما اتعملش حاجة."
            }
            val ceiling = data.optDouble("ceiling", 0.0)
            if (ceiling > 0.0 && amount > ceiling) {
                return "المبلغ فوق السقف (" + money(ceiling, item.optString("currency")) + "). ما اتعملش حاجة."
            }
            item.put("status", "approved")
            item.put("approved_at", System.currentTimeMillis())
            save(data)
            return "اتوافق على " + money(amount, item.optString("currency")) + " — لسه مفيش خصم، الخصم خطوة تانية."
        }
        return "مفيش طلب بالرقم " + id + "."
    }

    /** The charge itself. Without a provider it charges nothing and says so. */
    fun charge(id: String): String {
        val data = load()
        val intents = data.optJSONArray("intents") ?: return "مفيش طلبات دفع."
        for (i in 0 until intents.length()) {
            val item = intents.optJSONObject(i) ?: continue
            if (item.optString("id") != id) continue
            if (item.optString("status") != "approved") {
                return "الطلب " + id + " لسه مش متوافق عليه. مفيش خصم."
            }
            return "مفيش وسيلة دفع متوصلة في التطبيق، فما اخصمش حاجة. الطلب " + id +
                " بيفضل زي ما هو، وما بطلبش منك توصّل حاجة عشان يفضل شغّال."
        }
        return "مفيش طلب بالرقم " + id + "."
    }

    private fun money(amount: Double, currency: String): String {
        val whole = amount.toLong()
        val cents = Math.round((amount - whole) * 100).toInt()
        val text = if (cents == 0) whole.toString() else whole.toString() + "." + cents.toString().padStart(2, '0')
        return text + " " + currency.ifBlank { "EGP" }
    }

    companion object {
        @Volatile
        private var shared: PaymentKeeper? = null

        fun of(context: Context): PaymentKeeper =
            shared ?: synchronized(this) {
                shared ?: PaymentKeeper(context.applicationContext).also { shared = it }
            }
    }
}
