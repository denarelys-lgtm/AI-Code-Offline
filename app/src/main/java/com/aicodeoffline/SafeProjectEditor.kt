package com.aicodeoffline

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

/**
 * Review-first file proposal store. Proposals never touch the working project
 * until apply() is explicitly called by the UI.
 */
class SafeProjectEditor(context: Context) {
    private val appRoot = File(context.filesDir, "projects").canonicalFile
    private val proposalRoot = File(context.filesDir, "proposals").apply { mkdirs() }

    data class Proposal(
        val id: String,
        val relativePath: String,
        val reason: String,
        val originalHash: String?,
        val proposedHash: String,
        val isNewFile: Boolean
    )

    fun createProposal(
        projectId: String,
        relativePath: String,
        proposedContent: String,
        reason: String
    ): Proposal {
        val projectRoot = projectRoot(projectId)
        val target = resolveInside(projectRoot, relativePath)
        require(proposedContent.toByteArray(Charsets.UTF_8).size <= MAX_TEXT_BYTES) {
            "La propuesta supera el límite de 2 MB."
        }
        require(reason.isNotBlank()) { "La propuesta debe explicar su propósito." }
        val exists = target.exists()
        require(!exists || target.isFile) { "El destino no es un archivo normal." }
        val original = if (exists) target.readBytes() else null
        if (original != null) {
            require(original.size <= MAX_TEXT_BYTES) { "El archivo original supera 2 MB." }
            require(original.none { it == 0.toByte() }) { "No se permiten modificaciones binarias." }
        }
        val proposedBytes = proposedContent.toByteArray(Charsets.UTF_8)
        val id = UUID.randomUUID().toString()
        val folder = File(proposalRoot, id).apply { mkdirs() }
        original?.let { File(folder, "before.bin").writeBytes(it) }
        File(folder, "after.txt").writeBytes(proposedBytes)
        val proposal = Proposal(
            id, relativePath, reason, original?.let { sha256(it) },
            sha256(proposedBytes), !exists
        )
        File(folder, "proposal.properties").writeText(
            "projectId=" + projectId + "\npath=" + relativePath +
                "\nreason=" + reason.replace("\n", " ") +
                "\noriginalHash=" + (proposal.originalHash ?: "NEW") +
                "\nproposedHash=" + proposal.proposedHash +
                "\nisNewFile=" + proposal.isNewFile + "\n"
        )
        return proposal
    }

    fun apply(projectId: String, proposalId: String): Proposal {
        val folder = proposalFolder(proposalId)
        val properties = File(folder, "proposal.properties")
        require(properties.isFile) { "No se encontró la propuesta." }
        val values = properties.readLines().mapNotNull {
            val index = it.indexOf('=')
            if (index <= 0) null else it.substring(0, index) to it.substring(index + 1)
        }.toMap()
        require(values["projectId"] == projectId) { "La propuesta pertenece a otro proyecto." }
        val relativePath = values["path"] ?: error("Ruta ausente en la propuesta.")
        val target = resolveInside(projectRoot(projectId), relativePath)
        val expectedHash = values["originalHash"] ?: error("Hash original ausente.")
        val currentHash = if (target.isFile) sha256(target.readBytes()) else "NEW"
        require(currentHash == expectedHash) {
            "El archivo cambió desde que se creó la propuesta. Vuelve a analizarlo antes de aplicar."
        }
        val after = File(folder, "after.txt")
        require(after.isFile && sha256(after.readBytes()) == values["proposedHash"]) {
            "La propuesta está dañada o fue modificada."
        }
        val backup = File(folder, "backup.bin")
        if (target.exists()) target.copyTo(backup, overwrite = true)
        target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".aicodeoffline.tmp")
        try {
            FileOutputStream(temp).use { output ->
                after.inputStream().use { it.copyTo(output) }
                output.fd.sync()
            }
            require(temp.renameTo(target)) { "No se pudo reemplazar el archivo de forma segura." }
        } finally {
            if (temp.exists()) temp.delete()
        }
        File(folder, "applied").writeText(System.currentTimeMillis().toString())
        return Proposal(
            proposalId, relativePath, values["reason"].orEmpty(),
            if (expectedHash == "NEW") null else expectedHash,
            values["proposedHash"].orEmpty(), expectedHash == "NEW"
        )
    }

    fun rollback(projectId: String, proposalId: String) {
        val folder = proposalFolder(proposalId)
        val values = File(folder, "proposal.properties").readLines().mapNotNull {
            val index = it.indexOf('=')
            if (index <= 0) null else it.substring(0, index) to it.substring(index + 1)
        }.toMap()
        require(values["projectId"] == projectId) { "La propuesta pertenece a otro proyecto." }
        require(File(folder, "applied").exists()) { "La propuesta todavía no se ha aplicado." }
        val target = resolveInside(projectRoot(projectId), values["path"] ?: error("Ruta ausente."))
        val currentHash = if (target.isFile) sha256(target.readBytes()) else "MISSING"
        require(currentHash == values["proposedHash"]) {
            "El archivo fue editado después de aplicar la propuesta; no se sobrescribirá ese trabajo."
        }
        if (values["originalHash"] == "NEW") {
            require(target.delete()) { "No se pudo retirar el archivo nuevo." }
        } else {
            val backup = File(folder, "backup.bin")
            require(backup.isFile && sha256(backup.readBytes()) == values["originalHash"]) {
                "No se encontró una copia de seguridad válida."
            }
            val temp = File(target.parentFile, target.name + ".aicodeoffline.restore")
            try {
                backup.copyTo(temp, overwrite = true)
                require(temp.renameTo(target)) { "No se pudo restaurar el archivo." }
            } finally {
                if (temp.exists()) temp.delete()
            }
        }
        File(folder, "rolled-back").writeText(System.currentTimeMillis().toString())
    }

    private fun projectRoot(projectId: String): File {
        require(projectId.matches(Regex("[0-9a-fA-F-]{36}"))) { "Identificador de proyecto no válido." }
        val project = File(appRoot, projectId).canonicalFile
        require(project.parentFile == appRoot) { "Proyecto fuera del espacio permitido." }
        val working = File(project, "working").canonicalFile
        require(working.isDirectory && working.parentFile == project) { "Copia de trabajo no encontrada." }
        return working
    }

    private fun resolveInside(root: File, relativePath: String): File {
        require(relativePath.isNotBlank() && !relativePath.startsWith("/") &&
            !Regex("^[A-Za-z]:").containsMatchIn(relativePath)) { "Ruta absoluta no permitida." }
        val normalized = relativePath.replace('\\\\', '/')
        require(normalized.split('/').none { it.isBlank() || it == "." || it == ".." }) {
            "La ruta contiene segmentos no permitidos."
        }
        val target = File(root, normalized).canonicalFile
        require(target.path.startsWith(root.canonicalPath + File.separator)) {
            "La ruta sale de la carpeta del proyecto."
        }
        return target
    }

    private fun proposalFolder(id: String): File {
        require(id.matches(Regex("[0-9a-fA-F-]{36}"))) { "Identificador de propuesta no válido." }
        val folder = File(proposalRoot, id).canonicalFile
        require(folder.parentFile == proposalRoot.canonicalFile) { "Propuesta fuera del espacio permitido." }
        return folder
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    companion object {
        private const val MAX_TEXT_BYTES = 2 * 1024 * 1024
    }
}
