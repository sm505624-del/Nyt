package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AnimationClip
import com.example.model.AnimationType
import com.example.model.CartoonProjectData
import com.example.ui.theme.AmberGold
import com.example.ui.theme.CoralPink
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.SunnyCyan
import com.example.ui.theme.TextSecondary

@Composable
fun TimelineTransportBar(
    isPlaying: Boolean,
    currentTimeSec: Float,
    durationSec: Float,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onReset: () -> Unit,
    onSeek: (Float) -> Unit,
    onAdjustDuration: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = StudioSurface,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onPlayPause,
                modifier = Modifier.testTag("timeline_play_pause_button")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause Scene" else "Play Scene",
                    tint = SunnyCyan
                )
            }
            IconButton(
                onClick = onStop,
                modifier = Modifier.testTag("timeline_stop_button")
            ) {
                Icon(Icons.Default.Stop, contentDescription = "Stop Scene", tint = CoralPink)
            }
            IconButton(
                onClick = onReset,
                modifier = Modifier.testTag("timeline_reset_button")
            ) {
                Icon(Icons.Default.Replay, contentDescription = "Reset Scene", tint = TextSecondary)
            }

            Text(
                text = String.format("%.1fs", currentTimeSec),
                style = MaterialTheme.typography.labelSmall,
                color = SunnyCyan
            )
            Slider(
                value = currentTimeSec.coerceIn(0f, durationSec.coerceAtLeast(1f)),
                onValueChange = onSeek,
                valueRange = 0f..durationSec.coerceAtLeast(1f),
                colors = SliderDefaults.colors(
                    thumbColor = AmberGold,
                    activeTrackColor = ElectricViolet
                ),
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp)
                    .testTag("timeline_scrubber")
            )
            Text(
                text = String.format("%.0fs", durationSec),
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Spacer(Modifier.width(4.dp))
            TextButton(
                onClick = { onAdjustDuration((durationSec - 2f).coerceAtLeast(2f)) },
                modifier = Modifier.size(width = 34.dp, height = 36.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) {
                Text("-2s", style = MaterialTheme.typography.labelSmall)
            }
            TextButton(
                onClick = { onAdjustDuration((durationSec + 2f).coerceAtMost(60f)) },
                modifier = Modifier.size(width = 34.dp, height = 36.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
            ) {
                Text("+2s", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
fun TimelineTracksPanel(
    project: CartoonProjectData,
    selectedCharacterId: String?,
    currentTimeSec: Float,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onStop: () -> Unit,
    onReset: () -> Unit,
    onSeek: (Float) -> Unit,
    onAdjustDuration: (Float) -> Unit,
    onAddClip: (characterId: String, anim: AnimationType, startSec: Float, endSec: Float) -> Unit,
    onUpdateClip: (AnimationClip) -> Unit,
    onDeleteClip: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddClipDialog by remember { mutableStateOf(false) }
    var editingClip by remember { mutableStateOf<AnimationClip?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioSurface)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TimelineTransportBar(
                isPlaying = isPlaying,
                currentTimeSec = currentTimeSec,
                durationSec = project.durationSec,
                onPlayPause = onPlayPause,
                onStop = onStop,
                onReset = onReset,
                onSeek = onSeek,
                onAdjustDuration = onAdjustDuration,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Button(
                onClick = { showAddClipDialog = true },
                enabled = project.characters.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                modifier = Modifier.testTag("add_timeline_clip_button"),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Clip", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Character & Dialogue Tracks
        val totalDur = project.durationSec.coerceAtLeast(1f)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(StudioSurfaceElevated)
                .border(1.dp, StudioBorder, RoundedCornerShape(10.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (project.characters.isEmpty()) {
                Text(
                    "Add a character to schedule animation clips on the timeline.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                project.characters.forEach { ch ->
                    val charClips = project.animationClips.filter { it.characterId == ch.id }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = ch.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (ch.id == selectedCharacterId) SunnyCyan else Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(64.dp)
                        )
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .height(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF141827))
                                .border(1.dp, StudioBorder.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                        ) {
                            val trackW = maxWidth
                            charClips.forEach { clip ->
                                val startFrac = (clip.startSec / totalDur).coerceIn(0f, 1f)
                                val widthFrac = ((clip.endSec - clip.startSec) / totalDur).coerceIn(0.06f, 1f - startFrac)
                                Box(
                                    modifier = Modifier
                                        .offset(x = trackW * startFrac)
                                        .width(trackW * widthFrac)
                                        .height(30.dp)
                                        .padding(2.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(ElectricViolet.copy(alpha = 0.85f))
                                        .clickable { editingClip = clip }
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    Text(
                                        text = clip.animation.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            // Playhead vertical line
                            val headFrac = (currentTimeSec / totalDur).coerceIn(0f, 1f)
                            Box(
                                modifier = Modifier
                                    .offset(x = trackW * headFrac)
                                    .width(2.dp)
                                    .height(30.dp)
                                    .background(AmberGold)
                            )
                        }
                    }
                }
            }

            if (project.dialogueLines.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Dialogue",
                        style = MaterialTheme.typography.labelMedium,
                        color = CoralPink,
                        modifier = Modifier.width(64.dp)
                    )
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .height(26.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF141827))
                    ) {
                        val trackW = maxWidth
                        project.dialogueLines.forEach { dlg ->
                            val startFrac = (dlg.startSec / totalDur).coerceIn(0f, 1f)
                            val widthFrac = ((dlg.endSec - dlg.startSec) / totalDur).coerceIn(0.06f, 1f - startFrac)
                            Box(
                                modifier = Modifier
                                    .offset(x = trackW * startFrac)
                                    .width(trackW * widthFrac)
                                    .height(26.dp)
                                    .padding(2.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(CoralPink.copy(alpha = 0.8f))
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = dlg.text,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddClipDialog && project.characters.isNotEmpty()) {
        AddOrEditClipDialog(
            title = "Add Animation Clip",
            characters = project.characters.map { it.id to it.name },
            initialCharacterId = selectedCharacterId ?: project.characters.first().id,
            initialAnimation = AnimationType.WALK,
            initialStart = currentTimeSec.coerceIn(0f, (project.durationSec - 0.5f).coerceAtLeast(0f)),
            initialEnd = (currentTimeSec + 2.5f).coerceAtMost(project.durationSec),
            maxDuration = project.durationSec,
            onDismiss = { showAddClipDialog = false },
            onSave = { charId, anim, s, e ->
                onAddClip(charId, anim, s, e)
                showAddClipDialog = false
            },
            onDelete = null
        )
    }

    editingClip?.let { clip ->
        AddOrEditClipDialog(
            title = "Edit Animation Clip",
            characters = project.characters.map { it.id to it.name },
            initialCharacterId = clip.characterId,
            initialAnimation = clip.animation,
            initialStart = clip.startSec,
            initialEnd = clip.endSec,
            maxDuration = project.durationSec,
            onDismiss = { editingClip = null },
            onSave = { charId, anim, s, e ->
                onUpdateClip(clip.copy(characterId = charId, animation = anim, startSec = s, endSec = e))
                editingClip = null
            },
            onDelete = {
                onDeleteClip(clip.id)
                editingClip = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddOrEditClipDialog(
    title: String,
    characters: List<Pair<String, String>>,
    initialCharacterId: String,
    initialAnimation: AnimationType,
    initialStart: Float,
    initialEnd: Float,
    maxDuration: Float,
    onDismiss: () -> Unit,
    onSave: (String, AnimationType, Float, Float) -> Unit,
    onDelete: (() -> Unit)?
) {
    var charId by remember { mutableStateOf(initialCharacterId) }
    var anim by remember { mutableStateOf(initialAnimation) }
    var startSec by remember { mutableFloatStateOf(initialStart) }
    var endSec by remember { mutableFloatStateOf(initialEnd.coerceAtLeast(initialStart + 0.5f)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Character", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    characters.forEach { (id, name) ->
                        FilterChip(
                            selected = id == charId,
                            onClick = { charId = id },
                            label = { Text(name) }
                        )
                    }
                }

                Text("Animation", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AnimationType.entries.filter { it != AnimationType.STOPPED }.forEach { a ->
                        FilterChip(
                            selected = a == anim,
                            onClick = { anim = a },
                            label = { Text(a.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                Text("Start Time: ${String.format("%.1fs", startSec)}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = startSec,
                    onValueChange = {
                        startSec = it
                        if (endSec <= startSec + 0.3f) {
                            endSec = (startSec + 0.5f).coerceAtMost(maxDuration)
                        }
                    },
                    valueRange = 0f..(maxDuration - 0.3f).coerceAtLeast(0.3f)
                )

                Text("End Time: ${String.format("%.1fs", endSec)}", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = endSec,
                    onValueChange = { endSec = it.coerceAtLeast(startSec + 0.3f) },
                    valueRange = (startSec + 0.3f).coerceAtMost(maxDuration)..maxDuration
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(charId, anim, startSec, endSec) }) {
                Text("Save Clip")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onDelete != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        }
    )
}
