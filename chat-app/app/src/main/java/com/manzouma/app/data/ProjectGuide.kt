package com.manzouma.app.data

/**
 * The rules of the project she writes.
 *
 * Two of them matter more than the rest. The screens are Compose, because that is what can be
 * drawn off-device and shown to him before it is built — an activity layout is a screen he
 * has to install to see. And the build files are not hers: Gradle, AGP and Compose versions
 * belong to the build template, which keeps itself current, so a project she writes carries no
 * version numbers to go stale. If a build file must change, it changes because a compiler
 * error named it, not because she had an opinion about a version.
 */
object ProjectGuide {

    /** The build files a project does not write: the template owns them. */
    private val BUILD_FILES = listOf(
        "build.gradle", "build.gradle.kts",
        "settings.gradle", "settings.gradle.kts",
        "gradle.properties", "gradle/libs.versions.toml", "libs.versions.toml",
        "gradlew", "gradlew.bat", "gradle/wrapper/gradle-wrapper.properties",
        "proguard-rules.pro"
    )

    /** True when the path belongs to the build rather than to the app. */
    fun isBuildFile(path: String): Boolean {
        val clean = path.trim().trimStart('/').replace('\\', '/')
        if (clean.isEmpty()) return false
        if (BUILD_FILES.any { clean == it || clean.endsWith("/" + it) }) return true
        // A wrapper jar, a version catalogue under another folder, a lock file: all the build's.
        return clean.endsWith("gradle-wrapper.jar") ||
            clean.endsWith(".lockfile") ||
            clean.contains("/wrapper/")
    }

    /**
     * Does this file change what a screen looks like?
     *
     * A layout or a resource does, and so does any Kotlin or Java source — a screen is drawn
     * in code. A build file, a manifest, a readme and a test do not.
     */
    fun isScreenFile(path: String): Boolean {
        val clean = path.trim().lowercase()
        if (clean.isEmpty()) return false
        if (clean.contains("/res/") || clean.startsWith("res/")) return true
        return clean.endsWith(".kt") || clean.endsWith(".java")
    }

    /**
     * A build file she changed, and any version she pinned in it.
     *
     * Build files are hers to write when the work needs it — an app that cannot touch its own
     * build cannot fix a build. What is kept is the record: which file, and which versions
     * were pinned on purpose, so "the versions stay current" is a thing he can check rather
     * than a promise.
     */
    fun buildNote(path: String, text: String): BiText {
        val pins = pinnedVersions(text)
        return if (pins.isEmpty()) {
            BiText(
                "عدّلت ملف بناء: " + path + ". النسخ الباقية بتتحدّث من القالب.",
                "I changed a build file: " + path + ". The rest of the versions come from the template."
            )
        } else {
            BiText(
                "عدّلت ملف بناء: " + path + "، وثبّتت: " + pins.joinToString("، ") +
                    ". السبب متسجّل بالملاحظات.",
                "I changed a build file: " + path + ", and pinned: " + pins.joinToString(", ") +
                    ". The reason is in the notes."
            )
        }
    }

    /** The versions a build file names on purpose, in the forms Gradle actually uses. */
    fun pinnedVersions(text: String): List<String> {
        val found = linkedSetOf<String>()
        val patterns = listOf(
            Regex("""version\s*[=:]?\s*["']([0-9][^"']*)["']"""),
            Regex("""id\("([^"]+)"\)\s+version\s+"([0-9][^"]*)""""),
            Regex("""["'][\w.\-]+:[\w.\-]+:([0-9][^"']*)["']""")
        )
        text.lines().forEach { line ->
            if (line.trimStart().startsWith("//")) return@forEach
            patterns.forEach { pattern ->
                pattern.find(line)?.let { match ->
                    found.add(match.groupValues.drop(1).joinToString(" "))
                }
            }
        }
        return found.take(6).toList()
    }

    /**
     * The sentence a screen change produces when the screen cannot be drawn.
     *
     * It never pretends a render happened: an activity screen is a screen he has to install to
     * see, and saying so is the honest answer until the runner can draw one.
     */
    fun cannotDraw(): BiText = BiText(
        "الشاشة دي مرسومة بطريقة ما بقدر أصوّرها بعد، بس بقدر أبنيها.",
        "This screen is drawn in a way I cannot photograph yet, but I can build it."
    )

    /**
     * What the runner's screenshot refusal becomes for him.
     *
     * The runner says which of the two it is, in its own words; the app turns that into his
     * language and never into a claim that a picture exists. Anything else is a plain failure
     * sentence with the runner's own line kept under it, for the record.
     */
    fun screenshotFailure(runnerText: String): BiText {
        val text = runnerText.lowercase()
        return when {
            text.contains("activity rather than a composable") -> cannotDraw()
            text.contains("no composable that takes no arguments") -> BiText(
                "ما لقيت شاشة Compose جاهزة أصوّرها. سمّيلي الشاشة وأنا بجرّب.",
                "I found no Compose screen ready to draw. Name the screen and I will try it."
            )
            else -> BiText(
                "ما قدرت أصوّر الشاشة هالمرة.\n" + runnerText,
                "I could not draw the screen this time.\n" + runnerText
            )
        }
    }

    /** The rule about screens, said once when it matters. */
    fun composeOnly(): BiText = BiText(
        "الشاشات بتتكتب بـ Compose عشان أقدر أصوّرها قبل البناء.",
        "Screens are written in Compose so I can show them before the build."
    )
}
