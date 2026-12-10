package dev.flint.shared

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Real VT100/xterm PTY terminal panel.
 * - Android: backed by Termux's native PTY (`libtermux.so`) + `TerminalView` (real cursor, ANSI colors, vim/htop/Tab/Ctrl+C).
 * - Desktop: backed by host `/bin/bash` multi-session terminal.
 */
@Composable
expect fun RealTerminalPane(
    activeDistro: LinuxDistro?,
    onFocusTerminal: () -> Unit = {},
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
)
