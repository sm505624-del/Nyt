package com.example

import com.example.data.ProjectSerializer
import com.example.engine.AnimationEvaluator
import com.example.model.AnimationClip
import com.example.model.AnimationType
import com.example.model.BackgroundTemplate
import com.example.model.CharacterTemplate
import com.example.model.DialogueLine
import com.example.model.ExportResolution
import com.example.model.EyeOverride
import com.example.model.HandPose
import com.example.model.SceneCharacter
import com.example.model.createDefaultStarterProject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class StudioLogicUnitTest {

    @Test
    fun `libraries contain expected built-in characters and backgrounds`() {
        assertTrue(CharacterTemplate.entries.size >= 3)
        assertTrue(BackgroundTemplate.entries.size >= 10)
        val bgNames = BackgroundTemplate.entries.map { it.displayName }.toSet()
        listOf(
            "Bedroom", "Living Room", "School", "Classroom", "Street",
            "Park", "Garden", "Office", "City", "Studio"
        ).forEach { required ->
            assertTrue("Missing background: $required", bgNames.contains(required))
        }
        assertEquals(1280, ExportResolution.HD_720P.width)
        assertEquals(720, ExportResolution.HD_720P.height)
        assertEquals(1920, ExportResolution.FHD_1080P.width)
        assertEquals(1080, ExportResolution.FHD_1080P.height)
    }

    @Test
    fun `all 14 character animations and overrides evaluate cleanly`() {
        val baseChar = SceneCharacter(id = "leo_1", templateId = CharacterTemplate.LEO.id)

        for (anim in AnimationType.entries) {
            val pose = AnimationEvaluator.evaluatePose(
                character = baseChar.copy(defaultAnimation = anim),
                timeSec = 0.35f,
                isPlaying = true,
                clips = emptyList(),
                dialogueLines = emptyList(),
                useTimeline = false
            )
            assertFalseNaN(pose.bodyOffsetY)
            assertFalseNaN(pose.leftHipDeg)
            assertFalseNaN(pose.rightShoulderDeg)
        }

        // Walk alternates left and right legs
        val walkPose = AnimationEvaluator.evaluatePose(
            baseChar.copy(defaultAnimation = AnimationType.WALK),
            timeSec = 0.25f,
            isPlaying = true,
            clips = emptyList(),
            dialogueLines = emptyList(),
            useTimeline = false
        )
        assertTrue(abs(walkPose.leftHipDeg - walkPose.rightHipDeg) > 10f)

        // Run leans forward more than walk
        val runPose = AnimationEvaluator.evaluatePose(
            baseChar.copy(defaultAnimation = AnimationType.RUN),
            timeSec = 0.25f,
            isPlaying = true,
            clips = emptyList(),
            dialogueLines = emptyList(),
            useTimeline = false
        )
        assertTrue(runPose.torsoLeanDeg > walkPose.torsoLeanDeg)

        // Jump moves character upward
        val jumpAir = AnimationEvaluator.evaluatePose(
            baseChar.copy(defaultAnimation = AnimationType.JUMP),
            timeSec = 0.625f,
            isPlaying = true,
            clips = emptyList(),
            dialogueLines = emptyList(),
            useTimeline = false
        )
        assertTrue(jumpAir.bodyOffsetY < -30f)

        // Talk opens mouth without voice audio
        val talkPose = AnimationEvaluator.evaluatePose(
            baseChar.copy(defaultAnimation = AnimationType.TALK),
            timeSec = 0.14f,
            isPlaying = true,
            clips = emptyList(),
            dialogueLines = emptyList(),
            useTimeline = false
        )
        assertTrue(talkPose.mouthOpen > 0.15f)

        // Eye open / close overrides
        val closedEyes = AnimationEvaluator.evaluatePose(
            baseChar.copy(eyeOverride = EyeOverride.CLOSED),
            timeSec = 0.2f,
            isPlaying = true,
            clips = emptyList(),
            dialogueLines = emptyList(),
            useTimeline = false
        )
        assertEquals(0f, closedEyes.eyeOpenLeft, 0.001f)
        assertEquals(0f, closedEyes.eyeOpenRight, 0.001f)

        // Look left vs right gaze
        val lookLeft = AnimationEvaluator.evaluatePose(
            baseChar.copy(defaultAnimation = AnimationType.LOOK_LEFT),
            timeSec = 1.0f,
            isPlaying = true,
            clips = emptyList(),
            dialogueLines = emptyList(),
            useTimeline = false
        )
        val lookRight = AnimationEvaluator.evaluatePose(
            baseChar.copy(defaultAnimation = AnimationType.LOOK_RIGHT),
            timeSec = 1.0f,
            isPlaying = true,
            clips = emptyList(),
            dialogueLines = emptyList(),
            useTimeline = false
        )
        assertTrue(lookLeft.gazeX < -0.5f && lookRight.gazeX > 0.5f)

        // Independent left & right hand controls
        val handPose = AnimationEvaluator.evaluatePose(
            baseChar.copy(leftHandPose = HandPose.RAISE, rightHandPose = HandPose.REST),
            timeSec = 0.5f,
            isPlaying = true,
            clips = emptyList(),
            dialogueLines = emptyList(),
            useTimeline = false
        )
        assertTrue(handPose.leftShoulderDeg > 100f)
        assertTrue(abs(handPose.rightShoulderDeg) < 20f)
    }

    @Test
    fun `two character timeline clips and dialogue lines evaluate independently`() {
        val c1 = SceneCharacter(id = "c1", name = "Leo", templateId = CharacterTemplate.LEO.id)
        val c2 = SceneCharacter(id = "c2", name = "Maya", templateId = CharacterTemplate.MAYA.id)
        val clips = listOf(
            AnimationClip(id = "a1", characterId = "c1", animation = AnimationType.JUMP, startSec = 1.0f, endSec = 3.0f),
            AnimationClip(id = "a2", characterId = "c2", animation = AnimationType.SIT, startSec = 0.5f, endSec = 4.0f)
        )
        val dialogues = listOf(
            DialogueLine(id = "d1", characterId = "c2", text = "Hello!", startSec = 1.2f, endSec = 2.8f, autoTalkAnimation = true)
        )

        val pose1 = AnimationEvaluator.evaluatePose(c1, timeSec = 1.625f, isPlaying = true, clips = clips, dialogueLines = dialogues, useTimeline = true)
        val pose2 = AnimationEvaluator.evaluatePose(c2, timeSec = 1.625f, isPlaying = true, clips = clips, dialogueLines = dialogues, useTimeline = true)

        assertEquals(AnimationType.JUMP, pose1.activeAnimation)
        assertEquals(AnimationType.SIT, pose2.activeAnimation)
        assertTrue(pose2.hipsDropY > 30f)
        assertTrue(pose2.mouthOpen > 0.05f)
    }

    @Test
    fun `project json serialization preserves characters animations backgrounds and timeline`() {
        val starter = createDefaultStarterProject()
        val json = ProjectSerializer.toJson(starter)
        val decoded = ProjectSerializer.fromJson(json)
        assertNotNull(decoded)
        assertEquals(starter.name, decoded?.name)
        assertEquals(starter.characters.size, decoded?.characters?.size)
        assertEquals(starter.animationClips.size, decoded?.animationClips?.size)
        assertEquals(starter.dialogueLines.size, decoded?.dialogueLines?.size)
        assertEquals(starter.background.templateId, decoded?.background?.templateId)
    }

    private fun assertFalseNaN(value: Float) {
        assertTrue(!value.isNaN() && !value.isInfinite())
    }
}
