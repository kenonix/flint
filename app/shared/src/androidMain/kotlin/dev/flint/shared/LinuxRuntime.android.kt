package dev.flint.shared

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import kotlinx.coroutines.delay

actual object LinuxRuntime {
    private var appContext: Context? = null

    @Volatile
    private var activeProcess: Process? = null

    @Volatile
    private var displayProcess: Process? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        workspaceDir().mkdirs()
    }

    private fun requireContext(): Context =
        requireNotNull(appContext) { "LinuxRuntime.init(context) must be called in MainActivity" }

    private fun rootfsParentDir(): File = File(requireContext().filesDir, "rootfs").apply { mkdirs() }
    private fun rootfsDir(distroId: String): File = File(rootfsParentDir(), distroId)
    private fun workspaceDir(): File = File(WorkspaceFs.rootPath()).apply { if (!exists()) mkdirs() }

    private fun findProotBinary(): File? {
        val ctx = appContext ?: return null
        val bundled = File(ctx.applicationInfo.nativeLibraryDir, "libproot.so")
        if (bundled.exists() && bundled.canExecute()) return bundled
        val local = File(ctx.filesDir, "bin/proot")
        if (local.exists() && local.canExecute()) return local
        return null
    }

    actual fun isAndroidContainerMode(): Boolean = true

    actual fun hostSummary(): String {
        val prootState = if (isProotAvailable()) "proot ready" else "proot missing"
        return "Android · $prootState"
    }

    actual fun isProotAvailable(): Boolean = findProotBinary() != null

    actual fun installedDistroIds(): Set<String> {
        val ctx = appContext ?: return emptySet()
        val parent = File(ctx.filesDir, "rootfs")
        if (!parent.exists()) return emptySet()
        return parent.listFiles()
            ?.filter { it.isDirectory && File(it, ".flint_installed").exists() }
            ?.map { it.name }
            ?.toSet()
            ?: emptySet()
    }

    actual suspend fun installDistro(
        distro: LinuxDistro,
        onProgress: (DistroInstallProgress) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val ctx = requireContext()
            val targetDir = rootfsDir(distro.id)
            val isLocalFile = distro.rootfsUrlArm64.startsWith("/")
            val tmpFile = if (isLocalFile) {
                val local = File(distro.rootfsUrlArm64)
                if (!local.exists()) error("Local archive not found: ${distro.rootfsUrlArm64}")
                onProgress(DistroInstallProgress("Reading local archive ${local.name}...", 0.35f))
                local
            } else {
                val dl = File(ctx.cacheDir, "${distro.id}-rootfs.archive")
                onProgress(DistroInstallProgress("Downloading ${distro.name} (${distro.approxSizeMb} MB)...", 0.05f))

                val connection = (URL(distro.rootfsUrlArm64).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = true
                }

                try {
                    val responseCode = connection.responseCode
                    if (responseCode !in 200..299) {
                        error("HTTP $responseCode while downloading ${distro.name}")
                    }
                    val totalBytes = connection.contentLengthLong.coerceAtLeast(1L)
                    var downloaded = 0L

                    connection.inputStream.use { input ->
                        FileOutputStream(dl).use { output ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read < 0) break
                                output.write(buf, 0, read)
                                downloaded += read
                                val dlFrac = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                onProgress(
                                    DistroInstallProgress(
                                        "Downloading ${distro.name} (${downloaded / (1024 * 1024)} MB)...",
                                        0.05f + dlFrac * 0.65f,
                                    ),
                                )
                            }
                        }
                    }
                } finally {
                    connection.disconnect()
                }
                dl
            }

            if (targetDir.exists()) targetDir.deleteRecursively()
            targetDir.mkdirs()

            onProgress(DistroInstallProgress("Extracting ${distro.name} rootfs...", 0.72f))

            val isXz = distro.rootfsUrlArm64.endsWith(".tar.xz")
            TarGzExtractor.extract(
                archiveFile = tmpFile,
                destDir = targetDir,
                isXz = isXz,
                stripComponents = distro.stripComponents,
            ) { count ->
                val frac = (0.72f + (count / 6000f).coerceAtMost(0.24f))
                onProgress(DistroInstallProgress("Extracting ${distro.name} ($count files)...", frac))
            }

            if (!isLocalFile) tmpFile.delete()

            // Configure DNS so apt/apk/dnf work immediately inside proot
            val etcDir = File(targetDir, "etc").apply { mkdirs() }
            File(etcDir, "resolv.conf").writeText("nameserver 1.1.1.1\nnameserver 8.8.8.8\n")
            File(targetDir, ".flint_installed").writeText(distro.version)

            onProgress(DistroInstallProgress("${distro.name} ready!", 1.0f))
        }
    }

    actual suspend fun removeDistro(distroId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = rootfsDir(distroId)
            if (dir.exists()) dir.deleteRecursively()
        }
    }

    internal data class PtyLaunchSpec(
        val executablePath: String,
        val cwd: String,
        val args: Array<String>,
        val env: Array<String>,
    )

    internal fun buildPtyLaunchSpec(distro: LinuxDistro?): PtyLaunchSpec {
        val ctx = requireContext()
        val workspace = workspaceDir()
        val proot = findProotBinary()

        if (distro != null && proot != null && File(rootfsDir(distro.id), ".flint_installed").exists()) {
            val root = rootfsDir(distro.id).absolutePath
            val config = FlintSettings.load()
            File(root, "tmp").mkdirs()
            File(root, "root").mkdirs()
            val nativeLibDir = ctx.applicationInfo.nativeLibraryDir
            val loader64 = File(nativeLibDir, "libproot_loader.so")
            val loader32 = File(nativeLibDir, "libproot_loader32.so")

            val args = mutableListOf(
                "--link2symlink",
                "--kill-on-exit",
                "-0",
                "-r", root,
                "-b", "/dev",
                "-b", "/proc",
                "-b", "/sys",
                "-b", "${workspace.absolutePath}:/workspace",
            )
            if (config.guiBackend == GuiBackend.X11) {
                val termuxX11 = File("/data/data/com.termux/files/usr/tmp/.X11-unix")
                if (termuxX11.exists() && termuxX11.canRead()) {
                    args.addAll(listOf("-b", "${termuxX11.absolutePath}:/tmp/.X11-unix"))
                }
            }
            if (config.gpuPassthrough) {
                val kgsl = File("/dev/kgsl-3d0")
                if (kgsl.exists()) {
                    args.addAll(listOf("-b", "/dev/kgsl-3d0"))
                }
            }
            args.addAll(listOf("-w", "/workspace", distro.defaultShell, "-l"))

            val envList = mutableListOf(
                "PROOT_TMP_DIR=${ctx.cacheDir.absolutePath}",
                "HOME=/root",
                "TMPDIR=/tmp",
                "TEMP=/tmp",
                "TMP=/tmp",
                "TERM=xterm-256color",
                "COLORTERM=truecolor",
                "LANG=C.UTF-8",
                "CARGO_TARGET_DIR=/root/.cargo-target",
                "PATH=/root/.cargo/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
                "PS1=[${distro.id}] \\w # ",
            )
            if (loader64.exists()) envList.add("PROOT_LOADER=${loader64.absolutePath}")
            if (loader32.exists()) envList.add("PROOT_LOADER_32=${loader32.absolutePath}")
            when (config.guiBackend) {
                GuiBackend.BuiltInDisplay -> {
                    envList.add("DISPLAY=:0")
                    envList.add("LIBGL_ALWAYS_SOFTWARE=1")
                    envList.add("GALLIUM_DRIVER=llvmpipe")
                    envList.add("MESA_GL_VERSION_OVERRIDE=3.3")
                    envList.add("WINIT_UNIX_BACKEND=x11")
                    envList.add("SDL_VIDEODRIVER=x11")
                    envList.add("GDK_BACKEND=x11")
                }
                GuiBackend.X11 -> {
                    envList.add("DISPLAY=${config.x11Display.ifBlank { "127.0.0.1:0" }}")
                    envList.add("LIBGL_ALWAYS_INDIRECT=0")
                }
                else -> {}
            }

            return PtyLaunchSpec(
                executablePath = proot.absolutePath,
                cwd = workspace.absolutePath,
                args = args.toTypedArray(),
                env = envList.toTypedArray(),
            )
        }

        return PtyLaunchSpec(
            executablePath = "/system/bin/sh",
            cwd = workspace.absolutePath,
            args = emptyArray(),
            env = arrayOf(
                "TERM=xterm-256color",
                "HOME=${workspace.absolutePath}",
                "PATH=/system/bin:/system/xbin",
            ),
        )
    }

    internal fun buildInteractiveShellProcess(distro: LinuxDistro?): ProcessBuilder? {
        val ctx = appContext ?: return null
        val workspace = workspaceDir()
        val proot = findProotBinary()

        return if (distro != null && proot != null && File(rootfsDir(distro.id), ".flint_installed").exists()) {
            val root = rootfsDir(distro.id).absolutePath
            val config = FlintSettings.load()
            File(root, "tmp").mkdirs()
            File(root, "root").mkdirs()
            val nativeLibDir = ctx.applicationInfo.nativeLibraryDir
            val loader64 = File(nativeLibDir, "libproot_loader.so")
            val loader32 = File(nativeLibDir, "libproot_loader32.so")
            val args = mutableListOf(
                proot.absolutePath,
                "--link2symlink",
                "--kill-on-exit",
                "-0",
                "-r", root,
                "-b", "/dev",
                "-b", "/proc",
                "-b", "/sys",
                "-b", "${workspace.absolutePath}:/workspace",
            )
            if (config.guiBackend == GuiBackend.X11) {
                val termuxX11 = File("/data/data/com.termux/files/usr/tmp/.X11-unix")
                if (termuxX11.exists() && termuxX11.canRead()) {
                    args.addAll(listOf("-b", "${termuxX11.absolutePath}:/tmp/.X11-unix"))
                }
            }
            if (config.gpuPassthrough) {
                val kgsl = File("/dev/kgsl-3d0")
                if (kgsl.exists()) {
                    args.addAll(listOf("-b", "/dev/kgsl-3d0"))
                }
            }
            args.addAll(listOf("-w", "/workspace", distro.defaultShell))

            ProcessBuilder(args).apply {
                val env = environment()
                env.remove("LD_PRELOAD")
                env.remove("LD_LIBRARY_PATH")
                env["PROOT_TMP_DIR"] = ctx.cacheDir.absolutePath
                if (loader64.exists()) env["PROOT_LOADER"] = loader64.absolutePath
                if (loader32.exists()) env["PROOT_LOADER_32"] = loader32.absolutePath
                env["HOME"] = "/root"
                env["TMPDIR"] = "/tmp"
                env["TEMP"] = "/tmp"
                env["TMP"] = "/tmp"
                env["TERM"] = "xterm-256color"
                env["LANG"] = "C.UTF-8"
                if (config.guiBackend == GuiBackend.X11) {
                    env["DISPLAY"] = config.x11Display.ifBlank { ":0" }
                    env["LIBGL_ALWAYS_INDIRECT"] = "0"
                }
                env["CARGO_TARGET_DIR"] = "/root/.cargo-target"
                env["PATH"] = "/root/.cargo/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"
            }
        } else {
            ProcessBuilder("/system/bin/sh").directory(workspace)
        }
    }

    actual suspend fun execute(
        distro: LinuxDistro?,
        command: String,
        onChunk: (String) -> Unit,
    ): CommandResult = withContext(Dispatchers.IO) {
        val ctx = appContext ?: return@withContext CommandResult(1, "Android runtime not initialized")
        val workspace = workspaceDir()
        val proot = findProotBinary()

        try {
            val pb = if (distro != null && proot != null && File(rootfsDir(distro.id), ".flint_installed").exists()) {
                val root = rootfsDir(distro.id).absolutePath
                val config = FlintSettings.load()
                File(root, "tmp").mkdirs()
                File(root, "root").mkdirs()
                val nativeLibDir = ctx.applicationInfo.nativeLibraryDir
                val loader64 = File(nativeLibDir, "libproot_loader.so")
                val loader32 = File(nativeLibDir, "libproot_loader32.so")
                val args = mutableListOf(
                    proot.absolutePath,
                    "--link2symlink",
                    "--kill-on-exit",
                    "-0",
                    "-r", root,
                    "-b", "/dev",
                    "-b", "/proc",
                    "-b", "/sys",
                    "-b", "${workspace.absolutePath}:/workspace",
                )
                // Optional X11 socket bind (Termux:X11 or shared X11 socket)
                if (config.guiBackend == GuiBackend.X11) {
                    val termuxX11 = File("/data/data/com.termux/files/usr/tmp/.X11-unix")
                    if (termuxX11.exists()) {
                        args.addAll(listOf("-b", "${termuxX11.absolutePath}:/tmp/.X11-unix"))
                    }
                }
                // Optional Adreno GPU device node passthrough for Zink/Turnip OpenGL/Vulkan
                if (config.gpuPassthrough) {
                    val kgsl = File("/dev/kgsl-3d0")
                    if (kgsl.exists()) {
                        args.addAll(listOf("-b", "/dev/kgsl-3d0"))
                    }
                }
                args.addAll(listOf("-w", "/workspace", distro.defaultShell, "-lc", command))

                ProcessBuilder(args).apply {
                    val env = environment()
                    // Remove Android host env vars that break Linux binaries inside proot
                    env.remove("LD_PRELOAD")
                    env.remove("LD_LIBRARY_PATH")
                    env["PROOT_TMP_DIR"] = ctx.cacheDir.absolutePath
                    if (loader64.exists()) env["PROOT_LOADER"] = loader64.absolutePath
                    if (loader32.exists()) env["PROOT_LOADER_32"] = loader32.absolutePath
                    env["HOME"] = "/root"
                    env["TMPDIR"] = "/tmp"
                    env["TEMP"] = "/tmp"
                    env["TMP"] = "/tmp"
                    env["TERM"] = "xterm-256color"
                    env["LANG"] = "C.UTF-8"
                    if (config.guiBackend == GuiBackend.X11) {
                        env["DISPLAY"] = config.x11Display.ifBlank { ":0" }
                        env["LIBGL_ALWAYS_INDIRECT"] = "0"
                    }
                    // Keep Cargo build artifacts on ext4 (rootfs) so `cargo run` works
                    // even when /workspace is mounted from Android noexec FUSE (/storage/emulated/0).
                    env["CARGO_TARGET_DIR"] = "/root/.cargo-target"
                    env["PATH"] = "/root/.cargo/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin"
                }
            } else {
                // Direct Android shell fallback when distro isn't installed or libproot.so isn't bundled yet
                ProcessBuilder("/system/bin/sh", "-c", command)
                    .directory(workspace)
            }

            pb.redirectErrorStream(true)
            val process = pb.start()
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
            val exitCode = process.waitFor()
            activeProcess = null

            if (distro != null && proot == null) {
                val hint = "[flint] Note: libproot.so not bundled yet; ran on Android /system/bin/sh.\n"
                withContext(Dispatchers.Main) { onChunk(hint) }
                fullOutput.append(hint)
            }
            CommandResult(exitCode, fullOutput.toString().trimEnd())
        } catch (e: Exception) {
            activeProcess = null
            val msg = "exec error: ${e.message}\n"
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

    private fun isPortOpen(port: Int, timeoutMs: Int = 180): Boolean = runCatching {
        Socket().use { s ->
            s.connect(InetSocketAddress("127.0.0.1", port), timeoutMs)
            true
        }
    }.getOrDefault(false)

    actual fun isBuiltInDisplayRunning(): Boolean = displayProcess?.isAlive == true

    actual suspend fun startBuiltInDisplay(
        distro: LinuxDistro?,
        onStatus: (String) -> Unit,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val vncUrl = "http://127.0.0.1:6080/vnc.html?autoconnect=true&resize=scale"
            // If display server is already alive & listening on 6080, reconnect immediately without restarting
            if (isPortOpen(6080)) {
                withContext(Dispatchers.Main) { onStatus("Reconnecting to running display...") }
                return@runCatching vncUrl
            }

            if (distro == null) error("Install and select a Linux container first.")
            val proot = findProotBinary() ?: error("proot binary not found.")
            val root = rootfsDir(distro.id)
            if (!File(root, ".flint_installed").exists()) error("${distro.name} is not installed.")

            stopBuiltInDisplay()

            val setupScript = """
                set -e
                if ! command -v Xvfb >/dev/null 2>&1 || ! command -v x11vnc >/dev/null 2>&1; then
                  echo "[display] Installing Xvfb + x11vnc + Mesa + websockify..."
                  if command -v apk >/dev/null 2>&1; then
                    apk update
                    apk add --no-cache xvfb x11vnc mesa-dri-gallium mesa-gl python3 py3-pip curl tar || true
                    if ! command -v websockify >/dev/null 2>&1; then
                      apk add --no-cache py3-websockify || pip3 install --break-system-packages websockify || true
                    fi
                  elif command -v apt-get >/dev/null 2>&1; then
                    export DEBIAN_FRONTEND=noninteractive
                    apt-get update
                    apt-get install -y xvfb x11vnc novnc websockify libgl1-mesa-dri curl
                  elif command -v dnf >/dev/null 2>&1; then
                    dnf install -y xorg-x11-server-Xvfb x11vnc novnc python3-websockify mesa-dri-drivers curl
                  fi
                fi
                NOVNC_DIR=""
                if [ -d /usr/share/novnc ]; then
                  NOVNC_DIR="/usr/share/novnc"
                elif [ -d /opt/novnc ]; then
                  NOVNC_DIR="/opt/novnc"
                else
                  echo "[display] Downloading noVNC web client..."
                  mkdir -p /opt
                  curl -sL https://github.com/novnc/noVNC/archive/refs/tags/v1.5.0.tar.gz -o /tmp/novnc.tar.gz
                  tar -xzf /tmp/novnc.tar.gz -C /opt
                  mv /opt/noVNC-1.5.0 /opt/novnc
                  rm -f /tmp/novnc.tar.gz
                  NOVNC_DIR="/opt/novnc"
                fi
                rm -f /tmp/.X0-lock /tmp/.X11-unix/X0
                mkdir -p /tmp/.X11-unix
                chmod 1777 /tmp /tmp/.X11-unix || true
                echo "[display] Launching Xvfb :0 (1280x720x24 GLX, unix+tcp)..."
                Xvfb :0 -screen 0 1280x720x24 -ac -listen tcp +extension GLX +render -noreset >/tmp/xvfb.log 2>&1 &
                XVFB_PID=${'$'}!
                for i in 1 2 3 4 5 6 7 8 9 10; do
                  if [ -S /tmp/.X11-unix/X0 ]; then break; fi
                  if ! kill -0 ${'$'}XVFB_PID 2>/dev/null; then
                    echo "[display] Xvfb failed:"
                    cat /tmp/xvfb.log
                    exit 1
                  fi
                  sleep 1
                done
                if command -v xsetroot >/dev/null 2>&1; then
                  xsetroot -display :0 -solid "#1A1D24" 2>/dev/null || true
                fi
                echo "[display] Launching x11vnc on 127.0.0.1:5900 (-noshm)..."
                x11vnc -display :0 -forever -nopw -shared -rfbport 5900 -listen 127.0.0.1 -noshm -noxdamage -noxfixes -noxrecord -wait 20 >/tmp/x11vnc.log 2>&1 &
                VNC_PID=${'$'}!
                sleep 2
                if ! kill -0 ${'$'}VNC_PID 2>/dev/null; then
                  echo "[display] x11vnc failed:"
                  cat /tmp/x11vnc.log
                  exit 1
                fi
                echo "[display] Launching noVNC websockify on 127.0.0.1:6080..."
                exec websockify --web "${'$'}NOVNC_DIR" 127.0.0.1:6080 127.0.0.1:5900
            """.trimIndent()

            withContext(Dispatchers.Main) { onStatus("Booting Xvfb + x11vnc + noVNC...") }

            val spec = buildPtyLaunchSpec(distro)
            val cmdArgs = mutableListOf(spec.executablePath)
            // Replace trailing `-l` with `-c <setupScript>`
            val baseArgs = spec.args.dropLast(1)
            cmdArgs.addAll(baseArgs)
            cmdArgs.addAll(listOf("-c", setupScript))

            val pb = ProcessBuilder(cmdArgs).apply {
                val env = environment()
                env.clear()
                spec.env.forEach { entry ->
                    val idx = entry.indexOf('=')
                    if (idx > 0) env[entry.substring(0, idx)] = entry.substring(idx + 1)
                }
                redirectErrorStream(true)
            }

            val proc = pb.start()
            displayProcess = proc

            // Stream setup logs in background so user sees install progress
            Thread {
                runCatching {
                    proc.inputStream.bufferedReader().forEachLine { line ->
                        if (line.isNotBlank()) {
                            onStatus(line.take(90))
                        }
                    }
                }
            }.start()

            // Wait up to 180s (first-time package install may take a minute) for port 6080 to listen
            var ready = false
            repeat(180) {
                if (!proc.isAlive) {
                    error("Display server exited early (code ${proc.exitValue()}). Check container network/packages.")
                }
                val open = runCatching {
                    Socket().use { s ->
                        s.connect(InetSocketAddress("127.0.0.1", 6080), 250)
                        true
                    }
                }.getOrDefault(false)
                if (open) {
                    ready = true
                    return@repeat
                }
                delay(1000)
            }

            if (!ready) error("Timed out waiting for noVNC on port 6080.")
            "http://127.0.0.1:6080/vnc.html?autoconnect=true&resize=scale"
        }
    }

    actual fun stopBuiltInDisplay() {
        val proc = displayProcess ?: return
        runCatching {
            proc.destroy()
            if (proc.isAlive) proc.destroyForcibly()
        }
        displayProcess = null
    }
}
