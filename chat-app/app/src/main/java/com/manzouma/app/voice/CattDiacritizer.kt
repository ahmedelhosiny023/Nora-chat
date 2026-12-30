package com.manzouma.app.voice

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.LongBuffer

/**
 * CATT, the diacritizer, on the phone.
 *
 * His text has no vowel marks, and the voice's front end needs them: this is the step in
 * between. It is the encoder/decoder pair of ONNX files the CATT project publishes, run the
 * way its own code runs them: letters and their marks are paired, the encoder reads the
 * sentence, the decoder answers one mark at a time, and the answer is turned back into
 * Arabic with the marks on it.
 *
 * Nothing here changes his words. If the model and the text ever disagree about a letter, the
 * original letter is what comes back.
 */
class CattDiacritizer private constructor(
    private val env: OrtEnvironment,
    private val encoder: OrtSession,
    private val decoder: OrtSession
) {

    private val letters = LETTERS

    /** Both graphs go back to the runtime when the sentence is done: nothing stays resident. */
    fun close() {
        runCatching { encoder.close() }
        runCatching { decoder.close() }
    }

    private val letterIds: Map<String, Int> = letters.withIndex().associate { it.value to it.index }
    private val marks = MARKS
    private val markIds: Map<String, Int> = marks.withIndex().associate { it.value to it.index }
    private val padLetter = letterIds["<PAD>"] ?: 0
    private val padMark = markIds["<PAD>"] ?: 0
    private val noMark = "<NT>"

    /** One phrase in, the same phrase with its vowel marks out. */
    fun diacritize(text: String): String {
        val clean = cleanText(text)
        if (clean.isBlank()) return text
        val pairs = pairs(clean)
        if (pairs.isEmpty()) return text
        // The model reads the sentence framed by its start and end letters, so the sequence
        // it sees is longer than the text by exactly those two.
        val framed = mutableListOf("<BOS>" to "<BOS>")
        framed.addAll(pairs)
        framed.add("<EOS>" to "<EOS>")
        val ids = framed.map { (letterIds[it.first] ?: 0).toLong() }.toLongArray()
        // One prediction per letter after the first: shifted by one to sit on its letter.
        val predicted = listOf(noMark) + decode(ids)
        val builder = StringBuilder()
        for (index in framed.indices) {
            val letter = framed[index].first
            if (letter == "<BOS>" || letter == "<EOS>") continue
            builder.append(letter)
            val mark = predicted.getOrNull(index) ?: noMark
            // A shadda with its vowel is one tag in the model and two marks in the text.
            when {
                mark == noMark || mark == "<BOS>" || mark == "<EOS>" || mark == "<PAD>" -> Unit
                TAG_MARKS.containsKey(mark) -> builder.append(TAG_MARKS.getValue(mark))
                else -> builder.append(mark)
            }
        }
        return toArabic(builder.toString())
    }

    /** The encoder reads the sentence, the decoder answers one mark per letter. */
    private fun decode(ids: LongArray): List<String> {
        val src = tensor(longs(ids), longArrayOf(1, ids.size.toLong()))
        val srcMask = tensor(booleanMask(1, 1, ids.size, ids.size) { _, _, _, _ -> true }, longArrayOf(1, 1, ids.size.toLong(), ids.size.toLong()))
        try {
            // The encoder's result has to stay open while the decoder reads it.
            encoder.run(mapOf("src" to src, "src_mask" to srcMask)).use { result ->
                val encSrc = result[0] as OnnxTensor
                val target = mutableListOf(markIds["<BOS>"] ?: 1)
                var trgTensor: OnnxTensor? = null
                try {
                    while (target.size < ids.size) {
                        val trg = target.map { it.toLong() }.toLongArray()
                        trgTensor?.close()
                        val current = tensor(longs(trg), longArrayOf(1, trg.size.toLong()))
                        trgTensor = current
                        val trgMask = tensor(
                            booleanMask(1, 1, trg.size, trg.size) { _, _, q, k -> k <= q },
                            longArrayOf(1, 1, trg.size.toLong(), trg.size.toLong())
                        )
                        val srcTrgMask = tensor(
                            booleanMask(1, 1, trg.size, ids.size) { _, _, _, _ -> true },
                            longArrayOf(1, 1, trg.size.toLong(), ids.size.toLong())
                        )
                        try {
                            val out = decoder.run(
                                mapOf(
                                    "trg" to current,
                                    "enc_src" to encSrc,
                                    "trg_mask" to trgMask,
                                    "src_trg_mask" to srcTrgMask
                                )
                            ).use { result ->
                                @Suppress("UNCHECKED_CAST")
                                val scores = result[0].value as Array<Array<FloatArray>>
                                scores[0][scores[0].size - 1]
                            }
                            var best = 0
                            for (i in out.indices) if (out[i] > out[best]) best = i
                            // A space carries no mark, whatever the decoder said.
                            if (target.size < ids.size && ids[target.size] == (letterIds[" "] ?: -1).toLong()) {
                                best = markIds[noMark] ?: best
                            }
                            target.add(best)
                        } finally {
                            trgMask.close()
                            srcTrgMask.close()
                        }
                    }
                } finally {
                    trgTensor?.close()
                }
                return target.drop(1).map { marks[it] }
            }
        } finally {
            src.close()
            srcMask.close()
        }
    }

    private fun tensor(buffer: LongBuffer, shape: LongArray): OnnxTensor =
        OnnxTensor.createTensor(env, buffer, shape)

    private fun tensor(buffer: ByteBuffer, shape: LongArray): OnnxTensor =
        OnnxTensor.createTensor(env, buffer, shape, OnnxJavaType.BOOL)

    private fun longs(values: LongArray): LongBuffer = LongBuffer.wrap(values)

    private fun booleanMask(batch: Int, heads: Int, rows: Int, columns: Int, allowed: (Int, Int, Int, Int) -> Boolean): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(batch * heads * rows * columns).order(ByteOrder.nativeOrder())
        for (b in 0 until batch) for (h in 0 until heads) for (r in 0 until rows) for (c in 0 until columns) {
            buffer.put(if (allowed(b, h, r, c)) 1 else 0)
        }
        buffer.rewind()
        return buffer
    }

    private fun cleanText(text: String): String {
        var cleaned = text.replace("\u0640", "")
        cleaned = cleaned.replace('\u0671', '\u0627')
        val allowed = buildString {
            for (ch in cleaned) {
                val keep = ch == ' ' ||
                    (ch in '\u0621'..'\u063A') ||
                    (ch in '\u0640'..'\u0652') ||
                    ch == '\u0670' || ch == '\u0671' ||
                    ch in "\uFEFB\uFEF7\uFEF5\uFEF9"
                append(if (keep) ch else ' ')
            }
        }
        return allowed.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** Letters with the marks that follow them, in the spelling the model reads. */
    private fun pairs(clean: String): List<Pair<String, String>> {
        var text = toBuckwalter(clean).replace("`", "")
        for (i in SHADDA_LAST.indices) text = text.replace(SHADDA_LAST[i], SHADDA_FIRST[i])
        for (mark in TASHKEEL_CHARS) text = text.replace(mark + mark, mark)
        val out = mutableListOf<Pair<String, String>>()
        var i = 0
        while (i < text.length) {
            val ch = text[i].toString()
            if (i + 1 < text.length && ch !in marks && text[i + 1].toString() in marks) {
                val next = text[i + 1].toString()
                if (next == "~") {
                    val following = if (i + 2 < text.length) "~" + text[i + 2] else ""
                    out.add(ch to (SHADDA_TAGS[following] ?: "~"))
                    i += if (SHADDA_TAGS.containsKey(following)) 3 else 2
                    continue
                }
                out.add(ch to next)
                i += 2
                continue
            }
            if (ch !in marks) out.add(ch to noMark)
            i += 1
        }
        return out
    }

    private fun toBuckwalter(text: String): String = buildString {
        for (ch in text) append(AR_TO_BW[ch] ?: ch)
    }

    private fun toArabic(text: String): String = buildString {
        for (ch in text) {
            val arabic = BW_TO_AR[ch]
            if (arabic != null) append(arabic) else append(ch)
        }
    }

    companion object {
        private val LETTERS = listOf(
            "<PAD>", "<BOS>", "<EOS>", " ", "$", "&", "'", "*", "<", ">", "A", "D", "E", "H", "S",
            "T", "Y", "Z", "b", "d", "f", "g", "h", "j", "k", "l", "m", "n", "p", "q", "r", "s",
            "t", "v", "w", "x", "y", "z", "|", "}", "<MASK>"
        )

        private val MARKS = listOf(
            "<PAD>", "<BOS>", "<EOS>", "<NT>", "<SD>", "<SDD>", "<SF>", "<SFF>", "<SK>", "<SKK>",
            "F", "K", "N", "a", "i", "o", "u", "~"
        )

        /** The model's one-token shadda tags, written out as the two marks they stand for. */
        private val TAG_MARKS = mapOf(
            "<SF>" to "~a", "<SD>" to "~u", "<SK>" to "~i",
            "<SFF>" to "~F", "<SDD>" to "~N", "<SKK>" to "~K"
        )

        private val SHADDA_TAGS = mapOf(
            "~a" to "<SF>", "~u" to "<SD>", "~i" to "<SK>",
            "~F" to "<SFF>", "~N" to "<SDD>", "~K" to "<SKK>"
        )
        private val SHADDA_LAST = listOf("a~", "u~", "i~", "F~", "N~", "K~")
        private val SHADDA_FIRST = listOf("~a", "~u", "~i", "~F", "~N", "~K")
        private val TASHKEEL_CHARS = listOf("F", "N", "K", "a", "u", "i", "~", "o")

        private val BW_TO_AR = mapOf(
            '\'' to '\u0621', '|' to '\u0622', '>' to '\u0623', '&' to '\u0624', '<' to '\u0625',
            '}' to '\u0626', 'A' to '\u0627', 'b' to '\u0628', 'p' to '\u0629', 't' to '\u062A',
            'v' to '\u062B', 'j' to '\u062C', 'H' to '\u062D', 'x' to '\u062E', 'd' to '\u062F',
            '*' to '\u0630', 'r' to '\u0631', 'z' to '\u0632', 's' to '\u0633', '$' to '\u0634',
            'S' to '\u0635', 'D' to '\u0636', 'T' to '\u0637', 'Z' to '\u0638', 'E' to '\u0639',
            'g' to '\u063A', '_' to '\u0640', 'f' to '\u0641', 'q' to '\u0642', 'k' to '\u0643',
            'l' to '\u0644', 'm' to '\u0645', 'n' to '\u0646', 'h' to '\u0647', 'w' to '\u0648',
            'Y' to '\u0649', 'y' to '\u064A', 'F' to '\u064B', 'N' to '\u064C', 'K' to '\u064D',
            'a' to '\u064E', 'u' to '\u064F', 'i' to '\u0650', '~' to '\u0651', 'o' to '\u0652',
            '`' to '\u0670', '{' to '\u0671'
        )
        private val AR_TO_BW: Map<Char, Char> = BW_TO_AR.entries.associate { (bw, ar) -> ar to bw }

        /** Loads the two files the app downloads on first launch. */
        fun load(encoderFile: File, decoderFile: File): CattDiacritizer {
            val env = OrtEnvironment.getEnvironment()
            val options = OrtSession.SessionOptions().apply { setIntraOpNumThreads(1) }
            return CattDiacritizer(
                env,
                env.createSession(encoderFile.absolutePath, options),
                env.createSession(decoderFile.absolutePath, options)
            )
        }
    }
}
