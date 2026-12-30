package com.manzouma.app.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.manzouma.app.voice.VocaTts
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * The Voice row says what actually speaks.
 *
 * His screen on 30 Dec: the sheet said «سولافات» while the phone was speaking with the
 * on-device model. Sulafat is the voice-over voice he chose; it was never the app's voice.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceSpeaksWithTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun fresh() {
        // Each test gets its own application folder; the reader must follow it.
        VoiceSettings.resetForTests()
    }

    private fun store(json: String) {
        val folder = File(context.filesDir, "nora").apply { mkdirs() }
        File(folder, "voice.json").writeText(json)
    }

    /** A phone that has never chosen anything speaks with the on-device model, its own voice. */
    @Test
    fun theDefaultIsTheOnDeviceModel() {
        val (engine, voice) = VoiceSettings.of(context).speaksWith()
        assertEquals("local", engine)
        assertEquals(VocaTts.DEFAULT_VOICE, voice)
    }

    /** A cloud voice he chose is what the row says, and it is named as Gemini. */
    @Test
    fun aChosenCloudVoiceIsShownAsItIs() {
        store("""{"source":"cloud","voice":"Sulafat"}""")
        val (engine, voice) = VoiceSettings.of(context).speaksWith()
        assertEquals("cloud", engine)
        assertEquals("Sulafat", voice)
    }

    /** What he picks from the one list is what the row reads back, either engine. */
    @Test
    fun aPickFromTheListIsStoredAsItIs() {
        val settings = VoiceSettings.of(context)
        settings.choose(VoiceCatalog.CLOUD, "Kore")
        assertEquals("cloud" to "Kore", settings.speaksWith())
        settings.choose(VoiceCatalog.LOCAL, "lv_male")
        assertEquals("local" to "lv_male", settings.speaksWith())
    }

    /** A voice he chose inside the local model is kept, not replaced by the model's first. */
    @Test
    fun aChosenLocalVoiceIsKept() {
        store("""{"source":"local","voice":"lv_female"}""")
        val (engine, voice) = VoiceSettings.of(context).speaksWith()
        assertEquals("local", engine)
        assertEquals("lv_female", voice)
    }
}
