package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.model.PitchAnalysisSummary
import com.example.audio.model.formatDurationMs
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberGold
import com.example.ui.theme.MintCyan
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SoftSilver
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioDeepSlate
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import kotlin.math.max

@Composable
fun WaveformStudioCard(
    projectTitle: String,
    sourceLabel: String,
    isMerduEnabled: Boolean,
    isPlaying: Boolean,
    isProcessingDsp: Boolean,
    progress: Float,
    currentTimeMs: Long,
    totalTimeMs: Long,
    vuLevel: Float,
    trimStartRatio: Float,
    trimEndRatio: Float,
    originalBars: FloatArray,
    processedBars: FloatArray,
    pitchSummary: PitchAnalysisSummary,
    onToggleMerdu: (Boolean) -> Unit,
    onTogglePlayPause: () -> Unit,
    onStopReset: () -> Unit,
    onSeek: (Float) -> Unit,
    onTrimChanged: (Float, Float) -> Unit,
    onSaveProject: () -> Unit,
    onOpenExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeBars = if (isMerduEnabled) processedBars else originalBars
    val animatedVu by animateFloatAsState(
        targetValue = vuLevel,
        animationSpec = spring(stiffness = 500f),
        label = "vu_meter"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = StudioSurface,
        border = BorderStroke(1.dp, StudioBorder),
        tonalElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Header: Title + Pitch Badge + A/B Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = projectTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = StudioSurfaceElevated
                        ) {
                            Text(
                                text = sourceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftSilver,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (pitchSummary.dominantHz > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = "${pitchSummary.dominantNote} • ${pitchSummary.dominantHz} Hz",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MintCyan,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // A/B Toggle Pill: Asli vs Merdu
                AbComparePill(
                    isMerduEnabled = isMerduEnabled,
                    onToggle = onToggleMerdu
                )
            }

            // Interactive Waveform Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioObsidian)
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeek(frac)
                        }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeek(frac)
                        }
                    }
                    .testTag("waveform_canvas")
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp, vertical = 12.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val midY = h / 2f
                    val count = max(1, activeBars.size)
                    val slotW = w / count.toFloat()
                    val barW = (slotW * 0.62f).coerceAtLeast(2.dp.toPx())

                    // Center reference line
                    drawLine(
                        color = StudioBorder.copy(alpha = 0.5f),
                        start = Offset(0f, midY),
                        end = Offset(w, midY),
                        strokeWidth = 1.dp.toPx()
                    )

                    val activeBrush = if (isMerduEnabled) {
                        Brush.verticalGradient(listOf(AmberGlow, AmberGold, MintCyan))
                    } else {
                        Brush.verticalGradient(listOf(SoftSilver, MutedSlate))
                    }
                    val inactiveColor = StudioSurfaceElevated

                    for (i in 0 until count) {
                        val barFrac = i.toFloat() / count.toFloat()
                        val amp = activeBars[i].coerceIn(0.05f, 1f)
                        val barH = max(6.dp.toPx(), amp * h * 0.92f)
                        val x = i * slotW + (slotW - barW) / 2f
                        val y = midY - barH / 2f

                        if (barFrac <= progress) {
                            drawRoundRect(
                                brush = activeBrush,
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )
                        } else {
                            drawRoundRect(
                                color = inactiveColor,
                                topLeft = Offset(x, y),
                                size = Size(barW, barH),
                                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                            )
                        }
                    }

                    // Playhead cursor
                    val headX = (progress.coerceIn(0f, 1f) * w)
                    drawLine(
                        color = if (isMerduEnabled) MintCyan else Color.White,
                        start = Offset(headX, 0f),
                        end = Offset(headX, h),
                        strokeWidth = 2.dp.toPx()
                    )
                    drawCircle(
                        color = if (isMerduEnabled) MintCyan else Color.White,
                        radius = 4.dp.toPx(),
                        center = Offset(headX, 4.dp.toPx())
                    )
                }

                if (isProcessingDsp) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = StudioSurfaceElevated.copy(alpha = 0.92f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 2.dp,
                                color = AmberGold
                            )
                            Text(
                                text = "Memoles...",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmberGlow
                            )
                        }
                    }
                }
            }

            // Timecode + VU Meter row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatDurationMs(currentTimeMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isMerduEnabled) AmberGlow else SoftSilver
                )

                // Compact Stereo-style VU Level Meter
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MutedSlate,
                        modifier = Modifier.size(15.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(StudioObsidian)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedVu.coerceIn(0f, 1f))
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(MintCyan, AmberGold, AmberGlow)
                                    )
                                )
                        )
                    }
                }

                Text(
                    text = formatDurationMs(totalTimeMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedSlate
                )
            }

            // Trim Range Selector
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCut,
                            contentDescription = null,
                            tint = SoftSilver,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Potong Bagian Audio",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver
                        )
                    }
                    Text(
                        text = "${(trimStartRatio * 100).toInt()}% – ${(trimEndRatio * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedSlate
                    )
                }
                RangeSlider(
                    value = trimStartRatio..trimEndRatio,
                    onValueChange = { range ->
                        onTrimChanged(range.start, range.endInclusive)
                    },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = AmberGold,
                        activeTrackColor = AmberGold.copy(alpha = 0.7f),
                        inactiveTrackColor = StudioObsidian
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trim_range_slider")
                )
            }

            // Transport + Save/Export Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = onStopReset,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = StudioSurfaceElevated,
                            contentColor = SoftSilver
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("stop_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay,
                            contentDescription = stringResource(R.string.cd_stop)
                        )
                    }

                    Button(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isMerduEnabled) AmberGold else SoftSilver,
                            contentColor = StudioObsidian
                        ),
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("play_pause_button")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onSaveProject,
                        border = BorderStroke(1.dp, StudioBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("save_project_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = SoftSilver
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Simpan",
                            color = SoftSilver,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Button(
                        onClick = onOpenExport,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MintCyan,
                            contentColor = StudioObsidian
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("export_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.IosShare,
                            contentDescription = stringResource(R.string.cd_export_audio),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_export),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AbComparePill(
    isMerduEnabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = StudioObsidian,
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val origBg by animateColorAsState(
                targetValue = if (!isMerduEnabled) StudioSurfaceElevated else Color.Transparent,
                label = "orig_bg"
            )
            val merduBg by animateColorAsState(
                targetValue = if (isMerduEnabled) AmberGold else Color.Transparent,
                label = "merdu_bg"
            )

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(origBg)
                    .clickable { onToggle(false) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("ab_original_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.mode_original),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (!isMerduEnabled) MaterialTheme.colorScheme.onSurface else MutedSlate
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(merduBg)
                    .clickable { onToggle(true) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("ab_merdu_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = if (isMerduEnabled) StudioObsidian else MutedSlate
                    )
                    Text(
                        text = stringResource(R.string.mode_merdu),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (isMerduEnabled) StudioObsidian else MutedSlate
                    )
                }
            }
        }
    }
}
