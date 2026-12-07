package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.CoralPink
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.SunnyCyan
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.StudioViewModel

private enum class LeftTab(val label: String) {
    CHARACTERS("Characters"),
    BACKGROUNDS("Backgrounds")
}

private enum class RightTab(val label: String) {
    ANIMATE("Animate"),
    PROPERTIES("Properties"),
    DIALOGUE("Dialogue")
}

private enum class MobileTab(val label: String, val icon: ImageVector) {
    CHARACTERS("Chars", Icons.Default.People),
    BACKGROUNDS("BGs", Icons.Default.Image),
    ANIMATE("Animate", Icons.Default.Animation),
    PROPERTIES("Props", Icons.Default.Tune),
    DIALOGUE("Talk", Icons.Default.ChatBubble),
    TIMELINE("Timeline", Icons.Default.Timeline)
}

@Composable
fun CartoonStudioScreen(
    viewModel: StudioViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedProjects by viewModel.savedProjects.collectAsStateWithLifecycle()

    var showProjectsDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showPreviewDialog by remember { mutableStateOf(false) }

    var leftTab by remember { mutableStateOf(LeftTab.CHARACTERS) }
    var rightTab by remember { mutableStateOf(RightTab.ANIMATE) }
    var mobileTab by remember { mutableStateOf(MobileTab.ANIMATE) }

    val selectedCharacter = uiState.project.characters
        .firstOrNull { it.id == uiState.selectedCharacterId }

    Scaffold(
        containerColor = StudioObsidian,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            StudioTopToolbar(
                projectName = uiState.project.name,
                saveStatusLabel = if (uiState.hasUnsavedChanges) "Unsaved*" else uiState.lastSavedLabel,
                canUndo = uiState.canUndo,
                canRedo = uiState.canRedo,
                onOpenProjects = { showProjectsDialog = true },
                onSave = { viewModel.saveProjectNow() },
                onUndo = { viewModel.undo() },
                onRedo = { viewModel.redo() },
                onPreview = {
                    viewModel.playScene()
                    showPreviewDialog = true
                },
                onOpenExport = { showExportDialog = true }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isExpandedLayout = maxWidth >= 840.dp

            if (isExpandedLayout) {
                // Desktop / Tablet 3-Column Studio + Bottom Timeline
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        // Left Panel: Character Library & Background Library
                        Surface(
                            color = StudioSurface,
                            modifier = Modifier
                                .width(280.dp)
                                .fillMaxHeight()
                                .border(1.dp, StudioBorder)
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                TabRow(
                                    selectedTabIndex = leftTab.ordinal,
                                    containerColor = StudioSurfaceElevated
                                ) {
                                    LeftTab.entries.forEach { tab ->
                                        Tab(
                                            selected = leftTab == tab,
                                            onClick = { leftTab = tab },
                                            text = { Text(tab.label, style = MaterialTheme.typography.labelLarge) }
                                        )
                                    }
                                }
                                when (leftTab) {
                                    LeftTab.CHARACTERS -> CharacterLibraryPanel(
                                        sceneCharacters = uiState.project.characters,
                                        selectedCharacterId = uiState.selectedCharacterId,
                                        onAddBuiltInCharacter = { viewModel.addBuiltInCharacter(it) },
                                        onUploadCustomCharacter = { viewModel.addCustomCharacterFromUri(it) },
                                        onSelectCharacter = { viewModel.selectCharacter(it) }
                                    )
                                    LeftTab.BACKGROUNDS -> BackgroundLibraryPanel(
                                        background = uiState.project.background,
                                        isBackgroundEditMode = uiState.isBackgroundEditMode,
                                        bitmapLoader = viewModel::getBitmap,
                                        onSelectBuiltInBackground = { viewModel.selectBuiltInBackground(it) },
                                        onUploadCustomBackground = { viewModel.uploadCustomBackground(it) },
                                        onToggleBackgroundEditMode = { viewModel.setBackgroundEditMode(it) },
                                        onFitBackground = { viewModel.fitBackgroundToScene() },
                                        onUpdateBackground = { transform -> viewModel.updateBackground(true, transform) }
                                    )
                                }
                            }
                        }

                        // Center Stage Canvas
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(10.dp)
                        ) {
                            StudioCanvasStage(
                                project = uiState.project,
                                selectedCharacterId = uiState.selectedCharacterId,
                                isPlaying = uiState.isPlaying,
                                isLiveLoopingPose = uiState.isLiveLoopingPose,
                                currentTimeSec = uiState.currentTimeSec,
                                isBackgroundEditMode = uiState.isBackgroundEditMode,
                                bitmapLoader = viewModel::getBitmap,
                                onAdvancePlayback = viewModel::advancePlaybackDelta,
                                onSelectCharacter = viewModel::selectCharacter,
                                onBeginGesture = viewModel::beginCanvasGesture,
                                onEndGesture = viewModel::endCanvasGesture,
                                onMoveCharacter = { id, dx, dy ->
                                    viewModel.updateCharacterLive(id, recordUndo = false) { ch ->
                                        ch.copy(
                                            x = (ch.x + dx).coerceIn(0.05f, 0.95f),
                                            y = (ch.y + dy).coerceIn(0.25f, 0.98f)
                                        )
                                    }
                                },
                                onScaleCharacter = { id, newScale ->
                                    viewModel.updateCharacterLive(id, recordUndo = false) { ch ->
                                        ch.copy(scale = newScale)
                                    }
                                },
                                onRotateCharacter = { id, deg ->
                                    viewModel.updateCharacterLive(id, recordUndo = false) { ch ->
                                        ch.copy(rotationDeg = deg)
                                    }
                                },
                                onPanBackground = { dx, dy ->
                                    viewModel.updateBackground(recordUndo = false) { bg ->
                                        bg.copy(
                                            panX = (bg.panX + dx).coerceIn(-0.5f, 0.5f),
                                            panY = (bg.panY + dy).coerceIn(-0.5f, 0.5f)
                                        )
                                    }
                                }
                            )
                        }

                        // Right Panel: Animate / Properties / Dialogue
                        Surface(
                            color = StudioSurface,
                            modifier = Modifier
                                .width(310.dp)
                                .fillMaxHeight()
                                .border(1.dp, StudioBorder)
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                TabRow(
                                    selectedTabIndex = rightTab.ordinal,
                                    containerColor = StudioSurfaceElevated
                                ) {
                                    RightTab.entries.forEach { tab ->
                                        Tab(
                                            selected = rightTab == tab,
                                            onClick = { rightTab = tab },
                                            text = { Text(tab.label, style = MaterialTheme.typography.labelLarge) }
                                        )
                                    }
                                }
                                when (rightTab) {
                                    RightTab.ANIMATE -> CharacterAnimatePanel(
                                        selectedCharacter = selectedCharacter,
                                        allCharacters = uiState.project.characters,
                                        onSelectCharacter = { viewModel.selectCharacter(it) },
                                        onApplyAnimation = { viewModel.applyAnimationToSelected(it) },
                                        onSetEyeOverride = { viewModel.setSelectedEyeOverride(it) },
                                        onSetLeftHandPose = { viewModel.setSelectedLeftHandPose(it) },
                                        onSetRightHandPose = { viewModel.setSelectedRightHandPose(it) },
                                        onSetAnimationSpeed = { spd ->
                                            selectedCharacter?.let { ch ->
                                                viewModel.updateCharacterLive(ch.id) { it.copy(animationSpeed = spd) }
                                            }
                                        },
                                        onArrangeTwoCharactersFacing = { viewModel.arrangeTwoCharactersFacing() }
                                    )
                                    RightTab.PROPERTIES -> CharacterPropertiesPanel(
                                        selectedCharacter = selectedCharacter,
                                        onUpdateTransform = { rec, tr ->
                                            selectedCharacter?.let { ch -> viewModel.updateCharacterLive(ch.id, rec, tr) }
                                        },
                                        onFlipHorizontal = { viewModel.flipSelectedCharacter() },
                                        onBringForward = { viewModel.bringSelectedForward() },
                                        onSendBackward = { viewModel.sendSelectedBackward() },
                                        onDuplicate = { viewModel.duplicateSelectedCharacter() },
                                        onDelete = { viewModel.deleteSelectedCharacter() }
                                    )
                                    RightTab.DIALOGUE -> DialogueBuilderPanel(
                                        characters = uiState.project.characters,
                                        dialogueLines = uiState.project.dialogueLines,
                                        sceneDurationSec = uiState.project.durationSec,
                                        currentTimeSec = uiState.currentTimeSec,
                                        onAddDialogue = viewModel::addDialogueLine,
                                        onDeleteDialogue = viewModel::deleteDialogueLine,
                                        onArrangeTwoCharactersFacing = { viewModel.arrangeTwoCharactersFacing() }
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Timeline Panel
                    TimelineTracksPanel(
                        project = uiState.project,
                        selectedCharacterId = uiState.selectedCharacterId,
                        currentTimeSec = uiState.currentTimeSec,
                        isPlaying = uiState.isPlaying,
                        onPlayPause = viewModel::togglePlayPause,
                        onStop = viewModel::stopScene,
                        onReset = viewModel::resetScene,
                        onSeek = viewModel::seekTo,
                        onAdjustDuration = viewModel::setSceneDuration,
                        onAddClip = viewModel::addAnimationClip,
                        onUpdateClip = viewModel::updateAnimationClip,
                        onDeleteClip = viewModel::deleteAnimationClip
                    )
                }
            } else {
                // Mobile-Friendly Responsive Layout: Stage always visible at top + Quick Transport + Tabbed Panel below
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                ) {
                    // Always-visible 16:9 Stage Canvas
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(216.dp)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        StudioCanvasStage(
                            project = uiState.project,
                            selectedCharacterId = uiState.selectedCharacterId,
                            isPlaying = uiState.isPlaying,
                            isLiveLoopingPose = uiState.isLiveLoopingPose,
                            currentTimeSec = uiState.currentTimeSec,
                            isBackgroundEditMode = uiState.isBackgroundEditMode,
                            bitmapLoader = viewModel::getBitmap,
                            onAdvancePlayback = viewModel::advancePlaybackDelta,
                            onSelectCharacter = viewModel::selectCharacter,
                            onBeginGesture = viewModel::beginCanvasGesture,
                            onEndGesture = viewModel::endCanvasGesture,
                            onMoveCharacter = { id, dx, dy ->
                                viewModel.updateCharacterLive(id, recordUndo = false) { ch ->
                                    ch.copy(
                                        x = (ch.x + dx).coerceIn(0.05f, 0.95f),
                                        y = (ch.y + dy).coerceIn(0.25f, 0.98f)
                                    )
                                }
                            },
                            onScaleCharacter = { id, newScale ->
                                viewModel.updateCharacterLive(id, recordUndo = false) { ch ->
                                    ch.copy(scale = newScale)
                                }
                            },
                            onRotateCharacter = { id, deg ->
                                viewModel.updateCharacterLive(id, recordUndo = false) { ch ->
                                    ch.copy(rotationDeg = deg)
                                }
                            },
                            onPanBackground = { dx, dy ->
                                viewModel.updateBackground(recordUndo = false) { bg ->
                                    bg.copy(
                                        panX = (bg.panX + dx).coerceIn(-0.5f, 0.5f),
                                        panY = (bg.panY + dy).coerceIn(-0.5f, 0.5f)
                                    )
                                }
                            }
                        )
                    }

                    // Compact Transport & Scrubber Bar
                    TimelineTransportBar(
                        isPlaying = uiState.isPlaying,
                        currentTimeSec = uiState.currentTimeSec,
                        durationSec = uiState.project.durationSec,
                        onPlayPause = viewModel::togglePlayPause,
                        onStop = viewModel::stopScene,
                        onReset = viewModel::resetScene,
                        onSeek = viewModel::seekTo,
                        onAdjustDuration = viewModel::setSceneDuration
                    )

                    // Mobile Workspace Tab Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StudioSurfaceElevated)
                            .border(1.dp, StudioBorder)
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        MobileTab.entries.forEach { tab ->
                            val selected = mobileTab == tab
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (selected) ElectricViolet.copy(alpha = 0.28f) else Color.Transparent)
                                    .clickable { mobileTab = tab }
                                    .padding(vertical = 6.dp)
                                    .testTag("mobile_tab_${tab.name.lowercase()}"),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    tab.icon,
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(18.dp),
                                    tint = if (selected) SunnyCyan else TextSecondary
                                )
                                Text(
                                    tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) Color.White else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Active Tab Content Area
                    Surface(
                        color = StudioSurface,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when (mobileTab) {
                            MobileTab.CHARACTERS -> CharacterLibraryPanel(
                                sceneCharacters = uiState.project.characters,
                                selectedCharacterId = uiState.selectedCharacterId,
                                onAddBuiltInCharacter = { viewModel.addBuiltInCharacter(it) },
                                onUploadCustomCharacter = { viewModel.addCustomCharacterFromUri(it) },
                                onSelectCharacter = { viewModel.selectCharacter(it) }
                            )
                            MobileTab.BACKGROUNDS -> BackgroundLibraryPanel(
                                background = uiState.project.background,
                                isBackgroundEditMode = uiState.isBackgroundEditMode,
                                bitmapLoader = viewModel::getBitmap,
                                onSelectBuiltInBackground = { viewModel.selectBuiltInBackground(it) },
                                onUploadCustomBackground = { viewModel.uploadCustomBackground(it) },
                                onToggleBackgroundEditMode = { viewModel.setBackgroundEditMode(it) },
                                onFitBackground = { viewModel.fitBackgroundToScene() },
                                onUpdateBackground = { transform -> viewModel.updateBackground(true, transform) }
                            )
                            MobileTab.ANIMATE -> CharacterAnimatePanel(
                                selectedCharacter = selectedCharacter,
                                allCharacters = uiState.project.characters,
                                onSelectCharacter = { viewModel.selectCharacter(it) },
                                onApplyAnimation = { viewModel.applyAnimationToSelected(it) },
                                onSetEyeOverride = { viewModel.setSelectedEyeOverride(it) },
                                onSetLeftHandPose = { viewModel.setSelectedLeftHandPose(it) },
                                onSetRightHandPose = { viewModel.setSelectedRightHandPose(it) },
                                onSetAnimationSpeed = { spd ->
                                    selectedCharacter?.let { ch ->
                                        viewModel.updateCharacterLive(ch.id) { it.copy(animationSpeed = spd) }
                                    }
                                },
                                onArrangeTwoCharactersFacing = { viewModel.arrangeTwoCharactersFacing() }
                            )
                            MobileTab.PROPERTIES -> CharacterPropertiesPanel(
                                selectedCharacter = selectedCharacter,
                                onUpdateTransform = { rec, tr ->
                                    selectedCharacter?.let { ch -> viewModel.updateCharacterLive(ch.id, rec, tr) }
                                },
                                onFlipHorizontal = { viewModel.flipSelectedCharacter() },
                                onBringForward = { viewModel.bringSelectedForward() },
                                onSendBackward = { viewModel.sendSelectedBackward() },
                                onDuplicate = { viewModel.duplicateSelectedCharacter() },
                                onDelete = { viewModel.deleteSelectedCharacter() }
                            )
                            MobileTab.DIALOGUE -> DialogueBuilderPanel(
                                characters = uiState.project.characters,
                                dialogueLines = uiState.project.dialogueLines,
                                sceneDurationSec = uiState.project.durationSec,
                                currentTimeSec = uiState.currentTimeSec,
                                onAddDialogue = viewModel::addDialogueLine,
                                onDeleteDialogue = viewModel::deleteDialogueLine,
                                onArrangeTwoCharactersFacing = { viewModel.arrangeTwoCharactersFacing() }
                            )
                            MobileTab.TIMELINE -> TimelineTracksPanel(
                                project = uiState.project,
                                selectedCharacterId = uiState.selectedCharacterId,
                                currentTimeSec = uiState.currentTimeSec,
                                isPlaying = uiState.isPlaying,
                                onPlayPause = viewModel::togglePlayPause,
                                onStop = viewModel::stopScene,
                                onReset = viewModel::resetScene,
                                onSeek = viewModel::seekTo,
                                onAdjustDuration = viewModel::setSceneDuration,
                                onAddClip = viewModel::addAnimationClip,
                                onUpdateClip = viewModel::updateAnimationClip,
                                onDeleteClip = viewModel::deleteAnimationClip
                            )
                        }
                    }
                }
            }

            // Status Banner / Toast
            AnimatedVisibility(
                visible = uiState.statusBanner != null,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(12.dp)
            ) {
                uiState.statusBanner?.let { msg ->
                    Snackbar(
                        action = {
                            TextButton(onClick = viewModel::dismissBanner) {
                                Text("OK", color = SunnyCyan)
                            }
                        }
                    ) {
                        Text(msg)
                    }
                }
            }
        }
    }

    if (showProjectsDialog) {
        ProjectsManagerDialog(
            currentProjectId = uiState.project.id,
            currentProjectName = uiState.project.name,
            projects = savedProjects,
            onDismiss = { showProjectsDialog = false },
            onNewProject = viewModel::createNewProject,
            onLoadProject = viewModel::loadProject,
            onRenameProject = viewModel::renameProjectById,
            onDuplicateProject = viewModel::duplicateProjectById,
            onDeleteProject = viewModel::deleteProjectById,
            onExportJsonText = viewModel::exportCurrentProjectAsJson,
            onImportJsonText = viewModel::importProjectFromJson
        )
    }

    if (showExportDialog) {
        VideoExportDialog(
            project = uiState.project,
            exportState = uiState.exportState,
            onDismiss = { showExportDialog = false },
            onStartExport = viewModel::startVideoExport,
            onCancelExport = viewModel::cancelVideoExport,
            onResetExportState = viewModel::resetExportState
        )
    }

    if (showPreviewDialog) {
        FullScreenPreviewDialog(
            project = uiState.project,
            isPlaying = uiState.isPlaying,
            currentTimeSec = uiState.currentTimeSec,
            bitmapLoader = viewModel::getBitmap,
            onAdvancePlayback = viewModel::advancePlaybackDelta,
            onTogglePlayPause = viewModel::togglePlayPause,
            onDismiss = {
                viewModel.pauseScene()
                showPreviewDialog = false
            }
        )
    }
}

@Composable
private fun StudioTopToolbar(
    projectName: String,
    saveStatusLabel: String,
    canUndo: Boolean,
    canRedo: Boolean,
    onOpenProjects: () -> Unit,
    onSave: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onPreview: () -> Unit,
    onOpenExport: () -> Unit
) {
    Surface(
        color = StudioSurface,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .border(1.dp, StudioBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // App Logo Badge
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Brush.linearGradient(listOf(ElectricViolet, CoralPink))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.MovieCreation,
                    contentDescription = "Cartoon Motion Studio",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(8.dp))

            // Project Name + Status (Tap to open Projects Manager)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenProjects)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
                    .testTag("projects_button")
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = projectName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Default.FolderOpen,
                        contentDescription = "Open Projects",
                        modifier = Modifier.size(14.dp),
                        tint = SunnyCyan
                    )
                }
                Text(
                    text = saveStatusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (saveStatusLabel.contains("Unsaved")) CoralPink else EmeraldMint
                )
            }

            IconButton(
                onClick = onSave,
                modifier = Modifier.size(40.dp).testTag("save_project_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = "Save Project", tint = SunnyCyan, modifier = Modifier.size(20.dp))
            }
            IconButton(
                onClick = onUndo,
                enabled = canUndo,
                modifier = Modifier.size(38.dp).testTag("undo_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (canUndo) Color.White else TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onRedo,
                enabled = canRedo,
                modifier = Modifier.size(38.dp).testTag("redo_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (canRedo) Color.White else TextSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(
                onClick = onPreview,
                modifier = Modifier.size(38.dp).testTag("preview_button")
            ) {
                Icon(Icons.Default.PlayCircle, contentDescription = "Preview Scene", tint = Color.White, modifier = Modifier.size(22.dp))
            }

            Button(
                onClick = onOpenExport,
                colors = ButtonDefaults.buttonColors(containerColor = CoralPink),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("export_video_button")
            ) {
                Icon(Icons.Default.VideoFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
