package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import com.example.model.CartoonProjectData

object SceneRenderer {

    fun drawScene(
        canvas: Canvas,
        width: Int,
        height: Int,
        project: CartoonProjectData,
        timeSec: Float,
        isPlaying: Boolean,
        useTimeline: Boolean = true,
        bitmapLoader: (String) -> Bitmap?
    ) {
        if (width <= 0 || height <= 0) return

        // 1. Always render background behind all characters when lockedBehindCharacters is true (default)
        if (project.background.lockedBehindCharacters) {
            BackgroundRenderer.drawBackground(
                canvas = canvas,
                width = width,
                height = height,
                background = project.background,
                bitmapLoader = bitmapLoader
            )
        }

        // 2. Render characters sorted by zOrder
        val sortedChars = project.characters.sortedBy { it.zOrder }
        val w = width.toFloat()
        val h = height.toFloat()

        for (char in sortedChars) {
            val pose = AnimationEvaluator.evaluatePose(
                character = char,
                timeSec = timeSec,
                isPlaying = isPlaying,
                clips = project.animationClips,
                dialogueLines = project.dialogueLines,
                useTimeline = useTimeline
            )
            CharacterRenderer.drawCharacter(
                canvas = canvas,
                canvasWidth = w,
                canvasHeight = h,
                character = char,
                pose = pose,
                bitmapLoader = bitmapLoader
            )
        }

        // If user explicitly unchecked lockedBehindCharacters, draw translucent overlay bg
        if (!project.background.lockedBehindCharacters) {
            BackgroundRenderer.drawBackground(
                canvas = canvas,
                width = width,
                height = height,
                background = project.background,
                bitmapLoader = bitmapLoader
            )
        }

        // 3. Render active dialogue speech bubbles on top
        val activeDialogues = project.dialogueLines.filter {
            timeSec >= it.startSec && timeSec <= it.endSec
        }
        for (dlg in activeDialogues) {
            val speaker = sortedChars.firstOrNull { it.id == dlg.characterId } ?: continue
            CharacterRenderer.drawSpeechBubble(
                canvas = canvas,
                canvasWidth = w,
                canvasHeight = h,
                character = speaker,
                text = dlg.text
            )
        }
    }
}
