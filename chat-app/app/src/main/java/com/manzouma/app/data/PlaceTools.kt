package com.manzouma.app.data

import android.content.Context

/**
 * The place tools: a reminder that fires when he arrives somewhere.
 *
 * They sit with the other phone tools and answer in words, including when the place cannot be
 * found or the location permission is missing.
 */
object PlaceTools {

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "place_remind", "فكّرني لما أوصل مكان",
            "بيسجّل تذكير يشتغل لما توصل مكان معيّن، بنطاق تحدده",
            ToolKind.PHONE, "place_remind",
            listOf(ToolInput("place", "text"), ToolInput("radius", "number", false), ToolInput("note", "text", false)),
            returns = "text"
        ),
        ToolSpec(
            "place_list", "تذكيرات الأماكن",
            "بيوريك تذكيرات الأماكن المسجّلة",
            ToolKind.PHONE, "place_list", emptyList(), returns = "text"
        ),
        ToolSpec(
            "place_clear", "امسح تذكيرات الأماكن",
            "بيشيل كل تذكيرات الأماكن",
            ToolKind.PHONE, "place_clear", emptyList(), returns = "text"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText {
        val context = appContext ?: return BiText(
            "محتاج سياق التطبيق عشان أسجّل التذكير.",
            "I need the app context to register the reminder."
        )
        return when (target) {
            "place_remind" -> {
                val place = values["place"].orEmpty()
                val radius = values["radius"]?.toIntOrNull() ?: 200
                val note = values["note"].orEmpty()
                val line = PlaceReminders.add(context, place, radius, note)
                BiText(line, line)
            }
            "place_list" -> {
                val line = PlaceReminders.list(context)
                BiText(line, line)
            }
            "place_clear" -> {
                val line = PlaceReminders.clear(context)
                BiText(line, line)
            }
            else -> BiText("أداة مكان مش معروفة: $target", "Unknown place tool: $target")
        }
    }
}
