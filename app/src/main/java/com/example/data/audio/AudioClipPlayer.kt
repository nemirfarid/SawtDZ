package com.example.data.audio

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackState(
    val activeClipId: Long? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val errorMessage: String? = null
)

class AudioClipPlayer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var progressJob: Job? = null

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    fun togglePlay(clipId: Long, filePath: String, fallbackDurationMs: Long = 0L) {
        val current = _state.value
        if (current.activeClipId == clipId && mediaPlayer != null) {
            if (current.isPlaying) {
                pause()
            } else {
                resume()
            }
            return
        }
        playNew(clipId, filePath, fallbackDurationMs)
    }

    private fun playNew(clipId: Long, filePath: String, fallbackDurationMs: Long) {
        stop()
        val file = File(filePath)
        if (!file.exists() || file.length() == 0L) {
            _state.value = PlaybackState(
                activeClipId = clipId,
                errorMessage = "Le fichier audio est introuvable."
            )
            return
        }

        try {
            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopProgressUpdates()
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        positionMs = 0L
                    )
                    it.seekTo(0)
                }
                setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
                    stop()
                    _state.value = PlaybackState(
                        activeClipId = clipId,
                        errorMessage = "Impossible de lire ce fichier audio."
                    )
                    true
                }
                prepare()
                applySpeed(this, _state.value.playbackSpeed)
                start()
            }
            mediaPlayer = player
            val realDuration = player.duration.toLong().takeIf { it > 0L } ?: fallbackDurationMs
            _state.value = PlaybackState(
                activeClipId = clipId,
                isPlaying = true,
                positionMs = 0L,
                durationMs = realDuration,
                playbackSpeed = _state.value.playbackSpeed,
                errorMessage = null
            )
            startProgressUpdates()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play clip $filePath", e)
            stop()
            _state.value = PlaybackState(
                activeClipId = clipId,
                errorMessage = "Erreur de lecture audio."
            )
        }
    }

    fun seekTo(clipId: Long, fraction: Float) {
        val player = mediaPlayer ?: return
        if (_state.value.activeClipId != clipId) return
        val duration = player.duration.toLong().coerceAtLeast(0L)
        if (duration <= 0L) return
        val targetMs = (fraction.coerceIn(0f, 1f) * duration).toInt()
        try {
            player.seekTo(targetMs)
            _state.value = _state.value.copy(positionMs = targetMs.toLong())
        } catch (e: Exception) {
            Log.w(TAG, "Seek failed", e)
        }
    }

    fun skipBy(deltaMs: Long) {
        val player = mediaPlayer ?: return
        val duration = player.duration.toLong().coerceAtLeast(0L)
        if (duration <= 0L) return
        val currentMs = player.currentPosition.toLong()
        val targetMs = (currentMs + deltaMs).coerceIn(0L, duration)
        try {
            player.seekTo(targetMs.toInt())
            _state.value = _state.value.copy(positionMs = targetMs)
        } catch (e: Exception) {
            Log.w(TAG, "Skip failed", e)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _state.value = _state.value.copy(playbackSpeed = clamped)
        val player = mediaPlayer ?: return
        applySpeed(player, clamped)
    }

    private fun applySpeed(player: MediaPlayer, speed: Float) {
        try {
            val wasPlaying = player.isPlaying
            val params = player.playbackParams.apply { setSpeed(speed) }
            player.playbackParams = params
            if (!wasPlaying) {
                player.pause()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to apply playback speed $speed", e)
        }
    }

    fun pause() {
        try {
            mediaPlayer?.pause()
            stopProgressUpdates()
            _state.value = _state.value.copy(isPlaying = false)
        } catch (e: Exception) {
            Log.w(TAG, "Pause failed", e)
        }
    }

    private fun resume() {
        try {
            mediaPlayer?.let {
                applySpeed(it, _state.value.playbackSpeed)
                it.start()
            }
            _state.value = _state.value.copy(isPlaying = true, errorMessage = null)
            startProgressUpdates()
        } catch (e: Exception) {
            Log.w(TAG, "Resume failed", e)
        }
    }

    fun stop() {
        stopProgressUpdates()
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _state.value = PlaybackState()
    }

    fun release() {
        stop()
    }

    private fun startProgressUpdates() {
        stopProgressUpdates()
        progressJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer ?: break
                if (player.isPlaying) {
                    _state.value = _state.value.copy(
                        positionMs = player.currentPosition.toLong().coerceAtLeast(0L),
                        durationMs = player.duration.toLong().coerceAtLeast(_state.value.durationMs)
                    )
                }
                delay(60L)
            }
        }
    }

    private fun stopProgressUpdates() {
        progressJob?.cancel()
        progressJob = null
    }

    companion object {
        private const val TAG = "AudioClipPlayer"
    }
}
