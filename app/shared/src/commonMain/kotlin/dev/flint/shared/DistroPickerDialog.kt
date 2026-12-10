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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
fun DistroPickerDialog(
    distros: List<LinuxDistro>,
    installedIds: Set<String>,
    activeDistro: LinuxDistro?,
    multiContainerEnabled: Boolean,
    activeProjectName: String,
    installingDistroId: String?,
    installProgress: DistroInstallProgress?,
    installError: String?,
    onSelectActive: (LinuxDistro) -> Unit,
    onInstall: (LinuxDistro) -> Unit,
    onRemove: (LinuxDistro) -> Unit,
    onAddCustomContainer: (LinuxDistro) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FlintTheme.colors
    val s = flintStrings
    val isAndroid = LinuxRuntime.isAndroidContainerMode()
    val prootReady = LinuxRuntime.isProotAvailable()

    var showCustomForm by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customSource by remember { mutableStateOf(DistroCatalog.all.first().rootfsUrlArm64) }
    var customShell by remember { mutableStateOf("/bin/sh") }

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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = s.linuxEnvTitle,
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (!isAndroid) {
                            LinuxRuntime.hostSummary()
                        } else if (multiContainerEnabled) {
                            "${s.linuxPerProjectSubtitle} '$activeProjectName'"
                        } else {
                            s.linuxSharedSubtitle
                        },
                        color = colors.textMuted,
                        fontSize = 11.sp,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FlintIconButton(icon = FlintIconType.Settings, onClick = onOpenSettings)
                    FlintIconButton(icon = FlintIconType.Close, onClick = onDismiss)
                }
            }

            // Runtime status bar
            if (isAndroid) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FlintStatusChip(
                        label = if (prootReady) s.prootReady else s.prootMissing,
                        dotColor = if (prootReady) colors.statusSuccess else colors.statusWarning,
                    )
                    if (multiContainerEnabled) {
                        FlintStatusChip(
                            label = if (showCustomForm) s.cancelCustom else s.addCustomContainer,
                            dotColor = colors.accent,
                            onClick = { showCustomForm = !showCustomForm },
                        )
                    }
                }
            }

            // Custom container creation form (only when Multi-Container mode is enabled in Settings)
            if (isAndroid && multiContainerEnabled && showCustomForm) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surface0)
                        .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = s.customContainerHeader,
                        color = colors.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surface1)
                            .border(1.dp, colors.hairline, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        if (customName.isEmpty()) {
                            Text(s.containerNamePlaceholder, color = colors.textMuted, fontSize = 12.sp)
                        }
                        BasicTextField(
                            value = customName,
                            onValueChange = { customName = it },
                            singleLine = true,
                            textStyle = TextStyle(color = colors.textPrimary, fontSize = 12.sp),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surface1)
                            .border(1.dp, colors.hairline, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        BasicTextField(
                            value = customSource,
                            onValueChange = { customSource = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = colors.textPrimary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            ),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FlintStatusChip(
                                label = s.alpineTemplate,
                                onClick = {
                                    customSource = DistroCatalog.all[0].rootfsUrlArm64
                                    customShell = "/bin/sh"
                                },
                            )
                            FlintStatusChip(
                                label = s.ubuntuTemplate,
                                onClick = {
                                    customSource = DistroCatalog.all[1].rootfsUrlArm64
                                    customShell = "/bin/bash"
                                },
                            )
                        }
                        FlintStatusChip(
                            label = s.add,
                            dotColor = colors.statusSuccess,
                            onClick = {
                                val cleanName = customName.trim().ifEmpty { "custom-${distros.size + 1}" }
                                val id = cleanName.lowercase().replace(Regex("[^a-z0-9_-]"), "-")
                                val src = customSource.trim()
                                if (src.isNotEmpty()) {
                                    val newDistro = LinuxDistro(
                                        id = id,
                                        name = cleanName,
                                        version = "custom",
                                        packageManager = if (customShell == "/bin/sh") "apk" else "apt",
                                        libc = if (customShell == "/bin/sh") "musl" else "glibc",
                                        approxSizeMb = 30,
                                        description = "Custom container ($src)",
                                        rootfsUrlArm64 = src,
                                        defaultShell = customShell,
                                        stripComponents = if (src.contains("-pd-")) 1 else 0,
                                        isCustom = true,
                                    )
                                    onAddCustomContainer(newDistro)
                                    customName = ""
                                    showCustomForm = false
                                }
                            },
                        )
                    }
                }
            }

            if (installError != null) {
                Text(
                    text = installError,
                    color = colors.statusError,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.surface0)
                        .border(1.dp, colors.statusError.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .padding(8.dp),
                )
            }

            FlintHorizontalHairline()

            // Distro list
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                distros.forEach { distro ->
                    val installed = distro.id in installedIds
                    val isActive = activeDistro?.id == distro.id
                    val isInstalling = installingDistroId == distro.id
                    val cardShape = RoundedCornerShape(8.dp)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(if (isActive) colors.surface2 else colors.surface0)
                            .border(
                                width = 1.dp,
                                color = if (isActive) colors.accent else colors.hairline,
                                shape = cardShape,
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "${distro.name} ${distro.version}",
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                FlintStatusChip(label = distro.packageManager)
                                FlintStatusChip(label = distro.libc)
                            }
                            Text(
                                text = "~${distro.approxSizeMb} MB",
                                color = colors.textMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                        }

                        Text(
                            text = distro.description,
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                        )

                        if (isInstalling && installProgress != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = installProgress.stage,
                                    color = colors.accent,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(colors.surface2),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(installProgress.fraction.coerceIn(0.05f, 1f))
                                            .height(4.dp)
                                            .background(colors.accent),
                                    )
                                }
                            }
                        } else if (isAndroid) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (installed) {
                                    FlintStatusChip(
                                        label = if (isActive) s.active else s.useContainer,
                                        dotColor = if (isActive) colors.statusSuccess else colors.accent,
                                        onClick = { onSelectActive(distro) },
                                    )
                                    FlintStatusChip(
                                        label = s.remove,
                                        onClick = { onRemove(distro) },
                                    )
                                } else {
                                    FlintStatusChip(
                                        label = s.downloadAndInstall,
                                        dotColor = colors.accent,
                                        onClick = {
                                            if (installingDistroId == null) onInstall(distro)
                                        },
                                    )
                                    if (distro.isCustom) {
                                        FlintStatusChip(
                                            label = s.delete,
                                            onClick = { onRemove(distro) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
