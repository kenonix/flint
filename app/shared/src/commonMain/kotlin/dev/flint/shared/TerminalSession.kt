package dev.flint.shared

/**
 * Persistent shell session (keeps cwd, environment variables, and interactive stdin alive
 * across commands, supporting multiple concurrent terminal tabs).
 */
expect class TerminalSession(
    distro: LinuxDistro?,
    onChunk: (String) -> Unit,
    onExit: (Int) -> Unit,
) {
    fun start()
    fun sendLine(text: String)
    fun isAlive(): Boolean
    fun close()
}
