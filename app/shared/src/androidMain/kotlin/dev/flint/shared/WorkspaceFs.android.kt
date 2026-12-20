package dev.flint.shared

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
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
    }

    private fun defaultWorkspaceDir(): File {
        val ctx = requireNotNull(appContext) { "WorkspaceFs.init(context) must be called" }
        return File(ctx.filesDir, "workspace").apply { mkdirs() }
    }

    private fun loadProjects() {
        val ctx = appContext ?: return
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val legacyDemoDir = File(ctx.filesDir, "workspace").absolutePath

        projects.clear()
        val raw = prefs.getString(KEY_PROJECTS, null)
        if (!raw.isNullOrBlank()) {
            raw.lines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { line ->
                    val parts = line.split("|", limit = 2)
                    if (parts.size == 2) {
                        val name = parts[0]
                        val path = parts[1]
                        // Drop legacy auto-created demo workspace entry
                        if (name == "workspace (App)" && path == legacyDemoDir) return@forEach
                        projects.add(ProjectEntry(name = name, path = path))
                    }
                }
        }

        val savedActive = prefs.getString(KEY_ACTIVE, null)
        activePath = if (savedActive != null && projects.any { it.path == savedActive }) {
            savedActive
        } else {
            projects.firstOrNull()?.path.orEmpty()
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

    private fun rootDir(): File? {
        if (activePath.isBlank()) return null
        return File(activePath).apply { if (!exists()) mkdirs() }
    }

    actual fun rootPath(): String =
        if (activePath.isNotBlank()) activePath else appContext?.let { defaultWorkspaceDir().absolutePath } ?: "/workspace"

    actual fun storageRootPath(): String =
        Environment.getExternalStorageDirectory()?.absolutePath ?: "/storage/emulated/0"

    actual fun storageRoots(): List<StorageRoot> {
        val primaryPath = storageRootPath()
        val roots = linkedMapOf<String, StorageRoot>()
        roots[primaryPath] = StorageRoot(
            label = "Internal",
            path = primaryPath,
            isRemovable = false,
        )

        val ctx = appContext
        if (ctx != null) {
            // 1. StorageManager volumes (most reliable for SD cards on Android 8-15)
            val sm = ctx.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            sm?.storageVolumes?.forEach { volume ->
                if (volume.isPrimary) return@forEach
                if (volume.state != Environment.MEDIA_MOUNTED && volume.state != Environment.MEDIA_MOUNTED_READ_ONLY) {
                    return@forEach
                }
                val volPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    volume.directory?.absolutePath
                } else {
                    volume.uuid?.let { uuid ->
                        val candidate = File("/storage/$uuid")
                        if (candidate.isDirectory) candidate.absolutePath else null
                    }
                }
                if (!volPath.isNullOrBlank() && volPath !in roots) {
                    val desc = runCatching { volume.getDescription(ctx) }.getOrNull()?.takeIf { it.isNotBlank() }
                    roots[volPath] = StorageRoot(
                        label = desc ?: "SD Card",
                        path = volPath,
                        isRemovable = true,
                    )
                }
            }

            // 2. Fallback via getExternalFilesDirs(null): /storage/XXXX-XXXX/Android/data/...
            ctx.getExternalFilesDirs(null)?.forEach { extDir ->
                val full = extDir?.absolutePath ?: return@forEach
                val idx = full.indexOf("/Android/data/")
                if (idx > 0) {
                    val volPath = full.substring(0, idx)
                    if (volPath != primaryPath && volPath !in roots && File(volPath).isDirectory) {
                        roots[volPath] = StorageRoot(
                            label = "SD Card",
                            path = volPath,
                            isRemovable = true,
                        )
                    }
                }
            }
        }

        // 3. Fallback scan of /storage for mounted removable volumes (e.g. /storage/XXXX-XXXX)
        File("/storage").listFiles()?.forEach { child ->
            if (child.isDirectory && child.name !in setOf("emulated", "self", "enc_emulated")) {
                val volPath = child.absolutePath
                if (volPath != primaryPath && volPath !in roots) {
                    roots[volPath] = StorageRoot(
                        label = "SD Card (${child.name})",
                        path = volPath,
                        isRemovable = true,
                    )
                }
            }
        }

        return roots.values.toList()
    }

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

    actual fun activeProject(): ProjectEntry? =
        projects.find { it.path == activePath }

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
        projects.removeAll { it.path == path }
        if (activePath == path) {
            activePath = projects.firstOrNull()?.path.orEmpty()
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

    actual fun listFiles(): List<DiskFileEntry> {
        val root = rootDir() ?: return emptyList()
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
        val root = requireNotNull(rootDir()) { "No project selected" }
        File(root, relativePath).readText()
    }

    actual fun writeFile(relativePath: String, content: String): Result<Unit> = runCatching {
        val root = requireNotNull(rootDir()) { "No project selected" }
        val file = File(root, relativePath)
        file.parentFile?.mkdirs()
        file.writeText(content)
    }

    actual fun deleteFile(relativePath: String): Result<Unit> = runCatching {
        val root = requireNotNull(rootDir()) { "No project selected" }
        val file = File(root, relativePath)
        if (file.exists()) file.delete()
    }
}
