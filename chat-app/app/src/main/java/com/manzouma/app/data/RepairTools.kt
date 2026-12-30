package com.manzouma.app.data

/**
 * «أصلح البناء»: the way the model reaches the repair loop.
 *
 * `data/RepairLoop.kt` reads a compiler's failure and writes the ask; `ChatHost.startBuildLoop`
 * builds, repairs and builds again. Both are real and neither could be started by her: the only
 * door was `android_build`, which needs a file attached to the message. This is the other door -
 * the project she already has on the phone, built and repaired the same way.
 *
 * It spends no money and publishes nothing: it builds the project he already has, and the APK
 * comes back as a file in the chat.
 */
object RepairTools {

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "repair_start", "أصلح البناء",
            "بتبني مشروع التطبيق اللي على التليفون، ولو البناء فشل بتقرأ خطأ المترجم زي ما هو " +
                "وبتصلح الملفات اللي سمّاها وبتعيد البناء، لحد تلات محاولات، وبعدها بتقول اللي لسه بايظ",
            ToolKind.PHONE, "repair_start",
            emptyList(),
            returns = "file"
        )
    )
}
