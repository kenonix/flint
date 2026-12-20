package dev.flint.shared

import dev.flint.editorview.CodeLanguage

data class ProjectEntry(
    val name: String,
    val path: String,
)

data class StorageRoot(
    val label: String,
    val path: String,
    val isRemovable: Boolean = false,
)

data class DiskFileEntry(
    val relativePath: String,
    val name: String,
    val folder: String,
    val language: CodeLanguage,
)

fun inferLanguage(fileName: String): CodeLanguage = when (fileName.substringAfterLast('.', "").lowercase()) {
    "rs" -> CodeLanguage.Rust
    "kt", "kts" -> CodeLanguage.Kotlin
    "toml" -> CodeLanguage.Toml
    else -> CodeLanguage.Plain
}

expect object WorkspaceFs {
    fun rootPath(): String
    fun storageRootPath(): String
    fun storageRoots(): List<StorageRoot>
    fun hasStoragePermission(): Boolean
    fun requestStoragePermission()

    fun listProjects(): List<ProjectEntry>
    fun activeProject(): ProjectEntry?
    fun addProject(path: String, customName: String? = null): Result<ProjectEntry>
    fun selectProject(path: String)
    fun removeProject(path: String)

    fun listSubdirectories(dirPath: String): List<String>
    fun createDirectory(parentPath: String, folderName: String): Result<String>

    fun listFiles(): List<DiskFileEntry>
    fun readFile(relativePath: String): Result<String>
    fun writeFile(relativePath: String, content: String): Result<Unit>
    fun deleteFile(relativePath: String): Result<Unit>
}
