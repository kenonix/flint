package dev.flint.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Built-in Web / WebGL preview panel (hardware-accelerated Android WebView / Desktop browser launcher).
 */
@Composable
expect fun WebPreviewPane(
    initialUrl: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
)
