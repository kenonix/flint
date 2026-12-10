package dev.flint.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FlintHorizontalHairline(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(FlintTheme.colors.hairline),
    )
}

@Composable
fun FlintVerticalHairline(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(1.dp)
            .background(FlintTheme.colors.hairline),
    )
}

@Composable
fun FlintIconButton(
    icon: FlintIconType,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FlintTheme.colors
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .size(34.dp)
            .clip(shape)
            .background(if (active) colors.surface2 else Color.Transparent)
            .then(
                if (active) Modifier.border(1.dp, colors.hairline, shape) else Modifier,
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        FlintIcon(
            type = icon,
            tint = if (active) colors.textPrimary else colors.textSecondary,
            size = 17.dp,
        )
    }
}

@Composable
fun FlintStatusChip(
    label: String,
    dotColor: Color? = null,
    icon: FlintIconType? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = FlintTheme.colors
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(colors.surface2)
            .border(1.dp, colors.hairline, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            FlintIcon(type = icon, tint = colors.textSecondary, size = 12.dp)
        }
        if (dotColor != null) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
        }
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 11.sp,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun FlintEditorTab(
    title: String,
    selected: Boolean,
    dotColor: Color,
    modified: Boolean = false,
    onClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FlintTheme.colors
    Box(
        modifier = modifier
            .height(36.dp)
            .background(if (selected) colors.surface0 else colors.surface1)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = title,
                color = if (selected) colors.textPrimary else colors.textSecondary,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (modified) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(colors.accent),
                )
            }
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                FlintIcon(
                    type = FlintIconType.Close,
                    tint = colors.textMuted,
                    size = 11.dp,
                )
            }
        }
        // Subtle top accent line on active tab
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(colors.accent),
            )
        }
    }
}

@Composable
fun FlintTreeRow(
    label: String,
    depth: Int,
    isFolder: Boolean,
    expanded: Boolean = false,
    selected: Boolean = false,
    dotColor: Color? = null,
    badge: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FlintTheme.colors
    val shape = RoundedCornerShape(6.dp)
    val startPad: Dp = (10 + depth * 14).dp

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) colors.surface2 else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = startPad, end = 10.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (isFolder) {
            FlintIcon(
                type = if (expanded) FlintIconType.ChevronDown else FlintIconType.ChevronRight,
                tint = colors.textMuted,
                size = 12.dp,
            )
            FlintIcon(
                type = FlintIconType.Folder,
                tint = colors.textSecondary,
                size = 14.dp,
            )
        } else {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            } else {
                FlintIcon(
                    type = FlintIconType.File,
                    tint = colors.textMuted,
                    size = 14.dp,
                )
            }
        }

        Text(
            text = label,
            color = if (selected) colors.textPrimary else colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )

        if (!badge.isNullOrEmpty()) {
            Text(
                text = badge,
                color = when (badge) {
                    "M" -> colors.statusWarning
                    "A" -> colors.statusSuccess
                    else -> colors.textMuted
                },
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
