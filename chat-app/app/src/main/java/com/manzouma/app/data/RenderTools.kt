package com.manzouma.app.data

import android.app.Activity
import android.content.Context
import com.manzouma.app.ui.RenderHost
import java.io.File
import java.lang.ref.WeakReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The render tools: a picture of a real page, made on the phone.
 *
 * The loop they serve is his: «ورّيني الشاشة» ← تعديلات ← تعديل ← «ورّيني تاني». A picture
 * needs no build, no APK and no signing, and that is the whole point of it living here.
 *
 * Every picture says how it was made. A page this app cannot honestly photograph is refused
 * in words, with what it can do instead — never drawn approximately and passed off as real.
 * The app's own screens are not photographed at all: he sees them on his phone.
 */
object RenderTools {

    @Volatile
    private var activity: WeakReference<Activity>? = null

    /**
     * The pictures a call made, filed under that call's own key.
     *
     * One slot was not enough: two messages can be in flight at once now, and with one slot the
     * second screen call took the first one's pictures - or took none, because the first had
     * already emptied it. Each call files its pictures under its own key and takes only those.
     */
    private val shotsLock = Any()
    private val shots = HashMap<String, List<File>>()

    /** The vault and the chat's own folder: a project's pictures come through GitHub. */
    @Volatile
    private var vault: VaultStore? = null

    @Volatile
    private var mediaFolder: File? = null

    fun attach(context: Context) {
        RenderHost.context = context.applicationContext
    }

    /** The screen on show: the picture is drawn inside its own window, out of sight. */
    fun attachActivity(current: Activity?) {
        activity = current?.let { WeakReference(it) }
    }

    fun attachVault(store: VaultStore, folder: File) {
        vault = store
        mediaFolder = folder
    }

    /** What the call under [callKey] produced, taken once. */
    fun takeShots(callKey: String): List<File> = synchronized(shotsLock) {
        shots.remove(callKey) ?: emptyList()
    }

    /** Files the pictures a call just made, under its own key. */
    internal fun record(callKey: String, files: List<File>) = synchronized(shotsLock) {
        if (files.isEmpty()) shots.remove(callKey) else shots[callKey] = files
    }

    val SPECS: List<ToolSpec> = listOf(
        ToolSpec(
            "web_shot", "صوّر صفحة",
            "بتفتح صفحة ويب وبتصوّرها صورة حقيقية زي ما بتظهر",
            ToolKind.PHONE, "web_shot",
            listOf(ToolInput("url", "text")),
            returns = "image"
        ),
        ToolSpec(
            "project_checks", "شغّل فحوصات مشروع",
            "بتكتب فحوصات المشروع جوّاه (كومبايل، لينت، اختبارات، صور) وبتشغّلها وبتقول نتيجة كل خطوة — " +
                "من غير أي بناء APK",
            ToolKind.PHONE, "project_checks",
            listOf(ToolInput("repo", "text"), ToolInput("branch", "text", required = false)),
            returns = "text"
        ),
        ToolSpec(
            "project_shot", "صوّر شاشة من مشروع",
            "بتحط اختبار اللقطات وملف التشغيل بمستودع المشروع، وبتشغّله على جيت هاب، وبتنزّل صور حقيقية " +
                "من كود المشروع — من غير أي بناء APK",
            ToolKind.PHONE, "project_shot",
            listOf(
                ToolInput("repo", "text"),
                ToolInput("branch", "text", required = false),
                ToolInput("package", "text", required = false),
                ToolInput("composable", "text", required = false)
            ),
            returns = "image"
        )
    )

    suspend fun run(target: String, values: Map<String, String>, callKey: String = ""): BiText = when (target) {
        "web_shot" -> webShot(values["url"].orEmpty().trim(), callKey)
        "project_shot" -> projectShot(values, callKey)
        "project_checks" -> projectChecks(values)
        else -> BiText("ما عندي أداة رسم بهذا الاسم.", "I have no render tool by that name.")
    }

    private suspend fun webShot(url: String, callKey: String): BiText = withContext(Dispatchers.Main) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return@withContext BiText(
                "لازم رابط كامل يبدأ بـ https:// عشان أصوّره.",
                "I need a full link starting with https:// to photograph."
            )
        }
        val current = activity?.get()
            ?: return@withContext BiText(
                "ما لقيت نافذة التطبيق. افتح الشات وقول لي تاني.",
                "I could not find the app's window. Open the chat and ask me again."
            )
        val file = RenderHost.shootUrl(current, url)
        if (file == null) {
            BiText(
                "ما طلعت صورة للصفحة. يمكن الصفحة ما فتحت.",
                "No picture of the page came out. The page may not have opened."
            )
        } else {
            record(callKey, listOf(file))
            BiText(
                "هاي الصفحة " + url + " صورة حقيقية: الصفحة انفتحت وانرسمت زي ما بتظهر، " +
                    "بس بدون تسجيل دخول وبدون تمرير — أول شاشة بس.",
                "This is " + url + " as a real picture: the page loaded and was drawn as it appears, " +
                    "but signed out and without scrolling — the first screen only."
            )
        }
    }

    private suspend fun projectChecks(values: Map<String, String>): BiText {
        val store = vault
            ?: return BiText(
                "الفحوصات محتاجة الخزنة عشان توكن جيت هاب.",
                "The checks need the vault for the GitHub token."
            )
        val repo = values["repo"].orEmpty().trim()
        if (repo.isBlank()) {
            return BiText(
                "قول لي اسم المستودع بالشكل owner/name.",
                "Tell me the repository as owner/name."
            )
        }
        return ProjectShots.checks(
            repo = repo,
            branch = values["branch"].orEmpty().trim().ifBlank { "main" },
            tokenLabel = "github",
            vault = store
        )
    }

    private suspend fun projectShot(values: Map<String, String>, callKey: String): BiText {
        val store = vault
        val folder = mediaFolder
        if (store == null || folder == null) {
            return BiText(
                "الرسم من مشروع محتاج الخزنة ومجلد الشات، وواحد منهم مش جاهز.",
                "Rendering from a project needs the vault and the chat's folder, and one of them is not ready."
            )
        }
        val repo = values["repo"].orEmpty().trim()
        if (repo.isBlank()) {
            return BiText(
                "قول لي اسم المستودع بالشكل owner/name.",
                "Tell me the repository as owner/name."
            )
        }
        val outcome = ProjectShots.shoot(
            repo = repo,
            branch = values["branch"].orEmpty().trim().ifBlank { "main" },
            pkg = values["package"].orEmpty().trim().ifBlank { "app" },
            composable = values["composable"].orEmpty().trim().ifBlank { "App" },
            tokenLabel = "github",
            vault = store,
            mediaFolder = folder
        )
        record(callKey, outcome.pictures)
        return outcome.said
    }
}
