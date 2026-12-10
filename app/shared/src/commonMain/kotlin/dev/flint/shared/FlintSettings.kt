package dev.flint.shared

enum class GuiBackend(val id: String, val label: String) {
    BuiltInDisplay("novnc", "Built-in Display"),
    X11("x11", "External X11"),
    WebPreview("web", "Web / WebGL"),
    Off("off", "Off"),
}

data class FlintConfig(
    val language: AppLanguage = AppLanguage.System,
    val multiContainerEnabled: Boolean = false,
    val guiBackend: GuiBackend = GuiBackend.BuiltInDisplay,
    val x11Display: String = "127.0.0.1:0",
    val gpuPassthrough: Boolean = true,
    val webPreviewUrl: String = "http://127.0.0.1:8080",
)

expect object FlintSettings {
    fun load(): FlintConfig
    fun save(config: FlintConfig)
    fun getProjectContainerId(projectPath: String): String?
    fun setProjectContainerId(projectPath: String, distroId: String?)
    fun loadCustomDistros(): List<LinuxDistro>
    fun saveCustomDistros(distros: List<LinuxDistro>)
}
