package com.manzouma.app.data

/**
 * Reading a compiler's failure, so she can fix it herself.
 *
 * Three jobs, all of them plain text: find the files the error names, write the ask that
 * carries the error to her unchanged, and write the sentence he reads when she has to stop.
 * The loop itself lives with her, not here — this only knows how to read.
 */
object RepairLoop {

    /** How many times she may fix and rebuild before she stops and says what is still broken. */
    const val MAX_REPAIRS = 3

    /**
     * The files the compiler pointed at, as paths inside the project.
     *
     * Two shapes arrive: the `file:///…/MainActivity.kt:15:75` form and the bare
     * `app/src/…/Main.kt:12` form. A path that is not one of the project's own files is
     * dropped — a Gradle cache path is not something she can fix.
     */
    fun pathsIn(error: String, known: List<String>): List<String> {
        val found = linkedSetOf<String>()
        val pattern = Regex("""([A-Za-z0-9_./\\-]+\.(?:kt|kts|java|xml|gradle|properties|toml))(?::\d+)*""")
        pattern.findAll(error).forEach { match ->
            val raw = match.groupValues[1].replace('\\', '/').removePrefix("file://")
            val path = known.firstOrNull { it == raw } ?: known.firstOrNull { raw.endsWith("/" + it) }
            if (path != null) found.add(path)
        }
        return found.toList()
    }

    /**
     * What she is asked, when a build fails.
     *
     * The error goes in exactly as the runner sent it — no trimming, no paraphrase, no
     * "…and 3 more". Everything she needs to fix it is here, and nothing else is, so there
     * is no reason to touch a file the error never named.
     */
    fun askText(
        error: String,
        files: List<String>,
        contents: Map<String, String>,
        attempt: Int
    ): String = buildString {
        appendLine("البناء فشل (محاولة " + attempt + " من " + MAX_REPAIRS + ").")
        appendLine("هيدا نص الخطأ زي ما رجع من البناء، بالحرف:")
        appendLine("```")
        appendLine(error)
        appendLine("```")
        appendLine("ملفات المشروع:")
        files.forEach { appendLine("- " + it) }
        if (contents.isNotEmpty()) {
            contents.forEach { (path, text) ->
                appendLine("محتوى " + path + ":")
                appendLine("```")
                appendLine(text)
                appendLine("```")
            }
            appendLine("صلّحي الخطأ بـ project_write، واكتبي الملف كامل.")
        } else {
            appendLine("الخطأ ما سمّى ملف من ملفات المشروع. لو بدك تشوفي ملف، اقرأيه بـ project_read.")
        }
        append("لو الإصلاح قرار تصميم مش غلطة، اكتبي كلامك من غير أداة وأنا بوقف.")
    }

    /**
     * What he reads when she stops.
     *
     * A plain sentence first, because a Gradle path as the first line reads like she broke
     * something; the compiler's own line after it, verbatim, because that is the truth.
     */
    fun stopText(error: String, attempt: Int, touched: List<String>): BiText {
        val where = if (touched.isEmpty()) {
            ""
        } else {
            " الملفات اللي جرّبت فيها: " + touched.joinToString("، ") + "."
        }
        val plain = "لسه في خطأ ما قدرت أصلحه بعد " + arabic(attempt) + " محاولات: " +
            firstMeaningfulLine(error) + where
        val raw = rawLine(error)
        return BiText(
            plain + "\n" + raw,
            "Still failing after " + attempt + " tries: " + firstMeaningfulLine(error) + where +
                "\n" + raw
        )
    }

    /** The same number in the digits the chat writes its times with. */
    private fun arabic(value: Int): String = value.toString().map { digit ->
        if (digit in '0'..'9') ('٠'.code + (digit - '0')).toChar() else digit
    }.joinToString("")

    /** The compiler's own line, exactly as it came. */
    fun rawLine(error: String): String =
        error.lines().firstOrNull { it.startsWith("e: ") || it.contains("error:") }
            ?: error.lines().firstOrNull { it.isNotBlank() }
            ?: ""

    /** The line of the error that says what is wrong, in words a person reads first. */
    fun firstMeaningfulLine(error: String): String {
        val line = rawLine(error).trim()
        if (line.isEmpty()) return "البناء رجع خطأ بدون نص"
        // «e: file:///…/MainActivity.kt:15:75 Unresolved reference 'stockCount'.» becomes
        // «MainActivity.kt:15 — Unresolved reference 'stockCount'.»: the place, and the words.
        val shape = Regex("""^(?:e:\s*)?(?:file://)?(.+?)((?::\d+)+):?\s*(.*)$""")
        val match = shape.find(line)
        if (match != null) {
            val file = match.groupValues[1].substringAfterLast('/')
            val place = match.groupValues[2].removePrefix(":")
            val words = match.groupValues[3].ifBlank { line }
            return file + ":" + place + " — " + words
        }
        return line.removePrefix("e: ").replace("file://", "")
    }

    /**
     * What is actually wrong, in one plain sentence.
     *
     * The first thing he reads in a repair round is this, not the compiler's line: a Gradle
     * path as the headline reads like she broke something. The raw line still follows it, for
     * the record.
     */
    fun diagnose(error: String): BiText {
        val text = error.lowercase()
        val where = firstMeaningfulLine(error)
        val plain = when {
            text.contains("unresolved reference") ->
                "الكود بيستعمل اسم مش معرّف — يا ناقص تعريف، يا مكتوب غلط."
            text.contains("could not resolve") || text.contains("could not find") ||
                text.contains("dependency") ->
                "في مكتبة أو نسخة المشروع بيطلبها ومش موجودة."
            text.contains("failed to apply plugin") || text.contains("plugin") ->
                "قالب البناء ما قدر يشتغل على المشروع."
            text.contains("compilesdk") || text.contains("minsdk") || text.contains("targetsdk") ->
                "المشروع بيطلب نسخة SDK غير اللي عند البناء."
            text.contains("manifest") -> "في تعارض في ملف المانيفست."
            text.contains("duplicate class") -> "نفس المكتبة داخلة مرتين ب نسختين."
            else -> "البناء فشل."
        }
        return BiText(
            "التشخيص: " + plain + " المكان: " + where + "\n" + rawLine(error),
            "Diagnosis: " + plain + " At: " + where + "\n" + rawLine(error)
        )
    }

    /** «ما تغيّر شي»: a write that writes the same bytes is not a fix. */
    fun nothingChanged(): BiText = BiText(
        "ما تغيّر شي بالملف، فما في فايدة أعيد البناء.",
        "Nothing changed in the file, so rebuilding would only repeat the same error."
    )

    /** «صلحت كمان: …»: a file the error never named, said out loud rather than hidden. */
    fun extraFilesText(extra: List<String>): BiText = BiText(
        "صلحت كمان ملفات ما سمّاها الخطأ: " + extra.joinToString("، ") + ".",
        "I also changed files the error did not name: " + extra.joinToString(", ") + "."
    )

    /** One quiet line while she works, so the thread is not silent for minutes. */
    fun workingText(attempt: Int): BiText = BiText(
        "بحاول أصلح الخطأ — محاولة " + arabic(attempt) + " من " + arabic(MAX_REPAIRS),
        "Fixing the error — attempt " + attempt + " of " + MAX_REPAIRS
    )
}
