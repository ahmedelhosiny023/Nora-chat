package com.manzouma.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * The channel study (plan items 17 and 43): why a channel's videos worked, judged by the
 * channel against itself rather than against the biggest channel in the niche.
 *
 * The rules are the ones the youtube-agent-skill pack uses, written here as code so the app can
 * run them on his own numbers:
 *  - a video's multiple is its views over the channel's own median views. That is what makes a
 *    small channel's hit visible instead of invisible next to a giant one.
 *  - a title is linted on its own terms: too long gets cut in the feed, and two titles that say
 *    the same thing are the same click surface twice.
 *  - a retention export is read for the cliffs: the seconds where people left, and how far the
 *    line fell there.
 *
 * It never invents a number. A study with no posts says there is nothing to study.
 */
object ChannelStudy {

    data class Post(val title: String, val views: Long, val likes: Long = 0, val comments: Long = 0)

    data class Cliff(val atSecond: Int, val drop: Double)

    class Study(
        val posts: Int,
        val median: Double,
        val outliers: List<Pair<Post, Double>>,
        val weakest: List<Pair<Post, Double>>,
        val longTitles: List<Post>,
        val repeatedTitles: List<String>,
        val cliffs: List<Cliff>
    )

    /**
     * Reads the worker's answer. Two shapes arrive: the study's own `posts`, and the channel's
     * real uploads from `/yt/videos`, where the numbers are strings inside `statistics`.
     */
    fun postsFrom(json: JSONObject): List<Post> {
        val array: JSONArray = json.optJSONArray("posts")
            ?: json.optJSONArray("videos")
            ?: return emptyList()
        val posts = ArrayList<Post>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val title = item.optString("title").trim()
            if (title.isBlank()) continue
            posts.add(
                Post(
                    title = title,
                    views = number(item, "views"),
                    likes = number(item, "likes"),
                    comments = number(item, "comments")
                )
            )
        }
        return posts
    }

    /** A number that may arrive as a number or as a string, which the YouTube API does. */
    private fun number(item: JSONObject, key: String): Long {
        val raw = item.opt(key)
        return when (raw) {
            is Number -> raw.toLong()
            is String -> raw.toLongOrNull() ?: 0L
            else -> 0L
        }
    }

    /** The median of a list of numbers; zero when there is nothing to take it from. */
    fun median(values: List<Long>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle].toDouble()
        else (sorted[middle - 1] + sorted[middle]) / 2.0
    }

    /** How many times the channel's own median a video did. Zero median means no multiple. */
    fun multiple(views: Long, median: Double): Double =
        if (median <= 0.0) 0.0 else views / median

    /**
     * The retention export read for its cliffs: a drop of more than ten points between two
     * readings is where people actually left, and that is what he can change.
     */
    fun cliffs(csv: String, threshold: Double = 10.0): List<Cliff> {
        val rows = csv.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val points = ArrayList<Pair<Int, Double>>()
        rows.forEach { row ->
            val parts = row.split(",", "\t", ";").map { it.trim() }
            if (parts.size < 2) return@forEach
            val second = parts[0].removeSuffix("s").toDoubleOrNull() ?: return@forEach
            val value = parts[1].removeSuffix("%").toDoubleOrNull() ?: return@forEach
            points.add(second.toInt() to value)
        }
        val found = ArrayList<Cliff>()
        points.sortedBy { it.first }.zipWithNext { a, b ->
            val drop = a.second - b.second
            if (drop >= threshold) found.add(Cliff(b.first, drop))
        }
        return found
    }

    /** The whole study. Pure: the same posts and the same export always give the same page. */
    fun study(posts: List<Post>, retentionCsv: String = ""): Study {
        val median = median(posts.map { it.views })
        val withMultiple = posts.map { it to multiple(it.views, median) }
        val outliers = withMultiple.filter { it.second >= 2.0 }.sortedByDescending { it.second }.take(5)
        val weakest = withMultiple.filter { posts.size >= 3 && it.second in 0.0..0.5 }
            .sortedBy { it.second }.take(5)
        val longTitles = posts.filter { it.title.length > 60 }
        val repeated = posts.groupBy { it.title.trim().lowercase() }
            .filterValues { it.size > 1 }.keys.toList()
        return Study(
            posts = posts.size,
            median = median,
            outliers = outliers,
            weakest = weakest,
            longTitles = longTitles,
            repeatedTitles = repeated,
            cliffs = if (retentionCsv.isBlank()) emptyList() else cliffs(retentionCsv)
        )
    }

    /** The page he reads. */
    fun render(study: Study, channel: String = ""): BiText {
        if (study.posts == 0) {
            return BiText(
                "ما فيش بوستات أقراها للقناة" + (if (channel.isBlank()) "" else " «" + channel + "»") +
                    ". ابعتلي لينك القناة أو خلّيني أقراها من المتصفح.",
                "There are no posts for me to study" + (if (channel.isBlank()) "" else " \"" + channel + "\"") +
                    ". Send me the channel link, or let me read it from the browser."
            )
        }
        val ar = StringBuilder()
        val en = StringBuilder()
        ar.appendLine("دراسة القناة" + (if (channel.isBlank()) "" else " «" + channel + "»") +
            " — " + study.posts + " بوست، والوسيط " + study.median.toLong() + " مشاهدة.")
        en.appendLine("Channel study" + (if (channel.isBlank()) "" else " \"" + channel + "\"") +
            " — " + study.posts + " post(s), median " + study.median.toLong() + " views.")

        if (study.outliers.isNotEmpty()) {
            ar.appendLine("اللي عمل أكتر من ضعف الوسيط:")
            en.appendLine("What did more than twice the median:")
            study.outliers.forEach { (post, multiple) ->
                ar.appendLine("• «" + post.title + "» — " + String.format("%.1f", multiple) + "× الوسيط")
                en.appendLine("• \"" + post.title + "\" — " + String.format("%.1f", multiple) + "x the median")
            }
        } else {
            ar.appendLine("ما فيش بوست عمل ضعف الوسيط. ده مش فشل — ده معناه إن النمو محتاج موضوع جديد مش تحسين.")
            en.appendLine("No post did twice the median. That is not a failure: it means growth needs a new subject, not polish.")
        }

        if (study.weakest.isNotEmpty()) {
            ar.appendLine("واللي عمل نص الوسيط أو أقل:")
            en.appendLine("And what did half the median or less:")
            study.weakest.forEach { (post, multiple) ->
                ar.appendLine("• «" + post.title + "» — " + String.format("%.1f", multiple) + "×")
                en.appendLine("• \"" + post.title + "\" — " + String.format("%.1f", multiple) + "x")
            }
        }
        if (study.longTitles.isNotEmpty()) {
            ar.appendLine("عناوين طويلة هتتقص في الفيد: " + study.longTitles.size + ".")
            en.appendLine("Titles long enough to be cut in the feed: " + study.longTitles.size + ".")
        }
        if (study.repeatedTitles.isNotEmpty()) {
            ar.appendLine("وعناوين متكررة: " + study.repeatedTitles.joinToString("، "))
            en.appendLine("Repeated titles: " + study.repeatedTitles.joinToString(", "))
        }
        if (study.cliffs.isNotEmpty()) {
            ar.appendLine("أكبر نقط سابك فيها الناس (من تصدير الـretention):")
            en.appendLine("Where people left (from the retention export):")
            study.cliffs.take(5).forEach { cliff ->
                ar.appendLine("• عند الثانية " + cliff.atSecond + " — نزل " + cliff.drop.toInt() + " نقطة")
                en.appendLine("• at " + cliff.atSecond + "s — dropped " + cliff.drop.toInt() + " points")
            }
        }
        ar.appendLine("اللي مش بقدر أعمله: الهاستاجات مش بتأثر زي ما الناس فاكرة، فمش بقيّمها؛ والدراسة دي على الأرقام اللي وصلتني، مش على تخمين.")
        en.appendLine("What I do not do: judge hashtags, because they do not do what people think they do. This study is on the numbers I was given, not on a guess.")
        return BiText(ar.toString().trim(), en.toString().trim())
    }
}
