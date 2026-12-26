package com.aicodeoffline

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipInputStream

/**
 * Imports user archives into an immutable original archive plus a separate working copy.
 * No imported script or build task is executed.
 */
class ProjectWorkspace(context: Context) {
    private val root = File(context.filesDir, "projects").apply { mkdirs() }
    private val resolver = context.contentResolver

    data class ImportResult(
        val projectId: String,
        val projectName: String,
        val fileCount: Int,
        val expandedBytes: Long,
        val originalSha256: String
    )

    fun importZip(uri: Uri, displayName: String): ImportResult {
        val id = UUID.randomUUID().toString()
        val safeName = displayName.substringAfterLast('/').substringBeforeLast('.')
            .replace(Regex("[^A-Za-z0-9._ -]"), "_")
            .take(60).ifBlank { "Proyecto" }
        val projectDir = File(root, id)
        val originalDir = File(projectDir, "original").apply { mkdirs() }
        val workingDir = File(projectDir, "working").apply { mkdirs() }
        val archive = File(originalDir, "source.zip")

        try {
            val digest = MessageDigest.getInstance("SHA-256")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(archive).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        require(total <= MAX_ARCHIVE_BYTES) { "El ZIP supera el límite de 512 MB." }
                        digest.update(buffer, 0, read)
                        output.write(buffer, 0, read)
                    }
                }
            } ?: error("No se pudo leer el archivo seleccionado.")

            var count = 0
            var expanded = 0L
            ZipInputStream(BufferedInputStream(archive.inputStream())).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    count++
                    require(count <= MAX_ENTRIES) { "El ZIP contiene demasiados elementos." }
                    val normalized = entry.name.replace('\\\\', '/')
                    require(!normalized.startsWith("/") && !Regex("^[A-Za-z]:").containsMatchIn(normalized)) {
                        "El ZIP contiene una ruta absoluta no permitida."
                    }
                    val segments = normalized.trimEnd('/').split('/')
                    require(segments.isNotEmpty() && segments.none { it.isEmpty() || it == ".." || it == "." }) {
                        "El ZIP contiene una ruta insegura."
                    }
                    val target = File(workingDir, normalized).canonicalFile
                    require(target.path.startsWith(workingDir.canonicalPath + File.separator) || target == workingDir) {
                        "Se detectó una ruta que sale de la carpeta del proyecto."
                    }
                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        var entryBytes = 0L
                        FileOutputStream(target).use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            while (true) {
                                val read = zip.read(buffer)
                                if (read < 0) break
                                entryBytes += read
                                expanded += read
                                require(entryBytes <= MAX_ENTRY_BYTES) { "Un archivo del ZIP supera 64 MB." }
                                require(expanded <= MAX_EXPANDED_BYTES) { "El proyecto expandido supera 512 MB." }
                                output.write(buffer, 0, read)
                            }
                        }
                    }
                    zip.closeEntry()
                }
            }
            require(count > 0) { "El ZIP está vacío o no es válido." }
            File(projectDir, "project.properties").writeText(
                "name=$safeName\nid=$id\nfiles=$count\nexpandedBytes=$expanded\n"
            )
            return ImportResult(
                id, safeName, count, expanded,
                digest.digest().joinToString("") { "%02x".format(it) }
            )
        } catch (error: Exception) {
            projectDir.deleteRecursively()
            throw error
        }
    }


    fun workingDirectory(projectId: String): File? {
        require(projectId.matches(Regex("[0-9a-fA-F-]{36}"))) { "Identificador de proyecto no válido." }
        val project = File(root, projectId).canonicalFile
        require(project.parentFile == root.canonicalFile) { "Ruta de proyecto no válida." }
        return File(project, "working").takeIf { it.isDirectory }
    }

    fun listProjects(): List<File> =
        root.listFiles()?.filter { File(it, "working").isDirectory }?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    companion object {
        private const val MAX_ARCHIVE_BYTES = 512L * 1024 * 1024
        private const val MAX_EXPANDED_BYTES = 512L * 1024 * 1024
        private const val MAX_ENTRY_BYTES = 64L * 1024 * 1024
        private const val MAX_ENTRIES = 5000
    }
}
