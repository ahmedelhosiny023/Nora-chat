package com.manzouma.app.data

import android.content.Context
import com.manzouma.app.net.NoraApi
import org.json.JSONObject

/**
 * Signing him into an account without ever holding his password.
 *
 * The app asks the worker for a link, he opens it and signs in himself, and the worker keeps
 * the session. From then on the app asks for what it needs through that session, and the
 * phone stores only two facts: which account, and that it is connected.
 *
 * This is the default for every account, and it is why the vault stays small: a password only
 * ever exists inside the provider's own page.
 */
object AccountLink {

    private const val PREFS = "nora_accounts"
    private const val KEY_CONNECTED = "connected"
    private const val KEY_GRANTED = "granted"
    private const val KEY_BLOCKED = "blocked"

    /** The accounts the app knows how to ask about. */
    val KNOWN = setOf("google", "github", "openrouter", "claude", "gemini")

    /** Is this account connected, as far as the phone knows? */
    fun connected(context: Context, account: String): Boolean =
        prefs(context).getBoolean(KEY_CONNECTED + ":" + account, false)

    /**
     * Why the worker says this account cannot be linked right now, in a few words. Empty means
     * it said nothing, which is not the same as saying it is fine.
     */
    fun blocked(context: Context, account: String): String =
        prefs(context).getString(KEY_BLOCKED + ":" + account, "").orEmpty()

    fun markBlocked(context: Context, account: String, reason: String) {
        prefs(context).edit().putString(KEY_BLOCKED + ":" + account, reason.trim()).apply()
    }

    /** The services the worker says are actually granted for an account, by connector id. */
    fun granted(context: Context, account: String): Set<String> =
        prefs(context).getStringSet(KEY_GRANTED + ":" + account, emptySet())?.toSet() ?: emptySet()

    fun markGranted(context: Context, account: String, services: Set<String>) {
        prefs(context).edit().putStringSet(KEY_GRANTED + ":" + account, services).apply()
    }

    fun mark(context: Context, account: String, connected: Boolean) {
        prefs(context).edit().putBoolean(KEY_CONNECTED + ":" + account, connected).apply()
    }

    /**
     * The link he signs in on.
     *
     * Null means the worker could not make one — and that is said plainly rather than opening
     * a page that will not work.
     */
    suspend fun link(account: String): String? {
        if (!AppConfig.isConfigured) return null
        val reply = runCatching {
            NoraApi.post("/accounts/" + account + "/link", JSONObject())
        }.getOrNull() ?: return null
        return reply.optString("url").takeIf { it.startsWith("https://") }
    }

    /** Asks the worker whether the sign-in landed yet. */
    suspend fun refresh(context: Context, account: String): Boolean {
        if (!AppConfig.isConfigured) return connected(context, account)
        val reply = runCatching { NoraApi.get("/accounts/" + account + "/status") }.getOrNull()
            ?: return connected(context, account)
        val yes = reply.optBoolean("connected", false)
        mark(context, account, yes)
        // A refusal from the worker is kept as it said it, and cleared when it stops saying it.
        markBlocked(context, account, reply.optString("blocked", ""))
        // The worker may also say which services are actually granted. A missing list means
        // it does not know yet, and the rows fall back to the account-level answer.
        reply.optJSONArray("services")?.let { array ->
            val services = buildSet {
                for (index in 0 until array.length()) {
                    val id = array.optString(index, "")
                    if (id.isNotBlank()) add(id)
                }
            }
            markGranted(context, account, services)
        }
        return yes
    }

    /** What he reads, in his words, for each step of it. */
    fun asked(account: String): BiText = BiText(
        "هيدا رابط تسجيل الدخول لـ" + account + ". سجّل دخولك مرة، وبعدها بضل محفوظ عندي بلا ما أحتاج كلمة سرك:",
        "Here is the sign-in link for " + account + ". Sign in once, and it stays saved without me ever needing your password:"
    )

    fun landed(account: String): BiText = BiText(
        "تم. حساب " + account + " صار موصول وبقدر أستعمله.",
        "Done. Your " + account + " account is connected and I can use it."
    )

    fun notYet(account: String): BiText = BiText(
        "لسه ما وصلني إن حساب " + account + " اتوصل. افتح الرابط وسجّل دخولك، وبعدها قلّي.",
        "I have not seen " + account + " connect yet. Open the link, sign in, and tell me."
    )

    fun noLink(account: String): BiText = BiText(
        "ما قدرت أعملك رابط تسجيل دخول لـ" + account + " هلق. جرّب تاني بعدين.",
        "I could not make a sign-in link for " + account + " right now. Try again later."
    )

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
