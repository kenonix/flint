package dev.flint.shared

import android.content.Context

actual object FlintSettings {
    private const val PREFS = "flint_settings_v1"
    private const val KEY_LANG = "app_language"
    private const val KEY_MULTI = "multi_container"
    private const val KEY_GUI = "gui_backend"
    private const val KEY_X11 = "x11_display"
    private const val KEY_GPU = "gpu_passthrough"
    private const val KEY_WEB_URL = "web_preview_url"
    private const val KEY_CUSTOM_DISTROS = "custom_distros"
    private const val PREFIX_PROJ_DISTRO = "proj_distro_"

    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun prefs() = appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    actual fun load(): FlintConfig {
        val p = prefs() ?: return FlintConfig()
        val langId = p.getString(KEY_LANG, AppLanguage.System.id)
        val language = AppLanguage.entries.firstOrNull { it.id == langId } ?: AppLanguage.System
        val backendId = p.getString(KEY_GUI, GuiBackend.BuiltInDisplay.id)
        val backend = GuiBackend.entries.firstOrNull { it.id == backendId } ?: GuiBackend.BuiltInDisplay
        return FlintConfig(
            language = language,
            multiContainerEnabled = p.getBoolean(KEY_MULTI, false),
            guiBackend = backend,
            x11Display = p.getString(KEY_X11, "127.0.0.1:0") ?: "127.0.0.1:0",
            gpuPassthrough = p.getBoolean(KEY_GPU, true),
            webPreviewUrl = p.getString(KEY_WEB_URL, "http://127.0.0.1:8080") ?: "http://127.0.0.1:8080",
        )
    }

    actual fun save(config: FlintConfig) {
        prefs()?.edit()
            ?.putString(KEY_LANG, config.language.id)
            ?.putBoolean(KEY_MULTI, config.multiContainerEnabled)
            ?.putString(KEY_GUI, config.guiBackend.id)
            ?.putString(KEY_X11, config.x11Display)
            ?.putBoolean(KEY_GPU, config.gpuPassthrough)
            ?.putString(KEY_WEB_URL, config.webPreviewUrl)
            ?.apply()
    }

    actual fun getProjectContainerId(projectPath: String): String? =
        prefs()?.getString(PREFIX_PROJ_DISTRO + projectPath, null)

    actual fun setProjectContainerId(projectPath: String, distroId: String?) {
        val editor = prefs()?.edit() ?: return
        if (distroId == null) {
            editor.remove(PREFIX_PROJ_DISTRO + projectPath)
        } else {
            editor.putString(PREFIX_PROJ_DISTRO + projectPath, distroId)
        }
        editor.apply()
    }

    actual fun loadCustomDistros(): List<LinuxDistro> {
        val raw = prefs()?.getString(KEY_CUSTOM_DISTROS, null) ?: return emptyList()
        return raw.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapNotNull { line ->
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
        val encoded = distros.joinToString("\n") { d ->
            listOf(d.id, d.name, d.packageManager, d.libc, d.rootfsUrlArm64, d.defaultShell, d.stripComponents.toString())
                .joinToString("|")
        }
        prefs()?.edit()?.putString(KEY_CUSTOM_DISTROS, encoded)?.apply()
    }
}
