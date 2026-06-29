package com.volumemixer.utils

import android.content.Context
import android.media.AudioManager

class VolumeController(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /**
     * Sets volume for a given stream type (0–100 percent).
     * This is the widest control available without root.
     */
    fun setVolume(streamType: Int, percent: Int) {
        val max = audioManager.getStreamMaxVolume(streamType).coerceAtLeast(1)
        val target = (percent * max / 100).coerceIn(0, max)
        audioManager.setStreamVolume(streamType, target, 0)
    }

    /** Mute or un-mute an audio stream. */
    fun setMute(streamType: Int, mute: Boolean) {
        audioManager.adjustStreamVolume(
            streamType,
            if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,
            0
        )
    }

    fun isMuted(streamType: Int): Boolean = audioManager.isStreamMute(streamType)

    fun getVolumePercent(streamType: Int): Int {
        val max = audioManager.getStreamMaxVolume(streamType).coerceAtLeast(1)
        return (audioManager.getStreamVolume(streamType) * 100 / max).coerceIn(0, 100)
    }
}
