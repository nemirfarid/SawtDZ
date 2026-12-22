package com.example.data.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import com.example.data.model.VocalEffect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

data class RecordingState(
    val isRecording: Boolean = false,
    val elapsedMs: Long = 0L,
    val liveBars: List<Float> = List(30) { 0.12f },
    val errorMessage: String? = null
)

/**
 * Real Android AudioRecord microphone capture saving crisp 24 kHz 16-bit mono WAV clips.
 */
class LocalVoiceRecorder {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var audioRecord: AudioRecord? = null
    private var recordJob: Job? = null
    private val pcmBuffer = ByteArrayOutputStream()
    private val lock = Any()

    private val _state = MutableStateFlow(RecordingState())
    val state: StateFlow<RecordingState> = _state.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startRecording(): Boolean {
        if (_state.value.isRecording) return true

        val sampleRate = WavAudioUtils.DEFAULT_SAMPLE_RATE
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBuf <= 0) {
            _state.value = RecordingState(
                errorMessage = "Ce téléphone ne supporte pas l’enregistrement audio 24 kHz."
            )
            return false
        }

        val bufferSize = (minBuf * 2).coerceAtLeast(4096)
        return try {
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                _state.value = RecordingState(
                    errorMessage = "Impossible d’ouvrir le microphone. Vérifiez l’autorisation."
                )
                return false
            }

            synchronized(lock) {
                pcmBuffer.reset()
            }
            recorder.startRecording()
            audioRecord = recorder
            val startTime = System.currentTimeMillis()
            val bars = MutableList(30) { 0.12f }
            _state.value = RecordingState(isRecording = true, elapsedMs = 0L, liveBars = bars.toList())

            recordJob = scope.launch {
                val readBuf = ByteArray(2048)
                var lastUiUpdate = 0L
                while (isActive) {
                    val read = try {
                        recorder.read(readBuf, 0, readBuf.size)
                    } catch (e: Exception) {
                        Log.e(TAG, "AudioRecord read failed", e)
                        break
                    }
                    if (read > 0) {
                        synchronized(lock) {
                            pcmBuffer.write(readBuf, 0, read)
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastUiUpdate >= 65L) {
                            lastUiUpdate = now
                            val level = computeChunkLevel(readBuf, read)
                            bars.removeAt(0)
                            bars.add(level)
                            _state.value = RecordingState(
                                isRecording = true,
                                elapsedMs = (now - startTime).coerceAtLeast(0L),
                                liveBars = bars.toList()
                            )
                        }
                    }
                }
            }
            true
        } catch (e: SecurityException) {
            Log.e(TAG, "Missing RECORD_AUDIO permission", e)
            _state.value = RecordingState(
                errorMessage = "Autorisation microphone refusée."
            )
            false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            _state.value = RecordingState(
                errorMessage = "Erreur au démarrage du microphone."
            )
            false
        }
    }

    suspend fun stopAndBuildAudio(effect: VocalEffect): ParsedAudio? = withContext(Dispatchers.IO) {
        val job = recordJob
        recordJob = null
        job?.cancel()

        val recorder = audioRecord
        audioRecord = null
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }

        val rawPcm = synchronized(lock) {
            val bytes = pcmBuffer.toByteArray()
            pcmBuffer.reset()
            bytes
        }

        _state.value = RecordingState()

        if (rawPcm.size < 4000) {
            return@withContext null
        }

        val processedPcm = VocalDspProcessor.processPcm(
            rawPcm = rawPcm,
            sampleRate = WavAudioUtils.DEFAULT_SAMPLE_RATE,
            effect = effect
        )
        if (processedPcm.isEmpty()) return@withContext null

        WavAudioUtils.normalizeToWav(
            rawBytes = processedPcm,
            mimeType = "audio/L16;rate=${WavAudioUtils.DEFAULT_SAMPLE_RATE}"
        )
    }

    fun cancelRecording() {
        recordJob?.cancel()
        recordJob = null
        val recorder = audioRecord
        audioRecord = null
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        synchronized(lock) {
            pcmBuffer.reset()
        }
        _state.value = RecordingState()
    }

    fun release() {
        cancelRecording()
    }

    private fun computeChunkLevel(data: ByteArray, length: Int): Float {
        val sampleCount = length / 2
        if (sampleCount == 0) return 0.12f
        val buf = ByteBuffer.wrap(data, 0, sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
        var sumSq = 0.0
        for (i in 0 until sampleCount) {
            val s = buf.getShort(i * 2).toFloat() / 32768f
            sumSq += s * s
        }
        val rms = sqrt(sumSq / sampleCount).toFloat()
        return (rms * 4.5f).coerceIn(0.12f, 1.0f)
    }

    companion object {
        private const val TAG = "LocalVoiceRecorder"
    }
}
