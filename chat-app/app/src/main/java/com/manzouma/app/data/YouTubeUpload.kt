package com.manzouma.app.data

import org.json.JSONObject

/**
 * Putting a video on his channel (plan item 45): the file goes up, and the address that comes
 * back is the video's own.
 *
 * The upload runs on his own Google authorisation, which the worker holds. A video upload needs
 * a scope that reading mail does not, so the honest answers are three: the address, "your
 * Google consent does not cover uploads yet", or "the upload failed and here is what it said".
 * None of them pretends the video is up when it is not.
 */
object YouTubeUpload {

    /** What he reads, from what the worker answered. */
    fun say(answer: JSONObject?, title: String): BiText {
        if (answer == null) {
            return BiText(
                "ما وصلني رد من السيرفر على رفع «" + title + "». الفيديو مش مرفوع.",
                "The server gave no answer for uploading \"" + title + "\". The video is not uploaded."
            )
        }
        val url = answer.optString("video_url").trim()
        if (url.isNotBlank()) {
            return BiText(
                "الفيديو «" + title + "» اترفع: " + url,
                "The video \"" + title + "\" is uploaded: " + url
            )
        }
        val error = answer.optString("error").trim()
        if (error == "not_linked" || answer.optBoolean("linked") == false && error.isBlank()) {
            return BiText(
                "الرفع محتاج قناتك على يوتيوب مربوطة. ده لينك واحد تدوس عليه وتدخل بحسابك، وبعدها الرفع بيمشي لوحده.",
                "Uploading needs your YouTube channel linked. That is one link you tap and sign in with your account, and then uploads run on their own."
            )
        }
        if (error == "missing_scope") {
            return BiText(
                "الرفع محتاج موافقة جوجل على صلاحية الرفع. افتح لينك الربط ووافق، وبعدها الفيديو يطلع.",
                "Uploading needs your Google consent for the upload scope. Open the linking link and approve it, and then the video goes up."
            )
        }
        val needsConsent = answer.optBoolean("needs_consent", false) ||
            error.contains("scope", ignoreCase = true) ||
            error.contains("unauthorized", ignoreCase = true) ||
            error.contains("consent", ignoreCase = true)
        if (needsConsent) {
            return BiText(
                "الرفع محتاج موافقة جوجل على صلاحية الرفع على يوتيوب، ودي حاجة إنت اللي بتوافق عليها. " +
                    "الفيديو جاهز ومش مرفوع لحد ما توافق.",
                "Uploading needs your Google consent for the YouTube upload scope, and that is yours to give. " +
                    "The video is ready and not uploaded until you do."
            )
        }
        return BiText(
            "ما اترفعش «" + title + "»: " + (error.ifBlank { "السيرفر ما قالش السبب" }),
            "The video \"" + title + "\" was not uploaded: " + (error.ifBlank { "the server gave no reason" })
        )
    }
}
