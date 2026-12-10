package dev.flint.shared

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import java.io.File

actual object WorkspaceFs {
    private val ignoredDirs = setOf(".git", "target", "build", ".gradle", "node_modules")
    private const val PREFS_NAME = "flint_projects_v1"
    private const val KEY_PROJECTS = "projects"
    private const val KEY_ACTIVE = "active_path"

    private var appContext: Context? = null
    private var permissionRequester: (() -> Unit)? = null
    private val projects = mutableListOf<ProjectEntry>()
    private var activePath: String = ""

    fun init(context: Context, onRequestStoragePermission: () -> Unit = {}) {
        appContext = context.applicationContext
        permissionRequester = onRequestStoragePermission
        loadProjects()
        ensureStarterFiles()
    }

    private fun defaultWorkspaceDir(): File {
        val ctx = requireNotNull(appContext) { "WorkspaceFs.init(context) must be called" }
        return File(ctx.filesDir, "workspace").apply { mkdirs() }
    }

    private fun loadProjects() {
        val ctx = appContext ?: return
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaultDir = defaultWorkspaceDir().absolutePath

        projects.clear()
        val raw = prefs.getString(KEY_PROJECTS, null)
        if (!raw.isNullOrBlank()) {
            raw.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { line ->
                    val parts = line.split("|", limit = 2)
                    if (parts.size == 2) {
                        projects.add(ProjectEntry(name = parts[0], path = parts[1]))
                    }
                }
        }
        if (projects.none { it.path == defaultDir }) {
            projects.add(0, ProjectEntry(name = "workspace (App)", path = defaultDir))
        }

        val savedActive = prefs.getString(KEY_ACTIVE, null)
        activePath = if (savedActive != null && projects.any { it.path == savedActive }) {
            savedActive
        } else {
            projects.first().path
        }
        saveProjects()
    }

    private fun saveProjects() {
        val ctx = appContext ?: return
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val encoded = projects.joinToString("\n") { "${it.name}|${it.path}" }
        prefs.edit()
            .putString(KEY_PROJECTS, encoded)
            .putString(KEY_ACTIVE, activePath)
            .apply()
    }

    private fun rootDir(): File {
        if (activePath.isBlank()) return defaultWorkspaceDir()
        return File(activePath).apply { if (!exists()) mkdirs() }
    }

    actual fun rootPath(): String =
        if (activePath.isNotBlank()) activePath else appContext?.let { File(it.filesDir, "workspace").absolutePath } ?: "/workspace"

    actual fun storageRootPath(): String =
        Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"

    actual fun hasStoragePermission(): Boolean {
        val ctx = appContext ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ctx.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    actual fun requestStoragePermission() {
        permissionRequester?.invoke()
    }

    actual fun listProjects(): List<ProjectEntry> = projects.toList()

    actual fun activeProject(): ProjectEntry =
        projects.find { it.path == activePath } ?: ProjectEntry("workspace", rootPath())

    actual fun addProject(path: String, customName: String?): Result<ProjectEntry> = runCatching {
        val clean = path.trim().trimEnd('/').ifEmpty { "/" }
        val dir = File(clean)
        if (!dir.exists()) {
            val created = dir.mkdirs()
            if (!created && !dir.exists()) {
                error("Cannot create folder: $clean (check storage permission)")
            }
        }
        if (!dir.isDirectory) error("Not a directory: $clean")

        val canonical = dir.canonicalPath
        val existing = projects.find { it.path == canonical }
        val entry = existing ?: ProjectEntry(
            name = customName?.takeIf { it.isNotBlank() } ?: dir.name.ifBlank { canonical },
            path = canonical,
        ).also { projects.add(it) }

        activePath = entry.path
        saveProjects()
        entry
    }

    actual fun selectProject(path: String) {
        if (projects.any { it.path == path }) {
            activePath = path
            saveProjects()
        }
    }

    actual fun removeProject(path: String) {
        val defaultDir = appContext?.let { File(it.filesDir, "workspace").absolutePath }
        if (path == defaultDir) return // Keep built-in fallback workspace
        projects.removeAll { it.path == path }
        if (activePath == path) {
            activePath = projects.firstOrNull()?.path ?: defaultDir.orEmpty()
        }
        saveProjects()
    }

    actual fun listSubdirectories(dirPath: String): List<String> {
        val dir = File(dirPath)
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?.map { it.absolutePath }
            ?: emptyList()
    }

    actual fun createDirectory(parentPath: String, folderName: String): Result<String> = runCatching {
        val safeName = folderName.trim().replace('/', '_')
        require(safeName.isNotEmpty()) { "Folder name is empty" }
        val target = File(parentPath, safeName)
        if (!target.exists() && !target.mkdirs()) {
            error("Failed to create folder: ${target.absolutePath}")
        }
        target.absolutePath
    }

    actual fun ensureStarterFiles() {
        val root = defaultWorkspaceDir()
        if (root.listFiles()?.isNotEmpty() == true) return

        val starter = mapOf(
            "src/main.rs" to """
                // Flint Android Workspace (/workspace/src/main.rs)
                // Tap the Project chip in the top bar to add any folder in internal storage!
                fn main() {
                    println!("Hello from Flint on Android!");
                }
            """.trimIndent(),
            "Cargo.toml" to """
                [package]
                name = "flint-demo"
                version = "0.1.0"
                edition = "2021"

                [dependencies]
            """.trimIndent(),
            "notes/Main.kt" to """
                // Kotlin sample file
                fun main() {
                    val targets = listOf("Android", "Linux")
                    println("Flint IDE targets: ${'$'}targets")
                }
            """.trimIndent(),
        )

        starter.forEach { (rel, content) ->
            val file = File(root, rel)
            file.parentFile?.mkdirs()
            file.writeText(content)
        }
    }

    actual fun listFiles(): List<DiskFileEntry> {
        val root = rootDir()
        if (!root.exists() || !root.isDirectory) return emptyList()
        val result = mutableListOf<DiskFileEntry>()
        collect(root, root, 0, result)
        return result.sortedWith(compareBy<DiskFileEntry> { it.folder }.thenBy { it.name })
    }

    private fun collect(root: File, dir: File, depth: Int, out: MutableList<DiskFileEntry>) {
        if (depth > 4 || out.size >= 250) return
        val children = dir.listFiles()?.sortedBy { it.name } ?: return
        for (child in children) {
            if (child.isDirectory) {
                if (child.name in ignoredDirs) continue
                collect(root, child, depth + 1, out)
            } else if (child.isFile && child.length() <= 512 * 1024) {
                val rel = child.relativeTo(root).path
                val folder = rel.substringBeforeLast('/', ".")
                out.add(
                    DiskFileEntry(
                        relativePath = rel,
                        name = child.name,
                        folder = folder,
                        language = inferLanguage(child.name),
                    ),
                )
            }
        }
    }

    actual fun readFile(relativePath: String): Result<String> = runCatching {
        File(rootDir(), relativePath).readText()
    }

    actual fun writeFile(relativePath: String, content: String): Result<Unit> = runCatching {
        val file = File(rootDir(), relativePath)
        file.parentFile?.mkdirs()
        file.writeText(content)
    }

    actual fun deleteFile(relativePath: String): Result<Unit> = runCatching {
        val file = File(rootDir(), relativePath)
        if (file.exists()) file.delete()
    }
}
