package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.model.EffectModuleTab
import com.example.audio.model.MerduEffectSettings
import com.example.audio.model.MerduPreset
import com.example.ui.StudioUiState
import com.example.ui.components.EffectConsolePanel
import com.example.ui.components.WaveformStudioCard
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberGold
import com.example.ui.theme.MintCyan
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SoftSilver
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated

@Composable
fun StudioScreen(
    uiState: StudioUiState,
    isPlaying: Boolean,
    progress: Float,
    currentTimeMs: Long,
    totalTimeMs: Long,
    vuLevel: Float,
    onOpenRecord: () -> Unit,
    onTriggerImport: () -> Unit,
    onToggleMerdu: (Boolean) -> Unit,
    onTogglePlayPause: () -> Unit,
    onStopReset: () -> Unit,
    onSeek: (Float) -> Unit,
    onTrimChanged: (Float, Float) -> Unit,
    onSaveProject: () -> Unit,
    onOpenExport: () -> Unit,
    onSelectModuleTab: (EffectModuleTab) -> Unit,
    onApplyPreset: (MerduPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onOpenSavePresetDialog: () -> Unit,
    onUpdateSettings: ((MerduEffectSettings) -> MerduEffectSettings) -> Unit,
    onResetSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!uiState.hasAudioLoaded) {
                StudioWelcomeContent(
                    isImporting = uiState.isImportingAudio,
                    onOpenRecord = onOpenRecord,
                    onTriggerImport = onTriggerImport
                )
            } else {
                // Quick source switcher bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onOpenRecord,
                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.55f)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("record_new_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = stringResource(R.string.cd_record_mic),
                            tint = AmberGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Rekam Baru",
                            color = AmberGlow,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = onTriggerImport,
                        enabled = !uiState.isImportingAudio,
                        border = BorderStroke(1.dp, StudioBorder),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("import_other_button")
                    ) {
                        if (uiState.isImportingAudio) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MintCyan
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = stringResource(R.string.cd_import_audio),
                                tint = MintCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.isImportingAudio) "Memuat..." else "Impor Audio",
                            color = SoftSilver,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                WaveformStudioCard(
                    projectTitle = uiState.projectTitle,
                    sourceLabel = uiState.sourceType.label,
                    isMerduEnabled = uiState.isMerduEnabled,
                    isPlaying = isPlaying,
                    isProcessingDsp = uiState.isProcessingDsp,
                    progress = progress,
                    currentTimeMs = currentTimeMs,
                    totalTimeMs = totalTimeMs,
                    vuLevel = vuLevel,
                    trimStartRatio = uiState.settings.trimStartRatio,
                    trimEndRatio = uiState.settings.trimEndRatio,
                    originalBars = uiState.originalWaveformBars,
                    processedBars = uiState.processedWaveformBars,
                    pitchSummary = uiState.pitchSummary,
                    onToggleMerdu = onToggleMerdu,
                    onTogglePlayPause = onTogglePlayPause,
                    onStopReset = onStopReset,
                    onSeek = onSeek,
                    onTrimChanged = onTrimChanged,
                    onSaveProject = onSaveProject,
                    onOpenExport = onOpenExport
                )

                EffectConsolePanel(
                    activeTab = uiState.activeModuleTab,
                    settings = uiState.settings,
                    activePresetId = uiState.activePresetId,
                    builtInPresets = uiState.builtInPresets,
                    customPresets = uiState.customPresets,
                    onSelectTab = onSelectModuleTab,
                    onApplyPreset = onApplyPreset,
                    onDeleteCustomPreset = onDeleteCustomPreset,
                    onOpenSavePresetDialog = onOpenSavePresetDialog,
                    onUpdateSettings = onUpdateSettings,
                    onResetSettings = onResetSettings
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StudioWelcomeContent(
    isImporting: Boolean,
    onOpenRecord: () -> Unit,
    onTriggerImport: () -> Unit
) {
    // Atmospheric Hero Card with Generated Studio Art
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_studio_hero),
                contentDescription = stringResource(R.string.cd_studio_banner),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                StudioObsidian.copy(alpha = 0.25f),
                                StudioObsidian.copy(alpha = 0.72f),
                                StudioSurface
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 122.dp, start = 20.dp, end = 20.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = AmberGold.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = AmberGlow,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "STUDIO VOKAL & AUDIO",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmberGlow
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.hero_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.hero_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SoftSilver
                )
            }
        }
    }

    // Primary Input CTAs
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onOpenRecord,
            shape = MaterialTheme.shapes.large,
            colors = ButtonDefaults.buttonColors(
                containerColor = AmberGold,
                contentColor = StudioObsidian
            ),
            contentPadding = PaddingValues(vertical = 16.dp, horizontal = 14.dp),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("hero_record_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = stringResource(R.string.cd_record_mic),
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_record),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        OutlinedButton(
            onClick = onTriggerImport,
            enabled = !isImporting,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.5.dp, MintCyan.copy(alpha = 0.75f)),
            contentPadding = PaddingValues(vertical = 16.dp, horizontal = 14.dp),
            modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .testTag("hero_import_button")
        ) {
            if (isImporting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MintCyan
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = stringResource(R.string.cd_import_audio),
                    tint = MintCyan,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isImporting) "Memuat..." else stringResource(R.string.action_import),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MintCyan
            )
        }
    }

    // Feature Architecture Grid (2x2)
    Text(
        text = "Mesin Pemoles Suara Merdu",
        style = MaterialTheme.typography.titleMedium,
        color = SoftSilver,
        modifier = Modifier.padding(top = 4.dp)
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StudioFeatureTile(
                icon = Icons.Rounded.MusicNote,
                accent = AmberGold,
                title = "Koreksi Nada",
                description = "Menyelaraskan nada fals ke tangga nada Mayor, Minor, hingga Melayu.",
                modifier = Modifier.weight(1f)
            )
            StudioFeatureTile(
                icon = Icons.Rounded.Equalizer,
                accent = MintCyan,
                title = "Equalizer Hangat",
                description = "Menambah kehangatan bass, kejernihan vokal, dan kilau studio.",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StudioFeatureTile(
                icon = Icons.Rounded.SurroundSound,
                accent = MintCyan,
                title = "Gema & Harmoni",
                description = "Ruang reverb lembut dan lapisan paduan suara yang syahdu.",
                modifier = Modifier.weight(1f)
            )
            StudioFeatureTile(
                icon = Icons.Rounded.Tune,
                accent = AmberGlow,
                title = "Mastering Jernih",
                description = "Peredam noise latar, kompresor halus, dan anti-distorsi.",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StudioFeatureTile(
    icon: ImageVector,
    accent: Color,
    title: String,
    description: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(StudioSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )
        }
    }
}
