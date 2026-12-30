package com.manzouma.app.voice

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * The voice itself: the model's own ONNX graph, run on the phone.
 *
 * A vowelled phrase goes in through the Kotlin front end, the graph returns 24 kHz audio, and
 * this writes a WAV. The silence after each sentence is capped the way the model's own runner
 * caps it, the voice's level is applied, and a peak over full scale is scaled back rather than
 * clipped.
 */
class VocaTts private constructor(
    private val env: OrtEnvironment,
    private val session: OrtSession,
    private val meta: Meta
) {

    /** The graph goes back to the runtime after speaking: nothing stays resident. */
    fun close() {
        runCatching { session.close() }
    }

    data class Meta(
        val sampleRate: Int,
        val hop: Int,
        val voices: List<String>,
        val symbols: List<String>,
        val maxTokens: Int,
        val maxFrames: Int,
        val gain: Map<String, Double>,
        val pauseBetween: Double,
        val pauseEnd: Double
    )

    private val symbolIds: Map<String, Int> = meta.symbols.withIndex().associate { it.value to it.index }
    private val inputNames: Set<String> = session.inputNames

    /** The audio for one piece of text, at 24 kHz, mono. */
    fun speak(vowelled: String, voice: String = DEFAULT_VOICE, speed: Float = 1f): FloatArray {
        require(voice in meta.voices) { "unknown voice $voice" }
        val limit = meta.maxTokens - 12
        val pieces = mutableListOf<FloatArray>()
        val ends = mutableListOf<Int>()
        for ((phrase, punct) in phrases(vowelled)) {
            read(phrase, punct, voice, speed, limit, pieces, ends)
        }
        require(pieces.isNotEmpty()) { "nothing in the text could be read" }
        val hop = meta.hop
        val rate = meta.sampleRate
        val trimmed = pieces.mapIndexed { index, wave ->
            val keep = if (index == pieces.size - 1) meta.pauseEnd else meta.pauseBetween
            capEndSilence(wave, ends[index], hop, rate, keep)
        }
        var total = trimmed.sumOf { it.size }
        val joined = FloatArray(total)
        var at = 0
        for (wave in trimmed) {
            System.arraycopy(wave, 0, joined, at, wave.size)
            at += wave.size
        }
        val gain = meta.gain[voice] ?: 1.0
        var peak = 0f
        for (i in joined.indices) {
            joined[i] = (joined[i] * gain).toFloat()
            peak = max(peak, abs(joined[i]))
        }
        if (peak > 0.99f) {
            val scale = 0.99f / peak
            for (i in joined.indices) joined[i] *= scale
        }
        return joined
    }

    private fun read(
        phrase: String,
        punct: String,
        voice: String,
        speed: Float,
        limit: Int,
        pieces: MutableList<FloatArray>,
        ends: MutableList<Int>
    ) {
        val phones = ArabicFrontend.phonemizePhrase(phrase, punct)
        if (phones.size <= limit) {
            val (wave, end) = utterance(phones, voice, speed)
            if (wave.size <= meta.maxFrames * meta.hop) {
                pieces.add(wave)
                ends.add(end)
                return
            }
        }
        val shorter = shorter(phrase)
        require(shorter.isNotEmpty()) { "one word is too long to speak" }
        for (part in shorter) read(part, "", voice, speed, limit, pieces, ends)
    }

    /** One call of the graph: tokens and stress in, audio and the end frame out. */
    private fun utterance(
        phones: List<ArabicFrontend.Phone>,
        voice: String,
        speed: Float
    ): Pair<FloatArray, Int> {
        val tokens = LongArray(phones.size) { index -> idOf(phones[index].p).toLong() }
        val stress = LongArray(phones.size) { phones[it].stress.toLong() }
        val feed = mutableMapOf<String, OnnxTensor>()
        try {
            feed["tokens"] = tensor(env, longBuffer(tokens), longArrayOf(1, tokens.size.toLong()))
            feed["stress"] = tensor(env, longBuffer(stress), longArrayOf(1, stress.size.toLong()))
            feed["voice"] = tensor(
                env, longBuffer(longArrayOf(meta.voices.indexOf(voice).toLong())), longArrayOf(1)
            )
            feed["speed"] = tensor(env, floatBuffer(floatArrayOf(speed)), longArrayOf(1))
            feed["pitch_shift"] = tensor(env, floatBuffer(floatArrayOf(0f)), longArrayOf(1))
            feed["pitch_range"] = tensor(env, floatBuffer(floatArrayOf(1f)), longArrayOf(1))
            val inputs = feed.filterKeys { it in inputNames }
            val result = session.run(inputs)
            result.use {
                @Suppress("UNCHECKED_CAST")
                val audio = (it[0].value as Array<FloatArray>)[0]
                @Suppress("UNCHECKED_CAST")
                val durations = (it[1].value as Array<LongArray>)[0]
                return audio to durations[phones.size - 1].toInt()
            }
        } finally {
            feed.values.forEach { it.close() }
        }
    }

    private fun tensor(env: OrtEnvironment, buffer: LongBuffer, shape: LongArray): OnnxTensor =
        OnnxTensor.createTensor(env, buffer, shape)

    private fun tensor(env: OrtEnvironment, buffer: FloatBuffer, shape: LongArray): OnnxTensor =
        OnnxTensor.createTensor(env, buffer, shape)

    private fun longBuffer(values: LongArray): LongBuffer = LongBuffer.wrap(values)

    private fun floatBuffer(values: FloatArray): FloatBuffer = FloatBuffer.wrap(values)

    /**
     * The model's own names for the tokens the front end marks structurally: the front end
     * writes the start, the end and the word boundary as ^, $ and a space; the graph calls
     * them <bos>, <eos> and <sp>.
     */
    private fun idOf(symbol: String): Int = when (symbol) {
        "^" -> symbolIds["<bos>"] ?: 1
        "$" -> symbolIds["<eos>"] ?: 2
        " " -> symbolIds["<sp>"] ?: 3
        else -> symbolIds[symbol] ?: symbolIds["<unk>"] ?: 4
    }

    /** The model runs long silences at the end of a sentence: this trims them to what he hears. */
    private fun capEndSilence(wave: FloatArray, endFrames: Int, hop: Int, rate: Int, keep: Double): FloatArray {
        val extra = (endFrames * hop) - (keep * rate).toInt()
        if (extra <= 0 || extra >= wave.size) return wave
        val out = wave.copyOf(wave.size - extra)
        val fade = min((0.02 * rate).toInt(), out.size)
        for (i in 0 until fade) {
            out[out.size - fade + i] *= (1f - i.toFloat() / fade)
        }
        return out
    }

    /** One sentence is cut after commas, then between words, when it is too long for one call. */
    private fun shorter(text: String): List<String> {
        val clauses = text.split(Regex("(?<=[,;:—،؛])\\s+")).filter { it.isNotBlank() }
        if (clauses.size > 1) return clauses
        val words = text.split(" ").filter { it.isNotBlank() }
        if (words.size < 2) return emptyList()
        val half = (words.size + 1) / 2
        return listOf(words.subList(0, half).joinToString(" "), words.subList(half, words.size).joinToString(" "))
    }

    /** Text into (phrase, closing mark) at the marks the model knows. */
    private fun phrases(text: String): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        var current = StringBuilder()
        fun flush(mark: String) {
            val phrase = current.toString().trim()
            if (phrase.isNotEmpty() && phrase.any { it.isLetterOrDigit() }) {
                out.add(phrase to mark)
            } else if (mark.isNotEmpty() && out.isNotEmpty()) {
                out[out.size - 1] = out.last().first to out.last().second.ifEmpty { mark }
            }
            current = StringBuilder()
        }
        for (ch in text) {
            if (ch in PAUSE_MARKS) flush(ch.toString()) else current.append(ch)
        }
        flush("")
        return out
    }

    private val PAUSE_MARKS = "،,.؟?!:;؛…"

    companion object {
        const val DEFAULT_VOICE = "lv_female"

        /** Loads the graph and its metadata. Both files are the ones downloaded on first launch. */
        fun load(model: File, metaFile: File): VocaTts {
            val json = JSONObject(metaFile.readText())
            val voices = json.getJSONArray("voices").let { array ->
                (0 until array.length()).map { array.getString(it) }
            }
            val symbols = json.getJSONArray("symbols").let { array ->
                (0 until array.length()).map { array.getString(it) }
            }
            val gainJson = json.optJSONObject("voice_gain")
            val gain = voices.associateWith { voice -> gainJson?.optDouble(voice, 1.0) ?: 1.0 }
            val meta = Meta(
                sampleRate = json.getInt("sample_rate"),
                hop = json.getInt("hop"),
                voices = voices,
                symbols = symbols,
                maxTokens = json.getInt("max_tokens"),
                maxFrames = json.getInt("max_frames"),
                gain = gain,
                pauseBetween = json.optDouble("pause_between", 0.5),
                pauseEnd = json.optDouble("pause_end", 0.3)
            )
            val env = OrtEnvironment.getEnvironment()
            val options = OrtSession.SessionOptions().apply { setIntraOpNumThreads(1) }
            val session = env.createSession(model.absolutePath, options)
            return VocaTts(env, session, meta)
        }

        /** A 16-bit mono WAV, which is what a voice note in the app is. */
        fun writeWav(audio: FloatArray, sampleRate: Int, dest: File) {
            dest.parentFile?.mkdirs()
            val data = ByteArray(audio.size * 2)
            for (i in audio.indices) {
                val sample = (audio[i].coerceIn(-1f, 1f) * 32767f).toInt()
                data[i * 2] = (sample and 0xFF).toByte()
                data[i * 2 + 1] = ((sample shr 8) and 0xFF).toByte()
            }
            RandomAccessFile(dest, "rw").use { file ->
                file.setLength(0)
                fun writeInt(value: Int) {
                    file.write(value and 0xFF)
                    file.write((value shr 8) and 0xFF)
                    file.write((value shr 16) and 0xFF)
                    file.write((value shr 24) and 0xFF)
                }
                fun writeShort(value: Int) {
                    file.write(value and 0xFF)
                    file.write((value shr 8) and 0xFF)
                }
                file.write("RIFF".toByteArray())
                writeInt(36 + data.size)
                file.write("WAVE".toByteArray())
                file.write("fmt ".toByteArray())
                writeInt(16)
                writeShort(1)
                writeShort(1)
                writeInt(sampleRate)
                writeInt(sampleRate * 2)
                writeShort(2)
                writeShort(16)
                file.write("data".toByteArray())
                writeInt(data.size)
                file.write(data)
            }
        }
    }
}
