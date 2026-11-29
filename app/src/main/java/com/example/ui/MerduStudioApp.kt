package com.example.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.ui.components.ExportShareSheet
import com.example.ui.components.RecordBottomSheet
import com.example.ui.components.SavePresetDialog
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.AmberDeep
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberGold
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.StudioDeepSlate
import com.example.ui.theme.StudioObsidian

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MerduStudioApp(
    viewModel: StudioViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isPlaying by viewModel.playbackEngine.isPlaying.collectAsStateWithLifecycle()
    val progress by viewModel.playbackEngine.progress.collectAsStateWithLifecycle()
    val currentTimeMs by viewModel.playbackEngine.currentTimeMs.collectAsStateWithLifecycle()
    val totalTimeMs by viewModel.playbackEngine.totalTimeMs.collectAsStateWithLifecycle()
    val vuLevel by viewModel.playbackEngine.vuLevel.collectAsStateWithLifecycle()

    val isRecording by viewModel.recorderEngine.isRecording.collectAsStateWithLifecycle()
    val liveRecLevel by viewModel.recorderEngine.liveLevel.collectAsStateWithLifecycle()
    val liveRecBars by viewModel.recorderEngine.liveBars.collectAsStateWithLifecycle()
    val recElapsedMs by viewModel.recorderEngine.elapsedMs.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importAudioFromUri(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is StudioEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is StudioEvent.ShareAudioUri -> {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "audio/wav"
                        putExtra(Intent.EXTRA_STREAM, event.uri)
                        putExtra(Intent.EXTRA_SUBJECT, event.title)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(
                        Intent.createChooser(shareIntent, "Bagikan Audio Merdu")
                    )
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = StudioObsidian,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = StudioObsidian,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = StudioDeepSlate
                    ) {
                        NavigationBarItem(
                            selected = uiState.currentTab == StudioDestination.STUDIO,
                            onClick = { viewModel.selectDestination(StudioDestination.STUDIO) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.currentTab == StudioDestination.STUDIO) {
                                        Icons.Rounded.Tune
                                    } else {
                                        Icons.Outlined.Tune
                                    },
                                    contentDescription = stringResource(R.string.nav_studio)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_studio)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = AmberGlow,
                                selectedTextColor = AmberGlow,
                                indicatorColor = AmberDeep,
                                unselectedIconColor = MutedSlate,
                                unselectedTextColor = MutedSlate
                            ),
                            modifier = Modifier.testTag("nav_studio_tab")
                        )
                        NavigationBarItem(
                            selected = uiState.currentTab == StudioDestination.LIBRARY,
                            onClick = { viewModel.selectDestination(StudioDestination.LIBRARY) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.currentTab == StudioDestination.LIBRARY) {
                                        Icons.Rounded.LibraryMusic
                                    } else {
                                        Icons.Outlined.LibraryMusic
                                    },
                                    contentDescription = stringResource(R.string.nav_library)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_library)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = AmberGlow,
                                selectedTextColor = AmberGlow,
                                indicatorColor = AmberDeep,
                                unselectedIconColor = MutedSlate,
                                unselectedTextColor = MutedSlate
                            ),
                            modifier = Modifier.testTag("nav_library_tab")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = StudioDeepSlate,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.size(12.dp))
                        NavigationRailItem(
                            selected = uiState.currentTab == StudioDestination.STUDIO,
                            onClick = { viewModel.selectDestination(StudioDestination.STUDIO) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.currentTab == StudioDestination.STUDIO) {
                                        Icons.Rounded.Tune
                                    } else {
                                        Icons.Outlined.Tune
                                    },
                                    contentDescription = stringResource(R.string.nav_studio)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_studio)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = AmberGlow,
                                selectedTextColor = AmberGlow,
                                indicatorColor = AmberDeep,
                                unselectedIconColor = MutedSlate,
                                unselectedTextColor = MutedSlate
                            )
                        )
                        NavigationRailItem(
                            selected = uiState.currentTab == StudioDestination.LIBRARY,
                            onClick = { viewModel.selectDestination(StudioDestination.LIBRARY) },
                            icon = {
                                Icon(
                                    imageVector = if (uiState.currentTab == StudioDestination.LIBRARY) {
                                        Icons.Rounded.LibraryMusic
                                    } else {
                                        Icons.Outlined.LibraryMusic
                                    },
                                    contentDescription = stringResource(R.string.nav_library)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_library)) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = AmberGlow,
                                selectedTextColor = AmberGlow,
                                indicatorColor = AmberDeep,
                                unselectedIconColor = MutedSlate,
                                unselectedTextColor = MutedSlate
                            )
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(
                        targetState = uiState.currentTab,
                        label = "destination_crossfade"
                    ) { destination ->
                        when (destination) {
                            StudioDestination.STUDIO -> StudioScreen(
                                uiState = uiState,
                                isPlaying = isPlaying,
                                progress = progress,
                                currentTimeMs = currentTimeMs,
                                totalTimeMs = totalTimeMs,
                                vuLevel = vuLevel,
                                onOpenRecord = viewModel::openRecordingSheet,
                                onTriggerImport = {
                                    audioPickerLauncher.launch(arrayOf("audio/*"))
                                },
                                onToggleMerdu = viewModel::toggleMerduMode,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onStopReset = viewModel::stopPlayback,
                                onSeek = viewModel::seekTo,
                                onTrimChanged = viewModel::updateTrimRange,
                                onSaveProject = viewModel::saveCurrentProjectToLibrary,
                                onOpenExport = { viewModel.openExportSheet(true) },
                                onSelectModuleTab = viewModel::selectEffectModule,
                                onApplyPreset = viewModel::applyPreset,
                                onDeleteCustomPreset = viewModel::deleteCustomPreset,
                                onOpenSavePresetDialog = { viewModel.openSavePresetDialog(true) },
                                onUpdateSettings = viewModel::updateSettings,
                                onResetSettings = viewModel::resetSettingsToDefault
                            )

                            StudioDestination.LIBRARY -> LibraryScreen(
                                projects = uiState.savedProjects,
                                activeProjectId = uiState.projectId,
                                onOpenProject = viewModel::openProjectFromLibrary,
                                onDeleteProject = viewModel::deleteProjectFromLibrary,
                                onBackToStudio = {
                                    viewModel.selectDestination(StudioDestination.STUDIO)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.isRecordingSheetOpen) {
        RecordBottomSheet(
            isRecording = isRecording,
            liveLevel = liveRecLevel,
            liveBars = liveRecBars,
            elapsedMs = recElapsedMs,
            onStartRecording = viewModel::startMicRecording,
            onFinishRecording = viewModel::finishMicRecording,
            onDismiss = viewModel::closeRecordingSheet
        )
    }

    if (uiState.isExportSheetOpen) {
        ExportShareSheet(
            initialTitle = uiState.projectTitle,
            isMerduEnabled = uiState.isMerduEnabled,
            isExporting = uiState.isExporting,
            onExportToMusic = { name ->
                viewModel.updateProjectTitle(name)
                viewModel.exportToMusicFolder(name)
            },
            onShareAudio = { name ->
                viewModel.updateProjectTitle(name)
                viewModel.shareExportedAudio(name)
            },
            onDismiss = { viewModel.openExportSheet(false) }
        )
    }

    if (uiState.isSavePresetDialogOpen) {
        SavePresetDialog(
            onConfirm = viewModel::saveCustomPreset,
            onDismiss = { viewModel.openSavePresetDialog(false) }
        )
    }
}
