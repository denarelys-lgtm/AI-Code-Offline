package com.aicodeoffline

import java.io.File
import kotlin.math.ln

/**
 * Offline Code Radar: lightweight BM25 retrieval over project text files.
 * It avoids embeddings, network calls, and sending an entire repository to the model.
 */
class ProjectSearch {
    data class Match(val path: String, val score: Double, val excerpt: String)

    private data class Document(
        val path: String,
        val text: String,
        val terms: List<String>,
        val frequencies: Map<String, Int>
    )

    fun search(root: File, query: String, limit: Int = 5): List<Match> {
        if (!root.isDirectory || query.isBlank()) return emptyList()
        val queryTerms = tokenize(query).filter { it !in STOP_WORDS }.distinct().take(12)
        if (queryTerms.isEmpty()) return emptyList()

        val documents = mutableListOf<Document>()
        var indexedBytes = 0L
        val ignoredDirectories = setOf(
            ".git", ".gradle", ".idea", "build", "node_modules", ".venv",
            "venv", "dist", "target", "__pycache__"
        )
        val secretNames = setOf("id_rsa", "id_ed25519", "secrets.json", "credentials.json")
        val secretExtensions = setOf("pem", "key", "p12", "pfx", "jks", "keystore")

        val files = root.walkTopDown()
            .onEnter { dir -> dir == root || dir.name !in ignoredDirectories }
            .filter { file ->
                val lower = file.name.lowercase()
                file.isFile && file.length() in 1L..MAX_FILE_BYTES &&
                    !lower.startsWith(".env") && lower !in secretNames &&
                    file.extension.lowercase() !in secretExtensions
            }
            .take(MAX_FILES)
        for (file in files) {
            if (indexedBytes >= MAX_INDEX_BYTES) break
            val bytes = try { file.readBytes() } catch (_: Exception) { continue }
            if (bytes.any { it == 0.toByte() }) continue
            indexedBytes += bytes.size
            val text = bytes.toString(Charsets.UTF_8)
            val terms = tokenize(text)
            if (terms.isEmpty()) continue
            val frequencies = HashMap<String, Int>()
            terms.forEach { term -> frequencies[term] = (frequencies[term] ?: 0) + 1 }
            documents += Document(file.relativeTo(root).invariantSeparatorsPath, text, terms, frequencies)
        }
        if (documents.isEmpty()) return emptyList()

        val averageLength = documents.sumOf { it.terms.size }.toDouble() / documents.size
        val documentFrequency = HashMap<String, Int>()
        queryTerms.forEach { term ->
            documentFrequency[term] = documents.count { it.frequencies.containsKey(term) }
        }

        return documents.mapNotNull { document ->
            var score = 0.0
            for (term in queryTerms) {
                val frequency = document.frequencies[term] ?: continue
                val df = documentFrequency[term] ?: 0
                val idf = ln(1.0 + (documents.size - df + 0.5) / (df + 0.5))
                val lengthNorm = 1.2 * (1.0 - 0.75 + 0.75 * document.terms.size / averageLength)
                score += idf * (frequency * 2.2) / (frequency + lengthNorm)
            }
            if (score <= 0.0) null
            else Match(document.path, score, makeExcerpt(document.text, queryTerms))
        }.sortedByDescending { it.score }.take(limit)
    }

    private fun makeExcerpt(text: String, queryTerms: List<String>): String {
        val lines = text.lineSequence().toList()
        val ranked = lines.mapIndexedNotNull { index, line ->
            val lower = line.lowercase()
            val hits = queryTerms.count { lower.contains(it) }
            if (hits == 0 || line.isBlank()) null else index to hits
        }.sortedByDescending { it.second }.take(5).map { it.first }.sorted()
        return ranked.joinToString("\n") { index ->
            (index + 1).toString() + ": " + lines[index].trim().take(220)
        }.take(1100)
    }

    private fun tokenize(text: String): List<String> =
        TOKEN_REGEX.findAll(text.lowercase()).map { it.value }.toList()

    companion object {
        private const val MAX_FILES = 1200
        private const val MAX_FILE_BYTES = 256 * 1024L
        private const val MAX_INDEX_BYTES = 16L * 1024 * 1024
        private val TOKEN_REGEX = Regex("[a-z0-9_]{2,}")
        private val STOP_WORDS = setOf(
            "the", "and", "for", "with", "from", "this", "that", "are", "was",
            "que", "para", "con", "por", "una", "uno", "del", "las", "los",
            "como", "este", "esta", "eso", "son", "hay", "sus", "más", "pero"
        )
    }
}
