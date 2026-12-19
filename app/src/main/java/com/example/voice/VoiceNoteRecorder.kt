package com.example.voice

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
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

data class RecordedVoiceNote(
    val file: File,
    val durationMs: Long,
    val mimeType: String = "audio/mp4"
)

class VoiceNoteRecorder {

    companion object {
        private const val TAG = "VoiceNoteRecorder"
        private const val MIN_VALID_DURATION_MS = 350L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    private val _amplitudeNorm = MutableStateFlow(0f)
    val amplitudeNorm: StateFlow<Float> = _amplitudeNorm.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L
    private var meterJob: Job? = null

    fun start(context: Context): Result<Unit> {
        if (_isRecording.value) {
            return Result.success(Unit)
        }
        return runCatching {
            val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
            val file = File(exportsDir, "voice_${System.currentTimeMillis()}.m4a")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16000)
                setAudioEncodingBitRate(64000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            outputFile = file
            startTimeMs = System.currentTimeMillis()
            _elapsedMs.value = 0L
            _amplitudeNorm.value = 0.08f
            _isRecording.value = true

            meterJob?.cancel()
            meterJob = scope.launch {
                while (isActive && _isRecording.value) {
                    _elapsedMs.value = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)
                    val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    val norm = (amp / 14000f).coerceIn(0.06f, 1f)
                    _amplitudeNorm.value = norm
                    delay(65L)
                }
            }
        }.onFailure { err ->
            Log.e(TAG, "Failed to start voice note recording", err)
            cleanupRecorder(deleteFile = true)
        }
    }

    fun stopAndGetRecording(): RecordedVoiceNote? {
        val activeRecorder = recorder ?: return null
        val file = outputFile
        val elapsed = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(0L)

        meterJob?.cancel()
        meterJob = null
        _isRecording.value = false
        _amplitudeNorm.value = 0f

        var stoppedCleanly = false
        try {
            activeRecorder.stop()
            stoppedCleanly = true
        } catch (e: RuntimeException) {
            Log.w(TAG, "MediaRecorder.stop() runtime error (likely short tap)", e)
        } finally {
            runCatching { activeRecorder.reset() }
            runCatching { activeRecorder.release() }
            recorder = null
            outputFile = null
            _elapsedMs.value = 0L
        }

        if (!stoppedCleanly || file == null || !file.exists() || file.length() < 256L || elapsed < MIN_VALID_DURATION_MS) {
            file?.delete()
            return null
        }
        return RecordedVoiceNote(
            file = file,
            durationMs = elapsed,
            mimeType = "audio/mp4"
        )
    }

    fun cancelAndDelete() {
        cleanupRecorder(deleteFile = true)
    }

    private fun cleanupRecorder(deleteFile: Boolean) {
        meterJob?.cancel()
        meterJob = null
        _isRecording.value = false
        _elapsedMs.value = 0L
        _amplitudeNorm.value = 0f
        recorder?.let { mr ->
            runCatching { mr.stop() }
            runCatching { mr.reset() }
            runCatching { mr.release() }
        }
        recorder = null
        if (deleteFile) {
            outputFile?.delete()
        }
        outputFile = null
    }
}
