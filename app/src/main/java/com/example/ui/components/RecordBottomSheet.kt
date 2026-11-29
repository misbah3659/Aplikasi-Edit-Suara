package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.model.formatDurationMs
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralDeep
import com.example.ui.theme.CoralRecord
import com.example.ui.theme.MintCyan
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SoftSilver
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioDeepSlate
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceElevated
import kotlin.math.max

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordBottomSheet(
    isRecording: Boolean,
    liveLevel: Float,
    liveBars: List<Float>,
    elapsedMs: Long,
    onStartRecording: () -> Unit,
    onFinishRecording: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            permissionDeniedOnce = false
            onStartRecording()
        } else {
            permissionDeniedOnce = true
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val pulseScale by animateFloatAsState(
        targetValue = if (isRecording) (1.0f + liveLevel * 0.35f) else 1.0f,
        animationSpec = spring(stiffness = 450f),
        label = "mic_pulse"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioDeepSlate,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text(
                text = if (isRecording) "Sedang Merekam Vokal..." else "Bilik Rekaman Studio",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (!hasMicPermission) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = StudioSurfaceElevated,
                    border = BorderStroke(1.dp, StudioBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = stringResource(R.string.permission_mic_title),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (permissionDeniedOnce) {
                                "Izin mikrofon ditolak. Aktifkan izin mikrofon di Pengaturan aplikasi atau tekan tombol di bawah untuk meminta ulang."
                            } else {
                                stringResource(R.string.permission_mic_desc)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftSilver,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmberGold,
                                contentColor = StudioObsidian
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("grant_mic_permission_button")
                        ) {
                            Text(
                                text = stringResource(R.string.permission_mic_grant),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                // Live Elapsed Timer
                Text(
                    text = formatDurationMs(elapsedMs),
                    style = MaterialTheme.typography.displaySmall,
                    color = if (isRecording) CoralRecord else AmberGlow
                )

                // Live Scrolling Waveform Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(StudioObsidian)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (liveBars.isEmpty()) {
                        Text(
                            text = "Ketuk Mulai Rekam lalu bernyanyi atau berbicara dekat mikrofon",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            val w = size.width
                            val h = size.height
                            val midY = h / 2f
                            val slotCount = 48
                            val slotW = w / slotCount.toFloat()
                            val barW = (slotW * 0.58f).coerceAtLeast(3.dp.toPx())
                            val offsetStart = max(0, slotCount - liveBars.size)

                            liveBars.forEachIndexed { idx, amp ->
                                val x = (offsetStart + idx) * slotW + (slotW - barW) / 2f
                                val barH = max(5.dp.toPx(), amp * h * 0.92f)
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        listOf(CoralRecord, AmberGold)
                                    ),
                                    topLeft = Offset(x, midY - barH / 2f),
                                    size = Size(barW, barH),
                                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                                )
                            }
                        }
                    }
                }

                // Pulsing Mic Ring Indicator
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(110.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(
                                if (isRecording) CoralDeep.copy(alpha = 0.7f) else StudioSurfaceElevated
                            )
                    )
                    Button(
                        onClick = {
                            if (isRecording) onFinishRecording() else onStartRecording()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) CoralRecord else AmberGold,
                            contentColor = if (isRecording) MaterialTheme.colorScheme.onError else StudioObsidian
                        ),
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("record_action_circle_button")
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isRecording) "Hentikan rekaman" else "Mulai rekam",
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                // Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        border = BorderStroke(1.dp, StudioBorder),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("cancel_record_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Batal", color = SoftSilver)
                    }

                    Button(
                        onClick = {
                            if (isRecording) onFinishRecording() else onStartRecording()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isRecording) MintCyan else AmberGold,
                            contentColor = StudioObsidian
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .minimumInteractiveComponentSize()
                            .testTag("finish_record_button")
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Rounded.Check else Icons.Rounded.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isRecording) "Proses Jadi Merdu" else "Mulai Rekam",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
