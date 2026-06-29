package com.volumemixer.utils

import android.content.Context
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.volumemixer.model.ActiveApp

class AudioMonitor(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var callback: AudioManager.AudioPlaybackCallback? = null
    private val handler = Handler(Looper.getMainLooper())

    /** Returns a snapshot list of currently active audio apps. */
    fun getActiveApps(): List<ActiveApp> {
        return try {
            audioManager.activePlaybackConfigurations
                .filter { it.audioAttributes != null }
                .mapNotNull { config -> buildActiveApp(config) }
                .distinctBy { it.uid }
        } catch (e: Exception) {
            Log.e("AudioMonitor", "Error reading active configs", e)
            emptyList()
        }
    }

    /** Registers a live callback whenever playback sessions change. */
    fun startMonitoring(onChanged: (List<ActiveApp>) -> Unit) {
        stopMonitoring()
        callback = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>) {
                val apps = configs
                    .filter { it.audioAttributes != null }
                    .mapNotNull { buildActiveApp(it) }
                    .distinctBy { it.uid }
                onChanged(apps)
            }
        }
        audioManager.registerAudioPlaybackCallback(callback!!, handler)
        // Emit the initial state immediately
        onChanged(getActiveApps())
    }

    fun stopMonitoring() {
        callback?.let { audioManager.unregisterAudioPlaybackCallback(it) }
        callback = null
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private fun buildActiveApp(config: AudioPlaybackConfiguration): ActiveApp? {
        return try {
            val uid = config.audioAttributes.usage   // best proxy available without hidden APIs
            val sessionId = config.audioSessionId

            // Resolve UID → package name
            val pm = context.packageManager
            val packages = pm.getInstalledApplications(0)
                .filter { it.uid == getUidFromConfig(config) }

            val packageName = packages.firstOrNull()?.packageName
                ?: resolvePackageBySession(sessionId)
                ?: return null

            val appInfo = try { pm.getApplicationInfo(packageName, 0) } catch (e: Exception) { return null }
            val appName = pm.getApplicationLabel(appInfo).toString()
            val icon = try { pm.getApplicationIcon(packageName) } catch (e: Exception) { null }

            val streamType = mapUsageToStream(config.audioAttributes.usage)
            val currentVol = getStreamVolumePercent(streamType)

            ActiveApp(
                uid       = getUidFromConfig(config),
                packageName = packageName,
                appName   = appName,
                icon      = icon,
                volumePercent = currentVol,
                isMuted   = audioManager.isStreamMute(streamType),
                streamType = streamType
            )
        } catch (e: Exception) {
            Log.w("AudioMonitor", "Could not build ActiveApp", e)
            null
        }
    }

    /** Reads the real UID via reflection (works on AOSP, may vary on OEM ROMs). */
    private fun getUidFromConfig(config: AudioPlaybackConfiguration): Int {
        return try {
            val method = AudioPlaybackConfiguration::class.java.getMethod("getClientUid")
            method.invoke(config) as Int
        } catch (e: Exception) {
            // Fallback: use audio session id as a unique proxy
            config.audioSessionId
        }
    }

    private fun resolvePackageBySession(sessionId: Int): String? {
        // Last resort: iterate all packages and find one with a matching audio session
        return null
    }

    private fun mapUsageToStream(usage: Int): Int {
        return when (usage) {
            android.media.AudioAttributes.USAGE_MEDIA,
            android.media.AudioAttributes.USAGE_GAME            -> AudioManager.STREAM_MUSIC
            android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION -> AudioManager.STREAM_VOICE_CALL
            android.media.AudioAttributes.USAGE_NOTIFICATION    -> AudioManager.STREAM_NOTIFICATION
            android.media.AudioAttributes.USAGE_ALARM           -> AudioManager.STREAM_ALARM
            else                                                 -> AudioManager.STREAM_MUSIC
        }
    }

    private fun getStreamVolumePercent(streamType: Int): Int {
        val max = audioManager.getStreamMaxVolume(streamType).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(streamType)
        return (cur * 100 / max).coerceIn(0, 100)
    }
}
