package com.example.audio.io

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.audio.dsp.MerduDspEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

class AudioPlaybackEngine {

    private var originalFull: FloatArray = FloatArray(0)
    private var processedTrimmed: FloatArray = FloatArray(0)
    private var trimStartSample: Int = 0
    private var sampleRate: Int = MerduDspEngine.TARGET_SAMPLE_RATE

    @Volatile
    private var useMerduBuffer: Boolean = true

    @Volatile
    private var currentSampleIndex: Int = 0

    private var playJob: Job? = null
    private var activeTrack: AudioTrack? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _progress = MutableStateFlow(0f)
    val progress: StateFlow<Float> = _progress.asStateFlow()

    private val _currentTimeMs = MutableStateFlow(0L)
    val currentTimeMs: StateFlow<Long> = _currentTimeMs.asStateFlow()

    private val _totalTimeMs = MutableStateFlow(0L)
    val totalTimeMs: StateFlow<Long> = _totalTimeMs.asStateFlow()

    private val _vuLevel = MutableStateFlow(0f)
    val vuLevel: StateFlow<Float> = _vuLevel.asStateFlow()

    fun updateAudioBuffers(
        originalFull: FloatArray,
        processedTrimmed: FloatArray,
        trimStartRatio: Float,
        sampleRate: Int = MerduDspEngine.TARGET_SAMPLE_RATE
    ) {
        this.originalFull = originalFull
        this.processedTrimmed = processedTrimmed
        this.sampleRate = sampleRate
        this.trimStartSample = if (originalFull.isNotEmpty()) {
            (trimStartRatio.coerceIn(0f, 0.98f) * originalFull.size).toInt()
                .coerceIn(0, originalFull.size - 1)
        } else 0

        val totalSamples = processedTrimmed.size
        _totalTimeMs.value = ((totalSamples * 1000L) / sampleRate).coerceAtLeast(0L)
        if (currentSampleIndex >= totalSamples) {
            currentSampleIndex = 0
            _progress.value = 0f
            _currentTimeMs.value = 0L
        }
    }

    fun setMerduMode(enabled: Boolean) {
        useMerduBuffer = enabled
    }

    fun seekToProgress(fraction: Float) {
        val total = processedTrimmed.size
        if (total <= 0) return
        val clamped = fraction.coerceIn(0f, 1f)
        currentSampleIndex = (clamped * total).toInt().coerceIn(0, total - 1)
        _progress.value = clamped
        _currentTimeMs.value = (currentSampleIndex * 1000L) / sampleRate
    }

    fun togglePlayPause(scope: CoroutineScope) {
        if (_isPlaying.value) {
            pause()
        } else {
            play(scope)
        }
    }

    fun play(scope: CoroutineScope) {
        if (processedTrimmed.isEmpty()) return
        if (_isPlaying.value) return

        if (currentSampleIndex >= processedTrimmed.size - 1) {
            currentSampleIndex = 0
        }

        _isPlaying.value = true
        playJob = scope.launch(Dispatchers.IO) {
            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBufBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            activeTrack = track
            val chunkSamples = 1024
            val pcmShorts = ShortArray(chunkSamples)

            try {
                track.play()
                while (isActive && _isPlaying.value) {
                    val activeProc = processedTrimmed
                    val activeOrig = originalFull
                    val total = activeProc.size
                    if (total == 0) break

                    if (currentSampleIndex >= total) {
                        currentSampleIndex = 0
                        _progress.value = 0f
                        _currentTimeMs.value = 0L
                        _isPlaying.value = false
                        break
                    }

                    val count = min(chunkSamples, total - currentSampleIndex)
                    val merdu = useMerduBuffer
                    var peak = 0f

                    for (i in 0 until count) {
                        val pos = currentSampleIndex + i
                        val sample = if (merdu) {
                            activeProc[pos]
                        } else {
                            val origIdx = (trimStartSample + pos).coerceIn(0, maxOf(0, activeOrig.size - 1))
                            if (activeOrig.isNotEmpty()) activeOrig[origIdx] else 0f
                        }
                        val absVal = abs(sample)
                        if (absVal > peak) peak = absVal
                        pcmShorts[i] = (sample.coerceIn(-1f, 1f) * 32767f).roundToInt().toShort()
                    }

                    track.write(pcmShorts, 0, count)
                    currentSampleIndex += count
                    _progress.value = (currentSampleIndex.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    _currentTimeMs.value = (currentSampleIndex * 1000L) / sampleRate
                    _vuLevel.value = (peak * 1.15f).coerceIn(0f, 1f)
                }
            } finally {
                _vuLevel.value = 0f
                _isPlaying.value = false
                runCatching { track.pause() }
                runCatching { track.flush() }
                runCatching { track.release() }
                if (activeTrack === track) activeTrack = null
            }
        }
    }

    fun pause() {
        _isPlaying.value = false
        playJob?.cancel()
        playJob = null
        _vuLevel.value = 0f
    }

    fun stopAndReset() {
        pause()
        currentSampleIndex = 0
        _progress.value = 0f
        _currentTimeMs.value = 0L
    }
}
