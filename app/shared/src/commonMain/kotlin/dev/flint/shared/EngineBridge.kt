package dev.flint.shared

/**
 * Platform bridge to Rust `flint-core` (`libflint_ffi.so`).
 */
expect object EngineBridge {
    fun platformName(): String
    fun engineStatus(): String
}
