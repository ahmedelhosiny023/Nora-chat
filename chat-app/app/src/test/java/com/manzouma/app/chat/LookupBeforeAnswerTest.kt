package com.manzouma.app.chat

import com.manzouma.app.data.NoraDialect
import com.manzouma.app.data.Persona
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Her records travel with the message; they never replace her answer.
 *
 * His rule (30 Dec): she decides when to look and what to say. So there is no gate and no
 * canned "not in your record" line - a message that finds nothing still gets a real answer,
 * and the records that do match are handed to her as material.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LookupBeforeAnswerTest {

    private val persona = Persona(name = "نورا", dialect = NoraDialect.SHAMI)

    private val sent = mutableListOf<JSONObject>()

    private fun standInFrontOfTheModel() {
        NoraBrain.poster = { body, _ ->
            sent.add(JSONObject(body.toString()))
            JSONObject().put("reply", "من السجل: الموعد يوم ١٢ يناير.")
        }
    }

    @After
    fun putTheModelBack() {
        NoraBrain.poster = { body, _ -> com.manzouma.app.net.NoraApi.post("/chat", body) }
    }

    private fun ask(text: String, records: List<RecordLookup.Record>): NoraBrain.Reply = runBlocking {
        NoraBrain.reply(
            NoraBrain.Request(
                text = text,
                topicId = "t1",
                history = emptyList(),
                persona = persona,
                memory = emptyList(),
                deep = false,
                records = records
            )
        )
    }

    /** The fact in his record is handed to her, so the answer can come from it. */
    @Test
    fun aFactInHisRecordTravelsWithTheAnswer() {
        standInFrontOfTheModel()
        val records = listOf(
            RecordLookup.Record("الموعد النهائي للمشروع يوم ١٢ يناير", "كلامه", 10L),
            RecordLookup.Record("بحب القهوة السادة", "الذاكرة", 5L)
        )

        val reply = ask("امتى الموعد النهائي للمشروع؟", records)

        assertEquals("the model is called once", 1, sent.size)
        val memory = sent[0].getJSONArray("memory")
        val carried = (0 until memory.length()).map { memory.getString(it) }
        assertTrue("the record travels in the request: $carried", carried.any { it.contains("١٢ يناير") })
        assertTrue(reply.text.contains("١٢ يناير"))
    }

    /** Nothing found is not a refusal: the message still gets a real answer. */
    @Test
    fun nothingFoundIsStillAnswered() {
        standInFrontOfTheModel()

        val reply = ask("فين سجلت رقم جواز السفر؟", emptyList())

        assertEquals("the model still answers", 1, sent.size)
        assertTrue(reply.text.isNotBlank())
        assertFalse("no canned refusal: ${reply.text}", reply.text.contains("دوّرت في سجلك"))
    }

    /** His exact case: punctuation after a failed send is answered about the failure. */
    @Test
    fun punctuationAfterAFailureIsAnsweredNotRefused() {
        standInFrontOfTheModel()

        val reply = ask("؟؟؟؟؟", emptyList())

        assertEquals(1, sent.size)
        assertFalse("no record talk: ${reply.text}", reply.text.contains("سجلك"))
        assertFalse(sent[0].getBoolean("grounded"))
    }

    /** A complaint is a message to answer, never a record lookup to refuse. */
    @Test
    fun aComplaintIsAnsweredNotRefused() {
        standInFrontOfTheModel()

        val reply = ask("الارسال بيفشل ليه", emptyList())

        assertEquals(1, sent.size)
        assertFalse("no record talk: ${reply.text}", reply.text.contains("سجلك"))
    }

    /** A fact from another topic is found, because the search runs over everything held. */
    @Test
    fun aFactFromAnotherTopicIsFound() {
        standInFrontOfTheModel()
        val records = listOf(RecordLookup.Record("اسم الدكتور اللي بتابع معاه دكتور شريف", "كلامه", 1L))

        ask("مين الدكتور اللي بتابع معاه؟", records)

        val memory = sent[0].getJSONArray("memory")
        val carried = (0 until memory.length()).map { memory.getString(it) }
        assertTrue("the other topic's record is found: $carried", carried.any { it.contains("دكتور شريف") })
    }
}
