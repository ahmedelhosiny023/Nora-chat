package com.manzouma.app.data

/**
 * The review the app writes itself (plan items 105, 106 and 107).
 *
 * The scanners already run on every build and stop it: Trivy reads the dependency tree,
 * TruffleHog reads for live credentials, lint reads the Android rules. What they cannot do is
 * talk to him in the chat about the project he is writing right now. This does that: it reads
 * the project's own files, runs the same kinds of checks over the text it has, and returns one
 * written page — what was read, what was found and where, what it could not check, and the one
 * thing to fix first.
 *
 * It never says a project is safe. It says what it looked at and what it saw, because a review
 * that promises safety is worse than no review.
 */
object ProjectReview {

    /** One thing found in one file, at one line. */
    data class Finding(val path: String, val line: Int, val what: String, val why: String)

    class Report(
        val read: Int,
        val findings: List<Finding>,
        val secrets: Int,
        val plainHttp: Int,
        val notes: Int,
        val unreadable: List<String>
    ) {
        val clean: Boolean get() = findings.isEmpty()
    }

    /** A pattern worth naming, with the words he reads when it matches. */
    private class Rule(
        val name: String,
        val why: String,
        val regex: Regex,
        val secret: Boolean = false,
        val http: Boolean = false,
        val note: Boolean = false
    )

    private val rules = listOf(
        Rule(
            "مفتاح مكتوب في الكود", "المفتاح لازم يكون في الـvault أو في إعدادات الـworker، مش في ملف بيترفع على GitHub.",
            Regex("""(?i)\b(api[_-]?key|secret|token|password|passwd|pwd)\b\s*[:=]\s*["'][^"']{6,}["']"""),
            secret = true
        ),
        Rule(
            "مفتاح Google", "مفتاح Gemini/Google مكتوب صريح، وأي حد يشوف الملف يقدر يستخدمه.",
            Regex("""AIza[0-9A-Za-z_\-]{30,}"""), secret = true
        ),
        Rule(
            "مفتاح GitHub", "توكن GitHub مكتوب صريح، وده بيدي وصول للمستودعات.",
            Regex("""gh[pousr]_[A-Za-z0-9]{20,}"""), secret = true
        ),
        Rule(
            "مفتاح AWS", "مفتاح AWS مكتوب صريح.",
            Regex("""AKIA[0-9A-Z]{16}"""), secret = true
        ),
        Rule(
            "مفتاح خاص", "مفتاح توقيع أو SSH جوّه المشروع.",
            Regex("""-----BEGIN [A-Z ]*PRIVATE KEY-----"""), secret = true
        ),
        Rule(
            "رابط من غير تشفير", "http:// معناه البيانات ماشية مكشوفة؛ لازم https://.",
            Regex("""http://[a-zA-Z0-9.\-]+"""), http = true
        ),
        Rule(
            "شهادة مش متحقَّقة", "قبول أي شهادة بيفتح الباب لأي حد في النص.",
            Regex("""(?i)(TrustAllCerts|ALLOW_ALL_HOSTNAME_VERIFIER|HostnameVerifier\s*\{?\s*true)""")
        ),
        Rule(
            "جسر جافاسكريبت", "addJavascriptInterface بيدي للصفحة وصول لكود التطبيق.",
            Regex("""addJavascriptInterface""")
        ),
        Rule(
            "نسخة احتياطية مفتوحة", "allowBackup=\"true\" بيخلي بيانات التطبيق تتسحب من الجهاز.",
            Regex("allowBackup\\s*=\\s*\"true\"")
        ),
        Rule(
            "ملاحظة لسه مفتوحة", "TODO أو FIXME سايبين حاجة ناقصة في الكود.",
            Regex("""(?i)\b(TODO|FIXME|HACK)\b"""), note = true
        )
    )

    /** Files worth reading: code, config and manifests. Everything else is skipped on purpose. */
    fun worthReading(path: String): Boolean {
        val lower = path.lowercase()
        if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
            lower.endsWith(".webp") || lower.endsWith(".zip") || lower.endsWith(".apk") ||
            lower.endsWith(".jar") || lower.endsWith(".ttf") || lower.endsWith(".onnx")
        ) return false
        return true
    }

    /** The read itself. Pure: the same files always give the same report. */
    fun review(files: List<Pair<String, String>>): Report {
        val findings = ArrayList<Finding>()
        val unreadable = ArrayList<String>()
        var read = 0
        var secrets = 0
        var http = 0
        var notes = 0
        files.forEach { (path, text) ->
            if (!worthReading(path)) return@forEach
            if (text.isBlank()) {
                unreadable.add(path)
                return@forEach
            }
            read++
            text.lineSequence().forEachIndexed { index, line ->
                rules.forEach { rule ->
                    if (rule.regex.containsMatchIn(line)) {
                        if (rule.secret) secrets++
                        if (rule.http) http++
                        if (rule.note) notes++
                        // A note is kept as a count, not as a finding: it is not a fault.
                        if (!rule.note) {
                            findings.add(Finding(path, index + 1, rule.name, rule.why))
                        }
                    }
                }
            }
        }
        return Report(read, findings, secrets, http, notes, unreadable)
    }

    /** The written page he reads. */
    fun render(report: Report): BiText {
        if (report.read == 0) {
            return BiText(
                "ما لقيت ملفات أقراها في المشروع. اكتب الملفات الأول وبعدها أعملك مراجعة.",
                "I found no files to read in the project. Write the files first and I will review them."
            )
        }
        val ar = StringBuilder()
        val en = StringBuilder()
        ar.appendLine("مراجعة المشروع — قرأت " + report.read + " ملف.")
        en.appendLine("Project review — I read " + report.read + " file(s).")

        if (report.findings.isEmpty()) {
            ar.appendLine("ما لقيت مفتاح مكتوب، ولا رابط من غير تشفير، ولا باب مفتوح في اللي قريته.")
            en.appendLine("I found no written key, no plain http link and no open door in what I read.")
        } else {
            ar.appendLine("لقيت " + report.findings.size + " حاجة:")
            en.appendLine("I found " + report.findings.size + " thing(s):")
            report.findings.take(20).forEach { f ->
                ar.appendLine("• " + f.path + " سطر " + f.line + " — " + f.what + ". " + f.why)
                en.appendLine("• " + f.path + " line " + f.line + " — " + f.what + ". " + f.why)
            }
            if (report.findings.size > 20) {
                ar.appendLine("وفي " + (report.findings.size - 20) + " كمان مش مكتوبين هنا.")
                en.appendLine("And " + (report.findings.size - 20) + " more not listed here.")
            }
        }

        if (report.secrets > 0) {
            ar.appendLine("المفاتيح المكتوبة: " + report.secrets + ". أول حاجة تعملها: شيلها من الكود وحطها في الخزنة، وبعدها غيّرها.")
            en.appendLine("Written keys: " + report.secrets + ". First thing: take them out of the code into the vault, then rotate them.")
        }
        if (report.notes > 0) {
            ar.appendLine("وفي " + report.notes + " ملاحظة TODO/FIXME سايبها — مش عيب، بس دي حاجات لسه مفتوحة.")
            en.appendLine("There are " + report.notes + " TODO/FIXME notes left — not a fault, but open work.")
        }
        if (report.unreadable.isNotEmpty()) {
            ar.appendLine("ملفات فاضية ما قريتهاش: " + report.unreadable.joinToString("، "))
            en.appendLine("Empty files I did not read: " + report.unreadable.joinToString(", "))
        }
        ar.appendLine("اللي مش بقدر أعمله من هنا: فحص المكتبات نفسها (ده بيحصل في البناء بـTrivy)، ولا تجربة المسارات على السيرفر. المراجعة دي على الكود اللي مكتوب عندي.")
        en.appendLine("What I cannot do from here: check the dependencies themselves (the build does that with Trivy), or try the server's routes. This review is of the code I hold.")
        ar.appendLine("مش بقول إن المشروع آمن — بقول إيه اللي قريته وإيه اللي لقيته.")
        en.appendLine("I am not saying the project is safe — I am saying what I read and what I found.")
        return BiText(ar.toString().trim(), en.toString().trim())
    }
}
