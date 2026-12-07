package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AppDatabase
import com.example.data.MediaStorageHelper
import com.example.data.ProjectRepository
import com.example.data.ProjectSummary
import com.example.export.VideoExportEngine
import com.example.export.VideoExportProgress
import com.example.export.VideoExportRequest
import com.example.export.VideoExportResult
import com.example.model.AnimationClip
import com.example.model.AnimationType
import com.example.model.BackgroundFitMode
import com.example.model.BackgroundTemplate
import com.example.model.CartoonProjectData
import com.example.model.CharacterTemplate
import com.example.model.DialogueLine
import com.example.model.ExportResolution
import com.example.model.ExportScope
import com.example.model.EyeOverride
import com.example.model.HandPose
import com.example.model.SceneBackground
import com.example.model.SceneCharacter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Exporting(val progress: VideoExportProgress) : ExportUiState
    data class Success(val result: VideoExportResult) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

data class StudioUiState(
    val project: CartoonProjectData = CartoonProjectData(characters = emptyList()),
    val selectedCharacterId: String? = null,
    val isPlaying: Boolean = false,
    val isLiveLoopingPose: Boolean = true,
    val currentTimeSec: Float = 0f,
    val isBackgroundEditMode: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val lastSavedLabel: String = "Auto-saved",
    val statusBanner: String? = null,
    val exportState: ExportUiState = ExportUiState.Idle,
    val isInitialized: Boolean = false
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val mediaStorage = MediaStorageHelper(application)
    private val dao = AppDatabase.getInstance(application).cartoonProjectDao()
    private val repository = ProjectRepository(dao, mediaStorage)

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val savedProjects: StateFlow<List<ProjectSummary>> = repository.allProjectSummaries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val undoStack = ArrayDeque<CartoonProjectData>()
    private val redoStack = ArrayDeque<CartoonProjectData>()
    private var autoSaveJob: Job? = null
    private var exportJob: Job? = null
    private var gestureSnapshot: CartoonProjectData? = null

    init {
        viewModelScope.launch {
            val loaded = repository.loadOrCreateInitialProject()
            _uiState.update {
                it.copy(
                    project = loaded,
                    selectedCharacterId = loaded.characters.firstOrNull()?.id,
                    isInitialized = true,
                    hasUnsavedChanges = false,
                    lastSavedLabel = "Loaded"
                )
            }
        }
    }

    fun getBitmap(path: String): Bitmap? = mediaStorage.getBitmap(path)

    fun dismissBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }

    private fun showBanner(msg: String) {
        _uiState.update { it.copy(statusBanner = msg) }
    }

    private fun commitProjectChange(
        recordUndo: Boolean = true,
        transform: (CartoonProjectData) -> CartoonProjectData
    ) {
        val prev = _uiState.value.project
        val next = transform(prev)
        if (prev == next) return
        if (recordUndo) {
            undoStack.addLast(prev)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
        }
        _uiState.update {
            it.copy(
                project = next,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                hasUnsavedChanges = true
            )
        }
        scheduleAutoSave()
    }

    fun beginCanvasGesture() {
        if (gestureSnapshot == null) {
            gestureSnapshot = _uiState.value.project
        }
    }

    fun endCanvasGesture() {
        val snap = gestureSnapshot ?: return
        gestureSnapshot = null
        if (snap != _uiState.value.project) {
            undoStack.addLast(snap)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
            _uiState.update {
                it.copy(
                    canUndo = undoStack.isNotEmpty(),
                    canRedo = redoStack.isNotEmpty(),
                    hasUnsavedChanges = true
                )
            }
            scheduleAutoSave()
        }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_uiState.value.project)
        _uiState.update {
            val selId = it.selectedCharacterId?.takeIf { id -> prev.characters.any { c -> c.id == id } }
                ?: prev.characters.firstOrNull()?.id
            it.copy(
                project = prev,
                selectedCharacterId = selId,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                hasUnsavedChanges = true
            )
        }
        scheduleAutoSave()
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_uiState.value.project)
        _uiState.update {
            val selId = it.selectedCharacterId?.takeIf { id -> next.characters.any { c -> c.id == id } }
                ?: next.characters.firstOrNull()?.id
            it.copy(
                project = next,
                selectedCharacterId = selId,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                hasUnsavedChanges = true
            )
        }
        scheduleAutoSave()
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(900L)
            val saved = repository.saveProject(_uiState.value.project)
            _uiState.update {
                it.copy(
                    project = saved,
                    hasUnsavedChanges = false,
                    lastSavedLabel = "Auto-saved"
                )
            }
        }
    }

    fun saveProjectNow() {
        autoSaveJob?.cancel()
        viewModelScope.launch {
            val saved = repository.saveProject(_uiState.value.project)
            _uiState.update {
                it.copy(
                    project = saved,
                    hasUnsavedChanges = false,
                    lastSavedLabel = "Saved",
                    statusBanner = "Project \"${saved.name}\" saved"
                )
            }
        }
    }

    // Playback Controls
    fun togglePlayPause() {
        _uiState.update { state ->
            if (state.isPlaying) {
                state.copy(isPlaying = false)
            } else {
                val startT = if (state.currentTimeSec >= state.project.durationSec - 0.05f) 0f else state.currentTimeSec
                state.copy(isPlaying = true, isLiveLoopingPose = true, currentTimeSec = startT)
            }
        }
    }

    fun playScene() {
        _uiState.update { state ->
            val startT = if (state.currentTimeSec >= state.project.durationSec - 0.05f) 0f else state.currentTimeSec
            state.copy(isPlaying = true, isLiveLoopingPose = true, currentTimeSec = startT)
        }
    }

    fun pauseScene() {
        _uiState.update { it.copy(isPlaying = false) }
    }

    fun stopScene() {
        _uiState.update { it.copy(isPlaying = false, isLiveLoopingPose = false, currentTimeSec = 0f) }
    }

    fun resetScene() {
        _uiState.update { it.copy(isPlaying = false, isLiveLoopingPose = true, currentTimeSec = 0f) }
    }

    fun seekTo(timeSec: Float) {
        val dur = _uiState.value.project.durationSec.coerceAtLeast(1f)
        _uiState.update {
            it.copy(currentTimeSec = timeSec.coerceIn(0f, dur))
        }
    }

    fun advancePlaybackDelta(deltaSec: Float) {
        _uiState.update { state ->
            if (!state.isPlaying) return@update state
            val dur = state.project.durationSec.coerceAtLeast(1f)
            val nextT = state.currentTimeSec + deltaSec
            if (nextT >= dur) {
                state.copy(currentTimeSec = 0f)
            } else {
                state.copy(currentTimeSec = nextT)
            }
        }
    }

    // Character Library & Manipulation
    fun selectCharacter(id: String?) {
        _uiState.update { it.copy(selectedCharacterId = id, isBackgroundEditMode = false) }
    }

    fun setBackgroundEditMode(enabled: Boolean) {
        _uiState.update { it.copy(isBackgroundEditMode = enabled) }
    }

    fun addBuiltInCharacter(template: CharacterTemplate) {
        val existingCount = _uiState.value.project.characters.size
        val nextX = when (existingCount % 4) {
            0 -> 0.34f
            1 -> 0.66f
            2 -> 0.50f
            else -> 0.22f
        }
        val maxZ = (_uiState.value.project.characters.maxOfOrNull { it.zOrder } ?: -1) + 1
        val newChar = SceneCharacter(
            id = UUID.randomUUID().toString(),
            name = template.displayName,
            templateId = template.id,
            x = nextX,
            y = 0.87f,
            scale = 1.0f,
            flipX = existingCount % 2 == 1,
            zOrder = maxZ,
            defaultAnimation = AnimationType.IDLE
        )
        commitProjectChange { p ->
            p.copy(characters = p.characters + newChar)
        }
        _uiState.update {
            it.copy(
                selectedCharacterId = newChar.id,
                isBackgroundEditMode = false,
                isLiveLoopingPose = true,
                statusBanner = "Added ${template.displayName} to scene"
            )
        }
    }

    fun addCustomCharacterFromUri(uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) {
                mediaStorage.importUriToInternalPng(uri, "char")
            }
            if (path == null) {
                showBanner("Could not load selected PNG/WEBP image")
                return@launch
            }
            val maxZ = (_uiState.value.project.characters.maxOfOrNull { it.zOrder } ?: -1) + 1
            val newChar = SceneCharacter(
                id = UUID.randomUUID().toString(),
                name = "Custom Prop",
                isCustomImage = true,
                customImagePath = path,
                x = 0.5f,
                y = 0.86f,
                scale = 1.0f,
                zOrder = maxZ,
                defaultAnimation = AnimationType.IDLE
            )
            commitProjectChange { p ->
                p.copy(characters = p.characters + newChar)
            }
            _uiState.update {
                it.copy(
                    selectedCharacterId = newChar.id,
                    isBackgroundEditMode = false,
                    statusBanner = "Custom character image added"
                )
            }
        }
    }

    fun updateCharacterLive(id: String, recordUndo: Boolean = true, transform: (SceneCharacter) -> SceneCharacter) {
        commitProjectChange(recordUndo = recordUndo) { p ->
            p.copy(characters = p.characters.map { if (it.id == id) transform(it) else it })
        }
    }

    fun flipSelectedCharacter() {
        val id = _uiState.value.selectedCharacterId ?: return
        updateCharacterLive(id) { it.copy(flipX = !it.flipX) }
    }

    fun bringSelectedForward() {
        val id = _uiState.value.selectedCharacterId ?: return
        commitProjectChange { p ->
            val sorted = p.characters.sortedBy { it.zOrder }.toMutableList()
            val idx = sorted.indexOfFirst { it.id == id }
            if (idx in 0 until sorted.lastIndex) {
                val tmp = sorted[idx]
                sorted[idx] = sorted[idx + 1]
                sorted[idx + 1] = tmp
            }
            p.copy(characters = sorted.mapIndexed { i, c -> c.copy(zOrder = i) })
        }
    }

    fun sendSelectedBackward() {
        val id = _uiState.value.selectedCharacterId ?: return
        commitProjectChange { p ->
            val sorted = p.characters.sortedBy { it.zOrder }.toMutableList()
            val idx = sorted.indexOfFirst { it.id == id }
            if (idx > 0) {
                val tmp = sorted[idx]
                sorted[idx] = sorted[idx - 1]
                sorted[idx - 1] = tmp
            }
            p.copy(characters = sorted.mapIndexed { i, c -> c.copy(zOrder = i) })
        }
    }

    fun duplicateSelectedCharacter() {
        val id = _uiState.value.selectedCharacterId ?: return
        val source = _uiState.value.project.characters.firstOrNull { it.id == id } ?: return
        val maxZ = (_uiState.value.project.characters.maxOfOrNull { it.zOrder } ?: 0) + 1
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            name = "${source.name} 2",
            x = (source.x + 0.12f).coerceIn(0.1f, 0.9f),
            zOrder = maxZ
        )
        commitProjectChange { p -> p.copy(characters = p.characters + copy) }
        _uiState.update { it.copy(selectedCharacterId = copy.id, statusBanner = "Duplicated ${source.name}") }
    }

    fun deleteSelectedCharacter() {
        val id = _uiState.value.selectedCharacterId ?: return
        commitProjectChange { p ->
            val remaining = p.characters.filterNot { it.id == id }
            p.copy(
                characters = remaining,
                animationClips = p.animationClips.filterNot { it.characterId == id },
                dialogueLines = p.dialogueLines.filterNot { it.characterId == id }
            )
        }
        val nextSel = _uiState.value.project.characters.firstOrNull()?.id
        _uiState.update { it.copy(selectedCharacterId = nextSel) }
    }

    fun arrangeTwoCharactersFacing() {
        val chars = _uiState.value.project.characters
        if (chars.size < 2) {
            showBanner("Add at least 2 characters to arrange a conversation")
            return
        }
        val first = chars[0]
        val second = chars[1]
        commitProjectChange { p ->
            p.copy(
                characters = p.characters.map { ch ->
                    when (ch.id) {
                        first.id -> ch.copy(x = 0.32f, y = 0.87f, flipX = false, rotationDeg = 0f)
                        second.id -> ch.copy(x = 0.68f, y = 0.87f, flipX = true, rotationDeg = 0f)
                        else -> ch
                    }
                }
            )
        }
        showBanner("Positioned ${first.name} & ${second.name} facing each other")
    }

    // Animation Controls
    fun applyAnimationToSelected(animation: AnimationType) {
        val id = _uiState.value.selectedCharacterId ?: return
        updateCharacterLive(id) { it.copy(defaultAnimation = animation) }
        _uiState.update {
            it.copy(
                isLiveLoopingPose = animation != AnimationType.STOPPED
            )
        }
    }

    fun setSelectedEyeOverride(eyeOverride: EyeOverride) {
        val id = _uiState.value.selectedCharacterId ?: return
        updateCharacterLive(id) { it.copy(eyeOverride = eyeOverride) }
    }

    fun setSelectedLeftHandPose(pose: HandPose) {
        val id = _uiState.value.selectedCharacterId ?: return
        updateCharacterLive(id) { it.copy(leftHandPose = pose) }
        _uiState.update { it.copy(isLiveLoopingPose = true) }
    }

    fun setSelectedRightHandPose(pose: HandPose) {
        val id = _uiState.value.selectedCharacterId ?: return
        updateCharacterLive(id) { it.copy(rightHandPose = pose) }
        _uiState.update { it.copy(isLiveLoopingPose = true) }
    }

    // Background Controls
    fun selectBuiltInBackground(template: BackgroundTemplate) {
        commitProjectChange { p ->
            p.copy(
                background = p.background.copy(
                    isCustomImage = false,
                    templateId = template.id,
                    scale = 1.0f,
                    panX = 0f,
                    panY = 0f,
                    cropLeft = 0f,
                    cropTop = 0f,
                    cropRight = 1f,
                    cropBottom = 1f
                )
            )
        }
        showBanner("Background set to ${template.displayName}")
    }

    fun uploadCustomBackground(uri: Uri) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) {
                mediaStorage.importUriToInternalPng(uri, "bg")
            }
            if (path == null) {
                showBanner("Could not load selected background image")
                return@launch
            }
            commitProjectChange { p ->
                p.copy(
                    background = SceneBackground(
                        isCustomImage = true,
                        customImagePath = path,
                        fitMode = BackgroundFitMode.COVER,
                        brightness = 1.0f,
                        opacity = 1.0f,
                        lockedBehindCharacters = true
                    )
                )
            }
            showBanner("Custom background applied")
        }
    }

    fun updateBackground(recordUndo: Boolean = true, transform: (SceneBackground) -> SceneBackground) {
        commitProjectChange(recordUndo = recordUndo) { p ->
            p.copy(background = transform(p.background))
        }
    }

    fun fitBackgroundToScene() {
        updateBackground {
            it.copy(
                scale = 1.0f,
                panX = 0f,
                panY = 0f,
                cropLeft = 0f,
                cropTop = 0f,
                cropRight = 1f,
                cropBottom = 1f,
                fitMode = BackgroundFitMode.CONTAIN
            )
        }
        showBanner("Background fitted to 16:9 scene")
    }

    // Timeline & Dialogue Clips
    fun setSceneDuration(durationSec: Float) {
        val clamped = durationSec.coerceIn(2f, 60f)
        commitProjectChange { p -> p.copy(durationSec = clamped) }
        if (_uiState.value.currentTimeSec > clamped) {
            seekTo(clamped)
        }
    }

    fun addAnimationClip(characterId: String, animation: AnimationType, startSec: Float, endSec: Float) {
        val maxDur = _uiState.value.project.durationSec
        val s = startSec.coerceIn(0f, (maxDur - 0.3f).coerceAtLeast(0f))
        val e = endSec.coerceIn(s + 0.3f, maxDur)
        val clip = AnimationClip(
            characterId = characterId,
            animation = animation,
            startSec = s,
            endSec = e
        )
        commitProjectChange { p -> p.copy(animationClips = p.animationClips + clip) }
        showBanner("Added ${animation.label} clip")
    }

    fun updateAnimationClip(updated: AnimationClip) {
        val maxDur = _uiState.value.project.durationSec
        val s = updated.startSec.coerceIn(0f, (maxDur - 0.2f).coerceAtLeast(0f))
        val e = updated.endSec.coerceIn(s + 0.2f, maxDur)
        val clean = updated.copy(startSec = s, endSec = e)
        commitProjectChange { p ->
            p.copy(animationClips = p.animationClips.map { if (it.id == clean.id) clean else it })
        }
    }

    fun deleteAnimationClip(clipId: String) {
        commitProjectChange { p ->
            p.copy(animationClips = p.animationClips.filterNot { it.id == clipId })
        }
    }

    fun addDialogueLine(characterId: String, text: String, startSec: Float, endSec: Float) {
        if (text.isBlank()) return
        val maxDur = _uiState.value.project.durationSec
        val s = startSec.coerceIn(0f, (maxDur - 0.4f).coerceAtLeast(0f))
        val e = endSec.coerceIn(s + 0.4f, maxDur)
        val line = DialogueLine(
            characterId = characterId,
            text = text.trim(),
            startSec = s,
            endSec = e,
            autoTalkAnimation = true
        )
        commitProjectChange { p -> p.copy(dialogueLines = p.dialogueLines + line) }
        showBanner("Added dialogue bubble")
    }

    fun deleteDialogueLine(lineId: String) {
        commitProjectChange { p ->
            p.copy(dialogueLines = p.dialogueLines.filterNot { it.id == lineId })
        }
    }

    // Project Management (Room + JSON)
    fun renameCurrentProject(newName: String) {
        val clean = newName.trim().ifEmpty { "Untitled Cartoon" }
        commitProjectChange { p -> p.copy(name = clean) }
        saveProjectNow()
    }

    fun createNewProject(name: String = "New Cartoon Scene") {
        undoStack.clear()
        redoStack.clear()
        val fresh = CartoonProjectData(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifEmpty { "New Cartoon Scene" },
            durationSec = 8.0f,
            background = SceneBackground(templateId = BackgroundTemplate.PARK.id),
            characters = listOf(
                SceneCharacter(
                    id = UUID.randomUUID().toString(),
                    name = "Leo",
                    templateId = CharacterTemplate.LEO.id,
                    x = 0.5f,
                    y = 0.87f,
                    defaultAnimation = AnimationType.IDLE
                )
            )
        )
        viewModelScope.launch {
            val saved = repository.saveProject(fresh)
            _uiState.update {
                it.copy(
                    project = saved,
                    selectedCharacterId = saved.characters.firstOrNull()?.id,
                    isPlaying = false,
                    currentTimeSec = 0f,
                    canUndo = false,
                    canRedo = false,
                    hasUnsavedChanges = false,
                    lastSavedLabel = "Saved",
                    statusBanner = "Created \"${saved.name}\""
                )
            }
        }
    }

    fun loadProject(id: String) {
        viewModelScope.launch {
            val loaded = repository.loadProjectById(id) ?: return@launch
            undoStack.clear()
            redoStack.clear()
            _uiState.update {
                it.copy(
                    project = loaded,
                    selectedCharacterId = loaded.characters.firstOrNull()?.id,
                    isPlaying = false,
                    currentTimeSec = 0f,
                    canUndo = false,
                    canRedo = false,
                    hasUnsavedChanges = false,
                    lastSavedLabel = "Loaded",
                    statusBanner = "Loaded \"${loaded.name}\""
                )
            }
        }
    }

    fun renameProjectById(id: String, newName: String) {
        viewModelScope.launch {
            val renamed = repository.renameProject(id, newName) ?: return@launch
            if (_uiState.value.project.id == id) {
                _uiState.update { it.copy(project = renamed, statusBanner = "Renamed to \"${renamed.name}\"") }
            }
        }
    }

    fun duplicateProjectById(id: String) {
        viewModelScope.launch {
            val copy = repository.duplicateProject(id) ?: return@launch
            showBanner("Duplicated as \"${copy.name}\"")
        }
    }

    fun deleteProjectById(id: String) {
        viewModelScope.launch {
            repository.deleteProject(id)
            if (_uiState.value.project.id == id) {
                val next = repository.loadOrCreateInitialProject()
                _uiState.update {
                    it.copy(
                        project = next,
                        selectedCharacterId = next.characters.firstOrNull()?.id,
                        currentTimeSec = 0f,
                        isPlaying = false
                    )
                }
            }
            showBanner("Project deleted")
        }
    }

    fun exportCurrentProjectAsJson(): String {
        return repository.exportPortableJson(_uiState.value.project)
    }

    fun importProjectFromJson(jsonText: String) {
        viewModelScope.launch {
            val imported = repository.importPortableJson(jsonText)
            if (imported == null) {
                showBanner("Invalid Cartoon Motion Studio JSON file")
                return@launch
            }
            undoStack.clear()
            redoStack.clear()
            _uiState.update {
                it.copy(
                    project = imported,
                    selectedCharacterId = imported.characters.firstOrNull()?.id,
                    isPlaying = false,
                    currentTimeSec = 0f,
                    canUndo = false,
                    canRedo = false,
                    hasUnsavedChanges = false,
                    statusBanner = "Imported \"${imported.name}\""
                )
            }
        }
    }

    // HD MP4 Video Export
    fun startVideoExport(
        resolution: ExportResolution,
        fps: Int,
        durationSec: Float,
        scope: ExportScope
    ) {
        if (exportJob?.isActive == true) return
        _uiState.update {
            it.copy(
                isPlaying = false,
                exportState = ExportUiState.Exporting(
                    VideoExportProgress(0, (durationSec * fps).toInt().coerceAtLeast(1), 0f, "Starting export...")
                )
            )
        }
        exportJob = viewModelScope.launch {
            try {
                val res = VideoExportEngine.exportToMp4(
                    context = getApplication(),
                    request = VideoExportRequest(
                        project = _uiState.value.project,
                        resolution = resolution,
                        fps = fps,
                        durationSec = durationSec,
                        scope = scope,
                        currentTimeSec = _uiState.value.currentTimeSec
                    ),
                    bitmapLoader = { path -> mediaStorage.getBitmap(path) },
                    onProgress = { prog ->
                        _uiState.update { state ->
                            state.copy(exportState = ExportUiState.Exporting(prog))
                        }
                    }
                )
                _uiState.update { it.copy(exportState = ExportUiState.Success(res)) }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        exportState = ExportUiState.Error(
                            t.message ?: "Video export failed. Please try 720p HD or restart export."
                        )
                    )
                }
            }
        }
    }

    fun cancelVideoExport() {
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(exportState = ExportUiState.Idle) }
    }

    fun resetExportState() {
        _uiState.update { it.copy(exportState = ExportUiState.Idle) }
    }
}
