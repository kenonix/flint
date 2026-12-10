package dev.flint.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class FlintIconType {
    Sidebar,
    Search,
    Terminal,
    Close,
    ChevronRight,
    ChevronDown,
    Folder,
    File,
    GitBranch,
    Play,
    Plus,
    Settings,
    Preview,
}

/**
 * Lightweight Lucide-inspired 1.5dp stroke icons matching OpenWork / Zed minimalism.
 */
@Composable
fun FlintIcon(
    type: FlintIconType,
    tint: Color = FlintTheme.colors.textSecondary,
    size: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(
            width = (w * 0.1f).coerceAtLeast(1.4.dp.toPx()),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )

        when (type) {
            FlintIconType.Sidebar -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.16f),
                    size = Size(w * 0.76f, h * 0.68f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.38f, h * 0.16f),
                    end = Offset(w * 0.38f, h * 0.84f),
                    strokeWidth = stroke.width,
                )
            }

            FlintIconType.Search -> {
                drawCircle(
                    color = tint,
                    radius = w * 0.28f,
                    center = Offset(w * 0.44f, h * 0.44f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.65f, h * 0.65f),
                    end = Offset(w * 0.86f, h * 0.86f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
            }

            FlintIconType.Terminal -> {
                val p = Path().apply {
                    moveTo(w * 0.18f, h * 0.28f)
                    lineTo(w * 0.44f, h * 0.50f)
                    lineTo(w * 0.18f, h * 0.72f)
                }
                drawPath(p, color = tint, style = stroke)
                drawLine(
                    color = tint,
                    start = Offset(w * 0.52f, h * 0.72f),
                    end = Offset(w * 0.84f, h * 0.72f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
            }

            FlintIconType.Close -> {
                drawLine(
                    color = tint,
                    start = Offset(w * 0.24f, h * 0.24f),
                    end = Offset(w * 0.76f, h * 0.76f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.76f, h * 0.24f),
                    end = Offset(w * 0.24f, h * 0.76f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
            }

            FlintIconType.ChevronRight -> {
                val p = Path().apply {
                    moveTo(w * 0.36f, h * 0.22f)
                    lineTo(w * 0.66f, h * 0.50f)
                    lineTo(w * 0.36f, h * 0.78f)
                }
                drawPath(p, color = tint, style = stroke)
            }

            FlintIconType.ChevronDown -> {
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.36f)
                    lineTo(w * 0.50f, h * 0.66f)
                    lineTo(w * 0.78f, h * 0.36f)
                }
                drawPath(p, color = tint, style = stroke)
            }

            FlintIconType.Folder -> {
                val p = Path().apply {
                    moveTo(w * 0.12f, h * 0.26f)
                    lineTo(w * 0.40f, h * 0.26f)
                    lineTo(w * 0.50f, h * 0.36f)
                    lineTo(w * 0.88f, h * 0.36f)
                    lineTo(w * 0.88f, h * 0.78f)
                    lineTo(w * 0.12f, h * 0.78f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
            }

            FlintIconType.File -> {
                val p = Path().apply {
                    moveTo(w * 0.24f, h * 0.14f)
                    lineTo(w * 0.60f, h * 0.14f)
                    lineTo(w * 0.78f, h * 0.32f)
                    lineTo(w * 0.78f, h * 0.86f)
                    lineTo(w * 0.24f, h * 0.86f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
            }

            FlintIconType.GitBranch -> {
                drawCircle(tint, w * 0.11f, Offset(w * 0.30f, h * 0.24f), style = stroke)
                drawCircle(tint, w * 0.11f, Offset(w * 0.30f, h * 0.76f), style = stroke)
                drawCircle(tint, w * 0.11f, Offset(w * 0.72f, h * 0.34f), style = stroke)
                drawLine(
                    tint,
                    Offset(w * 0.30f, h * 0.35f),
                    Offset(w * 0.30f, h * 0.65f),
                    strokeWidth = stroke.width,
                )
                val branch = Path().apply {
                    moveTo(w * 0.72f, h * 0.45f)
                    cubicTo(w * 0.72f, h * 0.62f, w * 0.30f, h * 0.52f, w * 0.30f, h * 0.65f)
                }
                drawPath(branch, color = tint, style = stroke)
            }

            FlintIconType.Play -> {
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.20f)
                    lineTo(w * 0.80f, h * 0.50f)
                    lineTo(w * 0.28f, h * 0.80f)
                    close()
                }
                drawPath(p, color = tint, style = stroke)
            }

            FlintIconType.Plus -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.20f), Offset(w * 0.50f, h * 0.80f), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.20f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), stroke.width, StrokeCap.Round)
            }

            FlintIconType.Settings -> {
                drawCircle(tint, w * 0.16f, Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawCircle(tint, w * 0.34f, Offset(w * 0.50f, h * 0.50f), style = stroke)
            }

            FlintIconType.Preview -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.18f),
                    size = Size(w * 0.76f, h * 0.64f),
                    cornerRadius = CornerRadius(w * 0.12f, w * 0.12f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.12f, h * 0.38f),
                    end = Offset(w * 0.88f, h * 0.38f),
                    strokeWidth = stroke.width,
                )
            }
        }
    }
}
