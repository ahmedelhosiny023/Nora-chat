package com.manzouma.app.data

/**
 * The accounts and services the app can reach, described once.
 *
 * He saw a screen of connectors and wanted his own app to match it. The list is here for a
 * reason that is not decoration: a connector that cannot work for him — because the country
 * has no such rail, or because it costs money he did not agree to — must be refused in plain
 * words when she reaches for it, instead of failing somewhere later as a network error.
 *
 * Nothing here holds a key. A connector either goes through the link flow (he signs in once,
 * the worker keeps the session, the phone keeps the name) or through a permission the phone
 * already has. The two that need neither are the ones the phone does itself.
 *
 * Some connectors are not here at all, and that is deliberate: he asked for them to be gone
 * from the app, not listed as unavailable. A list that still names them is still offering
 * them, so absence is the only honest form of "no".
 */
data class Connector(
    val id: String,
    val title: String,
    /** What it actually takes to get it working, said plainly. */
    val takes: BiText,
    /** False when the service or the rail does not exist for him where he is. */
    val worksHere: Boolean,
    /** False when it needs money he has not agreed to. */
    val free: Boolean,
    /** False when it is real but not worth building for one person. */
    val worth: Boolean,
    /** One line he reads when the answer is no. */
    val note: BiText,
    /**
     * How it actually connects, in his words: the provider's own sign-in for the ones that
     * have a real OAuth flow, or a plain "not available yet" for the ones that do not.
     */
    val how: BiText = BiText("", ""),
    /**
     * How it connects: "oauth" when the provider has a real sign-in flow, "browser" when it
     * has no usable open API and the app's own browser with a saved profile is the path. No
     * third value: a row either connects, or it goes through the browser. Nothing is offered
     * that cannot work.
     */
    val via: String = "oauth",
    /** The site the browser path opens, for a row that connects in the app's browser. */
    val site: String = "",
    /**
     * The sign-in this row rides on. The nine Google rows all share "google": pressing any
     * of them starts the same flow, and the account being linked is one fact, not nine.
     */
    val group: String? = null
)

object ConnectorCatalog {

    /**
     * The phone's own two — contacts and calendar — are not on this page at all: he asked for
     * the page's rows, and the phone's own data needs no entry of its own.
     */
    val ON_THE_PHONE = setOf("contacts", "calendar")

    /** The ones that are only ever the link flow: sign in once, the session stays server-side. */
    val BY_LINK = setOf(
        "gmail", "google_calendar", "google_drive", "google_sheets", "google_docs",
        "google_contacts", "google_tasks", "google_slides", "google_photos",
        "github", "youtube", "facebook", "instagram", "tiktok",
        "spotify", "anghami", "shopify", "zoom", "canva", "pinterest", "x"
    )

    val ALL: List<Connector> = listOf(
        Connector(
            "gmail", "Gmail",
            BiText(
                "تسجيل دخول جوجل الرسمي: بيفتح صفحة جوجل نفسها، وإنت اللي بتسجل دخولك، والجلسة بتفضل عند المشغّل. أول ما يوصل الحساب، كل صفوف جوجل بتقرأ موصولة، واللي ناقصه صلاحية بيقول إنه ناقص.",
                "Google's own sign-in: it opens Google's page, you sign in yourself, and the session stays with the worker. Once the account is linked, every Google row reads connected, and one missing its scope says so."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بريد الجيميل — قراءة وإرسال",
                "Gmail — read and send"
            ),
            how = BiText(
                "تسجيل دخول جوجل الرسمي",
                "Official Google sign-in"
            ),
            group = "google",
        ),
        Connector(
            "google_calendar", "Google Calendar",
            BiText(
                "تسجيل دخول جوجل الرسمي: بيفتح صفحة جوجل نفسها، وإنت اللي بتسجل دخولك، والجلسة بتفضل عند المشغّل. أول ما يوصل الحساب، كل صفوف جوجل بتقرأ موصولة، واللي ناقصه صلاحية بيقول إنه ناقص.",
                "Google's own sign-in: it opens Google's page, you sign in yourself, and the session stays with the worker. Once the account is linked, every Google row reads connected, and one missing its scope says so."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "تقويم جوجل — قراءة ومواعيد",
                "Google Calendar — read and events"
            ),
            how = BiText(
                "تسجيل دخول جوجل الرسمي",
                "Official Google sign-in"
            ),
            group = "google",
        ),
        Connector(
            "google_drive", "Google Drive",
            BiText(
                "تسجيل دخول جوجل الرسمي: بيفتح صفحة جوجل نفسها، وإنت اللي بتسجل دخولك، والجلسة بتفضل عند المشغّل. أول ما يوصل الحساب، كل صفوف جوجل بتقرأ موصولة، واللي ناقصه صلاحية بيقول إنه ناقص.",
                "Google's own sign-in: it opens Google's page, you sign in yourself, and the session stays with the worker. Once the account is linked, every Google row reads connected, and one missing its scope says so."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "الدرايف — ملفات ومجلدات",
                "Drive — files and folders"
            ),
            how = BiText(
                "تسجيل دخول جوجل الرسمي",
                "Official Google sign-in"
            ),
            group = "google",
        ),
        Connector(
            "google_sheets", "Google Sheets",
            BiText(
                "تسجيل دخول جوجل الرسمي: بيفتح صفحة جوجل نفسها، وإنت اللي بتسجل دخولك، والجلسة بتفضل عند المشغّل. أول ما يوصل الحساب، كل صفوف جوجل بتقرأ موصولة، واللي ناقصه صلاحية بيقول إنه ناقص.",
                "Google's own sign-in: it opens Google's page, you sign in yourself, and the session stays with the worker. Once the account is linked, every Google row reads connected, and one missing its scope says so."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "الجداول — قراءة وكتابة",
                "Sheets — read and write"
            ),
            how = BiText(
                "تسجيل دخول جوجل الرسمي",
                "Official Google sign-in"
            ),
            group = "google",
        ),
        Connector(
            "google_docs", "Google Docs",
            BiText(
                "تسجيل دخول جوجل الرسمي: بيفتح صفحة جوجل نفسها، وإنت اللي بتسجل دخولك، والجلسة بتفضل عند المشغّل. أول ما يوصل الحساب، كل صفوف جوجل بتقرأ موصولة، واللي ناقصه صلاحية بيقول إنه ناقص.",
                "Google's own sign-in: it opens Google's page, you sign in yourself, and the session stays with the worker. Once the account is linked, every Google row reads connected, and one missing its scope says so."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "المستندات — قراءة وكتابة",
                "Docs — read and write"
            ),
            how = BiText(
                "تسجيل دخول جوجل الرسمي",
                "Official Google sign-in"
            ),
            group = "google",
        ),
        Connector(
            "google_contacts", "Google Contacts",
            BiText(
                "تسجيل دخول جوجل الرسمي: بيفتح صفحة جوجل نفسها، وإنت اللي بتسجل دخولك، والجلسة بتفضل عند المشغّل. أول ما يوصل الحساب، كل صفوف جوجل بتقرأ موصولة، واللي ناقصه صلاحية بيقول إنه ناقص.",
                "Google's own sign-in: it opens Google's page, you sign in yourself, and the session stays with the worker. Once the account is linked, every Google row reads connected, and one missing its scope says so."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "جهات الاتصال على حساب جوجل",
                "Contacts on the Google account"
            ),
            how = BiText(
                "تسجيل دخول جوجل الرسمي",
                "Official Google sign-in"
            ),
            group = "google",
        ),
        Connector(
            "google_tasks", "Google Tasks",
            BiText(
                "تسجيل دخول جوجل الرسمي: بيفتح صفحة جوجل نفسها، وإنت اللي بتسجل دخولك، والجلسة بتفضل عند المشغّل. أول ما يوصل الحساب، كل صفوف جوجل بتقرأ موصولة، واللي ناقصه صلاحية بيقول إنه ناقص.",
                "Google's own sign-in: it opens Google's page, you sign in yourself, and the session stays with the worker. Once the account is linked, every Google row reads connected, and one missing its scope says so."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "المهام والقوائم",
                "Tasks and lists"
            ),
            how = BiText(
                "تسجيل دخول جوجل الرسمي",
                "Official Google sign-in"
            ),
            group = "google",
        ),
        Connector(
            "google_slides", "Google Slides",
            BiText(
                "تسجيل دخول جوجل الرسمي: بيفتح صفحة جوجل نفسها، وإنت اللي بتسجل دخولك، والجلسة بتفضل عند المشغّل. أول ما يوصل الحساب، كل صفوف جوجل بتقرأ موصولة، واللي ناقصه صلاحية بيقول إنه ناقص.",
                "Google's own sign-in: it opens Google's page, you sign in yourself, and the session stays with the worker. Once the account is linked, every Google row reads connected, and one missing its scope says so."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "العروض التقديمية",
                "Slides"
            ),
            how = BiText(
                "تسجيل دخول جوجل الرسمي",
                "Official Google sign-in"
            ),
            group = "google",
        ),
        Connector(
            "google_photos", "Google Photos",
            BiText(
                "تسجيل دخول جوجل الرسمي: بيفتح صفحة جوجل نفسها، وإنت اللي بتسجل دخولك، والجلسة بتفضل عند المشغّل. أول ما يوصل الحساب، كل صفوف جوجل بتقرأ موصولة، واللي ناقصه صلاحية بيقول إنه ناقص.",
                "Google's own sign-in: it opens Google's page, you sign in yourself, and the session stays with the worker. Once the account is linked, every Google row reads connected, and one missing its scope says so."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "الصور — مكتبة الصور",
                "Photos — the library"
            ),
            how = BiText(
                "تسجيل دخول جوجل الرسمي",
                "Official Google sign-in"
            ),
            group = "google",
        ),
        Connector(
            "github", "GitHub",
            BiText(
                "تسجيل دخول جيتهاب الرسمي (صفحة جيتهاب نفسها). التوكن بيضل عند المشغّل، والتلفون بيعرف بس اسم الحساب.",
                "GitHub's own sign-in (GitHub's page). The token stays with the worker, and the phone knows only the account name."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بيرفع المشاريع ويشغّل البناء. بيلزم من أول يوم.",
                "It holds the projects and runs the builds. Needed from day one."
            ),
            how = BiText(
                "تسجيل دخول جيتهاب الرسمي",
                "Official GitHub sign-in"
            ),
        ),
        Connector(
            "youtube", "YouTube",
            BiText(
                "تسجيل دخول جوجل الرسمي على حساب جوجل اللي عليه القناة.",
                "Google's own sign-in, on the Google account that holds the channel."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بيرفع الفيديوهات ويقرأ أرقام القناة.",
                "It uploads videos and reads the channel's numbers."
            ),
            how = BiText(
                "تسجيل دخول جوجل الرسمي",
                "Official Google sign-in"
            ),
        ),
        Connector(
            "facebook", "Facebook",
            BiText(
                "تسجيل دخول ميتا الرسمي (صفحة فيسبوك نفسها)، والجلسة بتضل عند المشغّل.",
                "Meta's own sign-in (Facebook's page), and the session stays with the worker."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بينشر على صفحتك ويقرأ اللي عليها.",
                "It posts to your page and reads what is on it."
            ),
            how = BiText(
                "تسجيل دخول ميتا الرسمي",
                "Official Meta sign-in"
            ),
        ),
        Connector(
            "instagram", "Instagram",
            BiText(
                "تسجيل دخول ميتا الرسمي، وإنستجرام بيمشي على حساب فيسبوك نفسه.",
                "Meta's own sign-in, and Instagram rides on the same Facebook account."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بينشر صور وفيديو ويكتب الكابشن.",
                "It posts photos and video, and writes the caption."
            ),
            how = BiText(
                "تسجيل دخول ميتا الرسمي",
                "Official Meta sign-in"
            ),
        ),
        Connector(
            "tiktok", "TikTok",
            BiText(
                "تسجيل دخول تيك توك الرسمي (صفحة تيك توك نفسها)، وإنت اللي بتضغط «اربط». ما بينوصل شي من حاله.",
                "TikTok's own sign-in (TikTok's page), and you are the one who presses Connect. Nothing is linked on its own."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بينشر الفيديوهات ويقرأ أرقام الحساب.",
                "It posts videos and reads the account's numbers."
            ),
            how = BiText(
                "تسجيل دخول تيك توك الرسمي",
                "Official TikTok sign-in"
            ),
        ),
        Connector(
            "spotify", "Spotify",
            BiText(
                "تسجيل دخول سبوتيفاي الرسمي (صفحة سبوتيفاي نفسها)، والجلسة بتضل عند المشغّل.",
                "Spotify's own sign-in (Spotify's page), and the session stays with the worker."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بيقرأ مكتبتك وقوائم التشغيل.",
                "It reads your library and playlists."
            ),
            how = BiText(
                "تسجيل دخول سبوتيفاي الرسمي",
                "Official Spotify sign-in"
            ),
        ),
        Connector(
            "anghami", "Anghami",
            BiText(
                "بيقرأ قوائم التشغيل والمفضّلة — بتفتح الموقع في متصفح التطبيق وتسجل دخولك مرة واحدة، والجلسة بتفضل محفوظة. لو الموقع طلب تحقق أو كابتشا، بقولّك الخطوة اللي محتاجاك وبستنى.",
                "It reads your playlists and favourites — it opens the site in the app's browser, you sign in once, and the session stays saved. If the site asks for a check or a captcha, I tell you which step needs you and wait."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بيقرأ قوائم التشغيل والمفضّلة — بتفتح الموقع في متصفح التطبيق وتسجل دخولك مرة واحدة، والجلسة بتفضل محفوظة. لو الموقع طلب تحقق أو كابتشا، بقولّك الخطوة اللي محتاجاك وبستنى.",
                "It reads your playlists and favourites — it opens the site in the app's browser, you sign in once, and the session stays saved. If the site asks for a check or a captcha, I tell you which step needs you and wait."
            ),
            how = BiText(
                "بالمتصفح جوه التطبيق",
                "In the app's own browser"
            ),
            via = "browser", site = "https://www.anghami.com/",
        ),
        Connector(
            "shopify", "Shopify",
            BiText(
                "بيعمل متجر ويضيف منتجات ويقرأ الطلبات — بتفتح الموقع في متصفح التطبيق وتسجل دخولك مرة واحدة، والجلسة بتفضل محفوظة. لو الموقع طلب تحقق أو كابتشا، بقولّك الخطوة اللي محتاجاك وبستنى.",
                "It creates a store, adds products and reads orders — it opens the site in the app's browser, you sign in once, and the session stays saved. If the site asks for a check or a captcha, I tell you which step needs you and wait."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بيعمل متجر ويضيف منتجات ويقرأ الطلبات — بتفتح الموقع في متصفح التطبيق وتسجل دخولك مرة واحدة، والجلسة بتفضل محفوظة. لو الموقع طلب تحقق أو كابتشا، بقولّك الخطوة اللي محتاجاك وبستنى.",
                "It creates a store, adds products and reads orders — it opens the site in the app's browser, you sign in once, and the session stays saved. If the site asks for a check or a captcha, I tell you which step needs you and wait."
            ),
            how = BiText(
                "بالمتصفح جوه التطبيق",
                "In the app's own browser"
            ),
            via = "browser", site = "https://www.shopify.com/",
        ),
        Connector(
            "zoom", "Zoom",
            BiText(
                "تسجيل دخول زووم الرسمي: رابط دخول، وبعده كود بيرجع للسيرفر ويتحول لتوكن، والتوكن بيتجدد لوحده.",
                "Zoom's own sign-in: a sign-in link, then a code that comes back to the server and is exchanged for a token, which refreshes by itself."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بيقرأ الاجتماعات ويعمل اجتماع.",
                "It reads meetings and creates one."
            ),
            how = BiText(
                "تسجيل دخول زووم الرسمي",
                "Official Zoom sign-in"
            ),
        ),
        Connector(
            "canva", "Canva",
            BiText(
                "بيصمم على كانفا وياخد نسخ من التصاميم — بتفتح الموقع في متصفح التطبيق وتسجل دخولك مرة واحدة، والجلسة بتفضل محفوظة. لو الموقع طلب تحقق أو كابتشا، بقولّك الخطوة اللي محتاجاك وبستنى.",
                "It designs in Canva and takes copies of the designs — it opens the site in the app's browser, you sign in once, and the session stays saved. If the site asks for a check or a captcha, I tell you which step needs you and wait."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بيصمم على كانفا وياخد نسخ من التصاميم — بتفتح الموقع في متصفح التطبيق وتسجل دخولك مرة واحدة، والجلسة بتفضل محفوظة. لو الموقع طلب تحقق أو كابتشا، بقولّك الخطوة اللي محتاجاك وبستنى.",
                "It designs in Canva and takes copies of the designs — it opens the site in the app's browser, you sign in once, and the session stays saved. If the site asks for a check or a captcha, I tell you which step needs you and wait."
            ),
            how = BiText(
                "بالمتصفح جوه التطبيق",
                "In the app's own browser"
            ),
            via = "browser", site = "https://www.canva.com/",
        ),
        Connector(
            "pinterest", "Pinterest",
            BiText(
                "بيقرأ اللوحات وبيعمل بن — بتفتح الموقع في متصفح التطبيق وتسجل دخولك مرة واحدة، والجلسة بتفضل محفوظة. لو الموقع طلب تحقق أو كابتشا، بقولّك الخطوة اللي محتاجاك وبستنى.",
                "It reads your boards and pins — it opens the site in the app's browser, you sign in once, and the session stays saved. If the site asks for a check or a captcha, I tell you which step needs you and wait."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بيقرأ اللوحات وبيعمل بن — بتفتح الموقع في متصفح التطبيق وتسجل دخولك مرة واحدة، والجلسة بتفضل محفوظة. لو الموقع طلب تحقق أو كابتشا، بقولّك الخطوة اللي محتاجاك وبستنى.",
                "It reads your boards and pins — it opens the site in the app's browser, you sign in once, and the session stays saved. If the site asks for a check or a captcha, I tell you which step needs you and wait."
            ),
            how = BiText(
                "بالمتصفح جوه التطبيق",
                "In the app's own browser"
            ),
            via = "browser", site = "https://www.pinterest.com/",
        ),
        Connector(
            "x", "X",
            BiText(
                "بيقرأ المنشورات ويكتب تغريدة — بتفتح الموقع في متصفح التطبيق وتسجل دخولك مرة واحدة، والجلسة بتفضل محفوظة. لو الموقع طلب تحقق أو كابتشا، بقولّك الخطوة اللي محتاجاك وبستنى.",
                "It reads posts and writes a post — it opens the site in the app's browser, you sign in once, and the session stays saved. If the site asks for a check or a captcha, I tell you which step needs you and wait."
            ),
            worksHere = true, free = true, worth = true,
            note = BiText(
                "بيقرأ المنشورات ويكتب تغريدة — بتفتح الموقع في متصفح التطبيق وتسجل دخولك مرة واحدة، والجلسة بتفضل محفوظة. لو الموقع طلب تحقق أو كابتشا، بقولّك الخطوة اللي محتاجاك وبستنى.",
                "It reads posts and writes a post — it opens the site in the app's browser, you sign in once, and the session stays saved. If the site asks for a check or a captcha, I tell you which step needs you and wait."
            ),
            how = BiText(
                "بالمتصفح جوه التطبيق",
                "In the app's own browser"
            ),
            via = "browser", site = "https://x.com/",
        )
    )

    fun of(id: String): Connector? = ALL.firstOrNull { it.id == id.trim().lowercase() }

    /** What is worth building, in the order he asked for it. */
    fun worthBuilding(): List<Connector> = ALL.filter { it.worth }

    /** The ones that cannot work for him, so she says so instead of trying. */
    fun cannotWork(): List<Connector> = ALL.filter { !it.worth }

    /**
     * The line she says when he reaches for something that will not work, or null when the
     * connector is fine and there is nothing to warn about.
     */
    fun refusal(id: String): BiText? {
        val connector = of(id) ?: return null
        if (connector.worth) return null
        return connector.note
    }

    /**
     * The connector a tool name belongs to, by the first word of it: `slack_post` is Slack,
     * `granola_notes` is Granola. Null when the name is not a connector at all.
     */
    fun connectorOfTool(name: String): Connector? {
        val clean = name.trim().lowercase()
        if (clean.isEmpty()) return null
        // The longest id first, so a two-word id is not mistaken for a shorter neighbour.
        return ALL.filter { clean == it.id || clean.startsWith(it.id + "_") }
            .maxByOrNull { it.id.length }
    }

    /**
     * What she says when a tool for a connector that will not work is reached for anyway.
     * Null means the name is not one of ours, and the caller's own refusal stands.
     */
    fun refusalForTool(name: String): BiText? {
        val connector = connectorOfTool(name) ?: return null
        return if (connector.worth) null else connector.note
    }

    /** The sign-in a row rides on: its own id, or the group it shares with its siblings. */
    fun signInOf(id: String): String = of(id)?.group ?: id.trim().lowercase()

    /** The rows one sign-in serves: nine for Google, one for everyone else. */
    fun groupOf(signIn: String): List<Connector> = ALL.filter { (it.group ?: it.id) == signIn }

    /** Where a connector's session comes from: the phone itself, a link, or nothing at all. */
    fun route(id: String): String? {
        val clean = id.trim().lowercase()
        // The phone's own two are not rows on the page, but they are still connectors.
        if (clean in ON_THE_PHONE) return "device"
        val connector = of(clean) ?: return null
        return if (connector.via == "browser") "browser" else "link"
    }

    /** The rows that connect by the provider's own sign-in. */
    fun byOauth(): List<Connector> = ALL.filter { it.via != "browser" }

    /** The rows that connect in the app's browser, with a saved session. */
    fun byBrowser(): List<Connector> = ALL.filter { it.via == "browser" }

    /** The site a browser row opens. Empty for a row that connects by OAuth. */
    fun siteOf(id: String): String = of(id)?.site.orEmpty()
}
