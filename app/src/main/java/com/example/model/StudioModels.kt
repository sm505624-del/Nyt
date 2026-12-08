package com.example.model

import com.squareup.moshi.JsonClass
import java.util.UUID

enum class CharacterTemplate(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val accentColorHex: Long
) {
    LEO(
        id = "leo",
        displayName = "Leo",
        subtitle = "Stylish teen • Spiky black hair & hoodie",
        accentColorHex = 0xFFFF6B57
    ),
    MAYA(
        id = "maya",
        displayName = "Maya",
        subtitle = "Modern girl • Sleek bob & cozy cardigan",
        accentColorHex = 0xFF7C5CFF
    ),
    BOBO(
        id = "bobo",
        displayName = "Bobo",
        subtitle = "Comedy guy • Curly pompadour & suspenders",
        accentColorHex = 0xFF22D3EE
    ),
    ZARA(
        id = "zara",
        displayName = "Zara",
        subtitle = "Creative artist • Twin buns & denim jacket",
        accentColorHex = 0xFFFBBF24
    );

    companion object {
        fun fromId(id: String): CharacterTemplate =
            entries.firstOrNull { it.id == id } ?: LEO
    }
}

enum class BackgroundTemplate(
    val id: String,
    val displayName: String,
    val category: String,
    val previewColorHex: Long
) {
    BEDROOM("bedroom", "Bedroom", "Indoor", 0xFF3E4C7A),
    LIVING_ROOM("living_room", "Living Room", "Indoor", 0xFF6B4E3D),
    SCHOOL("school", "School", "Indoor", 0xFF5D6D7E),
    CLASSROOM("classroom", "Classroom", "Indoor", 0xFF2E5B4E),
    STREET("street", "Street", "Outdoor", 0xFF3B5C8F),
    PARK("park", "Park", "Outdoor", 0xFF4CA66B),
    GARDEN("garden", "Garden", "Outdoor", 0xFF57A773),
    OFFICE("office", "Office", "Indoor", 0xFF445572),
    CITY("city", "City", "Outdoor", 0xFF2D3A6E),
    STUDIO("studio", "Studio", "Stage", 0xFF2A2F4A),
    CAFE("cafe", "Cafe", "Indoor", 0xFF7A4B3A);

    companion object {
        fun fromId(id: String): BackgroundTemplate =
            entries.firstOrNull { it.id == id }
                ?: when (id) {
                    "city_street" -> STREET
                    else -> PARK
                }
    }
}

enum class AnimationType(val label: String, val category: String) {
    IDLE("Idle", "Pose"),
    WALK("Walk", "Locomotion"),
    RUN("Run", "Locomotion"),
    JUMP("Jump", "Action"),
    SIT("Sit", "Pose"),
    STAND_UP("Stand Up", "Pose"),
    TALK("Talk", "Acting"),
    HAND_WAVE("Hand Wave", "Hands"),
    HAND_GESTURE("Hand Gesture", "Hands"),
    BLINK_EYES("Blink Eyes", "Face"),
    LOOK_LEFT("Look Left", "Face"),
    LOOK_RIGHT("Look Right", "Face"),
    HEAD_NOD("Head Nod", "Head"),
    HEAD_SHAKE("Head Shake", "Head"),
    STOPPED("Stop", "Control")
}

enum class EyeOverride(val label: String) {
    AUTO("Auto Blink"),
    OPEN("Open Eyes"),
    CLOSED("Close Eyes")
}

enum class HandPose(val label: String) {
    AUTO("Auto"),
    REST("Rest"),
    RAISE("Raise"),
    WAVE("Wave"),
    POINT("Point")
}

enum class BackgroundFitMode(val label: String) {
    COVER("Fill / Crop"),
    CONTAIN("Fit Scene"),
    STRETCH("Stretch")
}

enum class ExportResolution(val label: String, val width: Int, val height: Int, val bitrate: Int) {
    HD_720P("720p HD (1280x720)", 1280, 720, 5_500_000),
    FHD_1080P("1080p Full HD (1920x1080)", 1920, 1080, 9_500_000)
}

enum class ExportScope(val label: String) {
    TIMELINE("Full Timeline"),
    CURRENT_SCENE("Current Scene")
}

@JsonClass(generateAdapter = true)
data class SceneCharacter(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Leo",
    val isCustomImage: Boolean = false,
    val templateId: String = CharacterTemplate.LEO.id,
    val customImagePath: String? = null,
    val customImageBase64: String? = null,
    /** Normalized center X position on the 16:9 stage [0..1] */
    val x: Float = 0.5f,
    /** Normalized foot/ground Y position on the 16:9 stage [0..1] */
    val y: Float = 0.86f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val flipX: Boolean = false,
    val zOrder: Int = 0,
    val defaultAnimation: AnimationType = AnimationType.IDLE,
    val eyeOverride: EyeOverride = EyeOverride.AUTO,
    val leftHandPose: HandPose = HandPose.AUTO,
    val rightHandPose: HandPose = HandPose.AUTO,
    val animationSpeed: Float = 1.0f
)

@JsonClass(generateAdapter = true)
data class SceneBackground(
    val isCustomImage: Boolean = false,
    val templateId: String = BackgroundTemplate.PARK.id,
    val customImagePath: String? = null,
    val customImageBase64: String? = null,
    val scale: Float = 1.0f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val fitMode: BackgroundFitMode = BackgroundFitMode.COVER,
    val brightness: Float = 1.0f,
    val opacity: Float = 1.0f,
    val lockedBehindCharacters: Boolean = true
)

@JsonClass(generateAdapter = true)
data class AnimationClip(
    val id: String = UUID.randomUUID().toString(),
    val characterId: String,
    val animation: AnimationType,
    val startSec: Float,
    val endSec: Float
)

@JsonClass(generateAdapter = true)
data class DialogueLine(
    val id: String = UUID.randomUUID().toString(),
    val characterId: String,
    val text: String,
    val startSec: Float,
    val endSec: Float,
    val autoTalkAnimation: Boolean = true
)

@JsonClass(generateAdapter = true)
data class CartoonProjectData(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Coffee Chat Episode 1",
    val durationSec: Float = 8.0f,
    val fps: Int = 30,
    val background: SceneBackground = SceneBackground(templateId = BackgroundTemplate.CAFE.id),
    val characters: List<SceneCharacter> = emptyList(),
    val animationClips: List<AnimationClip> = emptyList(),
    val dialogueLines: List<DialogueLine> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

fun createDefaultStarterProject(): CartoonProjectData {
    val leoId = "char_leo_starter"
    val mayaId = "char_maya_starter"
    return CartoonProjectData(
        id = UUID.randomUUID().toString(),
        name = "Cafe Hangout Scene",
        durationSec = 8.0f,
        fps = 30,
        background = SceneBackground(templateId = BackgroundTemplate.CAFE.id),
        characters = listOf(
            SceneCharacter(
                id = leoId,
                name = "Leo",
                templateId = CharacterTemplate.LEO.id,
                x = 0.34f,
                y = 0.87f,
                scale = 1.0f,
                flipX = false,
                zOrder = 0,
                defaultAnimation = AnimationType.TALK
            ),
            SceneCharacter(
                id = mayaId,
                name = "Maya",
                templateId = CharacterTemplate.MAYA.id,
                x = 0.66f,
                y = 0.87f,
                scale = 1.0f,
                flipX = true,
                zOrder = 1,
                defaultAnimation = AnimationType.HEAD_NOD
            )
        ),
        animationClips = listOf(
            AnimationClip(
                id = "clip_1",
                characterId = leoId,
                animation = AnimationType.TALK,
                startSec = 0.0f,
                endSec = 3.5f
            ),
            AnimationClip(
                id = "clip_2",
                characterId = mayaId,
                animation = AnimationType.HEAD_NOD,
                startSec = 0.5f,
                endSec = 3.5f
            ),
            AnimationClip(
                id = "clip_3",
                characterId = mayaId,
                animation = AnimationType.TALK,
                startSec = 3.8f,
                endSec = 7.2f
            ),
            AnimationClip(
                id = "clip_4",
                characterId = leoId,
                animation = AnimationType.HAND_WAVE,
                startSec = 6.0f,
                endSec = 8.0f
            )
        ),
        dialogueLines = listOf(
            DialogueLine(
                id = "dlg_1",
                characterId = leoId,
                text = "Hey Maya! Ready to animate our first episode?",
                startSec = 0.2f,
                endSec = 3.4f,
                autoTalkAnimation = true
            ),
            DialogueLine(
                id = "dlg_2",
                characterId = mayaId,
                text = "Yes! Let's export it in 1080p MP4 when we're done!",
                startSec = 3.8f,
                endSec = 7.4f,
                autoTalkAnimation = true
            )
        ),
        updatedAt = System.currentTimeMillis()
    )
}
