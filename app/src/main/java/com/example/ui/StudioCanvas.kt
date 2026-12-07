package com.example.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.CharacterRenderer
import com.example.engine.SceneRenderer
import com.example.model.CartoonProjectData
import com.example.model.SceneCharacter
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.SunnyCyan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private enum class DragHandleMode {
    NONE,
    MOVE_CHARACTER,
    RESIZE_CORNER,
    ROTATE_HANDLE,
    PAN_BACKGROUND
}

@Composable
fun StudioCanvasStage(
    project: CartoonProjectData,
    selectedCharacterId: String?,
    isPlaying: Boolean,
    isLiveLoopingPose: Boolean,
    currentTimeSec: Float,
    isBackgroundEditMode: Boolean,
    previewClean: Boolean = false,
    bitmapLoader: (String) -> Bitmap?,
    onAdvancePlayback: (Float) -> Unit,
    onSelectCharacter: (String?) -> Unit,
    onBeginGesture: () -> Unit,
    onEndGesture: () -> Unit,
    onMoveCharacter: (String, Float, Float) -> Unit,
    onScaleCharacter: (String, Float) -> Unit,
    onRotateCharacter: (String, Float) -> Unit,
    onPanBackground: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var liveClockSec by remember { mutableFloatStateOf(0f) }

    val playingLatest by rememberUpdatedState(isPlaying)
    val loopingLatest by rememberUpdatedState(isLiveLoopingPose)

    // 60 FPS continuous animation clock using withFrameNanos (Compose requestAnimationFrame equivalent)
    LaunchedEffect(Unit) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val dt = ((frameNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    if (playingLatest) {
                        onAdvancePlayback(dt)
                        liveClockSec += dt
                    } else if (loopingLatest) {
                        liveClockSec += dt
                    }
                }
                lastNs = frameNs
            }
        }
    }

    val renderTimeSec = if (isPlaying) {
        currentTimeSec
    } else if (isLiveLoopingPose) {
        if (currentTimeSec > 0.02f) currentTimeSec else liveClockSec
    } else {
        currentTimeSec
    }

    val useTimeline = isPlaying || currentTimeSec > 0.02f

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian),
        contentAlignment = Alignment.Center
    ) {
        val projectLatest by rememberUpdatedState(project)
        val selectedIdLatest by rememberUpdatedState(selectedCharacterId)
        val bgModeLatest by rememberUpdatedState(isBackgroundEditMode)

        var activeHandle by remember { mutableStateOf(DragHandleMode.NONE) }
        var dragTargetCharId by remember { mutableStateOf<String?>(null) }
        var initialScale by remember { mutableFloatStateOf(1f) }
        var initialDist by remember { mutableFloatStateOf(1f) }

        Box(
            modifier = Modifier
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .border(1.5.dp, Color(0xFF2B314A), RoundedCornerShape(12.dp))
                .testTag("animation_stage_canvas")
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(previewClean) {
                        if (previewClean) return@pointerInput
                        detectTapGestures { offset ->
                            if (bgModeLatest) return@detectTapGestures
                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val hitChar = hitTestCharacter(
                                projectLatest.characters,
                                offset,
                                w,
                                h
                            )
                            onSelectCharacter(hitChar?.id)
                        }
                    }
                    .pointerInput(previewClean) {
                        if (previewClean) return@pointerInput
                        detectDragGestures(
                            onDragStart = { startOffset ->
                                onBeginGesture()
                                val w = size.width.toFloat()
                                val h = size.height.toFloat()
                                if (bgModeLatest) {
                                    activeHandle = DragHandleMode.PAN_BACKGROUND
                                    return@detectDragGestures
                                }

                                val currentSel = projectLatest.characters
                                    .firstOrNull { it.id == selectedIdLatest }

                                if (currentSel != null) {
                                    val bounds = CharacterRenderer.getCharacterBoundsPx(currentSel, w, h)
                                    val center = Offset(bounds.centerX(), bounds.centerY())
                                    val rotHandle = rotatePoint(
                                        Offset(bounds.centerX(), bounds.top - 32f),
                                        center,
                                        currentSel.rotationDeg
                                    )
                                    if (hypot(startOffset.x - rotHandle.x, startOffset.y - rotHandle.y) <= 36f) {
                                        activeHandle = DragHandleMode.ROTATE_HANDLE
                                        dragTargetCharId = currentSel.id
                                        return@detectDragGestures
                                    }

                                    val corners = listOf(
                                        Offset(bounds.left, bounds.top),
                                        Offset(bounds.right, bounds.top),
                                        Offset(bounds.left, bounds.bottom),
                                        Offset(bounds.right, bounds.bottom)
                                    ).map { rotatePoint(it, center, currentSel.rotationDeg) }

                                    if (corners.any { hypot(startOffset.x - it.x, startOffset.y - it.y) <= 34f }) {
                                        activeHandle = DragHandleMode.RESIZE_CORNER
                                        dragTargetCharId = currentSel.id
                                        initialScale = currentSel.scale
                                        initialDist = hypot(startOffset.x - center.x, startOffset.y - center.y)
                                            .coerceAtLeast(24f)
                                        return@detectDragGestures
                                    }
                                }

                                val hitChar = hitTestCharacter(projectLatest.characters, startOffset, w, h)
                                if (hitChar != null) {
                                    onSelectCharacter(hitChar.id)
                                    activeHandle = DragHandleMode.MOVE_CHARACTER
                                    dragTargetCharId = hitChar.id
                                } else {
                                    activeHandle = DragHandleMode.NONE
                                    dragTargetCharId = null
                                }
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                val h = size.height.toFloat().coerceAtLeast(1f)

                                when (activeHandle) {
                                    DragHandleMode.PAN_BACKGROUND -> {
                                        onPanBackground(dragAmount.x / w, dragAmount.y / h)
                                    }
                                    DragHandleMode.MOVE_CHARACTER -> {
                                        val id = dragTargetCharId ?: return@detectDragGestures
                                        onMoveCharacter(id, dragAmount.x / w, dragAmount.y / h)
                                    }
                                    DragHandleMode.RESIZE_CORNER -> {
                                        val id = dragTargetCharId ?: return@detectDragGestures
                                        val ch = projectLatest.characters.firstOrNull { it.id == id } ?: return@detectDragGestures
                                        val bounds = CharacterRenderer.getCharacterBoundsPx(ch, w, h)
                                        val center = Offset(bounds.centerX(), bounds.centerY())
                                        val distNow = hypot(
                                            change.position.x - center.x,
                                            change.position.y - center.y
                                        ).coerceAtLeast(16f)
                                        val newScale = (initialScale * (distNow / initialDist)).coerceIn(0.3f, 2.5f)
                                        onScaleCharacter(id, newScale)
                                    }
                                    DragHandleMode.ROTATE_HANDLE -> {
                                        val id = dragTargetCharId ?: return@detectDragGestures
                                        val ch = projectLatest.characters.firstOrNull { it.id == id } ?: return@detectDragGestures
                                        val bounds = CharacterRenderer.getCharacterBoundsPx(ch, w, h)
                                        val center = Offset(bounds.centerX(), bounds.centerY())
                                        val angleRad = atan2(
                                            change.position.y - center.y,
                                            change.position.x - center.x
                                        )
                                        val deg = Math.toDegrees(angleRad.toDouble()).toFloat() + 90f
                                        val normalizedDeg = ((deg + 180f) % 360f + 360f) % 360f - 180f
                                        onRotateCharacter(id, normalizedDeg)
                                    }
                                    DragHandleMode.NONE -> Unit
                                }
                            },
                            onDragEnd = {
                                activeHandle = DragHandleMode.NONE
                                dragTargetCharId = null
                                onEndGesture()
                            },
                            onDragCancel = {
                                activeHandle = DragHandleMode.NONE
                                dragTargetCharId = null
                                onEndGesture()
                            }
                        )
                    }
            ) {
                val w = size.width.toInt()
                val h = size.height.toInt()
                drawIntoCanvas { canvas ->
                    SceneRenderer.drawScene(
                        canvas = canvas.nativeCanvas,
                        width = w,
                        height = h,
                        project = project,
                        timeSec = renderTimeSec,
                        isPlaying = isPlaying || isLiveLoopingPose,
                        useTimeline = useTimeline,
                        bitmapLoader = bitmapLoader
                    )
                }

                // Draw selection bounding box, 4 corner resize handles, and top rotation handle
                if (!previewClean && !isBackgroundEditMode) {
                    val selChar = project.characters.firstOrNull { it.id == selectedCharacterId }
                    if (selChar != null) {
                        val b = CharacterRenderer.getCharacterBoundsPx(selChar, size.width, size.height)
                        val center = Offset(b.centerX(), b.centerY())
                        val tl = rotatePoint(Offset(b.left, b.top), center, selChar.rotationDeg)
                        val tr = rotatePoint(Offset(b.right, b.top), center, selChar.rotationDeg)
                        val br = rotatePoint(Offset(b.right, b.bottom), center, selChar.rotationDeg)
                        val bl = rotatePoint(Offset(b.left, b.bottom), center, selChar.rotationDeg)
                        val topMid = rotatePoint(Offset(b.centerX(), b.top), center, selChar.rotationDeg)
                        val rotHandle = rotatePoint(Offset(b.centerX(), b.top - 32f), center, selChar.rotationDeg)

                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        val outlineStroke = Stroke(width = 3f, pathEffect = dashEffect)
                        val path = androidx.compose.ui.graphics.Path().apply {
                            moveTo(tl.x, tl.y)
                            lineTo(tr.x, tr.y)
                            lineTo(br.x, br.y)
                            lineTo(bl.x, bl.y)
                            close()
                        }
                        drawPath(path = path, color = SunnyCyan, style = outlineStroke)
                        drawLine(color = AmberGold, start = topMid, end = rotHandle, strokeWidth = 3f)

                        // Rotation handle
                        drawCircle(color = AmberGold, radius = 12f, center = rotHandle)
                        drawCircle(color = Color.White, radius = 6f, center = rotHandle)

                        // 4 Corner resize handles
                        for (corner in listOf(tl, tr, br, bl)) {
                            drawRect(
                                color = ElectricViolet,
                                topLeft = Offset(corner.x - 10f, corner.y - 10f),
                                size = Size(20f, 20f)
                            )
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(corner.x - 10f, corner.y - 10f),
                                size = Size(20f, 20f),
                                style = Stroke(width = 2.5f)
                            )
                        }
                    }
                }
            }

            if (isBackgroundEditMode && !previewClean) {
                Surface(
                    color = ElectricViolet.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "Drag canvas to move background",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

private fun rotatePoint(point: Offset, pivot: Offset, degrees: Float): Offset {
    if (degrees == 0f) return point
    val rad = Math.toRadians(degrees.toDouble())
    val cosA = cos(rad).toFloat()
    val sinA = sin(rad).toFloat()
    val dx = point.x - pivot.x
    val dy = point.y - pivot.y
    return Offset(
        pivot.x + dx * cosA - dy * sinA,
        pivot.y + dx * sinA + dy * cosA
    )
}

private fun hitTestCharacter(
    characters: List<SceneCharacter>,
    tap: Offset,
    width: Float,
    height: Float
): SceneCharacter? {
    val sortedDesc = characters.sortedByDescending { it.zOrder }
    for (ch in sortedDesc) {
        val b = CharacterRenderer.getCharacterBoundsPx(ch, width, height)
        val center = Offset(b.centerX(), b.centerY())
        val unrotated = rotatePoint(tap, center, -ch.rotationDeg)
        if (unrotated.x >= b.left - 14f &&
            unrotated.x <= b.right + 14f &&
            unrotated.y >= b.top - 14f &&
            unrotated.y <= b.bottom + 14f
        ) {
            return ch
        }
    }
    return null
}
