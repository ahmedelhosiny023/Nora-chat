package com.manzouma.app.data

import com.manzouma.app.docs.DocWriter
import java.io.File

/**
 * The plan as a PDF he holds.
 *
 * The document is drawn on the phone with the same writer that makes every other PDF in the app
 * — Arabic right to left, the phone's own page canvas — and it is checked before it is offered:
 * a PDF that will not open is a failure, not a result.
 *
 * It is regenerated every time the plan changes, so the copy in his hands always shows where the
 * task actually is.
 */
object PlanPdf {

    fun render(plan: PlanDoc.Plan, context: android.content.Context): File? {
        return runCatching {
            val base = File(context.filesDir, "nora")
            if (!base.exists()) base.mkdirs()
            val plans = File(base, "plans")
            if (!plans.exists()) plans.mkdirs()
            val dest = File(plans, plan.id + ".pdf")
            if (dest.exists()) dest.delete()
            DocWriter.writePdf(PlanDoc.render(plan), dest, plan.title)
            // The rule for anything called done: look at the result first.
            if (!dest.isFile || dest.length() < 400L) return@runCatching null
            if (!DocWriter.verify(dest, "pdf")) return@runCatching null
            dest
        }.getOrNull()
    }
}
