package com.manzouma.app.data

/**
 * Setting up an account or a page (plan item 9): the app opens the right page and fills what it
 * already knows, and stops at the line it cannot cross — the code that goes to his phone or his
 * mail. That line is his, and the app says so instead of pretending it made an account.
 */
object AccountSetup {

    /** The page where each platform's sign-up actually starts. */
    fun signUpPage(platform: String): String? = when (platform.trim().lowercase()) {
        "facebook", "فيس", "فيسبوك" -> "https://www.facebook.com/reg/"
        "instagram", "انستجرام", "إنستجرام" -> "https://www.instagram.com/accounts/emailsignup/"
        "tiktok", "تيك توك", "تيكتوك" -> "https://www.tiktok.com/signup"
        "youtube", "يوتيوب" -> "https://accounts.google.com/signup"
        "github", "جيت هاب", "جيتهاپ" -> "https://github.com/signup"
        "shopify", "شوبيفاي" -> "https://www.shopify.com/free-trial"
        "spotify", "سبوتيفاي" -> "https://www.spotify.com/signup"
        else -> null
    }

    /** What he is told: what was opened, what the app did, and the line it stops at. */
    fun say(platform: String, page: String?): BiText {
        if (page == null) {
            return BiText(
                "ما عنديش صفحة تسجيل لـ«" + platform + "». قول لي اسم المنصة زي ما هي أو ابعتلي لينك صفحة التسجيل.",
                "I have no sign-up page for \"" + platform + "\". Give me the platform's own name or send me the sign-up link."
            )
        }
        return BiText(
            "فتحت صفحة تسجيل «" + platform + "»: " + page + "\n" +
                "اللي بعمله: أفتح الصفحة وأملا اللي أعرفه. اللي مش بعمله: كود التحقق اللي بييجي على تليفونك " +
                "أو إيميلك — ده بيتكتب بإيدك إنت، وبعدها الحساب بيكمل عادي.",
            "I opened the " + platform + " sign-up page: " + page + "\n" +
                "What I do: open the page and fill in what I know. What I do not do: the verification code that " +
                "goes to your phone or your mail — you type that yourself, and the account carries on normally."
        )
    }
}
