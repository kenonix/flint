package dev.flint.shared

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

actual class TerminalSession actual constructor(
    private val distro: LinuxDistro?,
    private val onChunk: (String) -> Unit,
    private val onExit: (Int) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var process: Process? = null

    actual fun start() {
        if (process?.isAlive == true) return
        scope.launch {
            try {
                val pb = LinuxRuntime.buildInteractiveShellProcess(distro)
                    ?: error("Android runtime not initialized")
                pb.redirectErrorStream(true)
                val proc = pb.start()
                process = proc

                val buf = CharArray(1024)
                proc.inputStream.bufferedReader().use { reader ->
                    while (true) {
                        val count = reader.read(buf)
                        if (count < 0) break
                        val chunk = String(buf, 0, count)
                        withContext(Dispatchers.Main) { onChunk(chunk) }
                    }
                }
                val code = proc.waitFor()
                process = null
                withContext(Dispatchers.Main) { onExit(code) }
            } catch (e: Exception) {
                process = null
                val msg = "[session error] ${e.message}\n"
                withContext(Dispatchers.Main) {
                    onChunk(msg)
                    onExit(1)
                }
            }
        }
    }

    actual fun sendLine(text: String) {
        val proc = process ?: return
        scope.launch {
            runCatching {
                val out = proc.outputStream
                out.write((text + "\n").toByteArray(Charsets.UTF_8))
                out.flush()
            }
        }
    }

    actual fun isAlive(): Boolean = process?.isAlive == true

    actual fun close() {
        runCatching {
            process?.destroy()
            if (process?.isAlive == true) process?.destroyForcibly()
        }
        process = null
        scope.cancel()
    }
}
