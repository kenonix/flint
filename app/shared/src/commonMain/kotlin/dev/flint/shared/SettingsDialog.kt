package dev.flint.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.flint.designsystem.FlintHorizontalHairline
import dev.flint.designsystem.FlintIconButton
import dev.flint.designsystem.FlintIconType
import dev.flint.designsystem.FlintStatusChip
import dev.flint.designsystem.FlintTheme

@Composable
fun SettingsDialog(
    config: FlintConfig,
    onUpdate: (FlintConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FlintTheme.colors
    val s = flintStrings
    var draft by remember(config) { mutableStateOf(config) }

    fun apply(next: FlintConfig) {
        draft = next
        onUpdate(next)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface1)
                .border(1.dp, colors.hairline, RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {}
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = s.settingsTitle,
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = s.settingsSubtitle,
                        color = colors.textMuted,
                        fontSize = 11.sp,
                    )
                }
                FlintIconButton(icon = FlintIconType.Close, onClick = onDismiss)
            }

            FlintHorizontalHairline()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 0. Language Selector (System / 한국어 / English)
                SettingsSectionCard(
                    title = s.languageTitle,
                    subtitle = s.languageSubtitle,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            AppLanguage.System to s.langSystem,
                            AppLanguage.Korean to s.langKorean,
                            AppLanguage.English to s.langEnglish,
                        ).forEach { (lang, label) ->
                            val selected = draft.language == lang
                            FlintStatusChip(
                                label = label,
                                dotColor = if (selected) colors.accent else null,
                                onClick = { apply(draft.copy(language = lang)) },
                            )
                        }
                    }
                }

                // 1. Multi / Custom Container Option
                SettingsSectionCard(
                    title = s.multiContainerTitle,
                    subtitle = if (draft.multiContainerEnabled) s.multiContainerOnDesc else s.multiContainerOffDesc,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlintStatusChip(
                            label = if (draft.multiContainerEnabled) s.enabled else s.enableMultiContainer,
                            dotColor = if (draft.multiContainerEnabled) colors.statusSuccess else colors.textMuted,
                            onClick = { apply(draft.copy(multiContainerEnabled = !draft.multiContainerEnabled)) },
                        )
                    }
                }

                // 2. GUI Display Backend
                SettingsSectionCard(
                    title = s.guiOutputTitle,
                    subtitle = s.guiOutputSubtitle,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            GuiBackend.BuiltInDisplay to s.guiBuiltInDisplay,
                            GuiBackend.X11 to s.guiX11,
                            GuiBackend.WebPreview to s.guiWebPreview,
                            GuiBackend.Off to s.guiOff,
                        ).forEach { (backend, label) ->
                            val selected = draft.guiBackend == backend
                            FlintStatusChip(
                                label = label,
                                dotColor = if (selected) colors.accent else null,
                                onClick = { apply(draft.copy(guiBackend = backend)) },
                            )
                        }
                    }

                    if (draft.guiBackend == GuiBackend.BuiltInDisplay) {
                        Text(
                            text = s.builtInDisplayTip,
                            color = colors.textMuted,
                            fontSize = 10.sp,
                        )
                    }

                    if (draft.guiBackend == GuiBackend.X11) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "DISPLAY",
                                color = colors.textMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            Box(
                                modifier = Modifier
                                    .widthIn(min = 72.dp, max = 120.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.surface0)
                                    .border(1.dp, colors.hairline, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                BasicTextField(
                                    value = draft.x11Display,
                                    onValueChange = { apply(draft.copy(x11Display = it)) },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = colors.textPrimary,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    cursorBrush = SolidColor(colors.accent),
                                )
                            }
                            FlintStatusChip(
                                label = if (draft.gpuPassthrough) s.gpuOn else s.gpuOff,
                                dotColor = if (draft.gpuPassthrough) colors.statusSuccess else colors.textMuted,
                                onClick = { apply(draft.copy(gpuPassthrough = !draft.gpuPassthrough)) },
                            )
                        }
                        Text(
                            text = s.x11Tip,
                            color = colors.textMuted,
                            fontSize = 10.sp,
                        )
                    }

                    if (draft.guiBackend == GuiBackend.WebPreview) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = s.defaultPreviewUrl,
                                color = colors.textMuted,
                                fontSize = 11.sp,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.surface0)
                                    .border(1.dp, colors.hairline, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            ) {
                                BasicTextField(
                                    value = draft.webPreviewUrl,
                                    onValueChange = { apply(draft.copy(webPreviewUrl = it)) },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        color = colors.textPrimary,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    val colors = FlintTheme.colors
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface0)
            .border(1.dp, colors.hairline, shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 11.sp,
            )
        }
        content()
    }
}
