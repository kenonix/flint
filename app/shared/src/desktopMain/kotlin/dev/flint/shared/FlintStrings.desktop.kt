package dev.flint.shared

import java.util.Locale

actual fun systemLanguageCode(): String = Locale.getDefault().language ?: "en"
