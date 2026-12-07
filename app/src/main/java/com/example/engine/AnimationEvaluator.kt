package com.example.engine

import com.example.model.AnimationClip
import com.example.model.AnimationType
import com.example.model.DialogueLine
import com.example.model.EyeOverride
import com.example.model.HandPose
import com.example.model.SceneCharacter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Deterministic pose computed for a rigged cartoon character at a given time.
 * All angles are in degrees where 0 = neutral hanging down for limbs / upright for head & torso.
 */
data class CharacterPose(
    val bodyOffsetX: Float = 0f,
    val bodyOffsetY: Float = 0f,
    val hipsDropY: Float = 0f,
    val torsoLeanDeg: Float = 0f,
    val headBobY: Float = 0f,
    val headTiltDeg: Float = 0f,
    val headTurnX: Float = 0f,
    val gazeX: Float = 0f,
    val eyeOpenLeft: Float = 1f,
    val eyeOpenRight: Float = 1f,
    val mouthOpen: Float = 0f,
    val mouthSmile: Float = 0.7f,
    val leftShoulderDeg: Float = 8f,
    val leftElbowDeg: Float = -10f,
    val rightShoulderDeg: Float = -8f,
    val rightElbowDeg: Float = 10f,
    val leftHipDeg: Float = 0f,
    val leftKneeDeg: Float = 0f,
    val rightHipDeg: Float = 0f,
    val rightKneeDeg: Float = 0f,
    val activeAnimation: AnimationType = AnimationType.IDLE
)

object AnimationEvaluator {

    fun resolveAnimationAtTime(
        character: SceneCharacter,
        timeSec: Float,
        clips: List<AnimationClip>,
        dialogueLines: List<DialogueLine>,
        useTimeline: Boolean
    ): Pair<AnimationType, Float> {
        val activeDialogue = if (useTimeline) {
            dialogueLines.firstOrNull {
                it.characterId == character.id && timeSec >= it.startSec && timeSec <= it.endSec
            }
        } else null

        val activeClip = if (useTimeline) {
            clips.lastOrNull {
                it.characterId == character.id && timeSec >= it.startSec && timeSec <= it.endSec
            }
        } else null

        val anim = when {
            activeClip != null -> activeClip.animation
            activeDialogue?.autoTalkAnimation == true -> AnimationType.TALK
            else -> character.defaultAnimation
        }
        val localTime = if (activeClip != null) {
            (timeSec - activeClip.startSec).coerceAtLeast(0f)
        } else {
            timeSec.coerceAtLeast(0f)
        }
        return anim to localTime
    }

    fun evaluatePose(
        character: SceneCharacter,
        timeSec: Float,
        isPlaying: Boolean,
        clips: List<AnimationClip>,
        dialogueLines: List<DialogueLine>,
        useTimeline: Boolean = true
    ): CharacterPose {
        val (animation, localTime) = resolveAnimationAtTime(
            character = character,
            timeSec = timeSec,
            clips = clips,
            dialogueLines = dialogueLines,
            useTimeline = useTimeline
        )

        val t = if (animation == AnimationType.STOPPED) {
            0f
        } else {
            localTime * character.animationSpeed.coerceIn(0.3f, 2.5f)
        }

        val activeDialogue = if (useTimeline) {
            dialogueLines.firstOrNull {
                it.characterId == character.id && timeSec >= it.startSec && timeSec <= it.endSec
            }
        } else null

        // Natural blink cycle (blinks every ~3.4s for ~0.16s)
        val blinkCycle = t % 3.4f
        val autoBlinkOpen = if (blinkCycle in 3.10f..3.26f) {
            val p = (blinkCycle - 3.10f) / 0.16f
            abs(p * 2f - 1f).coerceIn(0f, 1f)
        } else {
            1f
        }

        var pose = when (animation) {
            AnimationType.STOPPED -> CharacterPose(
                eyeOpenLeft = 1f,
                eyeOpenRight = 1f,
                activeAnimation = AnimationType.STOPPED
            )

            AnimationType.IDLE -> {
                val breath = sin(t * 2.2f)
                CharacterPose(
                    bodyOffsetY = breath * 2.2f,
                    headBobY = breath * 1.4f,
                    headTiltDeg = sin(t * 1.1f) * 2.2f,
                    leftShoulderDeg = 10f + breath * 2.5f,
                    leftElbowDeg = -14f - breath * 2f,
                    rightShoulderDeg = -10f - breath * 2.5f,
                    rightElbowDeg = 14f + breath * 2f,
                    eyeOpenLeft = autoBlinkOpen,
                    eyeOpenRight = autoBlinkOpen,
                    mouthSmile = 0.75f,
                    activeAnimation = AnimationType.IDLE
                )
            }

            AnimationType.WALK -> {
                val w = t * 5.6f
                val stride = sin(w)
                val oppStride = sin(w + PI.toFloat())
                val bounce = abs(sin(w)) * 8f
                CharacterPose(
                    bodyOffsetY = -bounce,
                    torsoLeanDeg = 4f,
                    headBobY = -abs(sin(w)) * 2.5f,
                    headTiltDeg = sin(w * 0.5f) * 2.5f,
                    leftHipDeg = stride * 34f,
                    leftKneeDeg = max(0f, -cos(w) * 32f),
                    rightHipDeg = oppStride * 34f,
                    rightKneeDeg = max(0f, -cos(w + PI.toFloat()) * 32f),
                    leftShoulderDeg = oppStride * 30f,
                    leftElbowDeg = -20f - max(0f, oppStride * 20f),
                    rightShoulderDeg = stride * 30f,
                    rightElbowDeg = 20f + max(0f, stride * 20f),
                    eyeOpenLeft = autoBlinkOpen,
                    eyeOpenRight = autoBlinkOpen,
                    mouthSmile = 0.7f,
                    activeAnimation = AnimationType.WALK
                )
            }

            AnimationType.RUN -> {
                val w = t * 10.5f
                val stride = sin(w)
                val oppStride = sin(w + PI.toFloat())
                val bounce = abs(sin(w)) * 14f
                CharacterPose(
                    bodyOffsetY = -bounce,
                    torsoLeanDeg = 15f,
                    headBobY = -abs(sin(w)) * 3.5f,
                    headTiltDeg = -4f,
                    leftHipDeg = stride * 52f,
                    leftKneeDeg = max(0f, -cos(w) * 58f + 12f),
                    rightHipDeg = oppStride * 52f,
                    rightKneeDeg = max(0f, -cos(w + PI.toFloat()) * 58f + 12f),
                    leftShoulderDeg = oppStride * 54f - 10f,
                    leftElbowDeg = -68f,
                    rightShoulderDeg = stride * 54f + 10f,
                    rightElbowDeg = 68f,
                    eyeOpenLeft = autoBlinkOpen,
                    eyeOpenRight = autoBlinkOpen,
                    mouthSmile = 0.45f,
                    mouthOpen = 0.22f,
                    activeAnimation = AnimationType.RUN
                )
            }

            AnimationType.JUMP -> {
                // Smooth 1.25s jump loop: 0..0.22 crouch, 0.22..0.95 airborne parabola, 0.95..1.25 land
                val cycle = (t % 1.25f) / 1.25f
                when {
                    cycle < 0.18f -> {
                        val p = sin((cycle / 0.18f) * (PI / 2f).toFloat())
                        CharacterPose(
                            hipsDropY = p * 22f,
                            torsoLeanDeg = p * 10f,
                            leftHipDeg = -p * 30f,
                            leftKneeDeg = p * 54f,
                            rightHipDeg = -p * 30f,
                            rightKneeDeg = p * 54f,
                            leftShoulderDeg = p * 35f,
                            leftElbowDeg = -35f,
                            rightShoulderDeg = -p * 35f,
                            rightElbowDeg = 35f,
                            eyeOpenLeft = autoBlinkOpen,
                            eyeOpenRight = autoBlinkOpen,
                            activeAnimation = AnimationType.JUMP
                        )
                    }
                    cycle < 0.82f -> {
                        val airP = (cycle - 0.18f) / 0.64f
                        val arc = sin(airP * PI.toFloat())
                        CharacterPose(
                            bodyOffsetY = -arc * 88f,
                            torsoLeanDeg = (0.5f - airP) * 10f,
                            leftHipDeg = -arc * 22f,
                            leftKneeDeg = arc * 38f,
                            rightHipDeg = arc * 16f,
                            rightKneeDeg = arc * 26f,
                            leftShoulderDeg = 132f * arc + 14f,
                            leftElbowDeg = -28f,
                            rightShoulderDeg = -132f * arc - 14f,
                            rightElbowDeg = 28f,
                            eyeOpenLeft = 1f,
                            eyeOpenRight = 1f,
                            mouthOpen = 0.35f * arc,
                            mouthSmile = 0.95f,
                            activeAnimation = AnimationType.JUMP
                        )
                    }
                    else -> {
                        val landP = 1f - ((cycle - 0.82f) / 0.18f)
                        CharacterPose(
                            hipsDropY = landP * 18f,
                            torsoLeanDeg = landP * 8f,
                            leftHipDeg = -landP * 24f,
                            leftKneeDeg = landP * 44f,
                            rightHipDeg = -landP * 24f,
                            rightKneeDeg = landP * 44f,
                            leftShoulderDeg = landP * 22f + 8f,
                            rightShoulderDeg = -landP * 22f - 8f,
                            eyeOpenLeft = autoBlinkOpen,
                            eyeOpenRight = autoBlinkOpen,
                            activeAnimation = AnimationType.JUMP
                        )
                    }
                }
            }

            AnimationType.SIT -> {
                val breath = sin(t * 2f)
                CharacterPose(
                    hipsDropY = 48f,
                    bodyOffsetY = breath * 1.2f,
                    torsoLeanDeg = -3f,
                    leftHipDeg = -76f,
                    leftKneeDeg = 82f,
                    rightHipDeg = -72f,
                    rightKneeDeg = 78f,
                    leftShoulderDeg = 18f + breath * 2f,
                    leftElbowDeg = -46f,
                    rightShoulderDeg = -18f - breath * 2f,
                    rightElbowDeg = 46f,
                    eyeOpenLeft = autoBlinkOpen,
                    eyeOpenRight = autoBlinkOpen,
                    mouthSmile = 0.7f,
                    activeAnimation = AnimationType.SIT
                )
            }

            AnimationType.STAND_UP -> {
                // Smooth 1.5s stand-up transition from seated to upright, holding upright
                val p = min(1f, t / 1.2f)
                val smooth = p * p * (3f - 2f * p)
                val inv = 1f - smooth
                CharacterPose(
                    hipsDropY = inv * 48f,
                    torsoLeanDeg = sin(smooth * PI.toFloat()) * 14f,
                    leftHipDeg = -inv * 76f,
                    leftKneeDeg = inv * 82f,
                    rightHipDeg = -inv * 72f,
                    rightKneeDeg = inv * 78f,
                    leftShoulderDeg = 12f + sin(smooth * PI.toFloat()) * 20f,
                    leftElbowDeg = -28f * inv - 12f,
                    rightShoulderDeg = -12f - sin(smooth * PI.toFloat()) * 20f,
                    rightElbowDeg = 28f * inv + 12f,
                    eyeOpenLeft = autoBlinkOpen,
                    eyeOpenRight = autoBlinkOpen,
                    mouthSmile = 0.8f,
                    activeAnimation = AnimationType.STAND_UP
                )
            }

            AnimationType.TALK -> {
                // Varied mouth open/close cadence without requiring voice audio
                val syllable = (abs(sin(t * 11.5f)) * 0.65f + abs(sin(t * 17.3f)) * 0.35f)
                    .coerceIn(0.05f, 1f)
                val gesture = sin(t * 3.1f)
                CharacterPose(
                    bodyOffsetY = sin(t * 2.6f) * 2.0f,
                    headBobY = sin(t * 5.2f) * 2.5f,
                    headTiltDeg = sin(t * 2.4f) * 5.5f,
                    mouthOpen = if (isPlaying || timeSec > 0f) syllable else 0.45f,
                    mouthSmile = 0.65f,
                    leftShoulderDeg = 20f + gesture * 16f,
                    leftElbowDeg = -55f - gesture * 18f,
                    rightShoulderDeg = -22f + sin(t * 3.8f) * 18f,
                    rightElbowDeg = 58f + sin(t * 3.8f) * 16f,
                    eyeOpenLeft = autoBlinkOpen,
                    eyeOpenRight = autoBlinkOpen,
                    activeAnimation = AnimationType.TALK
                )
            }

            AnimationType.HAND_WAVE -> {
                val wave = sin(t * 7.5f)
                CharacterPose(
                    bodyOffsetY = sin(t * 2.5f) * 2f,
                    headTiltDeg = -6f + wave * 3f,
                    leftShoulderDeg = 12f,
                    leftElbowDeg = -14f,
                    rightShoulderDeg = -138f + wave * 12f,
                    rightElbowDeg = -36f + wave * 26f,
                    eyeOpenLeft = autoBlinkOpen,
                    eyeOpenRight = autoBlinkOpen,
                    mouthSmile = 0.95f,
                    activeAnimation = AnimationType.HAND_WAVE
                )
            }

            AnimationType.HAND_GESTURE -> {
                val g1 = sin(t * 4.2f)
                val g2 = cos(t * 3.1f)
                CharacterPose(
                    bodyOffsetY = sin(t * 2.4f) * 2f,
                    headTiltDeg = g1 * 4f,
                    leftShoulderDeg = 38f + g1 * 24f,
                    leftElbowDeg = -64f - g2 * 22f,
                    rightShoulderDeg = -46f + g2 * 26f,
                    rightElbowDeg = 68f + g1 * 20f,
                    eyeOpenLeft = autoBlinkOpen,
                    eyeOpenRight = autoBlinkOpen,
                    mouthSmile = 0.78f,
                    activeAnimation = AnimationType.HAND_GESTURE
                )
            }

            AnimationType.BLINK_EYES -> {
                val fastBlink = (t % 1.1f)
                val eyeOpen = if (fastBlink in 0.40f..0.62f) {
                    abs(((fastBlink - 0.40f) / 0.22f) * 2f - 1f)
                } else 1f
                CharacterPose(
                    bodyOffsetY = sin(t * 2f) * 1.5f,
                    eyeOpenLeft = eyeOpen,
                    eyeOpenRight = eyeOpen,
                    activeAnimation = AnimationType.BLINK_EYES
                )
            }

            AnimationType.LOOK_LEFT -> {
                val smoothLook = sin(min(1f, t * 2.5f) * (PI / 2f).toFloat())
                val lookAmt = if (t == 0f) 1f else smoothLook
                CharacterPose(
                    headTurnX = -lookAmt * 8f,
                    headTiltDeg = -lookAmt * 4f,
                    gazeX = -lookAmt * 0.9f,
                    eyeOpenLeft = autoBlinkOpen,
                    eyeOpenRight = autoBlinkOpen,
                    activeAnimation = AnimationType.LOOK_LEFT
                )
            }

            AnimationType.LOOK_RIGHT -> {
                val smoothLook = sin(min(1f, t * 2.5f) * (PI / 2f).toFloat())
                val lookAmt = if (t == 0f) 1f else smoothLook
                CharacterPose(
                    headTurnX = lookAmt * 8f,
                    headTiltDeg = lookAmt * 4f,
                    gazeX = lookAmt * 0.9f,
                    eyeOpenLeft = autoBlinkOpen,
                    eyeOpenRight = autoBlinkOpen,
                    activeAnimation = AnimationType.LOOK_RIGHT
                )
            }

            AnimationType.HEAD_NOD -> {
                val nod = sin(t * 6.0f)
                CharacterPose(
                    bodyOffsetY = sin(t * 2f) * 1.4f,
                    headBobY = nod * 6.5f,
                    headTiltDeg = nod * 5f,
                    eyeOpenLeft = autoBlinkOpen,
                    eyeOpenRight = autoBlinkOpen,
                    mouthSmile = 0.8f,
                    activeAnimation = AnimationType.HEAD_NOD
                )
            }

            AnimationType.HEAD_SHAKE -> {
                val shake = sin(t * 7.2f)
                CharacterPose(
                    headTurnX = shake * 8.5f,
                    headTiltDeg = -shake * 5f,
                    gazeX = -shake * 0.35f,
                    eyeOpenLeft = autoBlinkOpen,
                    eyeOpenRight = autoBlinkOpen,
                    mouthSmile = 0.35f,
                    activeAnimation = AnimationType.HEAD_SHAKE
                )
            }
        }

        // Apply active dialogue talk mouth if dialogue is active and autoTalkAnimation is enabled
        if (activeDialogue != null && activeDialogue.autoTalkAnimation && animation != AnimationType.TALK) {
            val syllable = (abs(sin(t * 11.5f)) * 0.65f + abs(sin(t * 17.3f)) * 0.35f)
                .coerceIn(0.1f, 1f)
            pose = pose.copy(mouthOpen = max(pose.mouthOpen, syllable))
        }

        // Apply manual Eye Override buttons (Open Eyes / Close Eyes)
        pose = when (character.eyeOverride) {
            EyeOverride.AUTO -> pose
            EyeOverride.OPEN -> pose.copy(eyeOpenLeft = 1f, eyeOpenRight = 1f)
            EyeOverride.CLOSED -> pose.copy(eyeOpenLeft = 0f, eyeOpenRight = 0f)
        }

        // Apply independent Left Hand Pose override
        pose = when (character.leftHandPose) {
            HandPose.AUTO -> pose
            HandPose.REST -> pose.copy(leftShoulderDeg = 10f, leftElbowDeg = -10f)
            HandPose.RAISE -> pose.copy(leftShoulderDeg = 135f, leftElbowDeg = -20f)
            HandPose.WAVE -> {
                val w = sin(t * 7.5f)
                pose.copy(leftShoulderDeg = 138f + w * 12f, leftElbowDeg = 32f + w * 24f)
            }
            HandPose.POINT -> pose.copy(leftShoulderDeg = 78f, leftElbowDeg = -12f)
        }

        // Apply independent Right Hand Pose override
        pose = when (character.rightHandPose) {
            HandPose.AUTO -> pose
            HandPose.REST -> pose.copy(rightShoulderDeg = -10f, rightElbowDeg = 10f)
            HandPose.RAISE -> pose.copy(rightShoulderDeg = -135f, rightElbowDeg = 20f)
            HandPose.WAVE -> {
                val w = sin(t * 7.5f)
                pose.copy(rightShoulderDeg = -138f + w * 12f, rightElbowDeg = -32f + w * 24f)
            }
            HandPose.POINT -> pose.copy(rightShoulderDeg = -78f, rightElbowDeg = 12f)
        }

        return pose
    }
}
