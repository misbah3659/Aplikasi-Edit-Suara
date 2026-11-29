package com.example.audio.model

import kotlin.math.roundToInt

enum class MusicalScale(
    val displayName: String,
    val intervals: IntArray
) {
    CHROMATIC("Kromatik", intArrayOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11)),
    MAJOR("Mayor", intArrayOf(0, 2, 4, 5, 7, 9, 11)),
    MINOR("Minor", intArrayOf(0, 2, 3, 5, 7, 8, 10)),
    PENTATONIC_MAJOR("Pentatonik", intArrayOf(0, 2, 4, 7, 9)),
    POP_BALLAD("Pop Ballad", intArrayOf(0, 2, 4, 5, 7, 9, 10, 11)),
    MELAYU_HARMONIC("Melayu", intArrayOf(0, 1, 4, 5, 7, 8, 11))
}

enum class RootNote(val label: String, val semitoneOffset: Int) {
    C("C", 0),
    C_SHARP("C#", 1),
    D("D", 2),
    D_SHARP("D#", 3),
    E("E", 4),
    F("F", 5),
    F_SHARP("F#", 6),
    G("G", 7),
    G_SHARP("G#", 8),
    A("A", 9),
    A_SHARP("A#", 10),
    B("B", 11)
}

enum class EffectModuleTab(val label: String) {
    PRESET("Preset"),
    NADA("Nada"),
    EQ("EQ"),
    GEMA("Gema"),
    DINAMIKA("Dinamika")
}

data class MerduEffectSettings(
    val pitchCorrectionAmount: Float = 0.55f,
    val retuneSpeed: Float = 0.50f,
    val transposeSemitones: Int = 0,
    val musicalScale: MusicalScale = MusicalScale.MAJOR,
    val rootNote: RootNote = RootNote.C,
    val warmthDb: Float = 2.5f,
    val presenceDb: Float = 3.0f,
    val brillianceDb: Float = 2.0f,
    val reverbMix: Float = 0.28f,
    val reverbSize: Float = 0.55f,
    val chorusMix: Float = 0.18f,
    val compressionAmount: Float = 0.55f,
    val noiseGateAmount: Float = 0.25f,
    val outputGainDb: Float = 1.5f,
    val trimStartRatio: Float = 0.0f,
    val trimEndRatio: Float = 1.0f
) {
    fun withClearedTrim(): MerduEffectSettings = copy(trimStartRatio = 0f, trimEndRatio = 1f)
}

data class MerduPreset(
    val id: String,
    val name: String,
    val subtitle: String,
    val settings: MerduEffectSettings,
    val isBuiltIn: Boolean = true
)

object BuiltInMerduPresets {
    val all: List<MerduPreset> = listOf(
        MerduPreset(
            id = "alami_hangat",
            name = "Alami Hangat",
            subtitle = "Vokal lembut, hangat & seimbang",
            settings = MerduEffectSettings(
                pitchCorrectionAmount = 0.35f,
                retuneSpeed = 0.30f,
                warmthDb = 3.0f,
                presenceDb = 2.0f,
                brillianceDb = 1.5f,
                reverbMix = 0.20f,
                reverbSize = 0.45f,
                chorusMix = 0.12f,
                compressionAmount = 0.48f,
                noiseGateAmount = 0.22f,
                outputGainDb = 1.5f
            )
        ),
        MerduPreset(
            id = "pop_studio",
            name = "Pop Studio",
            subtitle = "Koreksi nada presisi & vokal cerah",
            settings = MerduEffectSettings(
                pitchCorrectionAmount = 0.78f,
                retuneSpeed = 0.72f,
                warmthDb = 1.5f,
                presenceDb = 4.2f,
                brillianceDb = 3.5f,
                reverbMix = 0.26f,
                reverbSize = 0.55f,
                chorusMix = 0.22f,
                compressionAmount = 0.68f,
                noiseGateAmount = 0.30f,
                outputGainDb = 2.0f
            )
        ),
        MerduPreset(
            id = "akustik_syahdu",
            name = "Akustik Syahdu",
            subtitle = "Gema balada luas & harmoni lembut",
            settings = MerduEffectSettings(
                pitchCorrectionAmount = 0.52f,
                retuneSpeed = 0.40f,
                musicalScale = MusicalScale.POP_BALLAD,
                warmthDb = 3.8f,
                presenceDb = 2.5f,
                brillianceDb = 2.2f,
                reverbMix = 0.44f,
                reverbSize = 0.76f,
                chorusMix = 0.28f,
                compressionAmount = 0.52f,
                noiseGateAmount = 0.25f,
                outputGainDb = 1.5f
            )
        ),
        MerduPreset(
            id = "konser_megah",
            name = "Konser Megah",
            subtitle = "Panggung arena dengan paduan tebal",
            settings = MerduEffectSettings(
                pitchCorrectionAmount = 0.82f,
                retuneSpeed = 0.68f,
                warmthDb = 2.5f,
                presenceDb = 3.8f,
                brillianceDb = 4.0f,
                reverbMix = 0.55f,
                reverbSize = 0.90f,
                chorusMix = 0.42f,
                compressionAmount = 0.74f,
                noiseGateAmount = 0.28f,
                outputGainDb = 2.5f
            )
        ),
        MerduPreset(
            id = "klasik_melayu",
            name = "Klasik Melayu",
            subtitle = "Menjaga cengkok & cemerlang di telinga",
            settings = MerduEffectSettings(
                pitchCorrectionAmount = 0.42f,
                retuneSpeed = 0.28f,
                musicalScale = MusicalScale.MELAYU_HARMONIC,
                warmthDb = 2.8f,
                presenceDb = 3.4f,
                brillianceDb = 2.5f,
                reverbMix = 0.34f,
                reverbSize = 0.65f,
                chorusMix = 0.16f,
                compressionAmount = 0.55f,
                noiseGateAmount = 0.20f,
                outputGainDb = 1.8f
            )
        ),
        MerduPreset(
            id = "podcast_jernih",
            name = "Podcast Jernih",
            subtitle = "Suara bicara bersih tanpa gema",
            settings = MerduEffectSettings(
                pitchCorrectionAmount = 0.0f,
                retuneSpeed = 0.20f,
                warmthDb = 2.2f,
                presenceDb = 3.6f,
                brillianceDb = 1.8f,
                reverbMix = 0.0f,
                reverbSize = 0.20f,
                chorusMix = 0.0f,
                compressionAmount = 0.65f,
                noiseGateAmount = 0.45f,
                outputGainDb = 2.2f
            )
        )
    )
}

enum class AudioSourceType(val label: String) {
    RECORDING("Rekaman Mic"),
    IMPORTED("File Impor")
}

data class AudioProjectMeta(
    val id: String,
    val title: String,
    val createdAtMillis: Long,
    val durationMs: Long,
    val sampleRate: Int,
    val detectedNote: String,
    val detectedHz: Int,
    val presetId: String?,
    val sourceType: AudioSourceType,
    val settings: MerduEffectSettings
)

data class PitchAnalysisSummary(
    val dominantNote: String,
    val dominantHz: Int,
    val stabilityPercent: Int
)

fun formatDurationMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = totalSec / 60L
    val seconds = totalSec % 60L
    val tenths = ((ms.coerceAtLeast(0L) % 1000L) / 100L)
    return "%02d:%02d.%d".format(minutes, seconds, tenths)
}

fun formatDb(db: Float): String {
    val rounded = (db * 10f).roundToInt() / 10f
    return if (rounded > 0f) "+%.1f dB".format(rounded) else "%.1f dB".format(rounded)
}
