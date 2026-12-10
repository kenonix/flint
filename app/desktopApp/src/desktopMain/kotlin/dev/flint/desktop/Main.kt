package dev.flint.desktop

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import dev.flint.shared.FlintApp

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Flint",
        state = rememberWindowState(width = 1280.dp, height = 820.dp),
    ) {
        FlintApp()
    }
}
