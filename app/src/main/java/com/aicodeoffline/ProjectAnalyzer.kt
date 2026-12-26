package com.aicodeoffline

import java.io.File
import java.security.MessageDigest

/**
 * Deterministic, on-device project reconnaissance. It creates a compact technical
 * profile without executing project code or sending source files anywhere.
 */
class ProjectAnalyzer {
    data class Report(
        val rootName: String,
        val filesScanned: Int,
        val textBytesIndexed: Long,
        val languages: Map<String, Int>,
        val buildFiles: List<String>,
        val dependencies: List<String>,
        val todoItems: List<String>,
        val entryCandidates: List<String>,
        val fingerprint: String,
        val warnings: List<String>
    ) {
        fun toReadableText(): String = buildString {
            appendLine("PROJECT DNA — " + rootName)
            appendLine("Huella: " + fingerprint)
            appendLine("Archivos examinados: " + filesScanned)
            appendLine("Texto indexado: " + textBytesIndexed + " bytes")
            appendLine()
            appendLine("LENGUAJES")
            languages.forEach { (language, count) -> appendLine("- " + language + ": " + count) }
            appendLine()
            appendLine("ARCHIVOS DE CONSTRUCCIÓN")
            buildFiles.forEach { appendLine("- " + it) }
            appendLine()
            appendLine("DEPENDENCIAS DETECTADAS")
            dependencies.forEach { appendLine("- " + it) }
            appendLine()
            appendLine("TODO / FIXME")
            todoItems.forEach { appendLine("- " + it) }
            appendLine()
            appendLine("POSIBLES PUNTOS DE ENTRADA")
            entryCandidates.forEach { appendLine("- " + it) }
            if (warnings.isNotEmpty()) {
                appendLine()
                appendLine("LÍMITES DEL ANÁLISIS")
                warnings.forEach { appendLine("- " + it) }
            }
        }
    }

    fun analyze(root: File): Report {
        require(root.isDirectory) { "La carpeta de proyecto no existe." }
        val languageCounts = linkedMapOf<String, Int>()
        val buildFiles = mutableListOf<String>()
        val dependencies = linkedSetOf<String>()
        val todos = mutableListOf<String>()
        val entries = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val digest = MessageDigest.getInstance("SHA-256")
        var scanned = 0
        var indexedBytes = 0L
        var stopped = false

        val ignored = setOf(".git", ".gradle", ".idea", "build", "node_modules", ".venv", "venv", "dist", "target", "__pycache__")
        val extensions = mapOf(
            "kt" to "Kotlin", "kts" to "Kotlin Script", "java" to "Java",
            "py" to "Python", "cpp" to "C++", "cc" to "C++", "c" to "C",
            "h" to "C/C++ Header", "hpp" to "C++ Header", "xml" to "XML",
            "gradle" to "Gradle", "json" to "JSON", "yaml" to "YAML",
            "yml" to "YAML", "md" to "Markdown", "js" to "JavaScript",
            "ts" to "TypeScript", "tsx" to "TypeScript React", "jsx" to "JavaScript React",
            "dart" to "Dart", "rs" to "Rust", "go" to "Go", "cs" to "C#",
            "swift" to "Swift", "sh" to "Shell", "toml" to "TOML"
        )

        fun visit(directory: File) {
            if (stopped) return
            val children = directory.listFiles()?.sortedBy { it.name } ?: return
            for (file in children) {
                if (stopped) return
                if (file.isDirectory) {
                    if (file.name !in ignored && !file.name.startsWith("."))
                        visit(file)
                    continue
                }
                scanned++
                if (scanned > MAX_FILES) {
                    warnings += "Se alcanzó el límite de $MAX_FILES archivos."
                    stopped = true
                    return
                }
                val lowerName = file.name.lowercase()
                if (lowerName.startsWith(".env") ||
                    lowerName in setOf("id_rsa", "id_ed25519", "secrets.json", "credentials.json") ||
                    file.extension.lowercase() in setOf("pem", "key", "p12", "pfx", "jks", "keystore")) {
                    continue
                }
                val relative = file.relativeTo(root).invariantSeparatorsPath
                digest.update(relative.toByteArray(Charsets.UTF_8))
                digest.update(file.length().toString().toByteArray(Charsets.UTF_8))
                val extension = file.extension.lowercase()
                extensions[extension]?.let { languageCounts[it] = (languageCounts[it] ?: 0) + 1 }
                if (file.name in BUILD_FILE_NAMES || file.name.endsWith(".gradle.kts")) {
                    buildFiles += relative
                }
                if (file.name in ENTRY_FILE_NAMES || file.name == "AndroidManifest.xml") {
                    entries += relative
                }
                if (file.length() > MAX_TEXT_FILE_BYTES || indexedBytes >= MAX_INDEX_BYTES) {
                    continue
                }
                val bytes = try { file.readBytes() } catch (_: Exception) { continue }
                if (bytes.any { it == 0.toByte() }) continue
                indexedBytes += bytes.size
                digest.update(bytes)
                val text = bytes.toString(Charsets.UTF_8)
                text.lineSequence().forEachIndexed { lineIndex, line ->
                    if (todos.size < MAX_TODOS && TODO_REGEX.containsMatchIn(line)) {
                        todos += relative + ":" + (lineIndex + 1) + " " + line.trim().take(180)
                    }
                    if (dependencies.size < MAX_DEPENDENCIES &&
                        (line.contains("implementation(") || line.contains("api(") ||
                         line.contains("<artifactId>") || line.contains("requirements"))) {
                        val candidate = line.trim()
                        if (candidate.length in 3..180) dependencies += relative + ": " + candidate
                    }
                }
                if (indexedBytes >= MAX_INDEX_BYTES && warnings.none { it.contains("texto") }) {
                    warnings += "Se alcanzó el límite de texto indexado de 16 MB."
                }
            }
        }

        visit(root)
        if (scanned == 0) warnings += "No se encontraron archivos examinables."
        val fingerprint = digest.digest().take(12).joinToString("") { "%02x".format(it) }
        return Report(
            root.name, minOf(scanned, MAX_FILES), indexedBytes,
            languageCounts.toSortedMap(), buildFiles.take(80),
            dependencies.take(MAX_DEPENDENCIES), todos, entries.take(80),
            fingerprint, warnings
        )
    }

    companion object {
        private const val MAX_FILES = 5000
        private const val MAX_TEXT_FILE_BYTES = 256 * 1024L
        private const val MAX_INDEX_BYTES = 16L * 1024 * 1024
        private const val MAX_DEPENDENCIES = 120
        private const val MAX_TODOS = 100
        private val TODO_REGEX = Regex("\\b(TODO|FIXME|XXX)\\b", RegexOption.IGNORE_CASE)
        private val BUILD_FILE_NAMES = setOf(
            "settings.gradle", "settings.gradle.kts", "build.gradle", "build.gradle.kts",
            "pom.xml", "Cargo.toml", "package.json", "pubspec.yaml", "CMakeLists.txt",
            "Makefile", "requirements.txt", "pyproject.toml"
        )
        private val ENTRY_FILE_NAMES = setOf(
            "MainActivity.kt", "MainActivity.java", "main.py", "main.cpp", "main.c",
            "main.dart", "App.tsx", "App.jsx", "Program.cs", "main.go"
        )
    }
}
