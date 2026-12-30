package com.manzouma.app.data

import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The upload says what actually happened: up, not consented, or failed with its reason. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class YouTubeUploadTest {

    @Test
    fun aVideoThatWentUpGivesItsAddress() {
        val said = YouTubeUpload.say(JSONObject("""{"video_url":"https://youtu.be/abc"}"""), "حلقة")
        assertTrue(said.en.contains("https://youtu.be/abc"))
        assertTrue(said.en.contains("is uploaded"))
    }

    @Test
    fun aMissingScopeIsSaidInHisTermsAndNotCalledDone() {
        val said = YouTubeUpload.say(JSONObject("""{"error":"insufficient scope: youtube.upload"}"""), "حلقة")
        assertTrue(said.en.contains("your Google consent"))
        assertTrue(said.en.contains("not uploaded"))
    }

    @Test
    fun aFailedUploadKeepsTheServersReason() {
        val said = YouTubeUpload.say(JSONObject("""{"error":"quota exceeded"}"""), "حلقة")
        assertTrue(said.en.contains("quota exceeded"))
    }

    @Test
    fun anUnlinkedChannelIsOneLinkHeTaps() {
        val said = YouTubeUpload.say(JSONObject("""{"ok":false,"error":"not_linked"}"""), "حلقة")
        assertTrue(said.en.contains("your YouTube channel linked"))
        assertTrue(said.en.contains("one link"))
    }

    @Test
    fun aMissingUploadScopeIsHisConsent() {
        val said = YouTubeUpload.say(JSONObject("""{"ok":false,"error":"missing_scope"}"""), "حلقة")
        assertTrue(said.en.contains("your Google consent"))
    }

    @Test
    fun noAnswerAtAllIsNotSuccess() {
        val said = YouTubeUpload.say(null, "حلقة")
        assertTrue(said.en.contains("not uploaded"))
    }
}
