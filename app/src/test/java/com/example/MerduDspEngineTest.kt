package com.example

import com.example.audio.dsp.MerduDspEngine
import com.example.audio.model.BuiltInMerduPresets
import com.example.audio.model.MerduEffectSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class MerduDspEngineTest {

    private fun generateSineWave(freqHz: Float, durationSec: Float, sampleRate: Int = 44100): FloatArray {
        val count = (durationSec * sampleRate).toInt()
        return FloatArray(count) { i ->
            (0.45 * sin(2.0 * PI * freqHz * i / sampleRate)).toFloat()
        }
    }

    @Test
    fun `detects 440Hz A4 pitch accurately`() {
        val samples = generateSineWave(440f, 0.5f)
        val summary = MerduDspEngine.analyzePitchSummary(samples, 44100)
        assertEquals("A4", summary.dominantNote)
        assertTrue("Expected ~440 Hz but got ${summary.dominantHz}", summary.dominantHz in 436..444)
    }

    @Test
    fun `dsp pipeline processes vocal tone without NaN or clipping`() {
        val samples = generateSineWave(335f, 0.6f)
        val settings = BuiltInMerduPresets.all.first { it.id == "pop_studio" }.settings
        val processed = MerduDspEngine.processAudio(samples, 44100, settings)

        assertTrue(processed.isNotEmpty())
        assertTrue(abs(processed.size - samples.size) <= 256)
        for (s in processed) {
            assertFalse("Sample must not be NaN", s.isNaN())
            assertTrue("Sample must not clip past 1.0: $s", abs(s) <= 1.0f)
        }
    }

    @Test
    fun `trim range reduces output buffer length proportionally`() {
        val samples = generateSineWave(261.63f, 1.0f)
        val settings = MerduEffectSettings(
            pitchCorrectionAmount = 0f,
            reverbMix = 0f,
            chorusMix = 0f,
            trimStartRatio = 0.25f,
            trimEndRatio = 0.75f
        )
        val processed = MerduDspEngine.processAudio(samples, 44100, settings)
        assertTrue(processed.size in 21900..22200)
    }

    @Test
    fun `waveform extraction returns normalized bars`() {
        val samples = generateSineWave(220f, 0.4f)
        val bars = MerduDspEngine.extractWaveformBars(samples, 64)
        assertEquals(64, bars.size)
        assertTrue(bars.all { it in 0.04f..1.0f })
    }
}
