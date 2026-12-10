package dev.flint.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Built-in Display (noVNC / Xvfb) & Web/WebGL preview panel.
 */
@Composable
expect fun WebPreviewPane(
    initialUrl: String,
    activeDistro: LinuxDistro?,
    guiBackend: GuiBackend,
    expanded: Boolean,
    hidden: Boolean = false,
    onToggleExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
)
