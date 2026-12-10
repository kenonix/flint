package dev.flint.shared

import java.io.File
import java.util.Properties

actual object FlintSettings {
    private val file = File(System.getProperty("user.home") ?: ".", ".config/flint/settings.properties")
    private val customFile = File(System.getProperty("user.home") ?: ".", ".config/flint/custom_distros.txt")

    private fun loadProps(): Properties {
        val props = Properties()
        if (file.exists()) {
            runCatching { file.inputStream().use { props.load(it) } }
        }
        return props
    }

    private fun saveProps(props: Properties) {
        runCatching {
            file.parentFile?.mkdirs()
            file.outputStream().use { props.store(it, "Flint Settings") }
        }
    }

    actual fun load(): FlintConfig {
        val p = loadProps()
        val langId = p.getProperty("app_language", AppLanguage.System.id)
        val language = AppLanguage.entries.firstOrNull { it.id == langId } ?: AppLanguage.System
        val backendId = p.getProperty("gui_backend", GuiBackend.BuiltInDisplay.id)
        val backend = GuiBackend.entries.firstOrNull { it.id == backendId } ?: GuiBackend.BuiltInDisplay
        return FlintConfig(
            language = language,
            multiContainerEnabled = p.getProperty("multi_container", "false").toBoolean(),
            guiBackend = backend,
            x11Display = p.getProperty("x11_display", ":0"),
            gpuPassthrough = p.getProperty("gpu_passthrough", "true").toBoolean(),
            webPreviewUrl = p.getProperty("web_preview_url", "http://127.0.0.1:8080"),
        )
    }

    actual fun save(config: FlintConfig) {
        val p = loadProps()
        p.setProperty("app_language", config.language.id)
        p.setProperty("multi_container", config.multiContainerEnabled.toString())
        p.setProperty("gui_backend", config.guiBackend.id)
        p.setProperty("x11_display", config.x11Display)
        p.setProperty("gpu_passthrough", config.gpuPassthrough.toString())
        p.setProperty("web_preview_url", config.webPreviewUrl)
        saveProps(p)
    }

    actual fun getProjectContainerId(projectPath: String): String? =
        loadProps().getProperty("proj_$projectPath")

    actual fun setProjectContainerId(projectPath: String, distroId: String?) {
        val p = loadProps()
        if (distroId == null) p.remove("proj_$projectPath") else p.setProperty("proj_$projectPath", distroId)
        saveProps(p)
    }

    actual fun loadCustomDistros(): List<LinuxDistro> {
        if (!customFile.exists()) return emptyList()
        return customFile.readLines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 6) return@mapNotNull null
            LinuxDistro(
                id = parts[0],
                name = parts[1],
                version = "custom",
                packageManager = parts[2],
                libc = parts[3],
                approxSizeMb = 30,
                description = "Custom container (${parts[4]})",
                rootfsUrlArm64 = parts[4],
                defaultShell = parts[5],
                stripComponents = parts.getOrNull(6)?.toIntOrNull() ?: 0,
                isCustom = true,
            )
        }
    }

    actual fun saveCustomDistros(distros: List<LinuxDistro>) {
        runCatching {
            customFile.parentFile?.mkdirs()
            val encoded = distros.joinToString("\n") { d ->
                listOf(d.id, d.name, d.packageManager, d.libc, d.rootfsUrlArm64, d.defaultShell, d.stripComponents.toString())
                    .joinToString("|")
            }
            customFile.writeText(encoded)
        }
    }
}
