package dev.flint.shared

enum class GuiBackend(val id: String, val label: String) {
    Off("off", "Off"),
    X11("x11", "X11 (DISPLAY=:0)"),
    WebPreview("web", "Web / WebGL Preview"),
}

data class FlintConfig(
    val language: AppLanguage = AppLanguage.System,
    val multiContainerEnabled: Boolean = false,
    val guiBackend: GuiBackend = GuiBackend.X11,
    val x11Display: String = ":0",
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
