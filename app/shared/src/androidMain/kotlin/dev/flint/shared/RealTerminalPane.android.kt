package dev.flint.shared

import android.content.Context
import android.graphics.Typeface
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TerminalSession as TermuxSession
import com.termux.terminal.TerminalSessionClient
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient
import dev.flint.designsystem.FlintHorizontalHairline
import dev.flint.designsystem.FlintIcon
import dev.flint.designsystem.FlintIconButton
import dev.flint.designsystem.FlintIconType
import dev.flint.designsystem.FlintStatusChip
import dev.flint.designsystem.FlintTheme

private class AndroidPtyTab(
    val id: Int,
    val title: String,
    val distroLabel: String,
    val session: TermuxSession,
)

@Composable
actual fun RealTerminalPane(
    activeDistro: LinuxDistro?,
    onFocusTerminal: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier,
) {
    val colors = FlintTheme.colors
    val s = flintStrings
    val clipboard = LocalClipboardManager.current

    var nextId by remember { mutableStateOf(1) }
    val tabs = remember { mutableStateListOf<AndroidPtyTab>() }
    var activeTabId by remember { mutableStateOf(-1) }
    var terminalViewRef by remember { mutableStateOf<TerminalView?>(null) }
    var textSizePx by remember { mutableStateOf(34) }
    var updateCounter by remember { mutableStateOf(0) }

    val sessionClient = remember {
        object : TerminalSessionClient {
            override fun onTextChanged(changedSession: TermuxSession) {
                terminalViewRef?.onScreenUpdated()
            }

            override fun onTitleChanged(changedSession: TermuxSession) {
                updateCounter++
            }

            override fun onSessionFinished(finishedSession: TermuxSession) {
                terminalViewRef?.onScreenUpdated()
            }

            override fun onCopyTextToClipboard(session: TermuxSession, text: String?) {
                if (!text.isNullOrEmpty()) {
                    clipboard.setText(AnnotatedString(text))
                }
            }

            override fun onPasteTextFromClipboard(session: TermuxSession?) {
                val clip = clipboard.getText()?.text ?: return
                session?.write(clip)
            }

            override fun onBell(session: TermuxSession) {}
            override fun onColorsChanged(session: TermuxSession) {
                terminalViewRef?.onScreenUpdated()
            }

            override fun onTerminalCursorStateChange(state: Boolean) {}
            override fun getTerminalCursorStyle(): Int = TerminalEmulator.DEFAULT_TERMINAL_CURSOR_STYLE
            override fun logError(tag: String?, message: String?) {}
            override fun logWarn(tag: String?, message: String?) {}
            override fun logInfo(tag: String?, message: String?) {}
            override fun logDebug(tag: String?, message: String?) {}
            override fun logVerbose(tag: String?, message: String?) {}
            override fun logStackTraceWithMessage(tag: String?, message: String?, e: Exception?) {}
            override fun logStackTrace(tag: String?, e: Exception?) {}
        }
    }

    fun createPtyTab(distro: LinuxDistro?): AndroidPtyTab {
        val spec = LinuxRuntime.buildPtyLaunchSpec(distro)
        val id = nextId++
        val label = distro?.id ?: "sh"
        val session = TermuxSession(
            spec.executablePath,
            spec.cwd,
            spec.args,
            spec.env,
            TerminalEmulator.DEFAULT_TERMINAL_TRANSCRIPT_ROWS,
            sessionClient,
        )
        val tab = AndroidPtyTab(
            id = id,
            title = "Term $id",
            distroLabel = label,
            session = session,
        )
        tabs.add(tab)
        activeTabId = id
        terminalViewRef?.attachSession(session)
        return tab
    }

    fun closePtyTab(id: Int) {
        val idx = tabs.indexOfFirst { it.id == id }
        if (idx == -1) return
        tabs[idx].session.finishIfRunning()
        tabs.removeAt(idx)
        if (activeTabId == id) {
            val next = tabs.getOrNull(idx.coerceAtMost(tabs.lastIndex))
            activeTabId = next?.id ?: -1
            if (next != null) {
                terminalViewRef?.attachSession(next.session)
            }
        }
    }

    if (tabs.isEmpty()) {
        createPtyTab(activeDistro)
    }

    DisposableEffect(Unit) {
        onDispose {
            tabs.forEach { it.session.finishIfRunning() }
        }
    }

    val currentTab = tabs.find { it.id == activeTabId } ?: tabs.firstOrNull()

    Column(
        modifier = modifier.background(colors.surface1),
    ) {
        // Header row: TERMINAL + Clear + Copy + Close
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "${s.terminal} · PTY",
                color = colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlintStatusChip(
                    label = s.clear,
                    onClick = {
                        currentTab?.session?.write("\u000C")
                    },
                )
                FlintStatusChip(
                    label = s.copy,
                    onClick = {
                        val text = currentTab?.session?.emulator?.screen?.transcriptText?.trim()
                        if (!text.isNullOrEmpty()) {
                            clipboard.setText(AnnotatedString(text))
                        }
                    },
                )
                FlintIconButton(icon = FlintIconType.Close, onClick = onClose)
            }
        }

        // Session tabs strip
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
            tabs.forEach { tab ->
                val isSelected = tab.id == activeTabId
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
                        .clickable {
                            activeTabId = tab.id
                            terminalViewRef?.attachSession(tab.session)
                        }
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = "${tab.title} (${tab.distroLabel})",
                        color = if (isSelected) colors.textPrimary else colors.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    if (tabs.size > 1) {
                        Box(
                            modifier = Modifier
                                .clickable { closePtyTab(tab.id) }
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
                onClick = { createPtyTab(activeDistro) },
            )
        }

        FlintHorizontalHairline()

        // Real Termux VT100/xterm TerminalView
        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .background(colors.surface0),
            factory = { ctx ->
                TerminalView(ctx, null).apply {
                    setBackgroundColor(android.graphics.Color.parseColor("#0B0C0E"))
                    setTextSize(textSizePx)
                    setTypeface(Typeface.MONOSPACE)
                    isFocusable = true
                    isFocusableInTouchMode = true

                    setTerminalViewClient(object : TerminalViewClient {
                        override fun onScale(scale: Float): Float {
                            val next = (textSizePx * scale).toInt().coerceIn(22, 64)
                            textSizePx = next
                            setTextSize(next)
                            return 1.0f
                        }

                        override fun onSingleTapUp(e: MotionEvent?) {
                            onFocusTerminal()
                            requestFocus()
                            val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                            imm?.showSoftInput(this@apply, InputMethodManager.SHOW_IMPLICIT)
                        }

                        override fun shouldBackButtonBeMappedToEscape(): Boolean = false
                        override fun shouldEnforceCharBasedInput(): Boolean = false
                        override fun shouldUseCtrlSpaceWorkaround(): Boolean = false
                        override fun isTerminalViewSelected(): Boolean = true
                        override fun copyModeChanged(copyMode: Boolean) {}
                        override fun onKeyDown(keyCode: Int, e: KeyEvent?, session: TermuxSession?): Boolean {
                            if (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
                                session?.write("\r")
                                return true
                            }
                            return false
                        }
                        override fun onKeyUp(keyCode: Int, e: KeyEvent?): Boolean = false
                        override fun onLongPress(event: MotionEvent?): Boolean = false
                        override fun readControlKey(): Boolean = false
                        override fun readAltKey(): Boolean = false
                        override fun readShiftKey(): Boolean = false
                        override fun readFnKey(): Boolean = false
                        override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TermuxSession?): Boolean = false
                        override fun onEmulatorSet() {}
                        override fun logError(tag: String?, message: String?) {}
                        override fun logWarn(tag: String?, message: String?) {}
                        override fun logInfo(tag: String?, message: String?) {}
                        override fun logDebug(tag: String?, message: String?) {}
                        override fun logVerbose(tag: String?, message: String?) {}
                        override fun logStackTraceWithMessage(tag: String?, message: String?, e: Exception?) {}
                        override fun logStackTrace(tag: String?, e: Exception?) {}
                    })

                    currentTab?.let { attachSession(it.session) }
                    terminalViewRef = this
                }
            },
            update = { view ->
                if (currentTab != null && view.currentSession != currentTab.session) {
                    view.attachSession(currentTab.session)
                }
            },
        )

        FlintHorizontalHairline()

        // Compact terminal hardware/control keys bar (always flush above keyboard)
        val extraKeys = remember {
            listOf(
                "ESC" to "\u001B",
                "TAB" to "\t",
                "^C" to "\u0003",
                "^D" to "\u0004",
                "↵" to "\r",
                "↑" to "\u001B[A",
                "↓" to "\u001B[B",
                "←" to "\u001B[D",
                "→" to "\u001B[C",
                "/" to "/",
                "-" to "-",
                "|" to "|",
                "~" to "~",
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(colors.surface1)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            extraKeys.forEach { (label, seq) ->
                val shape = RoundedCornerShape(5.dp)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(colors.surface3)
                        .border(1.dp, colors.hairline, shape)
                        .clickable { currentTab?.session?.write(seq) }
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = colors.textPrimary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}
