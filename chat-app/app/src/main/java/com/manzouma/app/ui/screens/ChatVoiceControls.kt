package com.manzouma.app.ui.screens

/**
 * The voice note's own player, out of the page: play, pause, stop, and the seek the wave
 * asks for. Everything it touches lives in [ChatVoiceState], so the page keeps only the
 * state and the one button that presses it.
 */
internal class ChatVoicePlayer(private val voice: ChatVoiceState) {

    /** Silence, and the player goes with it. Called on every pause and on leaving the page. */
    fun stop() {
        runCatching { voice.voicePlayer.value?.stop() }
            .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:stopVoicePlayback failed", it) }
        runCatching { voice.voicePlayer.value?.release() }
            .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:stopVoicePlayback failed", it) }
        voice.voicePlayer.value = null
        voice.voicePlaying.value = false
    }

    /** Play, pause, or carry on: one button, and the note is the one waiting to be sent. */
    fun toggle() {
        val file = voice.pendingVoice.value ?: return
        val player = voice.voicePlayer.value
        if (player != null && voice.voicePlaying.value) {
            runCatching { player.pause() }
                .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:toggleVoicePlayback failed", it) }
            voice.voicePlaying.value = false
            return
        }
        if (player != null) {
            runCatching { player.start() }
                .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:toggleVoicePlayback failed", it) }
            voice.voicePlaying.value = true
            return
        }
        runCatching {
            val mp = android.media.MediaPlayer()
            mp.setDataSource(file.absolutePath)
            mp.prepare()
            voice.voiceDurationMs.intValue = mp.duration.coerceAtLeast(1)
            mp.setOnCompletionListener {
                voice.voicePlaying.value = false
                voice.voicePosMs.intValue = 0
                runCatching { it.seekTo(0) }
                    .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt: a guarded call failed", it) }
            }
            mp.seekTo(voice.voicePosMs.intValue)
            mp.start()
            voice.voicePlayer.value = mp
            voice.voicePlaying.value = true
        }.onFailure { voice.voicePlaying.value = false }
            .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:toggleVoicePlayback failed", it) }
    }

    /** Where the finger left the wave: the note jumps there, playing or not. */
    fun seek(fraction: Float) {
        val ms = (voice.voiceDurationMs.intValue * fraction.coerceIn(0f, 1f)).toInt()
        voice.voicePosMs.intValue = ms
        runCatching { voice.voicePlayer.value?.seekTo(ms) }
            .onFailure { android.util.Log.w("Manzouma", "ChatPanel.kt:seekVoiceTo failed", it) }
    }
}
