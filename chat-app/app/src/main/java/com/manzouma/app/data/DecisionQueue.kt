package com.manzouma.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * What is waiting for his decision, inside the app and nowhere else.
 *
 * An approval, a payment, a signature, or a saved password that stopped working: each one sits
 * here with what it is, what it costs or changes, and what happens on yes and on no. Nothing
 * expires and nothing is dropped: a request made while the phone was locked or offline is still
 * here when the app opens. Work that needs no decision never lands here — it runs and shows in
 * the normal history.
 *
 * The queue is the app's own: no message, no email and no outside channel is ever the place
 * where he is asked.
 */
data class Decision(
    val id: String,
    /** approval, payment, signature, credential. */
    val kind: String,
    val title: String,
    /** What it is. */
    val what: String,
    /** What it costs, or what it changes. */
    val effect: String,
    /** What happens if he says yes. */
    val onYes: String,
    /** What happens if he says no. */
    val onNo: String,
    /** Whatever the action needs when it is approved: a link, a tool name, an amount. */
    val payload: String = "",
    val createdAt: Long = 0L,
    val resolved: Boolean = false,
    val yes: Boolean = false,
    val resolvedAt: Long = 0L,
    /** pending, approved, done, failed, refused. Resolved only when done or refused. */
    val status: String = "pending",
    /** The actual result line after execution, empty until it really ran. */
    val result: String = ""
)

object DecisionQueue {

    const val CHANNEL = "nora_decisions"

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    private fun file(context: Context): File {
        val base = File(context.filesDir, "nora")
        if (!base.exists()) base.mkdirs()
        return File(base, "decisions.json")
    }

    fun all(context: Context? = appContext): List<Decision> = runCatching {
        val ctx = context ?: return@runCatching emptyList()
        val target = file(ctx)
        if (!target.isFile) return@runCatching emptyList()
        val bytes = target.readBytes()
        if (bytes.isEmpty()) return@runCatching emptyList()
        val text = String(
            if (NoraCipher.isSealed(bytes)) NoraCipher.open(bytes) else bytes,
            Charsets.UTF_8
        )
        val array = JSONArray(text)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            Decision(
                id = item.optString("id"),
                kind = item.optString("kind", "approval"),
                title = item.optString("title"),
                what = item.optString("what"),
                effect = item.optString("effect"),
                onYes = item.optString("onYes"),
                onNo = item.optString("onNo"),
                payload = item.optString("payload"),
                createdAt = item.optLong("createdAt"),
                resolved = item.optBoolean("resolved", false),
                yes = item.optBoolean("yes", false),
                resolvedAt = item.optLong("resolvedAt"),
                status = item.optString("status", if (item.optBoolean("resolved", false)) "done" else "pending"),
                result = item.optString("result")
            )
        }
    }.getOrDefault(emptyList())

    fun pending(context: Context? = appContext): List<Decision> =
        all(context).filter { !it.resolved }

    private fun save(context: Context, items: List<Decision>) {
        runCatching {
            val array = JSONArray()
            items.forEach { decision ->
                array.put(JSONObject().apply {
                    put("id", decision.id)
                    put("kind", decision.kind)
                    put("title", decision.title)
                    put("what", decision.what)
                    put("effect", decision.effect)
                    put("onYes", decision.onYes)
                    put("onNo", decision.onNo)
                    put("payload", decision.payload)
                    put("createdAt", decision.createdAt)
                    put("resolved", decision.resolved)
                    put("yes", decision.yes)
                    put("resolvedAt", decision.resolvedAt)
                    put("status", decision.status)
                    put("result", decision.result)
                })
            }
            val bytes = NoraCipher.seal(array.toString().toByteArray(Charsets.UTF_8))
            AtomicFile.write(file(context)) { bytes }
        }
    }

    /**
     * Puts one request in the queue and rings for it. A request that is already there with the
     * same id is not added twice: the queue holds the thing he has to decide, not a copy per
     * attempt.
     */
    fun add(
        kind: String,
        title: String,
        what: String,
        effect: String,
        onYes: String,
        onNo: String,
        payload: String = "",
        id: String = ""
    ): Decision? {
        val context = appContext ?: return null
        val clean = id.ifBlank { "dec-" + System.currentTimeMillis() + "-" + (title.hashCode() and 0xFFFF) }
        val items = all(context).toMutableList()
        val existing = items.firstOrNull { it.id == clean && !it.resolved }
        val decision = Decision(
            id = clean,
            kind = kind,
            title = title,
            what = what,
            effect = effect,
            onYes = onYes,
            onNo = onNo,
            payload = payload,
            createdAt = existing?.createdAt ?: System.currentTimeMillis()
        )
        if (existing != null) {
            items[items.indexOf(existing)] = decision
        } else {
            items.add(decision)
        }
        save(context, items)
        notify(context, decision)
        return decision
    }

    /** His answer. Yes or no, the request leaves the queue and the record stays. */
    fun resolve(id: String, yes: Boolean): Decision? {
        val context = appContext ?: return null
        val items = all(context).toMutableList()
        val index = items.indexOfFirst { it.id == id && !it.resolved }
        if (index < 0) return null
        val decided = items[index].copy(resolved = true, yes = yes, resolvedAt = System.currentTimeMillis(), status = if (yes) "approved" else "refused")
        items[index] = decided
        save(context, items)
        runCatching { appContext?.getSystemService(NotificationManager::class.java)?.cancel(id.hashCode()) }
        return decided
    }

    /** One decision by id, resolved or not. */
    fun get(id: String): Decision? = all().firstOrNull { it.id == id }

    /** Approval recorded, execution not yet done. Stays in the queue until it really runs. */
    fun markApproved(id: String): Decision? {
        val context = appContext ?: return null
        val items = all(context).toMutableList()
        val index = items.indexOfFirst { it.id == id && !it.resolved }
        if (index < 0) return null
        val marked = items[index].copy(yes = true, status = "approved")
        items[index] = marked
        save(context, items)
        return marked
    }

    /** Execution finished (or failed): only now is an approved decision resolved. */
    fun finish(id: String, ok: Boolean, result: String): Decision? {
        val context = appContext ?: return null
        val items = all(context).toMutableList()
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return null
        val done = items[index].copy(
            resolved = ok, yes = true, status = if (ok) "done" else "failed",
            result = result, resolvedAt = if (ok) System.currentTimeMillis() else 0L
        )
        items[index] = done
        save(context, items)
        runCatching { appContext?.getSystemService(NotificationManager::class.java)?.cancel(id.hashCode()) }
        return done
    }

    /** The queue as lines he reads: what it is, what it costs, and what each answer does. */
    fun lines(context: Context? = appContext): List<String> {
        val pending = pending(context)
        if (pending.isEmpty()) return emptyList()
        val out = ArrayList<String>()
        out.add("مستني قرارك في " + pending.size + ":")
        pending.forEachIndexed { index, decision ->
            out.add(
                (index + 1).toString() + ". [" + decision.kind + "] " + decision.title +
                    " — " + decision.what +
                    " | بيلزم: " + decision.effect +
                    " | لو قلت آه: " + decision.onYes +
                    " | لو قلت لأ: " + decision.onNo +
                    " | رقم القرار: " + decision.id
            )
        }
        return out
    }

    /** The notification: it says what it is, and a tap opens the app where the queue lives. */
    fun notify(context: Context, decision: Decision) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "قرارات مستنياك", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "كل موافقة أو دفعة أو توقيع أو باسورد محتاج قرارك" }
            )
        }
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val tap = open?.let {
            PendingIntent.getActivity(
                context,
                decision.id.hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val body = decision.what + " — بيلزم: " + decision.effect
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("مستني قرارك: " + decision.title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .apply { if (tap != null) setContentIntent(tap) }
            .build()
        runCatching { manager.notify(decision.id.hashCode(), notification) }
    }
}
