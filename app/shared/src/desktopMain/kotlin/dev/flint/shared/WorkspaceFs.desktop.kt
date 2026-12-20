package dev.flint.shared

import java.io.File

actual object WorkspaceFs {
    private val ignoredDirs = setOf(".git", "target", "build", ".gradle", "node_modules", ".idea")
    private val configFile = File(System.getProperty("user.home") ?: ".", ".config/flint/projects.txt")
    private val projects = mutableListOf<ProjectEntry>()
    private var activePath: String = ""

    init {
        loadProjects()
    }

    private fun loadProjects() {
        val cwd = File(System.getProperty("user.dir") ?: ".").canonicalFile
        projects.clear()
        if (configFile.exists()) {
            configFile.readLines()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach { line ->
                    val parts = line.split("|", limit = 2)
                    if (parts.size == 2 && File(parts[1]).isDirectory) {
                        projects.add(ProjectEntry(parts[0], parts[1]))
                    }
                }
        }
        if (projects.none { it.path == cwd.absolutePath }) {
            projects.add(0, ProjectEntry(cwd.name.ifBlank { cwd.absolutePath }, cwd.absolutePath))
        }
        activePath = projects.first().path
    }

    private fun saveProjects() {
        runCatching {
            configFile.parentFile?.mkdirs()
            configFile.writeText(projects.joinToString("\n") { "${it.name}|${it.path}" })
        }
    }

    private fun rootDir(): File = File(activePath.ifBlank { System.getProperty("user.dir") ?: "." }).canonicalFile

    actual fun rootPath(): String = rootDir().absolutePath

    actual fun storageRootPath(): String = System.getProperty("user.home") ?: "/"

    actual fun storageRoots(): List<StorageRoot> {
        val home = storageRootPath()
        return buildList {
            add(StorageRoot(label = "Home", path = home, isRemovable = false))
            if (home != "/") {
                add(StorageRoot(label = "/", path = "/", isRemovable = false))
            }
        }
    }

    actual fun hasStoragePermission(): Boolean = true

    actual fun requestStoragePermission() {}

    actual fun listProjects(): List<ProjectEntry> = projects.toList()

    actual fun activeProject(): ProjectEntry? =
        projects.find { it.path == activePath } ?: projects.firstOrNull()

    actual fun addProject(path: String, customName: String?): Result<ProjectEntry> = runCatching {
        val dir = File(path.trim()).canonicalFile
        if (!dir.exists() && !dir.mkdirs()) error("Cannot create folder: ${dir.absolutePath}")
        if (!dir.isDirectory) error("Not a directory: ${dir.absolutePath}")

        val existing = projects.find { it.path == dir.absolutePath }
        val entry = existing ?: ProjectEntry(
            name = customName?.takeIf { it.isNotBlank() } ?: dir.name.ifBlank { dir.absolutePath },
            path = dir.absolutePath,
        ).also { projects.add(it) }

        activePath = entry.path
        saveProjects()
        entry
    }

    actual fun selectProject(path: String) {
        if (projects.any { it.path == path }) {
            activePath = path
        }
    }

    actual fun removeProject(path: String) {
        if (projects.size <= 1) return
        projects.removeAll { it.path == path }
        if (activePath == path) {
            activePath = projects.first().path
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
        val root = rootDir()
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
                val rel = child.relativeTo(root).path.replace('\\', '/')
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
