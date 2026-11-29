package com.example.audio.dsp

import com.example.audio.model.MerduEffectSettings
import com.example.audio.model.MusicalScale
import com.example.audio.model.PitchAnalysisSummary
import com.example.audio.model.RootNote
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

object MerduDspEngine {

    const val TARGET_SAMPLE_RATE = 44100

    private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    fun processAudio(
        input: FloatArray,
        sampleRate: Int,
        settings: MerduEffectSettings
    ): FloatArray {
        if (input.isEmpty()) return FloatArray(0)

        // 1. Trim segment
        val startIdx = (settings.trimStartRatio.coerceIn(0f, 0.98f) * input.size).toInt()
            .coerceIn(0, input.size - 1)
        val endIdx = (settings.trimEndRatio.coerceIn(0.02f, 1f) * input.size).toInt()
            .coerceIn(startIdx + 1, input.size)

        var buffer = input.copyOfRange(startIdx, endIdx)
        if (buffer.size < 256) return buffer

        // 2. Remove DC offset + 80 Hz rumble high-pass filter
        removeDcAndHighPass(buffer, sampleRate, cutoffHz = 78.0)

        // 3. Noise Gate (before pitch/EQ so background hiss stays quiet)
        if (settings.noiseGateAmount > 0.01f) {
            applySmoothNoiseGate(buffer, sampleRate, settings.noiseGateAmount)
        }

        // 4. Pitch Correction & Transpose (TD-PSOLA preserving vocal formants)
        if (settings.pitchCorrectionAmount > 0.02f || settings.transposeSemitones != 0) {
            buffer = applyPsolaAutoTune(
                input = buffer,
                sampleRate = sampleRate,
                correctionAmount = settings.pitchCorrectionAmount,
                retuneSpeed = settings.retuneSpeed,
                transposeSemitones = settings.transposeSemitones,
                scale = settings.musicalScale,
                rootNote = settings.rootNote
            )
        }

        // 5. 3-Band Studio Vocal Equalizer (Warmth 180 Hz, Presence 2.8 kHz, Brilliance 9 kHz)
        if (abs(settings.warmthDb) > 0.05f) {
            BiquadFilter.lowShelf(sampleRate, 180.0, 0.707, settings.warmthDb.toDouble()).processInPlace(buffer)
        }
        if (abs(settings.presenceDb) > 0.05f) {
            BiquadFilter.peaking(sampleRate, 2800.0, 1.1, settings.presenceDb.toDouble()).processInPlace(buffer)
        }
        if (abs(settings.brillianceDb) > 0.05f) {
            BiquadFilter.highShelf(sampleRate, 9000.0, 0.707, settings.brillianceDb.toDouble()).processInPlace(buffer)
        }

        // 6. Vocal Harmoni / Chorus Doubler
        if (settings.chorusMix > 0.01f) {
            applyVocalChorus(buffer, sampleRate, settings.chorusMix)
        }

        // 7. Smooth Vocal Compressor (levels dynamics so soft singing blooms)
        if (settings.compressionAmount > 0.01f) {
            applySoftCompressor(buffer, sampleRate, settings.compressionAmount)
        }

        // 8. Silky Schroeder Studio Reverb
        if (settings.reverbMix > 0.01f) {
            applySchroederReverb(buffer, sampleRate, settings.reverbMix, settings.reverbSize)
        }

        // 9. Output Gain & Brickwall Soft Limiter (-0.5 dB ceiling)
        val gainLinear = 10.0.pow(settings.outputGainDb / 20.0).toFloat()
        for (i in buffer.indices) {
            val scaled = buffer[i] * gainLinear
            buffer[i] = (tanh((scaled * 1.05).toDouble()) * 0.94).toFloat()
        }

        return buffer
    }

    fun extractWaveformBars(samples: FloatArray, barCount: Int = 96): FloatArray {
        if (samples.isEmpty() || barCount <= 0) return FloatArray(barCount) { 0.05f }
        val bars = FloatArray(barCount)
        val step = max(1, samples.size / barCount)
        var globalMax = 0.001f
        for (b in 0 until barCount) {
            val from = (b.toLong() * samples.size / barCount).toInt().coerceIn(0, samples.size - 1)
            val to = min(samples.size, from + step)
            var peak = 0f
            val stride = max(1, (to - from) / 64)
            var i = from
            while (i < to) {
                val v = abs(samples[i])
                if (v > peak) peak = v
                i += stride
            }
            bars[b] = peak
            if (peak > globalMax) globalMax = peak
        }
        val norm = max(0.18f, globalMax)
        for (b in 0 until barCount) {
            bars[b] = (bars[b] / norm).coerceIn(0.04f, 1.0f)
        }
        return bars
    }

    fun analyzePitchSummary(samples: FloatArray, sampleRate: Int): PitchAnalysisSummary {
        if (samples.size < 2048) return PitchAnalysisSummary("--", 0, 0)
        val windowSize = 2048
        val hop = max(1024, samples.size / 48)
        val detectedHzList = ArrayList<Float>()
        val centsErrors = ArrayList<Float>()

        var pos = 0
        while (pos + windowSize <= samples.size) {
            val frame = detectPitchFrame(samples, pos, windowSize, sampleRate)
            if (frame.clarity >= 0.52f && frame.frequencyHz in 75f..880f) {
                detectedHzList.add(frame.frequencyHz)
                val midi = hzToMidi(frame.frequencyHz)
                val nearest = midi.roundToInt()
                centsErrors.add(abs((midi - nearest) * 100f))
            }
            pos += hop
        }

        if (detectedHzList.isEmpty()) return PitchAnalysisSummary("Vokal", 0, 0)
        val sorted = detectedHzList.sorted()
        val medianHz = sorted[sorted.size / 2]
        val midiRounded = hzToMidi(medianHz).roundToInt().coerceIn(24, 108)
        val noteName = NOTE_NAMES[midiRounded % 12] + ((midiRounded / 12) - 1)
        val avgCentsOff = centsErrors.average().toFloat()
        val stability = (100f - avgCentsOff * 1.4f).roundToInt().coerceIn(15, 99)
        return PitchAnalysisSummary(
            dominantNote = noteName,
            dominantHz = medianHz.roundToInt(),
            stabilityPercent = stability
        )
    }

    private fun removeDcAndHighPass(buffer: FloatArray, sampleRate: Int, cutoffHz: Double) {
        BiquadFilter.highPass(sampleRate, cutoffHz, 0.707).processInPlace(buffer)
    }

    private fun applySmoothNoiseGate(buffer: FloatArray, sampleRate: Int, amount: Float) {
        // Threshold from -54 dB (gentle) to -28 dB (aggressive)
        val thresholdDb = -54f + amount * 26f
        val threshold = 10f.pow(thresholdDb / 20f)
        val attackCoeff = exp(-1.0 / (0.004 * sampleRate)).toFloat()
        val releaseCoeff = exp(-1.0 / (0.090 * sampleRate)).toFloat()
        val gainSmoothCoeff = exp(-1.0 / (0.015 * sampleRate)).toFloat()
        val floorGain = 1f - amount * 0.92f

        var env = 0f
        var currentGain = 1f
        for (i in buffer.indices) {
            val absX = abs(buffer[i])
            env = if (absX > env) {
                attackCoeff * env + (1f - attackCoeff) * absX
            } else {
                releaseCoeff * env + (1f - releaseCoeff) * absX
            }
            val targetGain = if (env >= threshold) {
                1f
            } else {
                val ratio = (env / max(threshold, 1e-6f)).coerceIn(0f, 1f)
                floorGain + (1f - floorGain) * (ratio * ratio)
            }
            currentGain = gainSmoothCoeff * currentGain + (1f - gainSmoothCoeff) * targetGain
            buffer[i] *= currentGain
        }
    }

    private fun applySoftCompressor(buffer: FloatArray, sampleRate: Int, amount: Float) {
        val thresholdDb = -10f - amount * 16f // -10 dB down to -26 dB
        val ratio = 1.5f + amount * 4.5f      // 1.5:1 up to 6:1
        val attackCoeff = exp(-1.0 / (0.008 * sampleRate)).toFloat()
        val releaseCoeff = exp(-1.0 / (0.140 * sampleRate)).toFloat()
        val makeupGain = 10f.pow((amount * 4.2f) / 20f)

        var env = 0f
        for (i in buffer.indices) {
            val x = buffer[i]
            val absX = abs(x)
            env = if (absX > env) {
                attackCoeff * env + (1f - attackCoeff) * absX
            } else {
                releaseCoeff * env + (1f - releaseCoeff) * absX
            }
            val envDb = 20f * ln(max(env, 1e-6f)) / ln(10f)
            val gainReductionDb = if (envDb > thresholdDb) {
                val over = envDb - thresholdDb
                over * (1f - 1f / ratio)
            } else {
                0f
            }
            val compGain = 10f.pow(-gainReductionDb / 20f) * makeupGain
            buffer[i] = x * compGain
        }
    }

    private fun applyVocalChorus(buffer: FloatArray, sampleRate: Int, mix: Float) {
        val dryMix = 1f - mix * 0.25f
        val wetMix = mix * 0.55f
        val maxDelaySamples = (0.045 * sampleRate).toInt()
        val delayLine = FloatArray(maxDelaySamples)
        var writeIdx = 0

        val baseDelay1 = 0.013f * sampleRate
        val depth1 = 0.0032f * sampleRate
        val lfoInc1 = (2.0 * PI * 0.65 / sampleRate)

        val baseDelay2 = 0.022f * sampleRate
        val depth2 = 0.0041f * sampleRate
        val lfoInc2 = (2.0 * PI * 0.92 / sampleRate)

        var phase1 = 0.0
        var phase2 = PI / 2.0

        for (i in buffer.indices) {
            val input = buffer[i]
            delayLine[writeIdx] = input

            val d1 = baseDelay1 + depth1 * sin(phase1).toFloat()
            val d2 = baseDelay2 + depth2 * sin(phase2).toFloat()
            val wet = 0.5f * (readLinear(delayLine, writeIdx, d1) + readLinear(delayLine, writeIdx, d2))

            buffer[i] = input * dryMix + wet * wetMix

            writeIdx++
            if (writeIdx >= maxDelaySamples) writeIdx = 0
            phase1 += lfoInc1
            phase2 += lfoInc2
        }
    }

    private fun readLinear(delayLine: FloatArray, writeIdx: Int, delaySamples: Float): Float {
        val size = delayLine.size
        var readPos = writeIdx - delaySamples
        while (readPos < 0f) readPos += size
        val i0 = readPos.toInt() % size
        val i1 = (i0 + 1) % size
        val frac = readPos - readPos.toInt()
        return delayLine[i0] * (1f - frac) + delayLine[i1] * frac
    }

    private fun applySchroederReverb(
        buffer: FloatArray,
        sampleRate: Int,
        mix: Float,
        roomSize: Float
    ) {
        val scale = (sampleRate / 44100.0) * (0.65 + roomSize * 0.70)
        val combLengths = intArrayOf(
            (1557 * scale).toInt().coerceAtLeast(128),
            (1617 * scale).toInt().coerceAtLeast(128),
            (1491 * scale).toInt().coerceAtLeast(128),
            (1422 * scale).toInt().coerceAtLeast(128)
        )
        val allPassLengths = intArrayOf(
            (225 * scale).toInt().coerceAtLeast(32),
            (556 * scale).toInt().coerceAtLeast(32)
        )

        val feedback = (0.72f + roomSize * 0.16f).coerceIn(0.65f, 0.89f)
        val damp = 0.32f

        val combs = Array(combLengths.size) { idx ->
            CombFilter(combLengths[idx], feedback, damp)
        }
        val allPasses = Array(allPassLengths.size) { idx ->
            AllPassFilter(allPassLengths[idx], 0.5f)
        }

        val wetGain = mix * 0.48f
        val dryGain = 1f - mix * 0.22f

        for (i in buffer.indices) {
            val input = buffer[i]
            var combSum = 0f
            for (c in combs) {
                combSum += c.process(input)
            }
            var wet = combSum * 0.25f
            for (ap in allPasses) {
                wet = ap.process(wet)
            }
            buffer[i] = input * dryGain + wet * wetGain
        }
    }

    private data class PitchFrame(val frequencyHz: Float, val clarity: Float)
    private data class PitchMark(val pos: Int, val period: Int, val voiced: Boolean, val ratio: Float)

    private fun applyPsolaAutoTune(
        input: FloatArray,
        sampleRate: Int,
        correctionAmount: Float,
        retuneSpeed: Float,
        transposeSemitones: Int,
        scale: MusicalScale,
        rootNote: RootNote
    ): FloatArray {
        val n = input.size
        val windowSize = 2048
        val analysisHop = 256
        val transposeRatio = 2.0.pow(transposeSemitones / 12.0).toFloat()

        val frameCount = max(1, (n - windowSize) / analysisHop + 1)
        val framePeriods = IntArray(frameCount) { 220 }
        val frameVoiced = BooleanArray(frameCount) { false }
        val frameRatios = FloatArray(frameCount) { transposeRatio }

        var smoothedRatio = transposeRatio
        val smoothingAlpha = (0.12f + retuneSpeed * 0.78f).coerceIn(0.10f, 0.92f)

        for (f in 0 until frameCount) {
            val start = (f * analysisHop).coerceIn(0, max(0, n - windowSize))
            val result = detectPitchFrame(input, start, min(windowSize, n - start), sampleRate)
            if (result.clarity >= 0.47f && result.frequencyHz in 75f..880f) {
                val period = (sampleRate / result.frequencyHz).roundToInt().coerceIn(48, 580)
                framePeriods[f] = period
                frameVoiced[f] = true

                val detectedMidi = hzToMidi(result.frequencyHz)
                val targetMidi = quantizeMidiToScale(detectedMidi, scale, rootNote)
                val quantizedRatio = 2.0.pow((targetMidi - detectedMidi) / 12.0).toDouble().toFloat()
                val blendedAutoTuneRatio = 1f + (quantizedRatio - 1f) * correctionAmount
                val rawTargetRatio = (blendedAutoTuneRatio * transposeRatio).coerceIn(0.65f, 1.55f)

                smoothedRatio = smoothedRatio + (rawTargetRatio - smoothedRatio) * smoothingAlpha
                frameRatios[f] = smoothedRatio
            } else {
                frameVoiced[f] = false
                smoothedRatio = smoothedRatio + (transposeRatio - smoothedRatio) * 0.25f
                frameRatios[f] = transposeRatio
            }
        }

        // Build pitch-synchronous analysis marks
        val marks = ArrayList<PitchMark>(n / 180 + 16)
        var cursor = 0
        while (cursor < n) {
            val fIdx = (cursor / analysisHop).coerceIn(0, frameCount - 1)
            if (frameVoiced[fIdx]) {
                val p = framePeriods[fIdx]
                val searchStart = (cursor - p / 3).coerceIn(0, n - 1)
                val searchEnd = (cursor + p / 3).coerceIn(searchStart + 1, n)
                var bestIdx = cursor.coerceIn(0, n - 1)
                var bestVal = Float.NEGATIVE_INFINITY
                for (k in searchStart until searchEnd) {
                    if (input[k] > bestVal) {
                        bestVal = input[k]
                        bestIdx = k
                    }
                }
                marks.add(PitchMark(bestIdx, p, true, frameRatios[fIdx]))
                cursor = max(cursor + 32, bestIdx + p)
            } else {
                val step = 256
                marks.add(PitchMark(cursor, step, false, transposeRatio))
                cursor += step
            }
        }

        if (marks.isEmpty()) return input

        // Synthesis overlap-add loop
        val output = FloatArray(n)
        val weight = FloatArray(n)
        var synPos = 0.0
        var markCursor = 0

        while (synPos < n) {
            val synCenter = synPos.roundToInt().coerceIn(0, n - 1)
            while (markCursor + 1 < marks.size &&
                abs(marks[markCursor + 1].pos - synCenter) <= abs(marks[markCursor].pos - synCenter)
            ) {
                markCursor++
            }
            val mark = marks[markCursor]

            if (mark.voiced) {
                val radius = mark.period.coerceIn(48, 580)
                val outStep = (radius / mark.ratio.toDouble()).coerceIn(36.0, 900.0)
                overlapAddGrain(input, output, weight, mark.pos, synCenter, radius)
                synPos += outStep
            } else {
                val radius = 256
                overlapAddGrain(input, output, weight, synCenter, synCenter, radius)
                synPos += radius.toDouble()
            }
        }

        for (i in 0 until n) {
            val w = weight[i]
            output[i] = if (w > 1e-4f) output[i] / w else input[i]
        }
        return output
    }

    private fun overlapAddGrain(
        input: FloatArray,
        output: FloatArray,
        weight: FloatArray,
        inCenter: Int,
        outCenter: Int,
        radius: Int
    ) {
        val n = input.size
        val twoR = 2.0 * radius
        for (offset in -radius..radius) {
            val inIdx = inCenter + offset
            val outIdx = outCenter + offset
            if (inIdx in 0 until n && outIdx in 0 until n) {
                val win = (0.5 * (1.0 + cos(PI * offset / radius))).toFloat()
                // Slight safety floor inside window so weight doesn't hit 0 at edges
                val w = max(win, 0.001f)
                output[outIdx] += input[inIdx] * w
                weight[outIdx] += w
            }
        }
    }

    private fun detectPitchFrame(
        samples: FloatArray,
        start: Int,
        len: Int,
        sampleRate: Int
    ): PitchFrame {
        if (len < 600) return PitchFrame(0f, 0f)

        // Energy check to skip silence
        var energy = 0f
        for (i in 0 until len) {
            val s = samples[start + i]
            energy += s * s
        }
        val rms = sqrt(energy / len)
        if (rms < 0.008f) return PitchFrame(0f, 0f)

        val minLag = (sampleRate / 880).coerceAtLeast(32)
        val maxLag = min(len / 2 - 2, sampleRate / 75)
        if (maxLag <= minLag + 4) return PitchFrame(0f, 0f)

        // Normalized Square Difference Function (McLeod Pitch Method / NSDF)
        val nsdf = FloatArray(maxLag + 1)
        val nLen = len - maxLag
        for (lag in minLag..maxLag) {
            var acf = 0f
            var m = 0f
            for (i in 0 until nLen step 2) {
                val a = samples[start + i]
                val b = samples[start + i + lag]
                acf += a * b
                m += a * a + b * b
            }
            nsdf[lag] = if (m > 1e-8f) (2f * acf / m) else 0f
        }

        // Find first major positive peak above 80% of global max peak (avoids octave errors)
        var globalMax = 0f
        for (lag in minLag..maxLag) {
            if (nsdf[lag] > globalMax) globalMax = nsdf[lag]
        }
        if (globalMax < 0.42f) return PitchFrame(0f, globalMax)

        val threshold = globalMax * 0.85f
        var bestLag = -1
        var inPeak = false
        var localMax = -1f
        var localIdx = -1

        for (lag in (minLag + 1) until maxLag) {
            val v = nsdf[lag]
            if (v > 0f) {
                if (!inPeak && v >= nsdf[lag - 1]) {
                    inPeak = true
                    localMax = v
                    localIdx = lag
                } else if (inPeak) {
                    if (v > localMax) {
                        localMax = v
                        localIdx = lag
                    }
                    if (v < nsdf[lag - 1] && localMax >= threshold) {
                        bestLag = localIdx
                        break
                    }
                }
            } else if (inPeak) {
                if (localMax >= threshold) {
                    bestLag = localIdx
                    break
                }
                inPeak = false
            }
        }

        if (bestLag <= minLag || bestLag >= maxLag) {
            // Fallback to absolute maximum
            var maxIdx = minLag
            for (lag in minLag..maxLag) {
                if (nsdf[lag] > nsdf[maxIdx]) maxIdx = lag
            }
            bestLag = maxIdx
        }

        // Parabolic interpolation for sub-sample precision
        val y1 = nsdf[(bestLag - 1).coerceAtLeast(minLag)]
        val y2 = nsdf[bestLag]
        val y3 = nsdf[(bestLag + 1).coerceAtMost(maxLag)]
        val denom = 2f * (y1 - 2f * y2 + y3)
        val delta = if (abs(denom) > 1e-6f) ((y1 - y3) / denom).coerceIn(-0.5f, 0.5f) else 0f
        val refinedLag = bestLag + delta
        val freq = if (refinedLag > 1f) sampleRate / refinedLag else 0f

        return PitchFrame(freq, globalMax)
    }

    private fun hzToMidi(hz: Float): Float {
        return (69.0 + 12.0 * (ln(hz.toDouble() / 440.0) / ln(2.0))).toFloat()
    }

    private fun quantizeMidiToScale(
        midi: Float,
        scale: MusicalScale,
        rootNote: RootNote
    ): Float {
        val intervals = scale.intervals
        val baseRounded = midi.roundToInt()
        var bestMidi = baseRounded.toFloat()
        var minDist = Float.MAX_VALUE

        for (candidate in (baseRounded - 6)..(baseRounded + 6)) {
            val degree = ((candidate - rootNote.semitoneOffset) % 12 + 12) % 12
            if (degree in intervals) {
                val dist = abs(candidate - midi)
                if (dist < minDist) {
                    minDist = dist
                    bestMidi = candidate.toFloat()
                }
            }
        }
        return bestMidi
    }

    private class CombFilter(size: Int, private val feedback: Float, private val damp: Float) {
        private val buffer = FloatArray(size)
        private var idx = 0
        private var filterStore = 0f

        fun process(input: Float): Float {
            val output = buffer[idx]
            filterStore = output * (1f - damp) + filterStore * damp
            buffer[idx] = input + filterStore * feedback
            idx++
            if (idx >= buffer.size) idx = 0
            return output
        }
    }

    private class AllPassFilter(size: Int, private val feedback: Float) {
        private val buffer = FloatArray(size)
        private var idx = 0

        fun process(input: Float): Float {
            val bufOut = buffer[idx]
            val output = -input + bufOut
            buffer[idx] = input + bufOut * feedback
            idx++
            if (idx >= buffer.size) idx = 0
            return output
        }
    }

    private class BiquadFilter(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double
    ) {
        private var x1 = 0.0
        private var x2 = 0.0
        private var y1 = 0.0
        private var y2 = 0.0

        fun processInPlace(samples: FloatArray) {
            for (i in samples.indices) {
                val x0 = samples[i].toDouble()
                val y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
                x2 = x1
                x1 = x0
                y2 = y1
                y1 = y0
                samples[i] = y0.toFloat()
            }
        }

        companion object {
            fun highPass(sampleRate: Int, freq: Double, q: Double): BiquadFilter {
                val w0 = 2.0 * PI * freq / sampleRate
                val alpha = sin(w0) / (2.0 * q)
                val cosW0 = cos(w0)
                val a0 = 1.0 + alpha
                val b0 = ((1.0 + cosW0) / 2.0) / a0
                val b1 = (-(1.0 + cosW0)) / a0
                val b2 = ((1.0 + cosW0) / 2.0) / a0
                val a1 = (-2.0 * cosW0) / a0
                val a2 = (1.0 - alpha) / a0
                return BiquadFilter(b0, b1, b2, a1, a2)
            }

            fun peaking(sampleRate: Int, freq: Double, q: Double, gainDb: Double): BiquadFilter {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * freq / sampleRate
                val alpha = sin(w0) / (2.0 * q)
                val cosW0 = cos(w0)
                val a0 = 1.0 + alpha / a
                val b0 = (1.0 + alpha * a) / a0
                val b1 = (-2.0 * cosW0) / a0
                val b2 = (1.0 - alpha * a) / a0
                val a1 = (-2.0 * cosW0) / a0
                val a2 = (1.0 - alpha / a) / a0
                return BiquadFilter(b0, b1, b2, a1, a2)
            }

            fun lowShelf(sampleRate: Int, freq: Double, slope: Double, gainDb: Double): BiquadFilter {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * freq / sampleRate
                val cosW0 = cos(w0)
                val sinW0 = sin(w0)
                val alpha = (sinW0 / 2.0) * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
                val b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
                val b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
                val b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
                val a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
                val a2 = ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
                return BiquadFilter(b0, b1, b2, a1, a2)
            }

            fun highShelf(sampleRate: Int, freq: Double, slope: Double, gainDb: Double): BiquadFilter {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * freq / sampleRate
                val cosW0 = cos(w0)
                val sinW0 = sin(w0)
                val alpha = (sinW0 / 2.0) * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
                val b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
                val b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
                val b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
                val a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
                val a2 = ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
                return BiquadFilter(b0, b1, b2, a1, a2)
            }
        }
    }
}
