package com.example.audio.io

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.example.audio.dsp.MerduDspEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max

class AudioRecorderEngine {

    private var audioRecord: AudioRecord? = null
    private var recordingJob: Job? = null
    private val capturedChunks = ByteArrayOutputStream()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _liveLevel = MutableStateFlow(0f)
    val liveLevel: StateFlow<Float> = _liveLevel.asStateFlow()

    private val _liveBars = MutableStateFlow<List<Float>>(emptyList())
    val liveBars: StateFlow<List<Float>> = _liveBars.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs: StateFlow<Long> = _elapsedMs.asStateFlow()

    @SuppressLint("MissingPermission")
    fun startRecording(scope: CoroutineScope, onError: (String) -> Unit) {
        if (_isRecording.value) return

        val sampleRate = MerduDspEngine.TARGET_SAMPLE_RATE
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        }.getOrElse {
            onError("Mikrofon tidak dapat diakses: ${it.localizedMessage ?: "Error"}")
            return
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            onError("Mikrofon gagal diinisialisasi.")
            return
        }

        capturedChunks.reset()
        _liveBars.value = emptyList()
        _liveLevel.value = 0f
        _elapsedMs.value = 0L

        audioRecord = recorder
        _isRecording.value = true

        recordingJob = scope.launch(Dispatchers.IO) {
            val readShorts = ShortArray(2048)
            val byteBuf = ByteBuffer.allocate(readShorts.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            val startTime = System.currentTimeMillis()
            val bars = ArrayList<Float>(64)

            try {
                recorder.startRecording()
                while (isActive && _isRecording.value) {
                    val read = recorder.read(readShorts, 0, readShorts.size)
                    if (read > 0) {
                        byteBuf.clear()
                        var peak = 0f
                        for (i in 0 until read) {
                            val s = readShorts[i]
                            byteBuf.putShort(s)
                            val amp = abs(s / 32768f)
                            if (amp > peak) peak = amp
                        }
                        synchronized(capturedChunks) {
                            capturedChunks.write(byteBuf.array(), 0, read * 2)
                        }
                        val normalizedPeak = (peak * 1.6f).coerceIn(0.04f, 1f)
                        _liveLevel.value = normalizedPeak
                        _elapsedMs.value = System.currentTimeMillis() - startTime
                        bars.add(normalizedPeak)
                        if (bars.size > 48) bars.removeAt(0)
                        _liveBars.value = bars.toList()
                    }
                }
            } catch (t: Throwable) {
                onError("Rekaman terhenti: ${t.localizedMessage ?: "Kesalahan audio"}")
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }
        }
    }

    suspend fun stopRecording(): FloatArray = withContext(Dispatchers.IO) {
        _isRecording.value = false
        recordingJob?.join()
        recordingJob = null
        audioRecord = null
        _liveLevel.value = 0f

        val bytes = synchronized(capturedChunks) {
            capturedChunks.toByteArray()
        }
        capturedChunks.reset()
        if (bytes.size < 4) return@withContext FloatArray(0)

        val shortBuf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val samples = FloatArray(shortBuf.remaining())
        for (i in samples.indices) {
            samples[i] = (shortBuf.get() / 32768f).coerceIn(-1f, 1f)
        }
        samples
    }

    fun cancelRecording() {
        _isRecording.value = false
        recordingJob?.cancel()
        recordingJob = null
        runCatching { audioRecord?.stop() }
        runCatching { audioRecord?.release() }
        audioRecord = null
        synchronized(capturedChunks) {
            capturedChunks.reset()
        }
        _liveLevel.value = 0f
        _liveBars.value = emptyList()
        _elapsedMs.value = 0L
    }
}
