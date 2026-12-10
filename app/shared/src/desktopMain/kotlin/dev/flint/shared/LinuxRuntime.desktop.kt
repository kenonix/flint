package dev.flint.shared

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

actual object LinuxRuntime {
    @Volatile
    private var activeProcess: Process? = null

    actual fun isAndroidContainerMode(): Boolean = false

    actual fun hostSummary(): String {
        val osRelease = File("/etc/os-release")
        if (osRelease.exists()) {
            val pretty = osRelease.readLines()
                .firstOrNull { it.startsWith("PRETTY_NAME=") }
                ?.substringAfter("=")
                ?.trim('"')
            if (!pretty.isNullOrBlank()) return "Host · $pretty"
        }
        return "Host Linux"
    }

    actual fun isProotAvailable(): Boolean = true

    actual fun installedDistroIds(): Set<String> = emptySet()

    actual suspend fun installDistro(
        distro: LinuxDistro,
        onProgress: (DistroInstallProgress) -> Unit,
    ): Result<Unit> = Result.success(Unit)

    actual suspend fun removeDistro(distroId: String): Result<Unit> = Result.success(Unit)

    actual suspend fun execute(
        distro: LinuxDistro?,
        command: String,
        onChunk: (String) -> Unit,
    ): CommandResult = withContext(Dispatchers.IO) {
        try {
            val process = ProcessBuilder("/bin/bash", "-lc", command)
                .directory(File(WorkspaceFs.rootPath()))
                .redirectErrorStream(true)
                .start()
            activeProcess = process
            val fullOutput = StringBuilder()
            val buf = CharArray(1024)
            process.inputStream.bufferedReader().use { reader ->
                while (true) {
                    val count = reader.read(buf)
                    if (count < 0) break
                    val chunk = String(buf, 0, count)
                    fullOutput.append(chunk)
                    withContext(Dispatchers.Main) { onChunk(chunk) }
                }
            }
            val code = process.waitFor()
            activeProcess = null
            CommandResult(code, fullOutput.toString().trimEnd())
        } catch (e: Exception) {
            activeProcess = null
            val msg = "error: ${e.message}\n"
            withContext(Dispatchers.Main) { onChunk(msg) }
            CommandResult(1, msg.trimEnd())
        }
    }

    actual fun sendInput(text: String) {
        val proc = activeProcess ?: return
        runCatching {
            val out = proc.outputStream
            out.write((text + "\n").toByteArray(Charsets.UTF_8))
            out.flush()
        }
    }

    actual fun stopCurrent() {
        val proc = activeProcess ?: return
        runCatching {
            proc.destroy()
            if (proc.isAlive) proc.destroyForcibly()
        }
        activeProcess = null
    }

    actual fun isBuiltInDisplayRunning(): Boolean = false

    actual suspend fun startBuiltInDisplay(
        distro: LinuxDistro?,
        onStatus: (String) -> Unit,
    ): Result<String> = Result.success("http://127.0.0.1:8080")

    actual fun stopBuiltInDisplay() {}
}
