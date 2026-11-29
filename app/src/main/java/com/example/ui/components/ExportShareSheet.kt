package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberGold
import com.example.ui.theme.MintCyan
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.SoftSilver
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioDeepSlate
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceElevated

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportShareSheet(
    initialTitle: String,
    isMerduEnabled: Boolean,
    isExporting: Boolean,
    onExportToMusic: (String) -> Unit,
    onShareAudio: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var titleText by remember(initialTitle) { mutableStateOf(initialTitle) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = AmberGold
                )
                Column {
                    Text(
                        text = "Ekspor Audio Studio",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Format WAV Jernih 44.1 kHz • 16-bit PCM",
                        style = MaterialTheme.typography.labelMedium,
                        color = MintCyan
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = StudioSurfaceElevated,
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mode Audio yang Diekspor",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftSilver
                    )
                    Text(
                        text = if (isMerduEnabled) "Merdu (Dipoles)" else "Asli (Tanpa Efek)",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isMerduEnabled) AmberGlow else SoftSilver
                    )
                }
            }

            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                label = { Text("Nama Berkas Audio") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AmberGold,
                    unfocusedBorderColor = StudioBorder,
                    focusedLabelColor = AmberGlow,
                    unfocusedLabelColor = MutedSlate
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("export_filename_input")
            )

            if (isExporting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        color = AmberGold,
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Menyiapkan berkas audio WAV...", color = SoftSilver)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { onExportToMusic(titleText) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberGold,
                            contentColor = StudioObsidian
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("export_save_music_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simpan ke Folder Musik", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = { onShareAudio(titleText) },
                        border = BorderStroke(1.dp, MintCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("export_share_button")
                    ) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = null,
                            tint = MintCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bagikan ke Aplikasi Lain", color = MintCyan, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
