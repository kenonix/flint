package dev.flint.editorview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.flint.designsystem.FlintTheme
import kotlin.math.floor
import kotlin.math.max

/**
 * Custom Skia Canvas code editor surface (virtualized viewport rendering).
 * Designed to receive visible line slices + syntax spans from Rust `flint-core`.
 */
@Composable
fun FlintEditorCanvas(
    lines: List<String>,
    modifier: Modifier = Modifier,
) {
    val colors = FlintTheme.colors
    val textMeasurer = rememberTextMeasurer()

    var scrollOffsetPx by remember(lines) { mutableFloatStateOf(0f) }
    var activeLine by remember(lines) { mutableIntStateOf(0) }

    val codeStyle = remember(colors) {
        TextStyle(
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
        )
    }
    val commentStyle = remember(colors) {
        codeStyle.copy(color = colors.syntaxComment)
    }
    val gutterStyle = remember(colors) {
        TextStyle(
            color = colors.textMuted,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface0)
            .pointerInput(lines) {
                detectVerticalDragGestures { _, dragAmount ->
                    val lineHeightPx = 22.dp.toPx()
                    val maxScroll = max(0f, lines.size * lineHeightPx - size.height * 0.5f)
                    scrollOffsetPx = (scrollOffsetPx - dragAmount).coerceIn(0f, maxScroll)
                }
            }
            .pointerInput(lines) {
                detectTapGestures { offset ->
                    val lineHeightPx = 22.dp.toPx()
                    val clicked = floor((offset.y + scrollOffsetPx) / lineHeightPx).toInt()
                    if (clicked in lines.indices) {
                        activeLine = clicked
                    }
                }
            },
    ) {
        val lineHeightPx = 22.dp.toPx()
        val gutterWidthPx = 48.dp.toPx()
        val topPaddingPx = 8.dp.toPx()

        // Gutter hairline separator
        drawLine(
            color = colors.hairline,
            start = Offset(gutterWidthPx, 0f),
            end = Offset(gutterWidthPx, size.height),
            strokeWidth = 1f,
        )

        val firstVisible = max(0, floor(scrollOffsetPx / lineHeightPx).toInt())
        val visibleCount = (size.height / lineHeightPx).toInt() + 2
        val lastVisible = minOf(lines.lastIndex, firstVisible + visibleCount)

        for (index in firstVisible..lastVisible) {
            val y = topPaddingPx + index * lineHeightPx - scrollOffsetPx

            // Active line subtle highlight
            if (index == activeLine) {
                drawRect(
                    color = colors.surface2,
                    topLeft = Offset(gutterWidthPx + 1f, y - 2f),
                    size = Size(size.width - gutterWidthPx - 1f, lineHeightPx),
                )
            }

            // Line number
            val lineNum = (index + 1).toString()
            val numLayout = textMeasurer.measure(lineNum, gutterStyle)
            drawText(
                textLayoutResult = numLayout,
                topLeft = Offset(gutterWidthPx - numLayout.size.width - 12.dp.toPx(), y + 1f),
            )

            // Code line (comment heuristic until Rust Tree-sitter spans are wired)
            val lineText = lines[index]
            val style = if (lineText.trimStart().startsWith("//")) commentStyle else codeStyle
            val codeLayout = textMeasurer.measure(lineText, style)
            drawText(
                textLayoutResult = codeLayout,
                topLeft = Offset(gutterWidthPx + 14.dp.toPx(), y),
            )
        }
    }
}
