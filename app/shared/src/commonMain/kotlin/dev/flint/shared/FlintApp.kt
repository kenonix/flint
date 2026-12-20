package dev.flint.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.flint.designsystem.FlintEditorTab
import dev.flint.designsystem.FlintHorizontalHairline
import dev.flint.designsystem.FlintIcon
import dev.flint.designsystem.FlintIconButton
import dev.flint.designsystem.FlintIconType
import dev.flint.designsystem.FlintStatusChip
import dev.flint.designsystem.FlintTheme
import dev.flint.designsystem.FlintTreeRow
import dev.flint.designsystem.FlintVerticalHairline
import dev.flint.editorview.CodeLanguage
import dev.flint.editorview.FlintCodeEditor
import dev.flint.editorview.FlintCodingAccessoryBar
import dev.flint.editorview.cursorLineAndColumn
import dev.flint.editorview.insertAtCursor
import kotlinx.coroutines.launch

private class TerminalTabState(
    val id: Int,
    val title: String,
    val distroLabel: String,
) {
    val lines = mutableStateListOf<String>()
    var hasOpenPartialLine by mutableStateOf(false)
    var alive by mutableStateOf(true)
    var session: TerminalSession? = null

    fun appendChunk(chunk: String) {
        val cleaned = chunk.replace("\r\n", "\n")
        for (ch in cleaned) {
            when (ch) {
                '\n' -> {
                    if (!hasOpenPartialLine) lines.add("")
                    hasOpenPartialLine = false
                }
                '\r' -> {
                    if (hasOpenPartialLine && lines.isNotEmpty()) {
                        lines[lines.lastIndex] = ""
                    }
                }
                else -> {
                    if (!hasOpenPartialLine || lines.isEmpty()) {
                        lines.add(ch.toString())
                        hasOpenPartialLine = true
                    } else {
                        lines[lines.lastIndex] = lines.last() + ch
                    }
                }
            }
        }
        while (lines.size > 1000) {
            lines.removeAt(0)
        }
    }

    fun clear() {
        lines.clear()
        hasOpenPartialLine = false
    }
}

private fun languageDotColor(language: CodeLanguage): Color = when (language) {
    CodeLanguage.Rust -> Color(0xFFF78C6C)
    CodeLanguage.Kotlin -> Color(0xFFC792EA)
    CodeLanguage.Toml -> Color(0xFF6E9BFF)
    CodeLanguage.Plain -> Color(0xFF9AA3B2)
}

@Composable
fun FlintApp(imeVisible: Boolean = false) {
    FlintTheme {
        val colors = FlintTheme.colors
        val scope = rememberCoroutineScope()

        var config by remember { mutableStateOf(FlintSettings.load()) }
        val resolvedStrings = remember(config.language) { resolveStrings(config.language) }
        var customDistros by remember { mutableStateOf(FlintSettings.loadCustomDistros()) }
        val allDistros = remember(customDistros) { DistroCatalog.all + customDistros }

        var projects by remember { mutableStateOf(WorkspaceFs.listProjects()) }
        var activeProject by remember { mutableStateOf(WorkspaceFs.activeProject()) }
        var projectPickerOpen by remember { mutableStateOf(false) }
        var settingsOpen by remember { mutableStateOf(false) }
        var previewOpen by remember { mutableStateOf(false) }
        var previewExpanded by remember { mutableStateOf(false) }
        var previewHeightDp by remember { mutableStateOf(300f) }
        var terminalHeightDp by remember { mutableStateOf(240f) }
        var terminalFocused by remember { mutableStateOf(false) }

        val workspaceFiles = remember {
            mutableStateListOf<DiskFileEntry>().apply {
                addAll(WorkspaceFs.listFiles())
            }
        }
        val buffers = remember { mutableStateMapOf<String, TextFieldValue>() }
        val savedContents = remember { mutableStateMapOf<String, String>() }
        val openTabPaths = remember { mutableStateListOf<String>() }
        var activePath by remember { mutableStateOf("") }

        fun refreshWorkspaceFiles() {
            val fresh = WorkspaceFs.listFiles()
            workspaceFiles.clear()
            workspaceFiles.addAll(fresh)
        }

        fun openFile(entry: DiskFileEntry) {
            if (entry.relativePath !in buffers) {
                val text = WorkspaceFs.readFile(entry.relativePath).getOrElse { "// Failed to read: ${it.message}" }
                buffers[entry.relativePath] = TextFieldValue(text)
                savedContents[entry.relativePath] = text
            }
            if (entry.relativePath !in openTabPaths) {
                openTabPaths.add(entry.relativePath)
            }
            activePath = entry.relativePath
        }

        fun saveActiveFile() {
            val path = activePath
            if (path.isEmpty()) return
            val content = buffers[path]?.text ?: return
            WorkspaceFs.writeFile(path, content).onSuccess {
                savedContents[path] = content
            }
        }

        fun closeTab(path: String) {
            val idx = openTabPaths.indexOf(path)
            if (idx == -1) return
            openTabPaths.removeAt(idx)
            if (activePath == path) {
                activePath = openTabPaths.getOrNull(idx.coerceAtMost(openTabPaths.lastIndex)) ?: ""
            }
        }

        fun createUntitledFile() {
            if (activeProject == null) {
                projectPickerOpen = true
                return
            }
            val num = workspaceFiles.size + 1
            val relPath = "src/untitled_$num.rs"
            val initial = "// Created in Flint\npub fn hello() {\n    println!(\"Hello from $relPath\");\n}\n"
            WorkspaceFs.writeFile(relPath, initial).onSuccess {
                refreshWorkspaceFiles()
                workspaceFiles.find { it.relativePath == relPath }?.let { openFile(it) }
            }
        }

        fun reloadProjectWorkspace() {
            projects = WorkspaceFs.listProjects()
            activeProject = WorkspaceFs.activeProject()
            buffers.clear()
            savedContents.clear()
            openTabPaths.clear()
            activePath = ""
            refreshWorkspaceFiles()
            if (workspaceFiles.isNotEmpty()) {
                openFile(workspaceFiles.first())
            }
        }

        // Open first file automatically on startup
        LaunchedEffect(Unit) {
            if (openTabPaths.isEmpty() && workspaceFiles.isNotEmpty()) {
                openFile(workspaceFiles.first())
            }
        }

        var terminalOpen by remember { mutableStateOf(false) }
        var terminalTab by remember { mutableStateOf(0) } // 0 = Terminal, 1 = Problems
        var paletteOpen by remember { mutableStateOf(false) }
        var distroPickerOpen by remember { mutableStateOf(false) }

        var installedDistroIds by remember { mutableStateOf(LinuxRuntime.installedDistroIds()) }
        var activeDistro by remember {
            val boundId = if (config.multiContainerEnabled) {
                activeProject?.path?.let { FlintSettings.getProjectContainerId(it) }
            } else {
                null
            }
            mutableStateOf(
                allDistros.firstOrNull { it.id == boundId && it.id in installedDistroIds }
                    ?: allDistros.firstOrNull { it.id in installedDistroIds },
            )
        }
        var installingDistroId by remember { mutableStateOf<String?>(null) }
        var installProgress by remember { mutableStateOf<DistroInstallProgress?>(null) }
        var installError by remember { mutableStateOf<String?>(null) }

        var nextSessionId by remember { mutableStateOf(1) }
        val terminalSessions = remember { mutableStateListOf<TerminalTabState>() }
        var activeSessionId by remember { mutableStateOf(-1) }
        var terminalInput by remember { mutableStateOf("") }

        fun createTerminalSession(distro: LinuxDistro?): TerminalTabState {
            val id = nextSessionId++
            val label = distro?.id ?: "host"
            val tab = TerminalTabState(
                id = id,
                title = "Term $id",
                distroLabel = label,
            )
            tab.lines.add("flint-pty [$label] · ${WorkspaceFs.rootPath()}")
            val session = TerminalSession(
                distro = distro,
                onChunk = { chunk -> tab.appendChunk(chunk) },
                onExit = { code ->
                    tab.alive = false
                    tab.hasOpenPartialLine = false
                    tab.lines.add("[session exited: $code]")
                },
            )
            tab.session = session
            session.start()
            terminalSessions.add(tab)
            activeSessionId = id
            return tab
        }

        fun closeTerminalSession(id: Int) {
            val idx = terminalSessions.indexOfFirst { it.id == id }
            if (idx == -1) return
            terminalSessions[idx].session?.close()
            terminalSessions.removeAt(idx)
            if (activeSessionId == id) {
                activeSessionId = terminalSessions.getOrNull(idx.coerceAtMost(terminalSessions.lastIndex))?.id ?: -1
            }
        }

        fun activeTerminalTab(): TerminalTabState? =
            terminalSessions.find { it.id == activeSessionId } ?: terminalSessions.firstOrNull()

        LaunchedEffect(terminalOpen) {
            if (terminalOpen && terminalSessions.isEmpty()) {
                createTerminalSession(activeDistro)
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                terminalSessions.forEach { it.session?.close() }
            }
        }

        fun runTerminalCommand(raw: String) {
            val tab = activeTerminalTab() ?: createTerminalSession(activeDistro)
            val trimmed = raw.trim()
            if (trimmed == "clear") {
                tab.clear()
                return
            }
            if (!tab.alive || tab.session?.isAlive() != true) {
                val restarted = createTerminalSession(activeDistro)
                if (trimmed.isNotEmpty()) {
                    restarted.hasOpenPartialLine = false
                    restarted.lines.add("[${restarted.distroLabel}]$ $raw")
                    restarted.session?.sendLine(raw)
                }
                return
            }
            if (tab.hasOpenPartialLine && tab.lines.isNotEmpty()) {
                tab.lines[tab.lines.lastIndex] = tab.lines.last() + raw
                tab.hasOpenPartialLine = false
            } else {
                tab.lines.add("[${tab.distroLabel}]$ $raw")
            }
            tab.session?.sendLine(raw)
        }

        CompositionLocalProvider(LocalFlintStrings provides resolvedStrings) {
        val s = flintStrings
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.surface0),
        ) {
            val isCompact = maxWidth < 720.dp
            val effectiveImeVisible = imeVisible || WindowInsets.ime.getBottom(LocalDensity.current) > 0
            val terminalTypingMode = isCompact && terminalOpen && effectiveImeVisible && terminalFocused
            var sidebarOpen by remember { mutableStateOf(!isCompact) }

            LaunchedEffect(effectiveImeVisible) {
                if (!effectiveImeVisible) terminalFocused = false
            }

            LaunchedEffect(isCompact) {
                sidebarOpen = !isCompact
            }

            val activeFile = workspaceFiles.find { it.relativePath == activePath }
            val activeBuffer = buffers[activePath] ?: TextFieldValue("")
            val isActiveModified = activeFile != null && buffers[activePath]?.text != savedContents[activePath]
            val (cursorLine, cursorCol) = activeBuffer.cursorLineAndColumn()

            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Clean Top App Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .background(colors.surface1)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        FlintIconButton(
                            icon = FlintIconType.Sidebar,
                            active = sidebarOpen,
                            onClick = { sidebarOpen = !sidebarOpen },
                        )
                        FlintStatusChip(
                            label = if (LinuxRuntime.isAndroidContainerMode()) {
                                activeDistro?.let { "${it.id} · ${it.packageManager}" } ?: s.linuxChipDefault
                            } else {
                                "flint"
                            },
                            dotColor = if (activeDistro != null || !LinuxRuntime.isAndroidContainerMode()) {
                                colors.statusSuccess
                            } else {
                                colors.statusWarning
                            },
                            onClick = { distroPickerOpen = true },
                        )
                        if (activeFile != null) {
                            Text(
                                text = if (isCompact) activeFile.name else activeFile.relativePath,
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (isActiveModified) {
                            FlintStatusChip(
                                label = s.save,
                                dotColor = colors.accent,
                                onClick = { saveActiveFile() },
                            )
                        }
                        FlintIconButton(
                            icon = FlintIconType.Search,
                            active = paletteOpen,
                            onClick = { paletteOpen = !paletteOpen },
                        )
                        FlintIconButton(
                            icon = FlintIconType.Preview,
                            active = previewOpen,
                            onClick = { previewOpen = !previewOpen },
                        )
                        FlintIconButton(
                            icon = FlintIconType.Terminal,
                            active = terminalOpen,
                            onClick = { terminalOpen = !terminalOpen },
                        )
                        FlintIconButton(
                            icon = FlintIconType.Settings,
                            active = settingsOpen,
                            onClick = { settingsOpen = !settingsOpen },
                        )
                    }
                }

                FlintHorizontalHairline()

                // 2. Main IDE Workspace
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (sidebarOpen && !isCompact) {
                        ExplorerSidebar(
                            activeProject = activeProject,
                            files = workspaceFiles,
                            activePath = activePath,
                            onOpenProjectPicker = { projectPickerOpen = true },
                            onSelect = { openFile(it) },
                            onNewFile = { createUntitledFile() },
                            onRefresh = { refreshWorkspaceFiles() },
                            onClose = null,
                        )
                        FlintVerticalHairline()
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        // Open File Tabs Strip
                        if (openTabPaths.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .background(colors.surface1)
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                openTabPaths.forEach { path ->
                                    val file = workspaceFiles.find { it.relativePath == path }
                                        ?: DiskFileEntry(path, path.substringAfterLast('/'), ".", inferLanguage(path))
                                    val modified = buffers[path]?.text != savedContents[path]
                                    FlintEditorTab(
                                        title = file.name,
                                        selected = path == activePath,
                                        dotColor = languageDotColor(file.language),
                                        modified = modified,
                                        onClick = { activePath = path },
                                        onClose = { closeTab(path) },
                                    )
                                    FlintVerticalHairline()
                                }
                            }
                            FlintHorizontalHairline()
                        }

                        // Editor Surface (hidden when preview is expanded or terminal is actively typing on mobile)
                        if (!(previewOpen && previewExpanded) && !terminalTypingMode) {
                            if (activeFile != null) {
                                FlintCodeEditor(
                                    value = activeBuffer,
                                    language = activeFile.language,
                                    onValueChange = { updated -> buffers[activeFile.relativePath] = updated },
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .background(colors.surface0),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        if (activeProject == null) {
                                            Text(
                                                text = s.noProjectSelected,
                                                color = colors.textSecondary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            FlintStatusChip(
                                                label = s.openLocalFolder,
                                                icon = FlintIconType.Folder,
                                                dotColor = colors.accent,
                                                onClick = { projectPickerOpen = true },
                                            )
                                        } else {
                                            Text(
                                                text = s.noFileOpen,
                                                color = colors.textSecondary,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            FlintStatusChip(
                                                label = s.openQuickSearch,
                                                icon = FlintIconType.Search,
                                                onClick = { paletteOpen = true },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Built-in Display (noVNC) / Web / WebGL Preview Pane
                        // Kept alive at 0.dp while typing in terminal so the WebView/noVNC WebSocket NEVER disconnects!
                        if (previewOpen) {
                            if (!previewExpanded && !terminalTypingMode) {
                                // Drag handle bar to resize display height smoothly
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(14.dp)
                                        .background(colors.surface1)
                                        .pointerInput(Unit) {
                                            detectVerticalDragGestures { _, dragAmount ->
                                                val deltaDp = dragAmount / density
                                                previewHeightDp = (previewHeightDp - deltaDp).coerceIn(140f, 640f)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(colors.hairline),
                                    )
                                }
                            } else if (!terminalTypingMode) {
                                FlintHorizontalHairline()
                            }
                            WebPreviewPane(
                                initialUrl = config.webPreviewUrl,
                                activeDistro = activeDistro,
                                guiBackend = config.guiBackend,
                                expanded = previewExpanded,
                                hidden = terminalTypingMode,
                                onToggleExpand = { previewExpanded = !previewExpanded },
                                onClose = {
                                    previewOpen = false
                                    previewExpanded = false
                                },
                                modifier = when {
                                    terminalTypingMode -> Modifier.height(1.dp).fillMaxWidth()
                                    previewExpanded -> Modifier.weight(1f).fillMaxWidth()
                                    else -> Modifier.height(previewHeightDp.dp).fillMaxWidth()
                                },
                            )
                        }

                        // Real VT100/PTY Terminal Drawer (hidden when display is expanded to fullscreen; takes full space above keyboard when typing on mobile)
                        if (terminalOpen && !(previewOpen && previewExpanded)) {
                            if (!terminalTypingMode) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(14.dp)
                                        .background(colors.surface1)
                                        .pointerInput(Unit) {
                                            detectVerticalDragGestures { _, dragAmount ->
                                                val deltaDp = dragAmount / density
                                                terminalHeightDp = (terminalHeightDp - deltaDp).coerceIn(130f, 540f)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(42.dp)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(colors.hairline),
                                    )
                                }
                            } else {
                                FlintHorizontalHairline()
                            }
                            RealTerminalPane(
                                activeDistro = activeDistro,
                                onFocusTerminal = { terminalFocused = true },
                                onClose = {
                                    terminalOpen = false
                                    terminalFocused = false
                                },
                                modifier = if (terminalTypingMode) {
                                    Modifier.weight(1f).fillMaxWidth()
                                } else {
                                    Modifier.height(terminalHeightDp.dp).fillMaxWidth()
                                },
                            )
                        }

                        // Touch coding symbol bar on compact/Android devices (hidden when terminal is open)
                        if (isCompact && activeFile != null && !terminalOpen) {
                            FlintHorizontalHairline()
                            FlintCodingAccessoryBar(
                                onInsert = { snippet ->
                                    buffers[activeFile.relativePath] = activeBuffer.insertAtCursor(snippet)
                                },
                            )
                        }
                    }
                }

                // 3. Minimal Bottom Status Bar (hidden when keyboard is open on mobile so extra keys sit flush above keyboard)
                if (!(isCompact && effectiveImeVisible)) {
                    FlintHorizontalHairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .background(colors.surface1)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.clickable { projectPickerOpen = true },
                            ) {
                                FlintIcon(
                                    type = FlintIconType.Folder,
                                    tint = colors.textMuted,
                                    size = 12.dp,
                                )
                                Text(
                                    text = activeProject?.name ?: s.noProjectSelected,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                            if (!isCompact) {
                                Text(
                                    text = LinuxRuntime.hostSummary(),
                                    color = colors.textMuted,
                                    fontSize = 11.sp,
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (activeFile != null) {
                                Text(
                                    text = "Ln $cursorLine, Col $cursorCol",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Text(
                                    text = activeFile.language.displayName,
                                    color = colors.textMuted,
                                    fontSize = 11.sp,
                                )
                            }
                            if (!isCompact) {
                                Text(
                                    text = "UTF-8",
                                    color = colors.textMuted,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                    }
                }
            }

            // Mobile Drawer Overlay for File Explorer
            if (sidebarOpen && isCompact) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x99000000))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { sidebarOpen = false },
                ) {
                    Row(modifier = Modifier.fillMaxHeight()) {
                        ExplorerSidebar(
                            activeProject = activeProject,
                            files = workspaceFiles,
                            activePath = activePath,
                            onOpenProjectPicker = {
                                sidebarOpen = false
                                projectPickerOpen = true
                            },
                            onSelect = {
                                openFile(it)
                                sidebarOpen = false
                            },
                            onNewFile = {
                                createUntitledFile()
                                sidebarOpen = false
                            },
                            onRefresh = { refreshWorkspaceFiles() },
                            onClose = { sidebarOpen = false },
                            modifier = Modifier
                                .widthIn(max = 280.dp)
                                .fillMaxWidth(0.8f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {},
                        )
                        FlintVerticalHairline()
                    }
                }
            }

            // Searchable Command Palette / Quick Open
            if (paletteOpen) {
                QuickOpenPalette(
                    files = workspaceFiles,
                    activePath = activePath,
                    onSelect = {
                        openFile(it)
                        paletteOpen = false
                    },
                    onDismiss = { paletteOpen = false },
                )
            }

            // Linux Distribution Picker & Rootfs Installer Modal
            if (distroPickerOpen) {
                DistroPickerDialog(
                    distros = allDistros,
                    installedIds = installedDistroIds,
                    activeDistro = activeDistro,
                    multiContainerEnabled = config.multiContainerEnabled,
                    activeProjectName = activeProject?.name ?: s.noProjectSelected,
                    installingDistroId = installingDistroId,
                    installProgress = installProgress,
                    installError = installError,
                    onSelectActive = { distro ->
                        activeDistro = distro
                        if (config.multiContainerEnabled) {
                            activeProject?.path?.let { FlintSettings.setProjectContainerId(it, distro.id) }
                        }
                        distroPickerOpen = false
                    },
                    onInstall = { distro ->
                        installingDistroId = distro.id
                        installError = null
                        installProgress = DistroInstallProgress("Starting...", 0.02f)
                        scope.launch {
                            val result = LinuxRuntime.installDistro(distro) { progress ->
                                installProgress = progress
                            }
                            installingDistroId = null
                            installProgress = null
                            result.onSuccess {
                                installedDistroIds = LinuxRuntime.installedDistroIds()
                                activeDistro = distro
                                if (config.multiContainerEnabled) {
                                    activeProject?.path?.let { FlintSettings.setProjectContainerId(it, distro.id) }
                                }
                            }.onFailure { err ->
                                installError = err.message ?: "Installation failed"
                            }
                        }
                    },
                    onRemove = { distro ->
                        scope.launch {
                            LinuxRuntime.removeDistro(distro.id)
                            if (distro.isCustom) {
                                customDistros = customDistros.filterNot { it.id == distro.id }
                                FlintSettings.saveCustomDistros(customDistros)
                            }
                            installedDistroIds = LinuxRuntime.installedDistroIds()
                            if (activeDistro?.id == distro.id) {
                                activeDistro = (DistroCatalog.all + customDistros)
                                    .firstOrNull { it.id in installedDistroIds }
                            }
                        }
                    },
                    onAddCustomContainer = { newDistro ->
                        val updated = customDistros.filterNot { it.id == newDistro.id } + newDistro
                        customDistros = updated
                        FlintSettings.saveCustomDistros(updated)
                    },
                    onOpenSettings = {
                        distroPickerOpen = false
                        settingsOpen = true
                    },
                    onDismiss = {
                        if (installingDistroId == null) distroPickerOpen = false
                    },
                )
            }

            // Flint Settings Modal (Multi-container toggle, X11/GPU, Web Preview)
            if (settingsOpen) {
                SettingsDialog(
                    config = config,
                    onUpdate = { next ->
                        config = next
                        FlintSettings.save(next)
                    },
                    onDismiss = { settingsOpen = false },
                )
            }

            // Local Project Switcher & Internal Storage Folder Picker
            if (projectPickerOpen) {
                ProjectPickerDialog(
                    projects = projects,
                    activeProject = activeProject,
                    onSelectProject = { entry ->
                        WorkspaceFs.selectProject(entry.path)
                        reloadProjectWorkspace()
                        if (config.multiContainerEnabled) {
                            val boundId = FlintSettings.getProjectContainerId(entry.path)
                            allDistros.firstOrNull { it.id == boundId && it.id in installedDistroIds }
                                ?.let { activeDistro = it }
                        }
                        activeTerminalTab()?.lines?.add("[project] Switched workspace -> ${entry.path}")
                        projectPickerOpen = false
                    },
                    onAddProject = { path ->
                        WorkspaceFs.addProject(path).onSuccess { entry ->
                            reloadProjectWorkspace()
                            activeTerminalTab()?.lines?.add("[project] Added & mounted -> ${entry.path}")
                        }
                    },
                    onRemoveProject = { entry ->
                        WorkspaceFs.removeProject(entry.path)
                        reloadProjectWorkspace()
                    },
                    onDismiss = { projectPickerOpen = false },
                )
            }
        }
        }
    }
}

@Composable
private fun ExplorerSidebar(
    activeProject: ProjectEntry?,
    files: List<DiskFileEntry>,
    activePath: String,
    onOpenProjectPicker: () -> Unit,
    onSelect: (DiskFileEntry) -> Unit,
    onNewFile: () -> Unit,
    onRefresh: () -> Unit,
    onClose: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val colors = FlintTheme.colors
    val s = flintStrings
    val grouped = remember(files.toList()) { files.groupBy { it.folder } }
    val expandedFolders = remember { mutableStateMapOf<String, Boolean>() }

    Column(
        modifier = modifier
            .width(248.dp)
            .fillMaxHeight()
            .background(colors.surface1)
            .padding(horizontal = 8.dp, vertical = 10.dp),
    ) {
        // Workspace / Project Switcher card
        val switcherShape = RoundedCornerShape(8.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(switcherShape)
                .background(colors.surface2)
                .border(1.dp, colors.hairline, switcherShape)
                .clickable(onClick = onOpenProjectPicker)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = activeProject?.name ?: s.noProjectSelected,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = activeProject?.path ?: s.selectProjectHint,
                    color = colors.textMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FlintIcon(
                type = FlintIconType.ChevronDown,
                tint = colors.textMuted,
                size = 13.dp,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = s.explorer,
                color = colors.textMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlintStatusChip(label = s.sync, onClick = onRefresh)
                FlintIconButton(icon = FlintIconType.Plus, onClick = onNewFile)
                if (onClose != null) {
                    FlintIconButton(icon = FlintIconType.Close, onClick = onClose)
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            grouped.forEach { (folder, folderFiles) ->
                val isExpanded = expandedFolders[folder] ?: true
                FlintTreeRow(
                    label = if (folder == ".") "/workspace" else folder,
                    depth = 0,
                    isFolder = true,
                    expanded = isExpanded,
                    onClick = { expandedFolders[folder] = !isExpanded },
                )
                if (isExpanded) {
                    folderFiles.forEach { file ->
                        FlintTreeRow(
                            label = file.name,
                            depth = 1,
                            isFolder = false,
                            selected = file.relativePath == activePath,
                            dotColor = languageDotColor(file.language),
                            onClick = { onSelect(file) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomPanel(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onClose: () -> Unit,
    sessions: List<TerminalTabState>,
    activeSessionId: Int,
    onSelectSession: (Int) -> Unit,
    onNewSession: () -> Unit,
    onCloseSession: (Int) -> Unit,
    lines: List<String>,
    input: String,
    onInputChange: (String) -> Unit,
    onClear: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FlintTheme.colors
    val s = flintStrings
    val clipboard = LocalClipboardManager.current
    val terminalScroll = rememberScrollState()

    LaunchedEffect(lines.size, lines.lastOrNull(), activeSessionId) {
        terminalScroll.animateScrollTo(terminalScroll.maxValue)
    }

    Column(
        modifier = modifier
            .background(colors.surface1),
    ) {
        // Header row: Terminal / Problems + Clear / Copy / Close
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                PanelTabLabel(s.terminal, selectedTab == 0) { onSelectTab(0) }
                PanelTabLabel(s.problems, selectedTab == 1) { onSelectTab(1) }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectedTab == 0) {
                    FlintStatusChip(
                        label = s.clear,
                        onClick = onClear,
                    )
                    if (lines.isNotEmpty()) {
                        FlintStatusChip(
                            label = s.copy,
                            onClick = {
                                clipboard.setText(AnnotatedString(lines.joinToString("\n")))
                            },
                        )
                    }
                }
                FlintIconButton(icon = FlintIconType.Close, onClick = onClose)
            }
        }

        // Session tabs strip (Term 1, Term 2, +)
        if (selectedTab == 0) {
            FlintHorizontalHairline()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .background(colors.surface1)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sessions.forEach { session ->
                    val isSelected = session.id == activeSessionId
                    val chipShape = RoundedCornerShape(6.dp)
                    Row(
                        modifier = Modifier
                            .clip(chipShape)
                            .background(if (isSelected) colors.surface2 else Color.Transparent)
                            .border(
                                1.dp,
                                if (isSelected) colors.accent else colors.hairline,
                                chipShape,
                            )
                            .clickable { onSelectSession(session.id) }
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = "${session.title} (${session.distroLabel})",
                            color = if (isSelected) colors.textPrimary else colors.textSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                        if (sessions.size > 1) {
                            Box(
                                modifier = Modifier
                                    .clickable { onCloseSession(session.id) }
                                    .padding(2.dp),
                            ) {
                                FlintIcon(
                                    type = FlintIconType.Close,
                                    tint = colors.textMuted,
                                    size = 10.dp,
                                )
                            }
                        }
                    }
                }
                FlintStatusChip(
                    label = s.newSession,
                    dotColor = colors.accent,
                    onClick = onNewSession,
                )
            }
        }

        FlintHorizontalHairline()

        if (selectedTab == 0) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(colors.surface0)
                    .verticalScroll(terminalScroll)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                SelectionContainer {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        lines.forEach { line ->
                            Text(
                                text = line,
                                color = when {
                                    line.startsWith("[") && line.contains("]$ ") -> colors.accent
                                    line.startsWith("[session ") -> colors.statusWarning
                                    line.contains("ok.") -> colors.statusSuccess
                                    else -> colors.textSecondary
                                },
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }

            FlintHorizontalHairline()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(colors.surface1)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(7.dp))
                        .background(colors.surface0)
                        .border(1.dp, colors.hairline, RoundedCornerShape(7.dp))
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "$",
                        color = colors.accent,
                        fontSize = 13.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    )
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (input.isEmpty()) {
                            Text(
                                text = s.enterCommandPlaceholder,
                                color = colors.textMuted,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                        BasicTextField(
                            value = input,
                            onValueChange = onInputChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                            ),
                            cursorBrush = SolidColor(colors.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { onSubmit() }),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                FlintStatusChip(
                    label = s.send,
                    dotColor = colors.accent,
                    onClick = onSubmit,
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(colors.surface0),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = s.noProblems,
                    color = colors.textMuted,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun PanelTabLabel(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = FlintTheme.colors
    Text(
        text = label,
        color = if (selected) colors.textPrimary else colors.textMuted,
        fontSize = 11.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    )
}

@Composable
private fun QuickOpenPalette(
    files: List<DiskFileEntry>,
    activePath: String,
    onSelect: (DiskFileEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FlintTheme.colors
    val s = flintStrings
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, files.size) {
        if (query.isBlank()) files
        else files.filter {
            it.relativePath.contains(query, ignoreCase = true) || it.name.contains(query, ignoreCase = true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x88000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .padding(top = 56.dp, start = 16.dp, end = 16.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface2)
                .border(1.dp, colors.hairline, RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(colors.surface0)
                    .border(1.dp, colors.hairline, RoundedCornerShape(7.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FlintIcon(type = FlintIconType.Search, tint = colors.textMuted, size = 15.dp)
                Box(modifier = Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(
                            text = s.searchFilesPlaceholder,
                            color = colors.textMuted,
                            fontSize = 13.sp,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.sp),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            FlintHorizontalHairline()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                filtered.forEach { file ->
                    FlintTreeRow(
                        label = file.relativePath,
                        depth = 0,
                        isFolder = false,
                        selected = file.relativePath == activePath,
                        dotColor = languageDotColor(file.language),
                        onClick = { onSelect(file) },
                    )
                }
                if (filtered.isEmpty()) {
                    Text(
                        text = s.noMatchingFiles,
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
        }
    }
}
