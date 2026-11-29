package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.model.EffectModuleTab
import com.example.audio.model.MerduEffectSettings
import com.example.audio.model.MerduPreset
import com.example.audio.model.MusicalScale
import com.example.audio.model.RootNote
import com.example.audio.model.formatDb
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralRecord
import com.example.ui.theme.MintCyan
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SoftSilver
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import kotlin.math.roundToInt

@Composable
fun EffectConsolePanel(
    activeTab: EffectModuleTab,
    settings: MerduEffectSettings,
    activePresetId: String?,
    builtInPresets: List<MerduPreset>,
    customPresets: List<MerduPreset>,
    onSelectTab: (EffectModuleTab) -> Unit,
    onApplyPreset: (MerduPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onOpenSavePresetDialog: () -> Unit,
    onUpdateSettings: ((MerduEffectSettings) -> MerduEffectSettings) -> Unit,
    onResetSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Module Selector Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            EffectModuleTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val icon = moduleIcon(tab)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) AmberGold else StudioSurface,
                    border = BorderStroke(
                        1.dp,
                        if (selected) AmberGold else StudioBorder
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectTab(tab) }
                        .testTag("module_tab_${tab.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (selected) StudioObsidian else SoftSilver
                        )
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) StudioObsidian else SoftSilver
                        )
                    }
                }
            }
        }

        // Active Module Surface
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = StudioSurface,
            border = BorderStroke(1.dp, StudioBorder)
        ) {
            AnimatedContent(
                targetState = activeTab,
                label = "module_content"
            ) { tab ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (tab) {
                        EffectModuleTab.PRESET -> PresetModuleContent(
                            activePresetId = activePresetId,
                            builtInPresets = builtInPresets,
                            customPresets = customPresets,
                            onApplyPreset = onApplyPreset,
                            onDeleteCustomPreset = onDeleteCustomPreset,
                            onOpenSavePresetDialog = onOpenSavePresetDialog
                        )

                        EffectModuleTab.NADA -> PitchModuleContent(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings
                        )

                        EffectModuleTab.EQ -> EqModuleContent(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings
                        )

                        EffectModuleTab.GEMA -> ReverbChorusModuleContent(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings
                        )

                        EffectModuleTab.DINAMIKA -> DynamicsModuleContent(
                            settings = settings,
                            onUpdateSettings = onUpdateSettings,
                            onResetSettings = onResetSettings
                        )
                    }
                }
            }
        }
    }
}

private fun moduleIcon(tab: EffectModuleTab): ImageVector = when (tab) {
    EffectModuleTab.PRESET -> Icons.Rounded.AutoAwesome
    EffectModuleTab.NADA -> Icons.Rounded.MusicNote
    EffectModuleTab.EQ -> Icons.Rounded.Equalizer
    EffectModuleTab.GEMA -> Icons.Rounded.SurroundSound
    EffectModuleTab.DINAMIKA -> Icons.Rounded.Tune
}

@Composable
private fun PresetModuleContent(
    activePresetId: String?,
    builtInPresets: List<MerduPreset>,
    customPresets: List<MerduPreset>,
    onApplyPreset: (MerduPreset) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onOpenSavePresetDialog: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Racikan Suara Sekali Sentuh",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Pilih karakter vokal merdu lalu sesuaikan di tab lain bila perlu.",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedButton(
            onClick = onOpenSavePresetDialog,
            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("save_preset_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = AmberGlow,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Simpan",
                style = MaterialTheme.typography.labelLarge,
                color = AmberGlow
            )
        }
    }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(builtInPresets, key = { it.id }) { preset ->
            PresetCard(
                preset = preset,
                isSelected = preset.id == activePresetId,
                onClick = { onApplyPreset(preset) },
                onDelete = null
            )
        }
    }

    if (customPresets.isNotEmpty()) {
        Text(
            text = "Preset Buatan Anda",
            style = MaterialTheme.typography.titleSmall,
            color = MintCyan
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(customPresets, key = { it.id }) { preset ->
                PresetCard(
                    preset = preset,
                    isSelected = preset.id == activePresetId,
                    onClick = { onApplyPreset(preset) },
                    onDelete = { onDeleteCustomPreset(preset.id) }
                )
            }
        }
    }
}

@Composable
private fun PresetCard(
    preset: MerduPreset,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (isSelected) AmberDeep.copy(alpha = 0.55f) else StudioSurfaceElevated,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) AmberGold else StudioBorder
        ),
        modifier = Modifier
            .width(168.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("preset_card_${preset.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = if (isSelected) AmberGlow else MintCyan,
                    modifier = Modifier.size(18.dp)
                )
                if (onDelete != null) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Hapus preset",
                            tint = CoralRecord,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Text(
                text = preset.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (isSelected) AmberGlow else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = preset.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = SoftSilver,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PitchModuleContent(
    settings: MerduEffectSettings,
    onUpdateSettings: ((MerduEffectSettings) -> MerduEffectSettings) -> Unit
) {
    StudioSliderControl(
        title = "Koreksi Nada (Auto-Tune)",
        subtitle = "Menyelaraskan nada fals ke tangga nada pilihan",
        valueText = "${(settings.pitchCorrectionAmount * 100).roundToInt()}%",
        value = settings.pitchCorrectionAmount,
        valueRange = 0f..1f,
        accentColor = AmberGold,
        testTag = "slider_pitch_correction",
        onValueChange = { v ->
            onUpdateSettings { it.copy(pitchCorrectionAmount = v) }
        }
    )

    StudioSliderControl(
        title = "Kecepatan Transisi Nada",
        subtitle = "Rendah untuk vibrato alami, tinggi untuk efek pop modern",
        valueText = when {
            settings.retuneSpeed < 0.35f -> "Alami"
            settings.retuneSpeed < 0.7f -> "Seimbang"
            else -> "Cepat"
        },
        value = settings.retuneSpeed,
        valueRange = 0.1f..1f,
        accentColor = MintCyan,
        testTag = "slider_retune_speed",
        onValueChange = { v ->
            onUpdateSettings { it.copy(retuneSpeed = v) }
        }
    )

    // Transpose Semitone Stepper
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioObsidian)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Geser Tinggi Nada",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Naik atau turunkan kunci vokal (semitone)",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlate
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalIconButton(
                onClick = {
                    onUpdateSettings {
                        it.copy(transposeSemitones = (it.transposeSemitones - 1).coerceAtLeast(-6))
                    }
                },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = StudioSurfaceElevated,
                    contentColor = SoftSilver
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("transpose_minus_button")
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Turunkan nada")
            }
            Text(
                text = if (settings.transposeSemitones > 0) "+${settings.transposeSemitones}" else "${settings.transposeSemitones}",
                style = MaterialTheme.typography.titleMedium,
                color = AmberGlow,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            FilledTonalIconButton(
                onClick = {
                    onUpdateSettings {
                        it.copy(transposeSemitones = (it.transposeSemitones + 1).coerceAtMost(6))
                    }
                },
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = StudioSurfaceElevated,
                    contentColor = SoftSilver
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("transpose_plus_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Naikkan nada")
            }
        }
    }

    // Musical Scale Picker
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Tangga Nada",
            style = MaterialTheme.typography.titleSmall,
            color = SoftSilver
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MusicalScale.entries.forEach { scale ->
                val selected = settings.musicalScale == scale
                FilterChip(
                    selected = selected,
                    onClick = { onUpdateSettings { it.copy(musicalScale = scale) } },
                    label = {
                        Text(
                            text = scale.displayName,
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberGold,
                        selectedLabelColor = StudioObsidian,
                        containerColor = StudioSurfaceElevated,
                        labelColor = SoftSilver
                    )
                )
            }
        }
    }

    // Root Key Picker
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Nada Dasar (Kunci)",
            style = MaterialTheme.typography.titleSmall,
            color = SoftSilver
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RootNote.entries.forEach { note ->
                val selected = settings.rootNote == note
                FilterChip(
                    selected = selected,
                    onClick = { onUpdateSettings { it.copy(rootNote = note) } },
                    label = {
                        Text(
                            text = note.label,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MintCyan,
                        selectedLabelColor = StudioObsidian,
                        containerColor = StudioSurfaceElevated,
                        labelColor = SoftSilver
                    )
                )
            }
        }
    }
}

@Composable
private fun EqModuleContent(
    settings: MerduEffectSettings,
    onUpdateSettings: ((MerduEffectSettings) -> MerduEffectSettings) -> Unit
) {
    // Visual EQ Curve Preview
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(StudioObsidian)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val midY = h / 2f

            // Zero dB line
            drawLine(
                color = StudioBorder,
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 1.dp.toPx()
            )

            val warmthY = midY - (settings.warmthDb / 8f) * (h * 0.42f)
            val presenceY = midY - (settings.presenceDb / 8f) * (h * 0.42f)
            val brillianceY = midY - (settings.brillianceDb / 8f) * (h * 0.42f)

            val path = Path().apply {
                moveTo(0f, warmthY)
                cubicTo(w * 0.25f, warmthY, w * 0.35f, presenceY, w * 0.55f, presenceY)
                cubicTo(w * 0.72f, presenceY, w * 0.85f, brillianceY, w, brillianceY)
            }

            drawPath(
                path = path,
                brush = Brush.horizontalGradient(listOf(AmberGold, MintCyan, AmberGlow)),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )

            drawCircle(AmberGold, 4.5.dp.toPx(), Offset(w * 0.16f, warmthY))
            drawCircle(MintCyan, 4.5.dp.toPx(), Offset(w * 0.55f, presenceY))
            drawCircle(AmberGlow, 4.5.dp.toPx(), Offset(w * 0.88f, brillianceY))
        }
    }

    StudioSliderControl(
        title = "Kehangatan Vokal (Bass 180 Hz)",
        subtitle = "Memberi bobot lembut agar suara tidak tipis",
        valueText = formatDb(settings.warmthDb),
        value = settings.warmthDb,
        valueRange = -8f..8f,
        accentColor = AmberGold,
        testTag = "slider_eq_warmth",
        onValueChange = { v -> onUpdateSettings { it.copy(warmthDb = v) } }
    )

    StudioSliderControl(
        title = "Kejernihan & Artikulasi (2.8 kHz)",
        subtitle = "Membuat suara lebih dekat, tegas, dan jelas",
        valueText = formatDb(settings.presenceDb),
        value = settings.presenceDb,
        valueRange = -8f..8f,
        accentColor = MintCyan,
        testTag = "slider_eq_presence",
        onValueChange = { v -> onUpdateSettings { it.copy(presenceDb = v) } }
    )

    StudioSliderControl(
        title = "Kilau Udara Studio (9 kHz)",
        subtitle = "Menambah kesan renyah dan berkelas seperti rekaman studio",
        valueText = formatDb(settings.brillianceDb),
        value = settings.brillianceDb,
        valueRange = -8f..8f,
        accentColor = AmberGlow,
        testTag = "slider_eq_brilliance",
        onValueChange = { v -> onUpdateSettings { it.copy(brillianceDb = v) } }
    )
}

@Composable
private fun ReverbChorusModuleContent(
    settings: MerduEffectSettings,
    onUpdateSettings: ((MerduEffectSettings) -> MerduEffectSettings) -> Unit
) {
    StudioSliderControl(
        title = "Gema Merdu (Reverb)",
        subtitle = "Pantulan ruang halus agar nyanyian terasa syahdu & menyatu",
        valueText = "${(settings.reverbMix * 100).roundToInt()}%",
        value = settings.reverbMix,
        valueRange = 0f..1f,
        accentColor = MintCyan,
        testTag = "slider_reverb_mix",
        onValueChange = { v -> onUpdateSettings { it.copy(reverbMix = v) } }
    )

    StudioSliderControl(
        title = "Luas Ruangan",
        subtitle = "Dari bilik akustik intim hingga panggung konser megah",
        valueText = "${(settings.reverbSize * 100).roundToInt()}%",
        value = settings.reverbSize,
        valueRange = 0.1f..1f,
        accentColor = AmberGold,
        testTag = "slider_reverb_size",
        onValueChange = { v -> onUpdateSettings { it.copy(reverbSize = v) } }
    )

    StudioSliderControl(
        title = "Harmoni & Lapisan Vokal (Chorus)",
        subtitle = "Menebalkan suara seolah bernyanyi dengan lapisan harmoni halus",
        valueText = "${(settings.chorusMix * 100).roundToInt()}%",
        value = settings.chorusMix,
        valueRange = 0f..1f,
        accentColor = AmberGlow,
        testTag = "slider_chorus_mix",
        onValueChange = { v -> onUpdateSettings { it.copy(chorusMix = v) } }
    )
}

@Composable
private fun DynamicsModuleContent(
    settings: MerduEffectSettings,
    onUpdateSettings: ((MerduEffectSettings) -> MerduEffectSettings) -> Unit,
    onResetSettings: () -> Unit
) {
    StudioSliderControl(
        title = "Penyeimbang Dinamika (Compressor)",
        subtitle = "Menjaga nada pelan tetap terdengar tanpa pecah saat nada tinggi",
        valueText = "${(settings.compressionAmount * 100).roundToInt()}%",
        value = settings.compressionAmount,
        valueRange = 0f..1f,
        accentColor = AmberGold,
        testTag = "slider_compressor",
        onValueChange = { v -> onUpdateSettings { it.copy(compressionAmount = v) } }
    )

    StudioSliderControl(
        title = "Peredam Noise Latar",
        subtitle = "Mengurangi desis ruangan saat jeda antar lirik",
        valueText = "${(settings.noiseGateAmount * 100).roundToInt()}%",
        value = settings.noiseGateAmount,
        valueRange = 0f..1f,
        accentColor = MintCyan,
        testTag = "slider_noise_gate",
        onValueChange = { v -> onUpdateSettings { it.copy(noiseGateAmount = v) } }
    )

    StudioSliderControl(
        title = "Volume Akhir (Master Gain)",
        subtitle = "Dilengkapi pelindung klip otomatis anti-distorsi",
        valueText = formatDb(settings.outputGainDb),
        value = settings.outputGainDb,
        valueRange = -6f..9f,
        accentColor = AmberGlow,
        testTag = "slider_output_gain",
        onValueChange = { v -> onUpdateSettings { it.copy(outputGainDb = v) } }
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        TextButton(
            onClick = onResetSettings,
            colors = ButtonDefaults.textButtonColors(contentColor = SoftSilver),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("reset_effects_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Kembalikan ke Setelan Alami")
        }
    }
}

@Composable
private fun StudioSliderControl(
    title: String,
    subtitle: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: androidx.compose.ui.graphics.Color,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = StudioObsidian
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = StudioObsidian
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
