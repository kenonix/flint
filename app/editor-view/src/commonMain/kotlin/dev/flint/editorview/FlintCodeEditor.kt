package dev.flint.editorview

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.flint.designsystem.FlintTheme
import dev.flint.designsystem.FlintVerticalHairline

/**
 * Editable syntax-highlighted code editor with synced line-number gutter
 * and horizontal scrolling (native Android IME + Desktop keyboard support).
 */
@Composable
fun FlintCodeEditor(
    value: TextFieldValue,
    language: CodeLanguage,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FlintTheme.colors
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()

    val lineCount = remember(value.text) {
        value.text.count { it == '\n' } + 1
    }
    val currentLine = remember(value.text, value.selection) {
        val offset = value.selection.start.coerceIn(0, value.text.length)
        value.text.substring(0, offset).count { it == '\n' } + 1
    }

    val transformation = remember(language, colors) {
        SyntaxHighlightTransformation(language, colors)
    }

    val codeTextStyle = remember(colors) {
        TextStyle(
            color = colors.textPrimary,
            fontSize = 13.5.sp,
            lineHeight = 21.sp,
            fontFamily = FontFamily.Monospace,
        )
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface0),
    ) {
        // Line-number gutter (synced with editor vertical scroll)
        Column(
            modifier = Modifier
                .width(46.dp)
                .fillMaxHeight()
                .background(colors.surface0)
                .verticalScroll(verticalScroll)
                .padding(top = 12.dp, bottom = 120.dp, end = 10.dp),
            horizontalAlignment = Alignment.End,
        ) {
            for (line in 1..lineCount) {
                Text(
                    text = line.toString(),
                    color = if (line == currentLine) colors.textPrimary else colors.textMuted,
                    fontSize = 12.sp,
                    lineHeight = 21.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (line == currentLine) FontWeight.Medium else FontWeight.Normal,
                    textAlign = TextAlign.End,
                )
            }
        }

        FlintVerticalHairline()

        // Code editing viewport (vertical + horizontal scroll, no messy wrapping)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(verticalScroll)
                .horizontalScroll(horizontalScroll)
                .padding(start = 12.dp, top = 12.dp, end = 48.dp, bottom = 120.dp),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = codeTextStyle,
                cursorBrush = SolidColor(colors.accent),
                visualTransformation = transformation,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * Compact touch-friendly symbol bar for fast coding on Android phones & tablets.
 */
@Composable
fun FlintCodingAccessoryBar(
    onInsert: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FlintTheme.colors
    val keys = remember {
        listOf("TAB" to "    ", "{" to "{", "}" to "}", "(" to "(", ")" to ")", "[" to "[", "]" to "]", "<" to "<", ">" to ">", ";" to ";", "=" to "=", "\"" to "\"", "->" to "->", "/" to "/")
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .background(colors.surface1)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        keys.forEach { (label, insertText) ->
            val shape = RoundedCornerShape(6.dp)
            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(colors.surface3)
                    .border(1.dp, colors.hairline, shape)
                    .clickable { onInsert(insertText) }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

fun TextFieldValue.insertAtCursor(snippet: String): TextFieldValue {
    val start = selection.min.coerceIn(0, text.length)
    val end = selection.max.coerceIn(0, text.length)
    val updated = text.substring(0, start) + snippet + text.substring(end)
    val newCursor = start + snippet.length
    return copy(text = updated, selection = TextRange(newCursor))
}

fun TextFieldValue.cursorLineAndColumn(): Pair<Int, Int> {
    val pos = selection.start.coerceIn(0, text.length)
    val prefix = text.substring(0, pos)
    val line = prefix.count { it == '\n' } + 1
    val lastNewline = prefix.lastIndexOf('\n')
    val col = pos - lastNewline
    return line to col
}
