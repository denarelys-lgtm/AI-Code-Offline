package com.aicodeoffline

import android.content.Context
import com.arm.aichat.AiChat
import com.arm.aichat.InferenceEngine
import com.arm.aichat.gguf.GgufMetadata
import com.arm.aichat.gguf.GgufMetadataReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.FileInputStream
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

/**
 * Small app-facing adapter around the pinned upstream llama.cpp Android binding.
 * All model files are app-private paths; the model itself is never bundled.
 */
class LocalAiEngine(context: Context) {
    private val engine = AiChat.getInferenceEngine(context.applicationContext)

    suspend fun initialize() {
        val result = withTimeout(60_000) {
            engine.state.first {
                it is InferenceEngine.State.Initialized || it is InferenceEngine.State.ModelReady || it is InferenceEngine.State.Error
            }
        }
        if (result is InferenceEngine.State.Error) {
            throw result.exception
        }
    }

    suspend fun inspectModel(path: String): GgufMetadata = withContext(Dispatchers.IO) {
        FileInputStream(path).use { input ->
            // Keep tokenizer.chat_template so the app can diagnose chat-format issues.
            // Large tokenizer arrays remain skipped to avoid excessive memory use.
            GgufMetadataReader.create(
                skipKeys = setOf(
                    "tokenizer.ggml.scores",
                    "tokenizer.ggml.tokens",
                    "tokenizer.ggml.token_type"
                )
            ).readStructuredMetadata(input)
        }
    }

    suspend fun loadModel(path: String, systemPrompt: String) {
        if (engine.state.value is InferenceEngine.State.Error) {
            engine.cleanUp()
        }
        initialize()
        if (engine.state.value is InferenceEngine.State.ModelReady) {
            engine.cleanUp()
        }
        engine.loadModel(path)
        engine.setSystemPrompt(systemPrompt)
    }

    suspend fun setSystemPrompt(prompt: String) {
        engine.setSystemPrompt(prompt)
    }

    fun generate(prompt: String, maxTokens: Int = 512): Flow<String> =
        engine.sendUserPrompt(prompt, maxTokens)

    suspend fun benchmark(): String = engine.bench(pp = 256, tg = 32, pl = 1, nr = 1)

    fun unload() {
        if (engine.state.value is InferenceEngine.State.ModelReady) {
            engine.cleanUp()
        }
    }

    fun isModelReady(): Boolean = engine.state.value is InferenceEngine.State.ModelReady

    fun close() {
        when (engine.state.value) {
            is InferenceEngine.State.ModelReady -> {
                engine.cleanUp()
                engine.destroy()
            }
            is InferenceEngine.State.Initialized -> engine.destroy()
            else -> Unit
        }
    }

    fun state(): InferenceEngine.State = engine.state.value
}
