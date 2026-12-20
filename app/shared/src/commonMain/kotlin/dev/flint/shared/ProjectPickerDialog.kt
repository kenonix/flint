package dev.flint.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.flint.designsystem.FlintHorizontalHairline
import dev.flint.designsystem.FlintIconButton
import dev.flint.designsystem.FlintIconType
import dev.flint.designsystem.FlintStatusChip
import dev.flint.designsystem.FlintTheme
import dev.flint.designsystem.FlintTreeRow

@Composable
fun ProjectPickerDialog(
    projects: List<ProjectEntry>,
    activeProject: ProjectEntry?,
    onSelectProject: (ProjectEntry) -> Unit,
    onAddProject: (String) -> Result<ProjectEntry>,
    onRemoveProject: (ProjectEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FlintTheme.colors
    val s = flintStrings
    var mode by remember { mutableStateOf(if (projects.isEmpty()) 1 else 0) } // 0 = Projects list, 1 = Browse folder
    var currentDir by remember { mutableStateOf(WorkspaceFs.storageRootPath()) }
    var pathInput by remember { mutableStateOf(WorkspaceFs.storageRootPath()) }
    var newFolderName by remember { mutableStateOf("") }
    var showNewFolderInput by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val hasPermission = remember(refreshTick) { WorkspaceFs.hasStoragePermission() }
    val storageRoots = remember(refreshTick) { WorkspaceFs.storageRoots() }
    val subdirs = remember(currentDir, refreshTick) { WorkspaceFs.listSubdirectories(currentDir) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 500.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface1)
                .border(1.dp, colors.hairline, RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (mode == 0) s.projectsTitle else s.selectLocalFolderTitle,
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (mode == 0) s.projectsSubtitle else s.selectFolderSubtitle,
                        color = colors.textMuted,
                        fontSize = 11.sp,
                    )
                }
                FlintIconButton(icon = FlintIconType.Close, onClick = onDismiss)
            }

            // Mode switcher chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlintStatusChip(
                    label = "${s.savedProjectsTab} (${projects.size})",
                    dotColor = if (mode == 0) colors.accent else null,
                    onClick = {
                        mode = 0
                        errorMsg = null
                    },
                )
                FlintStatusChip(
                    label = s.addLocalFolderTab,
                    dotColor = if (mode == 1) colors.accent else null,
                    onClick = {
                        mode = 1
                        errorMsg = null
                        refreshTick++
                    },
                )
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    color = colors.statusError,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surface0)
                        .border(1.dp, colors.statusError.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .padding(8.dp),
                )
            }

            FlintHorizontalHairline()

            if (mode == 0) {
                // Saved Projects List
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (projects.isEmpty()) {
                        Text(
                            text = s.noSavedProjects,
                            color = colors.textMuted,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(10.dp),
                        )
                    } else {
                        projects.forEach { project ->
                            val isActive = project.path == activeProject?.path
                            val shape = RoundedCornerShape(8.dp)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(shape)
                                    .background(if (isActive) colors.surface2 else colors.surface0)
                                    .border(
                                        1.dp,
                                        if (isActive) colors.accent else colors.hairline,
                                        shape,
                                    )
                                    .clickable { onSelectProject(project) }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = project.name,
                                        color = colors.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = project.path,
                                        color = colors.textMuted,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (isActive) {
                                        FlintStatusChip(label = s.active, dotColor = colors.statusSuccess)
                                    }
                                    FlintIconButton(
                                        icon = FlintIconType.Close,
                                        onClick = { onRemoveProject(project) },
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Local Folder Browser
                if (!hasPermission) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.surface0)
                            .border(1.dp, colors.statusWarning.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = s.storagePermNotice,
                            color = colors.statusWarning,
                            fontSize = 11.sp,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FlintStatusChip(
                                label = s.grantStorageAccess,
                                dotColor = colors.statusWarning,
                                onClick = { WorkspaceFs.requestStoragePermission() },
                            )
                            FlintStatusChip(
                                label = s.refresh,
                                onClick = { refreshTick++ },
                            )
                        }
                    }
                }

                // Storage volume shortcuts (Internal Storage / SD Card)
                if (storageRoots.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        storageRoots.forEach { root ->
                            val isSelected = currentDir == root.path ||
                                (root.path != "/" && currentDir.startsWith("${root.path}/"))
                            val chipLabel = when {
                                root.label == "Internal" -> s.internalStorage
                                root.label == "SD Card" -> s.sdCard
                                root.isRemovable && root.label.startsWith("SD Card (") ->
                                    "${s.sdCard} ${root.label.removePrefix("SD Card ")}"
                                else -> root.label
                            }
                            FlintStatusChip(
                                label = chipLabel,
                                icon = FlintIconType.Folder,
                                dotColor = if (isSelected) colors.accent else null,
                                onClick = {
                                    currentDir = root.path
                                    pathInput = root.path
                                    errorMsg = null
                                    refreshTick++
                                },
                            )
                        }
                    }
                }

                // Editable path bar + Go button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(colors.surface0)
                            .border(1.dp, colors.hairline, RoundedCornerShape(7.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        BasicTextField(
                            value = pathInput,
                            onValueChange = { pathInput = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                            ),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    FlintStatusChip(
                        label = s.go,
                        onClick = {
                            currentDir = pathInput.trim().ifEmpty { WorkspaceFs.storageRootPath() }
                            refreshTick++
                        },
                    )
                }

                // Action row: Up, New Folder, Select This Folder
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlintStatusChip(
                            label = s.upFolder,
                            onClick = {
                                val parent = currentDir.trimEnd('/').substringBeforeLast('/', "/")
                                currentDir = parent.ifEmpty { "/" }
                                pathInput = currentDir
                                refreshTick++
                            },
                        )
                        FlintStatusChip(
                            label = s.newFolder,
                            onClick = { showNewFolderInput = !showNewFolderInput },
                        )
                    }

                    FlintStatusChip(
                        label = s.addThisFolder,
                        dotColor = colors.statusSuccess,
                        onClick = {
                            val target = pathInput.trim().ifEmpty { currentDir }
                            onAddProject(target)
                                .onSuccess { onDismiss() }
                                .onFailure { errorMsg = it.message ?: "Failed to add folder" }
                        },
                    )
                }

                if (showNewFolderInput) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(7.dp))
                                .background(colors.surface0)
                                .border(1.dp, colors.hairline, RoundedCornerShape(7.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                        ) {
                            if (newFolderName.isEmpty()) {
                                Text(
                                    text = s.newFolderPlaceholder,
                                    color = colors.textMuted,
                                    fontSize = 12.sp,
                                )
                            }
                            BasicTextField(
                                value = newFolderName,
                                onValueChange = { newFolderName = it },
                                singleLine = true,
                                textStyle = TextStyle(color = colors.textPrimary, fontSize = 12.sp),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        FlintStatusChip(
                            label = s.create,
                            dotColor = colors.accent,
                            onClick = {
                                WorkspaceFs.createDirectory(currentDir, newFolderName)
                                    .onSuccess { createdPath ->
                                        newFolderName = ""
                                        showNewFolderInput = false
                                        currentDir = createdPath
                                        pathInput = createdPath
                                        errorMsg = null
                                        refreshTick++
                                    }
                                    .onFailure { errorMsg = it.message }
                            },
                        )
                    }
                }

                // Directory list
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 240.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface0)
                        .border(1.dp, colors.hairline, RoundedCornerShape(8.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (subdirs.isEmpty()) {
                        Text(
                            text = if (hasPermission) s.noSubfolders else s.grantStorageToBrowse,
                            color = colors.textMuted,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(10.dp),
                        )
                    } else {
                        subdirs.forEach { dirPath ->
                            val dirName = dirPath.substringAfterLast('/')
                            FlintTreeRow(
                                label = dirName,
                                depth = 0,
                                isFolder = true,
                                expanded = false,
                                onClick = {
                                    currentDir = dirPath
                                    pathInput = dirPath
                                    errorMsg = null
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
