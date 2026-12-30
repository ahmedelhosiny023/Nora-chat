package com.manzouma.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The plan of a task, as a document that is always current.
 *
 * Phases hold steps, each step carries its own status and a line of what it did, and the file is
 * rewritten every time a step changes — so what is on the phone and what is on the server always
 * show where the task actually is. A step cannot finish without the document changing.
 *
 * The same document serves any kind of task: an app, a video, a site, research. Nothing here
 * knows what a build is; it knows phases, steps and their state.
 *
 * A change he asks for mid-way is written as a revision: the steps after it go back to waiting
 * and carry the line that they are re-derived, so stale work is not run again.
 */
object PlanDoc {

    const val WAITING = "waiting"
    const val RUNNING = "running"
    const val DONE = "done"
    const val FAILED = "failed"

    data class Step(
        val id: String,
        val title: String,
        val status: String,
        val note: String,
        val startedAt: Long,
        val endedAt: Long
    )

    data class Phase(val id: String, val title: String, val steps: List<Step>)

    data class Plan(
        val id: String,
        val title: String,
        /** app, video, site, research, anything. */
        val kind: String,
        val brief: String,
        val createdAt: Long,
        val updatedAt: Long,
        val revision: Int,
        val phases: List<Phase>,
        val history: List<String>
    ) {
        val steps: List<Step> get() = phases.flatMap { it.steps }
        val next: Step? get() = steps.firstOrNull { it.status == WAITING || it.status == RUNNING }
        val done: Int get() = steps.count { it.status == DONE }
        val failed: Int get() = steps.count { it.status == FAILED }
    }

    @Volatile
    private var appContext: Context? = null

    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    private fun dir(context: Context): File {
        val base = File(context.filesDir, "nora")
        if (!base.exists()) base.mkdirs()
        val plans = File(base, "plans")
        if (!plans.exists()) plans.mkdirs()
        return plans
    }

    private fun slug(title: String): String {
        val clean = title.trim().lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]+"), "-")
            .trim('-')
        return if (clean.isBlank()) "plan-" + System.currentTimeMillis() else clean.take(48)
    }

    private fun file(context: Context, id: String) = File(dir(context), id + ".json")

    // ------------------------------------------------------------------ reading and writing

    fun list(context: Context? = appContext): List<Plan> {
        val ctx = context ?: return emptyList()
        return dir(ctx).listFiles()
            ?.filter { it.isFile && it.name.endsWith(".json") }
            ?.mapNotNull { read(ctx, it.name.removeSuffix(".json")) }
            ?.sortedByDescending { it.updatedAt }
            .orEmpty()
    }

    fun load(id: String): Plan? {
        val ctx = appContext ?: return null
        return read(ctx, id)
    }

    private fun read(context: Context, id: String): Plan? = runCatching {
        val target = file(context, id)
        if (!target.isFile) return@runCatching null
        val bytes = target.readBytes()
        if (bytes.isEmpty()) return@runCatching null
        val text = String(if (NoraCipher.isSealed(bytes)) NoraCipher.open(bytes) else bytes, Charsets.UTF_8)
        val json = JSONObject(text)
        val phases = ArrayList<Phase>()
        val phaseArray = json.optJSONArray("phases") ?: JSONArray()
        for (p in 0 until phaseArray.length()) {
            val phase = phaseArray.optJSONObject(p) ?: continue
            val steps = ArrayList<Step>()
            val stepArray = phase.optJSONArray("steps") ?: JSONArray()
            for (s in 0 until stepArray.length()) {
                val step = stepArray.optJSONObject(s) ?: continue
                steps.add(
                    Step(
                        id = step.optString("id"),
                        title = step.optString("title"),
                        status = step.optString("status", WAITING),
                        note = step.optString("note"),
                        startedAt = step.optLong("startedAt"),
                        endedAt = step.optLong("endedAt")
                    )
                )
            }
            phases.add(Phase(phase.optString("id"), phase.optString("title"), steps))
        }
        val history = ArrayList<String>()
        val histArray = json.optJSONArray("history") ?: JSONArray()
        for (h in 0 until histArray.length()) history.add(histArray.optString(h))
        Plan(
            id = json.optString("id"),
            title = json.optString("title"),
            kind = json.optString("kind", "anything"),
            brief = json.optString("brief"),
            createdAt = json.optLong("createdAt"),
            updatedAt = json.optLong("updatedAt"),
            revision = json.optInt("revision", 1),
            phases = phases,
            history = history
        )
    }.getOrNull()

    private fun write(context: Context, plan: Plan) {
        runCatching {
            val json = JSONObject().apply {
                put("id", plan.id)
                put("title", plan.title)
                put("kind", plan.kind)
                put("brief", plan.brief)
                put("createdAt", plan.createdAt)
                put("updatedAt", plan.updatedAt)
                put("revision", plan.revision)
                put("phases", JSONArray().apply {
                    plan.phases.forEach { phase ->
                        put(JSONObject().apply {
                            put("id", phase.id)
                            put("title", phase.title)
                            put("steps", JSONArray().apply {
                                phase.steps.forEach { step ->
                                    put(JSONObject().apply {
                                        put("id", step.id)
                                        put("title", step.title)
                                        put("status", step.status)
                                        put("note", step.note)
                                        put("startedAt", step.startedAt)
                                        put("endedAt", step.endedAt)
                                    })
                                }
                            })
                        })
                    }
                })
                put("history", JSONArray(plan.history))
            }
            val bytes = NoraCipher.seal(json.toString().toByteArray(Charsets.UTF_8))
            AtomicFile.write(file(context, plan.id)) { bytes }
        }
    }

    // ------------------------------------------------------------------ the five steps

    /**
     * Step 2 and 3: the phases and their steps are set together and written as one document.
     * `phases` is a list of (phase title, step titles).
     */
    fun create(title: String, kind: String, brief: String, phases: List<Pair<String, List<String>>>): Plan? {
        val context = appContext ?: return null
        val id = slug(title)
        val now = System.currentTimeMillis()
        val built = phases.mapIndexed { index, phase ->
            Phase(
                id = "p" + (index + 1),
                title = phase.first,
                steps = phase.second.mapIndexed { stepIndex, stepTitle ->
                    Step(
                        id = "p" + (index + 1) + "s" + (stepIndex + 1),
                        title = stepTitle,
                        status = WAITING,
                        note = "",
                        startedAt = 0L,
                        endedAt = 0L
                    )
                }
            )
        }
        val plan = Plan(
            id = id,
            title = title.trim(),
            kind = kind.ifBlank { "anything" },
            brief = brief,
            createdAt = now,
            updatedAt = now,
            revision = 1,
            phases = built,
            history = listOf(stamp(now) + " — الخطة اتكتبت: " + built.sumOf { it.steps.size } + " خطوة في " + built.size + " مرحلة")
        )
        write(context, plan)
        return plan
    }

    /** Step 4: the step that runs now is marked, and the document changes with it. */
    fun mark(planId: String, stepId: String, status: String, note: String): Plan? {
        val context = appContext ?: return null
        val plan = read(context, planId) ?: return null
        val now = System.currentTimeMillis()
        var touched: Step? = null
        val phases = plan.phases.map { phase ->
            phase.copy(steps = phase.steps.map { step ->
                if (step.id != stepId) step else {
                    val updated = step.copy(
                        status = status,
                        note = if (note.isBlank()) step.note else note,
                        startedAt = if (status == RUNNING && step.startedAt == 0L) now else step.startedAt,
                        endedAt = if (status == DONE || status == FAILED) now else step.endedAt
                    )
                    touched = updated
                    updated
                }
            })
        }
        val label = touched ?: return null
        val line = stamp(now) + " — «" + label.title + "»: " + status +
            (if (note.isBlank()) "" else " — " + note)
        val updatedPlan = plan.copy(
            phases = phases,
            updatedAt = now,
            history = plan.history + line
        )
        write(context, updatedPlan)
        return updatedPlan
    }

    /**
     * Step 5: he changed something. The change is written, and every step after the one that is
     * running goes back to waiting with the note that it is re-derived — stale work is not run.
     */
    fun revise(planId: String, change: String): Plan? {
        val context = appContext ?: return null
        val plan = read(context, planId) ?: return null
        val now = System.currentTimeMillis()
        var seenCurrent = false
        val phases = plan.phases.map { phase ->
            phase.copy(steps = phase.steps.map { step ->
                if (step.status == DONE) step
                else if (!seenCurrent && step.status == RUNNING) {
                    seenCurrent = true
                    step.copy(note = (step.note + " | أُعيد اشتقاقه بعد تغيير: " + change).trim())
                } else if (seenCurrent || step.status == WAITING) {
                    seenCurrent = true
                    step.copy(status = WAITING, note = "اتعاد اشتقاقه بعد تغيير: " + change)
                } else step
            })
        }
        val updatedPlan = plan.copy(
            phases = phases,
            updatedAt = now,
            revision = plan.revision + 1,
            history = plan.history + (stamp(now) + " — تغيير من صاحب الشغل: " + change + " (نسخة " + (plan.revision + 1) + ")")
        )
        write(context, updatedPlan)
        return updatedPlan
    }

    private fun stamp(at: Long): String =
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date(at))

    /** The document as text: what is on the phone, and what is pushed to the server. */
    fun render(plan: Plan): String {
        val out = StringBuilder()
        out.append("# ").append(plan.title).append('\n')
        out.append("نوع الشغل: ").append(plan.kind).append(" — نسخة الخطة: ").append(plan.revision).append('\n')
        if (plan.brief.isNotBlank()) out.append("المطلوب: ").append(plan.brief).append('\n')
        out.append("آخر تحديث: ").append(stamp(plan.updatedAt)).append('\n')
        out.append("خلص ").append(plan.done).append(" من ").append(plan.steps.size)
        if (plan.failed > 0) out.append(" — فشل ").append(plan.failed)
        out.append('\n')
        plan.phases.forEach { phase ->
            out.append('\n').append("## ").append(phase.title).append('\n')
            phase.steps.forEach { step ->
                out.append("- [").append(step.status).append("] ").append(step.title)
                if (step.note.isNotBlank()) out.append(" — ").append(step.note)
                out.append('\n')
            }
        }
        if (plan.history.isNotEmpty()) {
            out.append('\n').append("## السجل").append('\n')
            plan.history.forEach { out.append("- ").append(it).append('\n') }
        }
        return out.toString()
    }
}
