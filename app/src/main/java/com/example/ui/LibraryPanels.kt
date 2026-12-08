package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.BackgroundRenderer
import com.example.engine.CharacterPose
import com.example.engine.CharacterRenderer
import com.example.model.BackgroundFitMode
import com.example.model.BackgroundTemplate
import com.example.model.CharacterTemplate
import com.example.model.SceneBackground
import com.example.model.SceneCharacter
import com.example.ui.theme.CoralPink
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.SunnyCyan
import com.example.ui.theme.TextSecondary

@Composable
fun CharacterLibraryPanel(
    sceneCharacters: List<SceneCharacter>,
    selectedCharacterId: String?,
    onAddBuiltInCharacter: (CharacterTemplate) -> Unit,
    onUploadCustomCharacter: (Uri) -> Unit,
    onSelectCharacter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onUploadCustomCharacter(uri)
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { onAddBuiltInCharacter(CharacterTemplate.LEO) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("add_character_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("+ Add Character", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.testTag("upload_character_button")
                ) {
                    Icon(Icons.Default.Upload, contentDescription = "Upload PNG or WEBP character", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("PNG/WEBP")
                }
            }
        }

        item {
            Text(
                text = "Built-in Rigged Characters",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        items(CharacterTemplate.entries) { template ->
            Card(
                colors = CardDefaults.cardColors(containerColor = StudioCard),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onAddBuiltInCharacter(template) }
                    .testTag("character_template_${template.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Live miniature character thumbnail
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF161A2B))
                            .border(1.dp, Color(template.accentColorHex).copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawIntoCanvas { c ->
                                CharacterRenderer.drawCharacter(
                                    canvas = c.nativeCanvas,
                                    canvasWidth = size.width,
                                    canvasHeight = size.height,
                                    character = SceneCharacter(
                                        templateId = template.id,
                                        x = 0.5f,
                                        y = 0.92f,
                                        scale = 1.52f
                                    ),
                                    pose = CharacterPose(),
                                    bitmapLoader = { null }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = template.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = template.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Add ${template.displayName}",
                        tint = SunnyCyan
                    )
                }
            }
        }

        if (sceneCharacters.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Characters in Scene (${sceneCharacters.size})",
                    style = MaterialTheme.typography.titleSmall
                )
            }
            items(sceneCharacters.sortedByDescending { it.zOrder }, key = { it.id }) { ch ->
                val isSelected = ch.id == selectedCharacterId
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) ElectricViolet.copy(alpha = 0.25f) else StudioSurfaceElevated
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) SunnyCyan else StudioBorder,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelectCharacter(ch.id) }
                        .testTag("scene_character_row_${ch.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) SunnyCyan else CoralPink)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (ch.isCustomImage) "Custom PNG/WEBP Prop" else "${ch.defaultAnimation.label} • Layer ${ch.zOrder + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                        if (isSelected) {
                            Icon(Icons.Default.Check, contentDescription = "Selected", tint = SunnyCyan)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BackgroundLibraryPanel(
    background: SceneBackground,
    isBackgroundEditMode: Boolean,
    bitmapLoader: (String) -> Bitmap?,
    onSelectBuiltInBackground: (BackgroundTemplate) -> Unit,
    onUploadCustomBackground: (Uri) -> Unit,
    onToggleBackgroundEditMode: (Boolean) -> Unit,
    onFitBackground: () -> Unit,
    onUpdateBackground: ((SceneBackground) -> SceneBackground) -> Unit,
    modifier: Modifier = Modifier
) {
    val bgPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onUploadCustomBackground(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    bgPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("add_background_button"),
                colors = ButtonDefaults.buttonColors(containerColor = CoralPink)
            ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("+ Add Background", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = onFitBackground,
                modifier = Modifier.testTag("fit_background_button")
            ) {
                Icon(Icons.Default.FitScreen, contentDescription = "Fit background to scene", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Fit")
            }
        }

        Text(
            text = "Built-in Scene Backgrounds (11)",
            style = MaterialTheme.typography.titleSmall
        )

        // Fixed-height grid inside scrollable column for smooth phone & tablet UX
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(BackgroundTemplate.entries) { tpl ->
                val selected = !background.isCustomImage && background.templateId == tpl.id
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioCard)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) SunnyCyan else StudioBorder,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectBuiltInBackground(tpl) }
                        .padding(6.dp)
                        .testTag("bg_template_${tpl.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(6.dp))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawIntoCanvas { c ->
                                BackgroundRenderer.drawBackground(
                                    canvas = c.nativeCanvas,
                                    width = size.width.toInt(),
                                    height = size.height.toInt(),
                                    background = SceneBackground(templateId = tpl.id),
                                    bitmapLoader = bitmapLoader
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tpl.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurfaceElevated),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Background Adjustments", style = MaterialTheme.typography.titleSmall)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.OpenWith, contentDescription = null, modifier = Modifier.size(18.dp), tint = SunnyCyan)
                        Spacer(Modifier.width(8.dp))
                        Text("Drag Canvas to Move BG", style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(
                        checked = isBackgroundEditMode,
                        onCheckedChange = onToggleBackgroundEditMode
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Layers, contentDescription = null, modifier = Modifier.size(18.dp), tint = ElectricViolet)
                        Spacer(Modifier.width(8.dp))
                        Text("Behind All Characters", style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(
                        checked = background.lockedBehindCharacters,
                        onCheckedChange = { locked ->
                            onUpdateBackground { it.copy(lockedBehindCharacters = locked) }
                        }
                    )
                }

                // Fit Mode chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BackgroundFitMode.entries.forEach { mode ->
                        FilterChip(
                            selected = background.fitMode == mode,
                            onClick = { onUpdateBackground { it.copy(fitMode = mode) } },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }

                LabeledSlider(
                    icon = Icons.Default.AspectRatio,
                    label = "Zoom / Resize",
                    valueText = "${(background.scale * 100).toInt()}%",
                    value = background.scale,
                    range = 0.5f..2.5f,
                    onValueChange = { s -> onUpdateBackground { it.copy(scale = s) } }
                )

                LabeledSlider(
                    icon = Icons.Default.Brightness6,
                    label = "Brightness",
                    valueText = "${(background.brightness * 100).toInt()}%",
                    value = background.brightness,
                    range = 0.25f..1.75f,
                    onValueChange = { b -> onUpdateBackground { it.copy(brightness = b) } }
                )

                LabeledSlider(
                    icon = Icons.Default.Opacity,
                    label = "Opacity",
                    valueText = "${(background.opacity * 100).toInt()}%",
                    value = background.opacity,
                    range = 0.0f..1.0f,
                    onValueChange = { o -> onUpdateBackground { it.copy(opacity = o) } }
                )

                LabeledSlider(
                    icon = Icons.Default.Crop,
                    label = "Horizontal Crop",
                    valueText = "${(background.cropLeft * 100).toInt()}%–${(background.cropRight * 100).toInt()}%",
                    value = background.cropLeft,
                    range = 0f..0.4f,
                    onValueChange = { crop ->
                        onUpdateBackground {
                            it.copy(cropLeft = crop, cropRight = 1f - crop)
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun LabeledSlider(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = TextSecondary)
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = SunnyCyan)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}
