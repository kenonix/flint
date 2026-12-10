package dev.flint.shared

data class LinuxDistro(
    val id: String,
    val name: String,
    val version: String,
    val packageManager: String,
    val libc: String,
    val approxSizeMb: Int,
    val description: String,
    val rootfsUrlArm64: String,
    val defaultShell: String = "/bin/sh",
    val stripComponents: Int = 0,
    val isCustom: Boolean = false,
)

object DistroCatalog {
    val all: List<LinuxDistro> = listOf(
        LinuxDistro(
            id = "alpine",
            name = "Alpine Linux",
            version = "3.21",
            packageManager = "apk",
            libc = "musl",
            approxSizeMb = 4,
            description = "Ultra-lightweight instant bootstrap. Great for fast CLI & Git.",
            rootfsUrlArm64 = "https://dl-cdn.alpinelinux.org/alpine/v3.21/releases/aarch64/alpine-minirootfs-3.21.3-aarch64.tar.gz",
            defaultShell = "/bin/sh",
            stripComponents = 0,
        ),
        LinuxDistro(
            id = "ubuntu",
            name = "Ubuntu",
            version = "24.04.5 LTS",
            packageManager = "apt",
            libc = "glibc",
            approxSizeMb = 30,
            description = "Standard glibc desktop/server base. Broadest apt & rustup compatibility.",
            rootfsUrlArm64 = "https://cdimage.ubuntu.com/ubuntu-base/releases/24.04/release/ubuntu-base-24.04.5-base-arm64.tar.gz",
            defaultShell = "/bin/bash",
            stripComponents = 0,
        ),
        LinuxDistro(
            id = "debian",
            name = "Debian",
            version = "12 Bookworm",
            packageManager = "apt",
            libc = "glibc",
            approxSizeMb = 38,
            description = "Stable glibc Debian rootfs pre-tuned for Android proot with apt.",
            rootfsUrlArm64 = "https://github.com/termux/proot-distro/releases/download/v4.17.3/debian-bookworm-aarch64-pd-v4.17.3.tar.xz",
            defaultShell = "/bin/bash",
            stripComponents = 1,
        ),
        LinuxDistro(
            id = "fedora",
            name = "Fedora",
            version = "41",
            packageManager = "dnf",
            libc = "glibc",
            approxSizeMb = 55,
            description = "Modern Fedora rootfs pre-tuned for Android proot with dnf.",
            rootfsUrlArm64 = "https://github.com/termux/proot-distro/releases/download/v4.17.3/fedora-aarch64-pd-v4.17.3.tar.xz",
            defaultShell = "/bin/bash",
            stripComponents = 1,
        ),
    )
}

data class DistroInstallProgress(
    val stage: String,
    val fraction: Float, // 0f..1f
)

data class CommandResult(
    val exitCode: Int,
    val output: String,
)

expect object LinuxRuntime {
    fun isAndroidContainerMode(): Boolean
    fun hostSummary(): String
    fun isProotAvailable(): Boolean
    fun installedDistroIds(): Set<String>
    suspend fun installDistro(
        distro: LinuxDistro,
        onProgress: (DistroInstallProgress) -> Unit,
    ): Result<Unit>

    suspend fun removeDistro(distroId: String): Result<Unit>

    suspend fun execute(
        distro: LinuxDistro?,
        command: String,
        onChunk: (String) -> Unit = {},
    ): CommandResult

    fun sendInput(text: String)
    fun stopCurrent()

    fun isBuiltInDisplayRunning(): Boolean
    suspend fun startBuiltInDisplay(
        distro: LinuxDistro?,
        onStatus: (String) -> Unit,
    ): Result<String>
    fun stopBuiltInDisplay()
}
