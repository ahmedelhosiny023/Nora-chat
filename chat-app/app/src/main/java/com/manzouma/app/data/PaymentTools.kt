package com.manzouma.app.data

import android.content.Context

/**
 * The payment tools, in the app: a ceiling he sets, a request for an exact amount, his approval
 * of that exact amount, and a charge that only happens when a provider is connected.
 *
 * Nothing here spends money on its own, and nothing pretends it did.
 */
object PaymentTools {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    private fun keeper(): PaymentKeeper? = appContext?.let { PaymentKeeper.of(it) }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "pay_ceiling", "حدد سقف الدفع",
            "بيحدد أقصى مبلغ تقدر تدفعه من غير سؤال تاني، وبيترفض أي مبلغ أكبر منه",
            ToolKind.PHONE, "pay_ceiling",
            listOf(ToolInput("amount", "number"), ToolInput("currency", "text", false)), returns = "text",
            needs = ToolNeeds.HIS_WORD
        ),
        ToolSpec(
            "pay_card", "اسم كارت (اختياري)",
            "اختياري تمامًا: بيسجّل اسم الكارت اللي في الخزنة، والرقم نفسه بيفضل فيها. " +
                "مفيش أي حاجة في التطبيق واقفة على إن كارت موجود",
            ToolKind.PHONE, "pay_card",
            listOf(ToolInput("name", "text")), returns = "text",
            needs = ToolNeeds.HIS_WORD
        ),
        ToolSpec(
            "pay_intent", "طلب دفع",
            "بيفتح طلب دفع بالمبلغ والطريقة اللي إنت قلتهما بالظبط، وبيرجّعهم لك تأكدهم. " +
                "مابيقترحش دفع من نفسه ومابيخصمش حاجة",
            ToolKind.PHONE, "pay_intent",
            listOf(ToolInput("amount", "number"), ToolInput("merchant", "text", false),
                ToolInput("reason", "text", false), ToolInput("currency", "text", false)),
            returns = "text"
        ),
        ToolSpec(
            "pay_approve", "موافقة على مبلغ",
            "بيسجّل موافقتك على المبلغ بالظبط. أي مبلغ مختلف بيترفض",
            ToolKind.PHONE, "pay_approve",
            listOf(ToolInput("id", "text"), ToolInput("amount", "number")), returns = "text",
            needs = ToolNeeds.HIS_WORD
        ),
        ToolSpec(
            "pay_charge", "نفّذ الدفع",
            "بينفّذ الخصم بعد موافقتك على المبلغ بالظبط، وبموافقة تانية منك على التنفيذ نفسه. " +
                "من غير وسيلة دفع متوصلة مابيخصمش حاجة ويقول كده",
            ToolKind.PHONE, "pay_charge",
            listOf(ToolInput("id", "text")), returns = "text",
            needs = ToolNeeds.HIS_WORD
        ),
        ToolSpec(
            "pay_state", "حالة الدفع",
            "بيقول الحالة زي ما هي. مفيش وسيلة دفع متوصلة؟ عادي — مفيش حاجة في التطبيق واقفة عليها",
            ToolKind.PHONE, "pay_state", emptyList(), returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText {
        val keeper = keeper() ?: return BiText("محتاج سياق التطبيق.", "I need the app context.")
        return when (target) {
            "pay_ceiling" -> {
                val amount = values["amount"]?.toDoubleOrNull() ?: -1.0
                val line = keeper.setCeiling(amount, values["currency"].orEmpty())
                BiText(line, line)
            }
            "pay_card" -> {
                val line = keeper.saveCardName(values["name"].orEmpty())
                BiText(line, line)
            }
            "pay_intent" -> {
                val amount = values["amount"]?.toDoubleOrNull() ?: 0.0
                val line = keeper.intent(
                    amount,
                    values["currency"].orEmpty(),
                    values["merchant"].orEmpty(),
                    values["reason"].orEmpty()
                )
                BiText(line, line)
            }
            "pay_approve" -> {
                val id = values["id"].orEmpty()
                val amount = values["amount"]?.toDoubleOrNull() ?: 0.0
                val line = if (id.isBlank()) "محتاج رقم الطلب." else keeper.approve(id, amount)
                BiText(line, line)
            }
            "pay_charge" -> {
                val id = values["id"].orEmpty()
                val line = if (id.isBlank()) "محتاج رقم الطلب." else keeper.charge(id)
                BiText(line, line)
            }
            "pay_state" -> {
                val line = keeper.state()
                BiText(line, line)
            }
            else -> BiText("أداة دفع مش معروفة: $target", "Unknown payment tool: $target")
        }
    }
}
