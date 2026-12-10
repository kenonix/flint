package dev.flint.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.flint.designsystem.FlintHorizontalHairline
import dev.flint.designsystem.FlintIcon
import dev.flint.designsystem.FlintIconButton
import dev.flint.designsystem.FlintIconType
import dev.flint.designsystem.FlintStatusChip
import dev.flint.designsystem.FlintTheme

private class DesktopTermTab(
    val id: Int,
    val title: String,
) {
    val lines = mutableStateListOf<String>()
    var session: TerminalSession? = null
}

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
    val tabs = remember { mutableStateListOf<DesktopTermTab>() }
    var activeId by remember { mutableStateOf(-1) }
    var input by remember { mutableStateOf("") }
    val scroll = rememberScrollState()

    fun createTab(): DesktopTermTab {
        val id = nextId++
        val tab = DesktopTermTab(id, "Term $id")
        val session = TerminalSession(
            distro = activeDistro,
            onChunk = { chunk ->
                chunk.replace("\r\n", "\n").lines().forEach { line ->
                    if (line.isNotEmpty()) tab.lines.add(line)
                }
            },
            onExit = { code -> tab.lines.add("[exit $code]") },
        )
        tab.session = session
        session.start()
        tabs.add(tab)
        activeId = id
        return tab
    }

    if (tabs.isEmpty()) createTab()

    DisposableEffect(Unit) {
        onDispose { tabs.forEach { it.session?.close() } }
    }

    val current = tabs.find { it.id == activeId } ?: tabs.firstOrNull()

    LaunchedEffect(current?.lines?.size) {
        scroll.animateScrollTo(scroll.maxValue)
    }

    Column(modifier = modifier.background(colors.surface1)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(text = s.terminal, color = colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                tabs.forEach { tab ->
                    val sel = tab.id == activeId
                    FlintStatusChip(
                        label = tab.title,
                        dotColor = if (sel) colors.accent else null,
                        onClick = { activeId = tab.id },
                    )
                }
                FlintStatusChip(label = s.newSession, onClick = { createTab() })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FlintStatusChip(label = s.clear, onClick = { current?.lines?.clear() })
                FlintStatusChip(
                    label = s.copy,
                    onClick = {
                        current?.lines?.joinToString("\n")?.let { clipboard.setText(AnnotatedString(it)) }
                    },
                )
                FlintIconButton(icon = FlintIconType.Close, onClick = onClose)
            }
        }

        FlintHorizontalHairline()

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(colors.surface0)
                .verticalScroll(scroll)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    current?.lines?.forEach { line ->
                        Text(
                            text = line,
                            color = colors.textSecondary,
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
                .height(42.dp)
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
                Text("$", color = colors.accent, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        val cmd = input
                        input = ""
                        if (cmd.trim() == "clear") current?.lines?.clear()
                        else {
                            current?.lines?.add("$ $cmd")
                            current?.session?.sendLine(cmd)
                        }
                    }),
                    modifier = Modifier.weight(1f),
                )
            }
            FlintStatusChip(
                label = s.send,
                dotColor = colors.accent,
                onClick = {
                    val cmd = input
                    input = ""
                    if (cmd.trim() == "clear") current?.lines?.clear()
                    else {
                        current?.lines?.add("$ $cmd")
                        current?.session?.sendLine(cmd)
                    }
                },
            )
        }
    }
}
