package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.audio.io.AudioCodecHelper
import com.example.audio.model.AudioProjectMeta
import com.example.audio.model.AudioSourceType
import com.example.audio.model.MerduEffectSettings
import com.example.audio.model.MerduPreset
import com.example.audio.model.MusicalScale
import com.example.audio.model.RootNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "merdu_studio_prefs")

class StudioRepository(private val context: Context) {

    private val customPresetsKey = stringPreferencesKey("custom_presets_json")
    private val projectsDir: File get() = File(context.filesDir, "projects").apply { mkdirs() }
    private val indexFile: File get() = File(projectsDir, "projects_index.json")

    val customPresetsFlow: Flow<List<MerduPreset>> = context.studioDataStore.data.map { prefs ->
        val raw = prefs[customPresetsKey] ?: return@map emptyList()
        parsePresetsJson(raw)
    }

    suspend fun saveCustomPreset(preset: MerduPreset) {
        context.studioDataStore.edit { prefs ->
            val current = prefs[customPresetsKey]?.let { parsePresetsJson(it) } ?: emptyList()
            val updated = listOf(preset.copy(isBuiltIn = false)) +
                current.filterNot { it.id == preset.id }
            prefs[customPresetsKey] = serializePresetsJson(updated)
        }
    }

    suspend fun deleteCustomPreset(presetId: String) {
        context.studioDataStore.edit { prefs ->
            val current = prefs[customPresetsKey]?.let { parsePresetsJson(it) } ?: emptyList()
            val updated = current.filterNot { it.id == presetId }
            prefs[customPresetsKey] = serializePresetsJson(updated)
        }
    }

    suspend fun loadProjects(): List<AudioProjectMeta> = withContext(Dispatchers.IO) {
        if (!indexFile.exists()) return@withContext emptyList()
        runCatching {
            val arr = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.getString("id")
                    if (pcmFileFor(id).exists()) {
                        add(jsonToProjectMeta(obj))
                    }
                }
            }.sortedByDescending { it.createdAtMillis }
        }.getOrDefault(emptyList())
    }

    suspend fun saveProject(
        meta: AudioProjectMeta,
        originalSamples: FloatArray
    ): List<AudioProjectMeta> = withContext(Dispatchers.IO) {
        AudioCodecHelper.savePcm16(originalSamples, pcmFileFor(meta.id))
        val existing = loadProjects().filterNot { it.id == meta.id }
        val updated = (listOf(meta) + existing).sortedByDescending { it.createdAtMillis }
        writeProjectsIndex(updated)
        updated
    }

    suspend fun updateProjectMeta(meta: AudioProjectMeta): List<AudioProjectMeta> = withContext(Dispatchers.IO) {
        val existing = loadProjects()
        val updated = existing.map { if (it.id == meta.id) meta else it }
        writeProjectsIndex(updated)
        updated
    }

    suspend fun loadProjectSamples(projectId: String): FloatArray {
        return AudioCodecHelper.loadPcm16(pcmFileFor(projectId))
    }

    suspend fun deleteProject(projectId: String): List<AudioProjectMeta> = withContext(Dispatchers.IO) {
        pcmFileFor(projectId).delete()
        val updated = loadProjects().filterNot { it.id == projectId }
        writeProjectsIndex(updated)
        updated
    }

    private fun pcmFileFor(projectId: String): File = File(projectsDir, "$projectId.pcm")

    private fun writeProjectsIndex(list: List<AudioProjectMeta>) {
        val arr = JSONArray()
        list.forEach { arr.put(projectMetaToJson(it)) }
        indexFile.writeText(arr.toString())
    }

    private fun settingsToJson(s: MerduEffectSettings): JSONObject = JSONObject().apply {
        put("pitchCorrectionAmount", s.pitchCorrectionAmount.toDouble())
        put("retuneSpeed", s.retuneSpeed.toDouble())
        put("transposeSemitones", s.transposeSemitones)
        put("musicalScale", s.musicalScale.name)
        put("rootNote", s.rootNote.name)
        put("warmthDb", s.warmthDb.toDouble())
        put("presenceDb", s.presenceDb.toDouble())
        put("brillianceDb", s.brillianceDb.toDouble())
        put("reverbMix", s.reverbMix.toDouble())
        put("reverbSize", s.reverbSize.toDouble())
        put("chorusMix", s.chorusMix.toDouble())
        put("compressionAmount", s.compressionAmount.toDouble())
        put("noiseGateAmount", s.noiseGateAmount.toDouble())
        put("outputGainDb", s.outputGainDb.toDouble())
        put("trimStartRatio", s.trimStartRatio.toDouble())
        put("trimEndRatio", s.trimEndRatio.toDouble())
    }

    private fun jsonToSettings(obj: JSONObject): MerduEffectSettings {
        val scale = runCatching {
            MusicalScale.valueOf(obj.optString("musicalScale", MusicalScale.MAJOR.name))
        }.getOrDefault(MusicalScale.MAJOR)
        val root = runCatching {
            RootNote.valueOf(obj.optString("rootNote", RootNote.C.name))
        }.getOrDefault(RootNote.C)
        return MerduEffectSettings(
            pitchCorrectionAmount = obj.optDouble("pitchCorrectionAmount", 0.55).toFloat(),
            retuneSpeed = obj.optDouble("retuneSpeed", 0.50).toFloat(),
            transposeSemitones = obj.optInt("transposeSemitones", 0),
            musicalScale = scale,
            rootNote = root,
            warmthDb = obj.optDouble("warmthDb", 2.5).toFloat(),
            presenceDb = obj.optDouble("presenceDb", 3.0).toFloat(),
            brillianceDb = obj.optDouble("brillianceDb", 2.0).toFloat(),
            reverbMix = obj.optDouble("reverbMix", 0.28).toFloat(),
            reverbSize = obj.optDouble("reverbSize", 0.55).toFloat(),
            chorusMix = obj.optDouble("chorusMix", 0.18).toFloat(),
            compressionAmount = obj.optDouble("compressionAmount", 0.55).toFloat(),
            noiseGateAmount = obj.optDouble("noiseGateAmount", 0.25).toFloat(),
            outputGainDb = obj.optDouble("outputGainDb", 1.5).toFloat(),
            trimStartRatio = obj.optDouble("trimStartRatio", 0.0).toFloat(),
            trimEndRatio = obj.optDouble("trimEndRatio", 1.0).toFloat()
        )
    }

    private fun projectMetaToJson(m: AudioProjectMeta): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("title", m.title)
        put("createdAtMillis", m.createdAtMillis)
        put("durationMs", m.durationMs)
        put("sampleRate", m.sampleRate)
        put("detectedNote", m.detectedNote)
        put("detectedHz", m.detectedHz)
        put("presetId", m.presetId ?: "")
        put("sourceType", m.sourceType.name)
        put("settings", settingsToJson(m.settings))
    }

    private fun jsonToProjectMeta(obj: JSONObject): AudioProjectMeta {
        val source = runCatching {
            AudioSourceType.valueOf(obj.optString("sourceType", AudioSourceType.RECORDING.name))
        }.getOrDefault(AudioSourceType.RECORDING)
        return AudioProjectMeta(
            id = obj.getString("id"),
            title = obj.getString("title"),
            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
            durationMs = obj.optLong("durationMs", 0L),
            sampleRate = obj.optInt("sampleRate", 44100),
            detectedNote = obj.optString("detectedNote", "Vokal"),
            detectedHz = obj.optInt("detectedHz", 0),
            presetId = obj.optString("presetId").takeIf { it.isNotBlank() },
            sourceType = source,
            settings = jsonToSettings(obj.optJSONObject("settings") ?: JSONObject())
        )
    }

    private fun serializePresetsJson(presets: List<MerduPreset>): String {
        val arr = JSONArray()
        presets.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("subtitle", p.subtitle)
                    put("settings", settingsToJson(p.settings))
                }
            )
        }
        return arr.toString()
    }

    private fun parsePresetsJson(raw: String): List<MerduPreset> {
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        MerduPreset(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            subtitle = obj.optString("subtitle", "Preset buatan sendiri"),
                            settings = jsonToSettings(obj.optJSONObject("settings") ?: JSONObject()),
                            isBuiltIn = false
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
