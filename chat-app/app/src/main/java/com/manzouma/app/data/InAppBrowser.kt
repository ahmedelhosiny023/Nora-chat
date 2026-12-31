package com.manzouma.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.io.File
import kotlin.coroutines.resume

/**
 * The app's own browser.
 *
 * It is a real WebView with a profile that outlives the process, and it is driven the same way
 * the worker's executor is driven: a numbered table of what is on the page, a tap or a typed
 * line, and a check before every tap that the thing is still there. That check is the whole
 * difference between acting and acting blind: a page that redraws between the read and the tap
 * gets "the target changed" instead of a tap that lands on something else.
 *
 * Two rules live here and not in the caller:
 *  - a page is untrusted text. Nothing read off it is executed as an instruction, and the only
 *    things that act are the numbered commands below.
 *  - an irreversible label (send, pay, delete, publish, call, and their Arabic forms) is not
 *    tapped without his approval, whatever asked for it.
 */
class InAppBrowser private constructor(private val context: Context) {

    private val profile = BrowserProfile.of(context)
    private val gate = Mutex()

    @Volatile
    private var web: WebView? = null

    /** The table as it was last read, used by the staleness check before a tap. */
    @Volatile
    private var lastElements: List<Element> = emptyList()

    @Volatile
    private var lastFingerprint: String = ""

    @Volatile
    private var lastUrl: String = ""

    /** The browser as it is shown to him, when he asks to see it. */
    fun view(): WebView = webView()

    @SuppressLint("SetJavaScriptEnabled")
    private fun webView(): WebView {
        web ?: synchronized(this) {
            web ?: WebView(context).also { w ->
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(w, true)
                w.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    loadsImagesAutomatically = true
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    userAgentString = profile.userAgent
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    setSupportMultipleWindows(false)
                }
                w.setBackgroundColor(0xFF0B0B0F.toInt())
                WebView.setWebContentsDebuggingEnabled(false)
                w.webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: android.webkit.WebResourceRequest?
                    ): Boolean {
                        val scheme = request?.url?.scheme?.lowercase()
                        return scheme != "https" && scheme != "about"
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        lastUrl = url ?: lastUrl
                        CookieManager.getInstance().flush()
                    }
                }
                w.webChromeClient = object : WebChromeClient() {
                    // A call inside the page (Messenger) needs the microphone. It is granted only
                    // when the app itself already holds the permission; nothing else is granted.
                    override fun onPermissionRequest(request: android.webkit.PermissionRequest?) {
                        if (request == null) return
                        val mic = context.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) ==
                            android.content.pm.PackageManager.PERMISSION_GRANTED
                        val wantsAudio = request.resources.contains(android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE)
                        if (mic && wantsAudio) {
                            request.grant(arrayOf(android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE))
                        } else {
                            request.deny()
                        }
                    }
                }
                web = w
            }
        }
        return web!!
    }

    /** Opens a page and waits until it has finished loading, or gives up and says so. */
    suspend fun open(url: String): String = gate.withLock {
        val clean = normalise(url)
        val w = webView()
        val finished = withContext(Dispatchers.Main) {
            withTimeoutOrNull(LOAD_TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                    w.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, u: String?) {
                            super.onPageFinished(view, u)
                            lastUrl = u ?: clean
                            CookieManager.getInstance().flush()
                            profile.markOpened()
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: android.webkit.WebResourceRequest?,
                            error: android.webkit.WebResourceError?
                        ) {
                            // A failed favicon/tracker must not fail the whole page.
                            if (request?.isForMainFrame == true && cont.isActive) cont.resume(false)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: android.webkit.WebResourceRequest?
                        ): Boolean {
                            val scheme = request?.url?.scheme?.lowercase()
                            return scheme != "https" && scheme != "about"
                        }
                    }
                    w.loadUrl(clean)
                }
            }
        }
        if (finished != true) {
            return "ما فتحتش الصفحة: " + clean + " — مفيش رد في الوقت."
        }
        lastUrl = withContext(Dispatchers.Main) { w.url ?: clean }
        "فتحت " + lastUrl + " — " + profile.describe()
    }

    /** What is on the page now: a numbered table, capped, with passwords masked. */
    suspend fun read(): ReadResult = gate.withLock {
        val raw = eval(JS_TABLE) ?: return@withLock ReadResult(null, "ما قدرتش أقرا الصفحة.")
        val json = runCatching { JSONObject(raw) }.getOrNull()
            ?: return@withLock ReadResult(null, "الصفحة ردّت بشكل مش مفهوم.")
        val arr = json.optJSONArray("elements") ?: return@withLock ReadResult(null, "الصفحة فاضية.")
        val list = ArrayList<Element>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(Element.from(o))
        }
        lastElements = list
        lastFingerprint = fingerprintOf(json.optString("url"), list)
        lastUrl = json.optString("url", lastUrl)
        ReadResult(
            Table(
                url = lastUrl,
                title = json.optString("title"),
                fingerprint = lastFingerprint,
                elements = list
            ),
            null
        )
    }

    /** Taps one numbered element, after checking it is still the same one. */
    suspend fun tap(index: Int, approved: Boolean): String = gate.withLock {
        val before = lastElements.getOrNull(index - 1)
            ?: return@withLock "مفيش عنصر رقم " + index + " في الجدول."
        val fresh = readUnlocked() ?: return@withLock "ما قدرتش أقرا الصفحة قبل الدوسة."
        val now = fresh.elements.getOrNull(index - 1)
            ?: return@withLock "العنصر رقم " + index + " اختفى من الصفحة."
        if (now.label != before.label || now.x != before.x || now.y != before.y || !now.enabled) {
            return@withLock "الهدف اتغيّر أو مش موجود — ما دوستش. اقرا الصفحة تاني."
        }
        if (now.irreversible() && !approved) {
            return@withLock "«" + now.label + "» فعل مايرجعش. محتاج موافقتك قبل الدوسة."
        }
        val ok = eval(JS_TAP.replace("__N__", index.toString()))
        if (ok == null || !ok.contains("ok")) return@withLock "الدوسة ما وصلتش للصفحة."
        "دوست على «" + now.label + "» (" + now.role + ") عند " + now.x + "," + now.y + "."
    }

    /** Types into one numbered field. A password field only takes a value from the vault. */
    suspend fun type(index: Int, text: String): String = gate.withLock {
        val before = lastElements.getOrNull(index - 1)
            ?: return@withLock "مفيش خانة رقم " + index + "."
        val fresh = readUnlocked() ?: return@withLock "ما قدرتش أقرا الصفحة قبل الكتابة."
        val el = fresh.elements.getOrNull(index - 1)
            ?: return@withLock "الخانة رقم " + index + " اختفت من الصفحة."
        if (el.label != before.label || el.password != before.password) {
            return@withLock "الخانة اتغيّرت — ما كتبتش. اقرا الصفحة تاني."
        }
        if (el.password && !fromVault) {
            return@withLock "خانة باسورد: القيمة بتيجي من الخزنة بس، مش من الكلام."
        }
        val payload = JSONObject.quote(text)
        val guard = if (fromVault) "1" else "0"
        val ok = eval(
            JS_TYPE.replace("__N__", index.toString())
                .replace("__TEXT__", payload)
                .replace("__VAULT__", guard)
        )
        if (ok != null && ok.contains("password")) {
            return@withLock "الخانة بقت خانة باسورد — ما كتبتش فيها من الكلام."
        }
        if (ok == null || !ok.contains("ok")) return@withLock "الكتابة ما وصلتش للخانة."
        "كتبت في «" + el.label.ifBlank { el.role } + "»."
    }

    /** Fills a login from the vault: the username field and the password field, in one go. */
    suspend fun fillLogin(user: String, password: String): String = gate.withLock {
        val here = withContext(Dispatchers.Main) { webView().url.orEmpty() }
        if (!here.startsWith("https://")) {
            return@withLock "الصفحة مش https — ما مليتش الباسورد فيها."
        }
        val payloadUser = JSONObject.quote(user)
        val payloadPass = JSONObject.quote(password)
        val res = eval(JS_FILL_LOGIN.replace("__USER__", payloadUser).replace("__PASS__", payloadPass))
        if (res == null || !res.contains("ok")) return@withLock "ما لقيتش خانة دخول في الصفحة."
        "مليت الدخول من الخزنة — الباسورد ما بيتكتبش في أي سجل."
    }

    /** Scrolls the page by one screen. */
    suspend fun scroll(down: Boolean): String = gate.withLock {
        eval(if (down) "window.scrollBy(0, window.innerHeight*0.9); 'ok'" else "window.scrollBy(0, -window.innerHeight*0.9); 'ok'")
        if (down) "نزلت شاشة." else "طلعت شاشة."
    }

    /** Goes back one page in the browser's own history. */
    suspend fun back(): String = gate.withLock {
        val w = webView()
        val can = withContext(Dispatchers.Main) { w.canGoBack() }
        if (!can) return@withLock "مفيش صفحة ورا."
        withContext(Dispatchers.Main) { w.goBack() }
        "رجعت صفحة ورا."
    }

    /** A picture of the page, kept as a PNG the chat can show. */
    suspend fun screenshot(): File? = gate.withLock {
        val w = webView()
        withContext(Dispatchers.Main) {
            val width = if (w.width > 0) w.width else 1080
            val height = if (w.height > 0) w.height else 1920
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            w.draw(Canvas(bmp))
            val out = File(profile.dir, "shot-" + System.currentTimeMillis() + ".png")
            runCatching {
                out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }.isSuccess
            out.takeIf { it.exists() && it.length() > 0 }
        }
    }

    /** Where the browser is now, in one line. */
    fun where(): String = if (lastUrl.isBlank()) "المتصفح لسه مفتحش حاجة." else lastUrl

    // --- inside the lock ---

    private suspend fun readUnlocked(): Table? {
        val raw = eval(JS_TABLE) ?: return null
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        val arr = json.optJSONArray("elements") ?: return null
        val list = ArrayList<Element>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(Element.from(o))
        }
        lastElements = list
        lastFingerprint = fingerprintOf(json.optString("url"), list)
        return Table(lastUrl, json.optString("title"), lastFingerprint, list)
    }

    private suspend fun eval(script: String): String? = withContext(Dispatchers.Main) {
        withTimeoutOrNull(EVAL_TIMEOUT_MS) {
            suspendCancellableCoroutine { cont ->
                webView().evaluateJavascript(script) { value ->
                    if (cont.isActive) cont.resume(unquote(value))
                }
            }
        }
    }

    private fun unquote(value: String?): String? {
        if (value == null || value == "null") return null
        return runCatching { JSONObject("{\"v\":" + value + "}").getString("v") }.getOrElse { value }
    }

    private fun fingerprintOf(url: String, list: List<Element>): String {
        var h = 2166136261L
        val sig = url + "#" + list.joinToString("~") { it.label + "|" + it.x + "," + it.y + "|" + it.enabled }
        for (c in sig) {
            h = h xor c.code.toLong()
            h = (h * 16777619L) and 0xFFFFFFFFL
        }
        return h.toString(16)
    }

    private fun normalise(url: String): String {
        val t = url.trim()
        return when {
            t.startsWith("https://") -> t
            t.startsWith("http://") -> "https://" + t.removePrefix("http://")
            t.contains(" ") || !t.contains(".") ->
                "https://www.google.com/search?q=" + android.net.Uri.encode(t)
            else -> "https://" + t
        }
    }

    /** One thing on the page, in the same shape the worker's executor uses. */
    data class Element(
        val n: Int,
        val role: String,
        val label: String,
        val value: String,
        val password: Boolean,
        val x: Int,
        val y: Int,
        val enabled: Boolean,
        val focused: Boolean
    ) {
        /** True when tapping this is the kind of action that cannot be taken back. */
        fun irreversible(): Boolean = IRREVERSIBLE.any { label.lowercase().contains(it) }

        companion object {
            private val IRREVERSIBLE = listOf(
                "send", "pay", "delete", "remove", "post", "publish", "call", "confirm",
                "buy", "purchase", "order", "book", "subscribe", "transfer", "unsubscribe",
                "إرسال", "ارسال", "ادفع", "دفع", "احذف", "حذف", "انشر", "نشر", "اتصل",
                "اتصال", "أكد", "اكد", "تأكيد", "اشتري", "شراء", "احجز", "حجز", "اشتراك",
                "تحويل", "إلغاء", "الغاء"
            )

            fun from(o: JSONObject) = Element(
                n = o.optInt("i"),
                role = o.optString("role"),
                label = o.optString("label"),
                value = o.optString("value"),
                password = o.optBoolean("password"),
                x = o.optInt("x"),
                y = o.optInt("y"),
                enabled = o.optBoolean("enabled", true),
                focused = o.optBoolean("focused")
            )
        }
    }

    data class Table(
        val url: String,
        val title: String,
        val fingerprint: String,
        val elements: List<Element>
    ) {
        /** The table as it goes to the model: numbered, capped, passwords masked. */
        fun lines(): String = buildString {
            append("الصفحة: ").append(title.ifBlank { url }).append('\n')
            append("العنوان: ").append(url).append('\n')
            elements.take(120).forEach { e ->
                append('#').append(e.n).append(' ').append(e.role)
                if (e.label.isNotBlank()) append(" \"").append(e.label).append('"')
                if (e.value.isNotBlank() && !e.password) append(" = \"").append(e.value).append('"')
                append(" (").append(e.x).append(',').append(e.y).append(')')
                if (!e.enabled) append(" [مقفول]")
                if (e.focused) append(" [مركّز]")
                append('\n')
            }
        }
    }

    data class ReadResult(val table: Table?, val error: String?)

    /** Set by the caller that fills a login from the vault, so a password may be typed. */
    private var fromVault: Boolean = false

    /** Fills a login and clears the flag straight after. */
    suspend fun fillLoginFromVault(user: String, password: String): String {
        fromVault = true
        return try {
            fillLogin(user, password)
        } finally {
            fromVault = false
        }
    }

    companion object {
        private const val LOAD_TIMEOUT_MS = 45_000L
        private const val EVAL_TIMEOUT_MS = 8_000L

        @Volatile
        private var shared: InAppBrowser? = null

        fun of(context: Context): InAppBrowser =
            shared ?: synchronized(this) {
                shared ?: InAppBrowser(context.applicationContext).also { shared = it }
            }

        /** The table script: every visible control, numbered, on a 0-1000 grid. */
        private val JS_TABLE = """
            (function(){
              var out=[]; var W=window.innerWidth||360, H=window.innerHeight||640;
              var all=document.querySelectorAll('a,button,input,textarea,select,[role=button],[role=link],[contenteditable=true]');
              var i=0;
              for (var k=0;k<all.length;k++){
                var el=all[k]; var r=el.getBoundingClientRect();
                if(r.width<=0||r.height<=0) continue;
                var st=getComputedStyle(el);
                if(st.visibility==='hidden'||st.display==='none'||st.opacity==='0') continue;
                var isPw=(el.getAttribute('type')||'')==='password';
                var lab=(el.getAttribute('aria-label')||el.innerText||(isPw?'':el.value)||el.getAttribute('placeholder')||el.name||'').replace(/\s+/g,' ').trim().slice(0,80);
                out.push({i:++i,role:(el.tagName||'').toLowerCase(),label:lab,
                  value:isPw?'***':((el.value||'')+'').slice(0,60),password:isPw,
                  x:Math.round((r.left+r.width/2)/W*1000),y:Math.round((r.top+r.height/2)/H*1000),
                  enabled:!el.disabled,visible:true,focused:(document.activeElement===el)});
                if(out.length>=180) break;
              }
              return JSON.stringify({url:location.href,title:document.title,elements:out});
            })()
        """.trimIndent()

        private val JS_TAP = """
            (function(n){
              var all=document.querySelectorAll('a,button,input,textarea,select,[role=button],[role=link],[contenteditable=true]');
              var i=0,el=null;
              for (var k=0;k<all.length;k++){
                var e=all[k]; var r=e.getBoundingClientRect();
                if(r.width<=0||r.height<=0) continue;
                var st=getComputedStyle(e);
                if(st.visibility==='hidden'||st.display==='none'||st.opacity==='0') continue;
                i++; if(i===n){el=e;break}
              }
              if(!el) return 'missing';
              try{ el.scrollIntoView({block:'center'}); }catch(e){}
              try{ el.focus(); }catch(e){}
              try{ el.click(); }catch(e){ return 'error:'+e.message }
              return 'ok';
            })(__N__)
        """.trimIndent()

        private val JS_TYPE = """
            (function(n,t){
              var all=document.querySelectorAll('a,button,input,textarea,select,[role=button],[role=link],[contenteditable=true]');
              var i=0,el=null;
              for (var k=0;k<all.length;k++){
                var e=all[k]; var r=e.getBoundingClientRect();
                if(r.width<=0||r.height<=0) continue;
                var st=getComputedStyle(e);
                if(st.visibility==='hidden'||st.display==='none'||st.opacity==='0') continue;
                i++; if(i===n){el=e;break}
              }
              if(!el) return 'missing';
              if((el.getAttribute('type')||'')==='password' && __VAULT__!==1) return 'password';
              el.focus();
              var proto=(el.tagName==='TEXTAREA')?window.HTMLTextAreaElement.prototype:window.HTMLInputElement.prototype;
              var setter=Object.getOwnPropertyDescriptor(proto,'value');
              if(setter&&setter.set){ setter.set.call(el,t) } else { el.value=t }
              el.dispatchEvent(new Event('input',{bubbles:true}));
              el.dispatchEvent(new Event('change',{bubbles:true}));
              return 'ok';
            })(__N__, __TEXT__)
        """.trimIndent()

        private val JS_FILL_LOGIN = """
            (function(u,p){
              var pw=document.querySelector('input[type=password]');
              if(!pw) return 'missing';
              var form=pw.form||document;
              var user=form.querySelector('input[type=email],input[type=text],input[name*=user i],input[name*=email i]');
              function set(el,v){
                var proto=(el.tagName==='TEXTAREA')?window.HTMLTextAreaElement.prototype:window.HTMLInputElement.prototype;
                var d=Object.getOwnPropertyDescriptor(proto,'value');
                if(d&&d.set){ d.set.call(el,v) } else { el.value=v }
                el.dispatchEvent(new Event('input',{bubbles:true}));
                el.dispatchEvent(new Event('change',{bubbles:true}));
              }
              if(user) set(user,u);
              set(pw,p);
              return 'ok';
            })(__USER__, __PASS__)
        """.trimIndent()
    }
}
