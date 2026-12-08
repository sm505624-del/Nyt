package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AnimationType
import com.example.model.DialogueLine
import com.example.model.EyeOverride
import com.example.model.HandPose
import com.example.model.SceneCharacter
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralPink
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.SunnyCyan
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CharacterAnimatePanel(
    selectedCharacter: SceneCharacter?,
    allCharacters: List<SceneCharacter>,
    onSelectCharacter: (String) -> Unit,
    onApplyAnimation: (AnimationType) -> Unit,
    onSetEyeOverride: (EyeOverride) -> Unit,
    onSetLeftHandPose: (HandPose) -> Unit,
    onSetRightHandPose: (HandPose) -> Unit,
    onSetAnimationSpeed: (Float) -> Unit,
    onArrangeTwoCharactersFacing: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (allCharacters.size >= 2) {
            OutlinedButton(
                onClick = onArrangeTwoCharactersFacing,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("face_each_other_button")
            ) {
                Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(18.dp), tint = SunnyCyan)
                Spacer(Modifier.width(8.dp))
                Text("Face 2 Characters Toward Each Other")
            }
        }

        if (allCharacters.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                allCharacters.forEach { ch ->
                    FilterChip(
                        selected = ch.id == selectedCharacter?.id,
                        onClick = { onSelectCharacter(ch.id) },
                        label = { Text(ch.name) }
                    )
                }
            }
        }

        if (selectedCharacter == null) {
            EmptySelectionCard("Tap any character on the canvas or add one from the Characters tab to animate.")
            return
        }

        if (selectedCharacter.isCustomImage) {
            Card(
                colors = CardDefaults.cardColors(containerColor = StudioSurfaceElevated),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "${selectedCharacter.name} is an uploaded PNG/WEBP prop. Use Properties to move, resize, rotate, and flip it, or add a built-in character for full limb & face rigging.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(12.dp)
                )
            }
            return
        }

        // Main Animation Actions + Stop Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Animate ${selectedCharacter.name}",
                style = MaterialTheme.typography.titleSmall
            )
            OutlinedButton(
                onClick = { onApplyAnimation(AnimationType.STOPPED) },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError),
                modifier = Modifier.testTag("stop_animation_button")
            ) {
                Icon(Icons.Default.StopCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Stop Anim")
            }
        }

        val actionAnims = AnimationType.entries.filter { it != AnimationType.STOPPED }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            actionAnims.forEach { anim ->
                val isActive = selectedCharacter.defaultAnimation == anim
                FilterChip(
                    selected = isActive,
                    onClick = { onApplyAnimation(anim) },
                    label = { Text(anim.label, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricViolet,
                        selectedLabelColor = Color.White
                    ),
                    modifier = Modifier.testTag("anim_btn_${anim.name.lowercase()}")
                )
            }
        }

        // Eye Controls (Open / Close / Auto Blink)
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurfaceElevated),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp), tint = SunnyCyan)
                    Spacer(Modifier.width(6.dp))
                    Text("Eye Controls", style = MaterialTheme.typography.titleSmall)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EyeOverride.entries.forEach { eye ->
                        FilterChip(
                            selected = selectedCharacter.eyeOverride == eye,
                            onClick = { onSetEyeOverride(eye) },
                            label = { Text(eye.label, style = MaterialTheme.typography.labelMedium) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("eye_btn_${eye.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Independent Left & Right Hand Controls
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurfaceElevated),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PanTool, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberGold)
                    Spacer(Modifier.width(6.dp))
                    Text("Independent Hand Controls", style = MaterialTheme.typography.titleSmall)
                }
                Text("Left Hand", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HandPose.entries.forEach { pose ->
                        FilterChip(
                            selected = selectedCharacter.leftHandPose == pose,
                            onClick = { onSetLeftHandPose(pose) },
                            label = { Text(pose.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
                Text("Right Hand", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HandPose.entries.forEach { pose ->
                        FilterChip(
                            selected = selectedCharacter.rightHandPose == pose,
                            onClick = { onSetRightHandPose(pose) },
                            label = { Text(pose.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
            }
        }

        LabeledSlider(
            icon = Icons.Default.Speed,
            label = "Animation Speed",
            valueText = String.format("%.1fx", selectedCharacter.animationSpeed),
            value = selectedCharacter.animationSpeed,
            range = 0.4f..2.2f,
            onValueChange = onSetAnimationSpeed
        )
    }
}

@Composable
fun CharacterPropertiesPanel(
    selectedCharacter: SceneCharacter?,
    onUpdateTransform: (Boolean, (SceneCharacter) -> SceneCharacter) -> Unit,
    onFlipHorizontal: () -> Unit,
    onBringForward: () -> Unit,
    onSendBackward: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (selectedCharacter == null) {
            EmptySelectionCard("Select a character on the stage to edit position, scale, rotation, flip, and layer order.")
            return
        }

        Text(
            text = "Properties • ${selectedCharacter.name}",
            style = MaterialTheme.typography.titleSmall
        )

        // Transform & Layer Quick Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QuickActionTile(
                icon = Icons.Default.Flip,
                label = "Flip",
                active = selectedCharacter.flipX,
                onClick = onFlipHorizontal,
                modifier = Modifier
                    .weight(1f)
                    .testTag("flip_character_button")
            )
            QuickActionTile(
                icon = Icons.Default.ArrowUpward,
                label = "Forward",
                onClick = onBringForward,
                modifier = Modifier
                    .weight(1f)
                    .testTag("bring_forward_button")
            )
            QuickActionTile(
                icon = Icons.Default.ArrowDownward,
                label = "Backward",
                onClick = onSendBackward,
                modifier = Modifier
                    .weight(1f)
                    .testTag("send_backward_button")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onDuplicate,
                modifier = Modifier
                    .weight(1f)
                    .testTag("duplicate_character_button")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Duplicate")
            }
            OutlinedButton(
                onClick = onDelete,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError),
                modifier = Modifier
                    .weight(1f)
                    .testTag("delete_character_button")
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Delete")
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurfaceElevated),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LabeledSlider(
                    icon = Icons.Default.ZoomOutMap,
                    label = "Scale / Size",
                    valueText = "${(selectedCharacter.scale * 100).toInt()}%",
                    value = selectedCharacter.scale,
                    range = 0.35f..2.3f,
                    onValueChange = { s -> onUpdateTransform(true) { it.copy(scale = s) } }
                )

                LabeledSlider(
                    icon = Icons.AutoMirrored.Filled.RotateRight,
                    label = "Rotation",
                    valueText = "${selectedCharacter.rotationDeg.toInt()}°",
                    value = selectedCharacter.rotationDeg,
                    range = -180f..180f,
                    onValueChange = { deg -> onUpdateTransform(true) { it.copy(rotationDeg = deg) } }
                )

                LabeledSlider(
                    icon = Icons.Default.Flip,
                    label = "Position X",
                    valueText = "${(selectedCharacter.x * 100).toInt()}%",
                    value = selectedCharacter.x,
                    range = 0.05f..0.95f,
                    onValueChange = { nx -> onUpdateTransform(true) { it.copy(x = nx) } }
                )

                LabeledSlider(
                    icon = Icons.Default.Flip,
                    label = "Position Y (Ground)",
                    valueText = "${(selectedCharacter.y * 100).toInt()}%",
                    value = selectedCharacter.y,
                    range = 0.25f..0.98f,
                    onValueChange = { ny -> onUpdateTransform(true) { it.copy(y = ny) } }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogueBuilderPanel(
    characters: List<SceneCharacter>,
    dialogueLines: List<DialogueLine>,
    sceneDurationSec: Float,
    currentTimeSec: Float,
    onAddDialogue: (characterId: String, text: String, startSec: Float, endSec: Float) -> Unit,
    onDeleteDialogue: (String) -> Unit,
    onArrangeTwoCharactersFacing: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSpeakerId by remember(characters) {
        mutableStateOf(characters.firstOrNull()?.id.orEmpty())
    }
    var textInput by remember { mutableStateOf("") }
    var startSec by remember(currentTimeSec) { mutableFloatStateOf(currentTimeSec.coerceIn(0f, (sceneDurationSec - 1f).coerceAtLeast(0f))) }
    var durationSec by remember { mutableFloatStateOf(2.5f) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Dialogue & Conversation", style = MaterialTheme.typography.titleSmall)
            if (characters.size >= 2) {
                OutlinedButton(onClick = onArrangeTwoCharactersFacing) {
                    Text("Face Pair")
                }
            }
        }

        if (characters.isEmpty()) {
            EmptySelectionCard("Add characters first to create dialogue speech bubbles.")
            return
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            characters.forEach { ch ->
                FilterChip(
                    selected = ch.id == selectedSpeakerId,
                    onClick = { selectedSpeakerId = ch.id },
                    label = { Text(ch.name) }
                )
            }
        }

        OutlinedTextField(
            value = textInput,
            onValueChange = { textInput = it },
            label = { Text("Speech bubble text") },
            placeholder = { Text("Type dialogue line...") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dialogue_text_input"),
            maxLines = 3
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Start: ${String.format("%.1fs", startSec)}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = startSec,
                    onValueChange = { startSec = it },
                    valueRange = 0f..(sceneDurationSec - 0.5f).coerceAtLeast(0.5f)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Length: ${String.format("%.1fs", durationSec)}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = durationSec,
                    onValueChange = { durationSec = it },
                    valueRange = 0.6f..6.0f
                )
            }
        }

        Button(
            onClick = {
                val targetId = selectedSpeakerId.ifEmpty { characters.first().id }
                onAddDialogue(targetId, textInput, startSec, (startSec + durationSec).coerceAtMost(sceneDurationSec))
                textInput = ""
            },
            enabled = textInput.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = CoralPink),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_dialogue_button")
        ) {
            Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Speech Bubble")
        }

        if (dialogueLines.isNotEmpty()) {
            Text("Conversation Sequence (${dialogueLines.size})", style = MaterialTheme.typography.titleSmall)
            dialogueLines.sortedBy { it.startSec }.forEach { line ->
                val speakerName = characters.firstOrNull { it.id == line.characterId }?.name ?: "Character"
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioCard),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$speakerName • ${String.format("%.1fs", line.startSec)}–${String.format("%.1fs", line.endSec)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = SunnyCyan,
                                fontWeight = FontWeight.Bold
                            )
                            Text(line.text, style = MaterialTheme.typography.bodyMedium)
                        }
                        IconButton(onClick = { onDeleteDialogue(line.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete line", tint = CrimsonError)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) ElectricViolet.copy(alpha = 0.35f) else StudioCard)
            .border(1.dp, if (active) SunnyCyan else StudioBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp), tint = if (active) SunnyCyan else Color.White)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun EmptySelectionCard(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurfaceElevated)
            .border(1.dp, StudioBorder, RoundedCornerShape(12.dp))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
    }
}
