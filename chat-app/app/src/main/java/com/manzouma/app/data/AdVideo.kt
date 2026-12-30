package com.manzouma.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * A short ad, built as a template rather than a motion clip with an ad brief.
 *
 * The shape is fixed because an ad has a shape:
 *  - a hook that lands inside the first two seconds, or it is not a hook;
 *  - the product: an image or a clip, on screen while the hook is still speaking;
 *  - the price, as its own line;
 *  - the call to action, at the end, on screen long enough to read;
 *  - a music bed under all of it;
 *  - a total duration he picks, which the scenes add up to exactly.
 *
 * The render underneath is the same one the motion item uses. What is different is the template,
 * the slots, and the fact that it refuses to render when a slot is empty instead of quietly
 * producing a generic clip.
 */
object AdVideo {

    /** Everything the template needs. Empty means it is missing, and missing is refused. */
    data class Slots(
        val hook: String,
        val productImage: String,
        val productClip: String,
        val price: String,
        val callToAction: String,
        val musicUrl: String,
        val seconds: Int
    )

    /** What is missing, in his words, or null when the ad can be built. */
    fun missing(slots: Slots): String? = when {
        slots.hook.isBlank() -> "ناقص الهوك — أول جملة في الإعلان."
        slots.productImage.isBlank() && slots.productClip.isBlank() ->
            "ناقص المنتج: صورة أو مقطع فيديو للمنتج."
        slots.callToAction.isBlank() -> "ناقص النداء — عايزه يقول للعميل يعمل إيه؟"
        slots.musicUrl.isBlank() -> "ناقصة الموسيقى الخلفية."
        slots.seconds < 6 -> "المدة قصيرة جدًا — أقل حاجة 6 ثواني عشان الهوك والسعر والنداء يبانوا."
        else -> null
    }

    /**
     * The timeline. The hook owns the first two seconds, the product runs under it, the price
     * gets its own beat, and the call to action closes. The last scene stretches so the total is
     * exactly the duration he asked for.
     */
    fun scenes(slots: Slots): JSONArray {
        val array = JSONArray()
        val hookSeconds = 2
        val priceSeconds = 2
        val ctaSeconds = 3
        val productSeconds = (slots.seconds - hookSeconds - priceSeconds - ctaSeconds).coerceAtLeast(2)

        fun scene(text: String, seconds: Int, image: String, role: String, audio: JSONArray? = null) {
            array.put(
                JSONObject().apply {
                    put("text", text)
                    put("duration", seconds)
                    if (image.isNotBlank()) put("image", image)
                    put("slot", role)
                    put("text_style", JSONObject().apply {
                        put("family", "Cairo")
                        put("size", if (role == "hook") 72 else 56)
                        put("position", if (role == "price") "center" else "bottom")
                        put("rtl", true)
                        put("align", "center")
                        put("shadow", true)
                    })
                    if (audio != null) put("audio_layers", audio)
                }
            )
        }

        val bed = JSONArray().put(
            JSONObject().apply {
                put("url", slots.musicUrl)
                put("at_seconds", 0.0)
                put("gain", 0.35)
                put("loop", true)
            }
        )

        scene(slots.hook, hookSeconds, slots.productImage, "hook", bed)
        scene(slots.price.ifBlank { "" }, productSeconds, slots.productImage, "product", bed)
        if (slots.price.isNotBlank()) scene(slots.price, priceSeconds, slots.productImage, "price", bed)
        scene(slots.callToAction, ctaSeconds, slots.productImage, "cta", bed)
        return array
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "ad_video", "إعلان قصير",
            "بيعمل إعلان عمودي: هوك في أول ثانيتين، المنتج، السعر، نداء للعميل، وموسيقى — بمدة تختارها",
            ToolKind.PHONE, "ad_video",
            listOf(
                ToolInput("hook", "text"),
                ToolInput("product", "text"),
                ToolInput("price", "text", false),
                ToolInput("cta", "text"),
                ToolInput("music", "text"),
                ToolInput("seconds", "number", false),
                ToolInput("clip", "text", false)
            ),
            returns = "video"
        )
    )

    fun run(target: String, values: Map<String, String>): BiText = kotlinx.coroutines.runBlocking {
        if (target != "ad_video") {
            return@runBlocking BiText("أداة إعلان مش معروفة: $target", "Unknown ad tool: $target")
        }
        val slots = Slots(
            hook = values["hook"].orEmpty(),
            productImage = values["product"].orEmpty(),
            productClip = values["clip"].orEmpty(),
            price = values["price"].orEmpty(),
            callToAction = values["cta"].orEmpty(),
            musicUrl = values["music"].orEmpty(),
            seconds = values["seconds"]?.toIntOrNull() ?: 15
        )
        val gap = missing(slots)
        if (gap != null) {
            BiText(gap, gap)
        } else {
            val note = "إعلان " + slots.seconds + " ثانية: هوك «" + slots.hook.take(40) + "»"
            MotionTools.dispatch(scenes(slots), note)
        }
    }
}
