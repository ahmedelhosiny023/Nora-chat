package com.manzouma.app.data

import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * A voice request must reach the voice code, not the settings screen.
 *
 * Found 30 Dec: he asked for a spoken answer and got «أداة صوت مش معروفة: voice_talk» in the
 * chat. The tool was advertised, the act for it existed, and neither was ever reached: the
 * call path claimed every «voice_» name and handed it to the dispatcher that only knows the
 * four settings tools. These tests are the lock on that door.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class VoiceRoutingTest {

    private fun registry(): ToolRegistry = ToolRegistry(RuntimeEnvironment.getApplication())

    /** «بصوتك» is the answer spoken, and the phone decides that - it is not a server call. */
    @Test
    fun aSpokenAnswerGoesToThePhone() {
        assertFalse("voice_talk is not a call", ToolCalls.handles("voice_talk"))
        val act = ToolActs.plan(registry(), "voice_talk", JSONObject())
        assertTrue("voice_talk speaks the answer, got $act", act is ToolAct.SpeakReply)
    }

    /** The live conversation loop keeps its own name, and still opens the live loop. */
    @Test
    fun liveTalkKeepsItsOwnName() {
        assertFalse("voice_live is not a call", ToolCalls.handles("voice_live"))
        val act = ToolActs.plan(registry(), "voice_live", JSONObject())
        assertTrue("voice_live opens live talk, got $act", act is ToolAct.VoiceTalk)
    }

    /**
     * The dispatcher's rule: nothing reaches it by name alone. A «voice_» target may only be
     * sent to the settings dispatcher when the dispatcher has a spec for it - otherwise the
     * request dies there with a name he was never meant to see.
     */
    @Test
    fun noVoiceToolReachesTheDispatcherWithoutASpec() {
        val known = VoiceTools.SPECS.map { it.target }.toSet()
        val orphaned = registry().all()
            .map { it.target }
            .filter { it.startsWith("voice_") }
            .filter { ToolCalls.handles(it) }
            .filterNot { it in known }
        assertTrue("voice tools with no dispatcher spec: $orphaned", orphaned.isEmpty())
    }

    /** The settings tools themselves are unchanged: they still run as calls. */
    @Test
    fun theSettingsToolsStillRunAsCalls() {
        assertTrue(ToolCalls.handles("voice_state"))
        assertTrue(ToolCalls.handles("voice_local"))
    }
}
