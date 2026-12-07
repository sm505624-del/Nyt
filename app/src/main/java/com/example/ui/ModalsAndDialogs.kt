package com.example.ui

import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ProjectSummary
import com.example.model.CartoonProjectData
import com.example.model.ExportResolution
import com.example.model.ExportScope
import com.example.ui.theme.CoralPink
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.SunnyCyan
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.ExportUiState
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsManagerDialog(
    currentProjectId: String,
    currentProjectName: String,
    projects: List<ProjectSummary>,
    onDismiss: () -> Unit,
    onNewProject: (String) -> Unit,
    onLoadProject: (String) -> Unit,
    onRenameProject: (String, String) -> Unit,
    onDuplicateProject: (String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onExportJsonText: () -> String,
    onImportJsonText: (String) -> Unit
) {
    val context = LocalContext.current
    var showNewDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ProjectSummary?>(null) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            val json = onExportJsonText()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }
            if (!text.isNullOrBlank()) {
                onImportJsonText(text)
                onDismiss()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .border(1.dp, StudioBorder, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Studio Projects", style = MaterialTheme.typography.headlineSmall)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                // New Project + JSON Export/Import bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showNewDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("new_project_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            val safe = currentProjectName.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "project" }
                            exportJsonLauncher.launch("$safe.cms.json")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_json_button")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("JSON Out", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { importJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_json_button")
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("JSON In", maxLines = 1)
                    }
                }

                val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(projects, key = { it.id }) { item ->
                        val isCurrent = item.id == currentProjectId
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (isCurrent) ElectricViolet.copy(alpha = 0.2f) else StudioCard
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isCurrent) 1.5.dp else 1.dp,
                                    color = if (isCurrent) SunnyCyan else StudioBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onLoadProject(item.id)
                                    onDismiss()
                                }
                                .testTag("project_item_${item.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${item.characterCount} chars • ${item.durationSec.toInt()}s • ${dateFmt.format(Date(item.updatedAt))}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary
                                    )
                                }
                                IconButton(onClick = { renameTarget = item }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Rename project", tint = SunnyCyan)
                                }
                                IconButton(onClick = { onDuplicateProject(item.id) }) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate project", tint = Color.White)
                                }
                                IconButton(onClick = { onDeleteProject(item.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete project", tint = CrimsonError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        var nameInput by remember { mutableStateOf("Cartoon Episode") }
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            title = { Text("New Cartoon Project") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Project Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onNewProject(nameInput)
                    showNewDialog = false
                    onDismiss()
                }) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewDialog = false }) { Text("Cancel") }
            }
        )
    }

    renameTarget?.let { target ->
        var nameInput by remember { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Project Name") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRenameProject(target.id, nameInput)
                    renameTarget = null
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun VideoExportDialog(
    project: CartoonProjectData,
    exportState: ExportUiState,
    onDismiss: () -> Unit,
    onStartExport: (ExportResolution, Int, Float, ExportScope) -> Unit,
    onCancelExport: () -> Unit,
    onResetExportState: () -> Unit
) {
    val context = LocalContext.current
    var resolution by remember { mutableStateOf(ExportResolution.HD_720P) }
    var fps by remember { mutableIntStateOf(30) }
    var scope by remember { mutableStateOf(ExportScope.TIMELINE) }
    var durationSec by remember(project.durationSec) { mutableFloatStateOf(project.durationSec) }

    val saveAsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4")
    ) { destUri ->
        val success = exportState as? ExportUiState.Success ?: return@rememberLauncherForActivityResult
        if (destUri != null) {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                FileInputStream(success.result.file).use { input ->
                    input.copyTo(out)
                }
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (exportState !is ExportUiState.Exporting) {
                onResetExportState()
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .border(1.dp, StudioBorder, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Movie, contentDescription = null, tint = CoralPink)
                        Spacer(Modifier.width(8.dp))
                        Text("Export HD MP4 Video", style = MaterialTheme.typography.headlineSmall)
                    }
                    if (exportState !is ExportUiState.Exporting) {
                        IconButton(onClick = {
                            onResetExportState()
                            onDismiss()
                        }) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    }
                }

                when (exportState) {
                    is ExportUiState.Idle -> {
                        Text("Resolution (16:9 Aspect Ratio)", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExportResolution.entries.forEach { res ->
                                FilterChip(
                                    selected = resolution == res,
                                    onClick = { resolution = res },
                                    label = { Text(if (res == ExportResolution.HD_720P) "720p HD" else "1080p Full HD") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_res_${res.height}p")
                                )
                            }
                        }

                        Text("Export Scope", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExportScope.entries.forEach { sc ->
                                FilterChip(
                                    selected = scope == sc,
                                    onClick = { scope = sc },
                                    label = { Text(sc.label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Text("Frame Rate & Format", style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(24, 30).forEach { f ->
                                FilterChip(
                                    selected = fps == f,
                                    onClick = { fps = f },
                                    label = { Text("$f FPS • MP4 (H.264)") }
                                )
                            }
                        }

                        Text(
                            text = "Video Duration: ${String.format("%.1fs", durationSec)} (${(durationSec * fps).toInt()} frames)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Slider(
                            value = durationSec,
                            onValueChange = { durationSec = it },
                            valueRange = 2f..60f
                        )

                        Button(
                            onClick = { onStartExport(resolution, fps, durationSec, scope) },
                            colors = ButtonDefaults.buttonColors(containerColor = CoralPink),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("start_video_export_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Render & Download MP4", fontWeight = FontWeight.Bold)
                        }
                    }

                    is ExportUiState.Exporting -> {
                        val prog = exportState.progress
                        Text(prog.statusText, style = MaterialTheme.typography.bodyLarge)
                        LinearProgressIndicator(
                            progress = { prog.progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp)),
                            color = SunnyCyan,
                            trackColor = StudioCard
                        )
                        Text(
                            text = "${resolution.label} • $fps FPS MP4",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        OutlinedButton(
                            onClick = onCancelExport,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonError),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cancel Export")
                        }
                    }

                    is ExportUiState.Success -> {
                        val r = exportState.result
                        val sizeMb = String.format("%.2f MB", r.fileSizeBytes / (1024f * 1024f))
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StudioSurfaceElevated),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldMint)
                                    Spacer(Modifier.width(8.dp))
                                    Text("MP4 Ready for CapCut / VN!", style = MaterialTheme.typography.titleMedium, color = EmeraldMint)
                                }
                                Text(
                                    text = "${r.width}x${r.height} • ${r.fps} FPS • ${String.format("%.1fs", r.durationSec)} • $sizeMb",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (r.galleryUri != null) {
                                    Text(
                                        text = "Saved to Movies/Cartoon Motion Studio",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SunnyCyan
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(r.shareUri, "video/mp4")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(viewIntent) }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Watch")
                            }
                            Button(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "video/mp4"
                                        putExtra(Intent.EXTRA_STREAM, r.shareUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share Video to CapCut / VN"))
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = CoralPink),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Share")
                            }
                        }

                        OutlinedButton(
                            onClick = { saveAsLauncher.launch(r.file.name) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save MP4 Copy to Device Folder...")
                        }

                        TextButton(
                            onClick = onResetExportState,
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Export Another Resolution")
                        }
                    }

                    is ExportUiState.Error -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CrimsonError.copy(alpha = 0.16f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = exportState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CrimsonError,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                        Button(
                            onClick = onResetExportState,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Try Again")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FullScreenPreviewDialog(
    project: CartoonProjectData,
    isPlaying: Boolean,
    currentTimeSec: Float,
    bitmapLoader: (String) -> Bitmap?,
    onAdvancePlayback: (Float) -> Unit,
    onTogglePlayPause: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioObsidian)
                .padding(12.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Preview • ${project.name}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row {
                        IconButton(onClick = onTogglePlayPause) {
                            Icon(
                                if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause Preview",
                                tint = SunnyCyan
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close Preview")
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                    StudioCanvasStage(
                        project = project,
                        selectedCharacterId = null,
                        isPlaying = isPlaying,
                        isLiveLoopingPose = true,
                        currentTimeSec = currentTimeSec,
                        isBackgroundEditMode = false,
                        previewClean = true,
                        bitmapLoader = bitmapLoader,
                        onAdvancePlayback = onAdvancePlayback,
                        onSelectCharacter = {},
                        onBeginGesture = {},
                        onEndGesture = {},
                        onMoveCharacter = { _, _, _ -> },
                        onScaleCharacter = { _, _ -> },
                        onRotateCharacter = { _, _ -> },
                        onPanBackground = { _, _ -> }
                    )
                }
            }
        }
    }
}
