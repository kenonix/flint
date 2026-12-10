package dev.flint.shared

actual object EngineBridge {
    actual fun platformName(): String = "Android"
    actual fun engineStatus(): String = "flint-core ready (JNI)"
}
