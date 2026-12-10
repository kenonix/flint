package dev.flint.shared

actual object EngineBridge {
    actual fun platformName(): String = "Linux Desktop"
    actual fun engineStatus(): String = "flint-core ready (FFI)"
}
