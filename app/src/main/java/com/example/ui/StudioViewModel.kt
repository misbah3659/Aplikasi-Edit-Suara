package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.dsp.MerduDspEngine
import com.example.audio.io.AudioCodecHelper
import com.example.audio.io.AudioPlaybackEngine
import com.example.audio.io.AudioRecorderEngine
import com.example.audio.model.AudioProjectMeta
import com.example.audio.model.AudioSourceType
import com.example.audio.model.BuiltInMerduPresets
import com.example.audio.model.EffectModuleTab
import com.example.audio.model.MerduEffectSettings
import com.example.audio.model.MerduPreset
import com.example.audio.model.PitchAnalysisSummary
import com.example.data.StudioRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class StudioDestination {
    STUDIO,
    LIBRARY
}

data class StudioUiState(
    val currentTab: StudioDestination = StudioDestination.STUDIO,
    val activeModuleTab: EffectModuleTab = EffectModuleTab.PRESET,
    val hasAudioLoaded: Boolean = false,
    val projectId: String? = null,
    val projectTitle: String = "Proyek Baru",
    val sourceType: AudioSourceType = AudioSourceType.RECORDING,
    val isMerduEnabled: Boolean = true,
    val isProcessingDsp: Boolean = false,
    val isImportingAudio: Boolean = false,
    val isExporting: Boolean = false,
    val isRecordingSheetOpen: Boolean = false,
    val isExportSheetOpen: Boolean = false,
    val isSavePresetDialogOpen: Boolean = false,
    val settings: MerduEffectSettings = BuiltInMerduPresets.all.first().settings,
    val activePresetId: String? = BuiltInMerduPresets.all.first().id,
    val builtInPresets: List<MerduPreset> = BuiltInMerduPresets.all,
    val customPresets: List<MerduPreset> = emptyList(),
    val savedProjects: List<AudioProjectMeta> = emptyList(),
    val originalWaveformBars: FloatArray = FloatArray(96) { 0.06f },
    val processedWaveformBars: FloatArray = FloatArray(96) { 0.06f },
    val pitchSummary: PitchAnalysisSummary = PitchAnalysisSummary("--", 0, 0),
    val totalRawDurationMs: Long = 0L
)

sealed class StudioEvent {
    data class ShowMessage(val message: String) : StudioEvent()
    data class ShareAudioUri(val uri: Uri, val title: String) : StudioEvent()
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StudioRepository(application)
    val recorderEngine = AudioRecorderEngine()
    val playbackEngine = AudioPlaybackEngine()

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<StudioEvent>()
    val events: SharedFlow<StudioEvent> = _events.asSharedFlow()

    private var originalSamples: FloatArray = FloatArray(0)
    private var processedSamples: FloatArray = FloatArray(0)
    private var dspJob: Job? = null

    init {
        viewModelScope.launch {
            val projects = repository.loadProjects()
            _uiState.update { it.copy(savedProjects = projects) }
        }
        viewModelScope.launch {
            repository.customPresetsFlow.collect { custom ->
                _uiState.update { it.copy(customPresets = custom) }
            }
        }
    }

    fun selectDestination(destination: StudioDestination) {
        _uiState.update { it.copy(currentTab = destination) }
    }

    fun selectEffectModule(tab: EffectModuleTab) {
        _uiState.update { it.copy(activeModuleTab = tab) }
    }

    fun openRecordingSheet() {
        playbackEngine.pause()
        _uiState.update { it.copy(isRecordingSheetOpen = true) }
    }

    fun closeRecordingSheet() {
        recorderEngine.cancelRecording()
        _uiState.update { it.copy(isRecordingSheetOpen = false) }
    }

    fun startMicRecording() {
        recorderEngine.startRecording(viewModelScope) { err ->
            viewModelScope.launch {
                _events.emit(StudioEvent.ShowMessage(err))
                _uiState.update { it.copy(isRecordingSheetOpen = false) }
            }
        }
    }

    fun finishMicRecording() {
        viewModelScope.launch {
            val recorded = recorderEngine.stopRecording()
            _uiState.update { it.copy(isRecordingSheetOpen = false) }
            if (recorded.size < 4410) {
                _events.emit(StudioEvent.ShowMessage("Rekaman terlalu singkat. Coba rekam minimal 1 detik."))
                return@launch
            }
            val stamp = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            loadNewAudioBuffer(
                samples = recorded,
                title = "Rekaman Vokal $stamp",
                sourceType = AudioSourceType.RECORDING,
                existingProjectId = null,
                keepCurrentSettings = false
            )
        }
    }

    fun importAudioFromUri(uri: Uri) {
        viewModelScope.launch {
            playbackEngine.pause()
            _uiState.update { it.copy(isImportingAudio = true) }
            try {
                val decoded = AudioCodecHelper.decodeUriToMonoPcm(getApplication(), uri)
                loadNewAudioBuffer(
                    samples = decoded.samples,
                    title = decoded.displayTitle,
                    sourceType = AudioSourceType.IMPORTED,
                    existingProjectId = null,
                    keepCurrentSettings = false
                )
            } catch (t: Throwable) {
                _events.emit(
                    StudioEvent.ShowMessage(
                        "Gagal mengimpor audio: ${t.localizedMessage ?: "Format tidak didukung"}"
                    )
                )
            } finally {
                _uiState.update { it.copy(isImportingAudio = false) }
            }
        }
    }

    private fun loadNewAudioBuffer(
        samples: FloatArray,
        title: String,
        sourceType: AudioSourceType,
        existingProjectId: String?,
        keepCurrentSettings: Boolean
    ) {
        playbackEngine.stopAndReset()
        originalSamples = samples
        val rawBars = MerduDspEngine.extractWaveformBars(samples, 96)
        val rawDurationMs = (samples.size * 1000L) / MerduDspEngine.TARGET_SAMPLE_RATE
        val defaultPreset = BuiltInMerduPresets.all.first()
        val settingsToUse = if (keepCurrentSettings) {
            _uiState.value.settings
        } else {
            defaultPreset.settings
        }
        val presetIdToUse = if (keepCurrentSettings) _uiState.value.activePresetId else defaultPreset.id

        _uiState.update {
            it.copy(
                currentTab = StudioDestination.STUDIO,
                hasAudioLoaded = true,
                projectId = existingProjectId ?: UUID.randomUUID().toString(),
                projectTitle = title,
                sourceType = sourceType,
                isMerduEnabled = true,
                originalWaveformBars = rawBars,
                totalRawDurationMs = rawDurationMs,
                settings = settingsToUse,
                activePresetId = presetIdToUse
            )
        }
        playbackEngine.setMerduMode(true)
        triggerDspProcessing(settingsToUse, debounceMs = 0L, runPitchAnalysis = true)
    }

    fun toggleMerduMode(enabled: Boolean) {
        _uiState.update { it.copy(isMerduEnabled = enabled) }
        playbackEngine.setMerduMode(enabled)
    }

    fun applyPreset(preset: MerduPreset) {
        val current = _uiState.value.settings
        val updated = preset.settings.copy(
            trimStartRatio = current.trimStartRatio,
            trimEndRatio = current.trimEndRatio
        )
        _uiState.update {
            it.copy(
                settings = updated,
                activePresetId = preset.id,
                isMerduEnabled = true
            )
        }
        playbackEngine.setMerduMode(true)
        triggerDspProcessing(updated, debounceMs = 40L, runPitchAnalysis = false)
    }

    fun updateSettings(transform: (MerduEffectSettings) -> MerduEffectSettings) {
        val updated = transform(_uiState.value.settings)
        _uiState.update {
            it.copy(
                settings = updated,
                activePresetId = null,
                isMerduEnabled = true
            )
        }
        playbackEngine.setMerduMode(true)
        triggerDspProcessing(updated, debounceMs = 140L, runPitchAnalysis = false)
    }

    fun updateTrimRange(startRatio: Float, endRatio: Float) {
        val safeStart = startRatio.coerceIn(0f, 0.94f)
        val safeEnd = endRatio.coerceIn(safeStart + 0.05f, 1f)
        val updated = _uiState.value.settings.copy(
            trimStartRatio = safeStart,
            trimEndRatio = safeEnd
        )
        _uiState.update { it.copy(settings = updated) }
        triggerDspProcessing(updated, debounceMs = 180L, runPitchAnalysis = false)
    }

    fun resetSettingsToDefault() {
        val defaultPreset = BuiltInMerduPresets.all.first()
        val updated = defaultPreset.settings
        _uiState.update {
            it.copy(
                settings = updated,
                activePresetId = defaultPreset.id,
                isMerduEnabled = true
            )
        }
        playbackEngine.setMerduMode(true)
        triggerDspProcessing(updated, debounceMs = 0L, runPitchAnalysis = false)
    }

    private fun triggerDspProcessing(
        settings: MerduEffectSettings,
        debounceMs: Long,
        runPitchAnalysis: Boolean
    ) {
        if (originalSamples.isEmpty()) return
        dspJob?.cancel()
        dspJob = viewModelScope.launch {
            if (debounceMs > 0L) delay(debounceMs)
            _uiState.update { it.copy(isProcessingDsp = true) }

            val snapshotOrig = originalSamples
            val result = withContext(Dispatchers.Default) {
                val proc = MerduDspEngine.processAudio(
                    input = snapshotOrig,
                    sampleRate = MerduDspEngine.TARGET_SAMPLE_RATE,
                    settings = settings
                )
                val procBars = MerduDspEngine.extractWaveformBars(proc, 96)
                val pitch = if (runPitchAnalysis) {
                    MerduDspEngine.analyzePitchSummary(snapshotOrig, MerduDspEngine.TARGET_SAMPLE_RATE)
                } else null
                Triple(proc, procBars, pitch)
            }

            processedSamples = result.first
            playbackEngine.updateAudioBuffers(
                originalFull = snapshotOrig,
                processedTrimmed = processedSamples,
                trimStartRatio = settings.trimStartRatio,
                sampleRate = MerduDspEngine.TARGET_SAMPLE_RATE
            )
            _uiState.update { state ->
                state.copy(
                    isProcessingDsp = false,
                    processedWaveformBars = result.second,
                    pitchSummary = result.third ?: state.pitchSummary
                )
            }
        }
    }

    fun togglePlayPause() {
        playbackEngine.togglePlayPause(viewModelScope)
    }

    fun seekTo(fraction: Float) {
        playbackEngine.seekToProgress(fraction)
    }

    fun stopPlayback() {
        playbackEngine.stopAndReset()
    }

    fun updateProjectTitle(newTitle: String) {
        _uiState.update { it.copy(projectTitle = newTitle) }
    }

    fun saveCurrentProjectToLibrary() {
        val state = _uiState.value
        if (!state.hasAudioLoaded || originalSamples.isEmpty()) return
        val id = state.projectId ?: UUID.randomUUID().toString()
        val cleanTitle = state.projectTitle.trim().ifEmpty { "Rekaman Merdu" }
        val meta = AudioProjectMeta(
            id = id,
            title = cleanTitle,
            createdAtMillis = System.currentTimeMillis(),
            durationMs = state.totalRawDurationMs,
            sampleRate = MerduDspEngine.TARGET_SAMPLE_RATE,
            detectedNote = state.pitchSummary.dominantNote,
            detectedHz = state.pitchSummary.dominantHz,
            presetId = state.activePresetId,
            sourceType = state.sourceType,
            settings = state.settings
        )
        viewModelScope.launch {
            val updatedList = repository.saveProject(meta, originalSamples)
            _uiState.update {
                it.copy(
                    projectId = id,
                    projectTitle = cleanTitle,
                    savedProjects = updatedList
                )
            }
            _events.emit(StudioEvent.ShowMessage("Proyek \"$cleanTitle\" disimpan ke Koleksi."))
        }
    }

    fun openProjectFromLibrary(meta: AudioProjectMeta) {
        viewModelScope.launch {
            playbackEngine.stopAndReset()
            val samples = repository.loadProjectSamples(meta.id)
            if (samples.isEmpty()) {
                _events.emit(StudioEvent.ShowMessage("Berkas audio proyek tidak ditemukan."))
                return@launch
            }
            _uiState.update {
                it.copy(
                    settings = meta.settings,
                    activePresetId = meta.presetId
                )
            }
            loadNewAudioBuffer(
                samples = samples,
                title = meta.title,
                sourceType = meta.sourceType,
                existingProjectId = meta.id,
                keepCurrentSettings = true
            )
        }
    }

    fun deleteProjectFromLibrary(projectId: String) {
        viewModelScope.launch {
            val updated = repository.deleteProject(projectId)
            _uiState.update { it.copy(savedProjects = updated) }
            _events.emit(StudioEvent.ShowMessage("Proyek dihapus dari Koleksi."))
        }
    }

    fun openSavePresetDialog(open: Boolean) {
        _uiState.update { it.copy(isSavePresetDialogOpen = open) }
    }

    fun saveCustomPreset(name: String) {
        val cleanName = name.trim().ifEmpty { "Preset Saya" }
        val state = _uiState.value
        val preset = MerduPreset(
            id = "custom_${UUID.randomUUID()}",
            name = cleanName,
            subtitle = "Nada ${state.settings.musicalScale.displayName} • Reverb ${(state.settings.reverbMix * 100).toInt()}%",
            settings = state.settings.withClearedTrim(),
            isBuiltIn = false
        )
        viewModelScope.launch {
            repository.saveCustomPreset(preset)
            _uiState.update {
                it.copy(
                    activePresetId = preset.id,
                    isSavePresetDialogOpen = false
                )
            }
            _events.emit(StudioEvent.ShowMessage("Preset \"$cleanName\" berhasil disimpan."))
        }
    }

    fun deleteCustomPreset(presetId: String) {
        viewModelScope.launch {
            repository.deleteCustomPreset(presetId)
            _events.emit(StudioEvent.ShowMessage("Preset kustom dihapus."))
        }
    }

    fun openExportSheet(open: Boolean) {
        _uiState.update { it.copy(isExportSheetOpen = open) }
    }

    fun exportToMusicFolder(exportTitle: String) {
        val samplesToExport = if (_uiState.value.isMerduEnabled) processedSamples else {
            val start = (_uiState.value.settings.trimStartRatio * originalSamples.size).toInt()
                .coerceIn(0, maxOf(0, originalSamples.size - 1))
            val end = (_uiState.value.settings.trimEndRatio * originalSamples.size).toInt()
                .coerceIn(start + 1, maxOf(start + 1, originalSamples.size))
            if (originalSamples.isEmpty()) FloatArray(0) else originalSamples.copyOfRange(start, end)
        }
        if (samplesToExport.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val result = AudioCodecHelper.exportToMediaStoreMusic(
                context = getApplication(),
                samples = samplesToExport,
                sampleRate = MerduDspEngine.TARGET_SAMPLE_RATE,
                title = exportTitle
            )
            _uiState.update { it.copy(isExporting = false, isExportSheetOpen = false) }
            result.onSuccess { path ->
                _events.emit(StudioEvent.ShowMessage("Audio WAV tersimpan di $path"))
            }.onFailure { err ->
                _events.emit(StudioEvent.ShowMessage("Gagal mengekspor: ${err.localizedMessage ?: "Error"}"))
            }
        }
    }

    fun shareExportedAudio(exportTitle: String) {
        val samplesToExport = if (_uiState.value.isMerduEnabled) processedSamples else originalSamples
        if (samplesToExport.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            val result = AudioCodecHelper.prepareShareableWavUri(
                context = getApplication(),
                samples = samplesToExport,
                sampleRate = MerduDspEngine.TARGET_SAMPLE_RATE,
                title = exportTitle
            )
            _uiState.update { it.copy(isExporting = false, isExportSheetOpen = false) }
            result.onSuccess { uri ->
                _events.emit(StudioEvent.ShareAudioUri(uri, exportTitle))
            }.onFailure { err ->
                _events.emit(StudioEvent.ShowMessage("Gagal menyiapkan berkas: ${err.localizedMessage ?: "Error"}"))
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        playbackEngine.stopAndReset()
        recorderEngine.cancelRecording()
    }
}
