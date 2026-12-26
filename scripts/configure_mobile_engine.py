from pathlib import Path

root = Path("llama.cpp/examples/llama.android/lib/src/main")

cpp = root / "cpp/ai_chat.cpp"
if not cpp.is_file():
    raise SystemExit("Pinned llama.cpp Android source was not checked out.")

text = cpp.read_text(encoding="utf-8")
replacements = {
    "constexpr int   DEFAULT_CONTEXT_SIZE    = 8192;":
        "constexpr int   DEFAULT_CONTEXT_SIZE    = 4096;",
    "constexpr int   BATCH_SIZE              = 512;":
        "constexpr int   BATCH_SIZE              = 256;",
    "constexpr int   N_THREADS_MAX           = 4;":
        "constexpr int   N_THREADS_MAX           = 6;",
    "#include <unistd.h>":
        "#include <unistd.h>\n#include <mutex>",
    "static common_sampler                   * g_sampler;":
        """static common_sampler                   * g_sampler;
static std::mutex g_native_error_mutex;
static std::string g_last_native_error;

static void aichat_capture_log_callback(enum ggml_log_level level, const char * text, void *) {
    if (level == GGML_LOG_LEVEL_ERROR || level == GGML_LOG_LEVEL_WARN) {
        std::lock_guard<std::mutex> lock(g_native_error_mutex);
        g_last_native_error.append(text ? text : "");
        if (g_last_native_error.size() > 12000) {
            g_last_native_error.erase(0, g_last_native_error.size() - 12000);
        }
    }
    const int prio = android_log_prio_from_ggml(level);
    if (ai_should_log(prio)) __android_log_write(prio, LOG_TAG, text ? text : "");
}""",
    """    ggml_backend_load_all_from_path(path_to_backend);
    env->ReleaseStringUTFChars(nativeLibDir, path_to_backend);""":
        """    ggml_backend_load_all_from_path(path_to_backend);
    if (ggml_backend_reg_count() == 0) {
        LOGw("No backend loaded from nativeLibraryDir; retrying default backend search.");
        ggml_backend_load_all();
    }
    for (size_t i = 0; i < ggml_backend_reg_count(); ++i) {
        LOGi("Registered GGML backend: %s", ggml_backend_reg_name(ggml_backend_reg_get(i)));
    }
    env->ReleaseStringUTFChars(nativeLibDir, path_to_backend);""",
    "llama_log_set(aichat_android_log_callback, nullptr);":
        "llama_log_set(aichat_capture_log_callback, nullptr);",
    "    auto *model = llama_model_load_from_file(model_path, model_params);":
        """    {
        std::lock_guard<std::mutex> lock(g_native_error_mutex);
        g_last_native_error.clear();
    }
    auto *model = llama_model_load_from_file(model_path, model_params);""",
    "    g_model = model;\n    return 0;\n}\n\nstatic llama_context *init_context":
        """    g_model = model;
    return 0;
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_arm_aichat_internal_InferenceEngineImpl_lastLoadError(JNIEnv *env, jobject) {
    std::lock_guard<std::mutex> lock(g_native_error_mutex);
    return env->NewStringUTF(g_last_native_error.c_str());
}

static llama_context *init_context"""
}
for old, new in replacements.items():
    count = text.count(old)
    if count != 1:
        raise SystemExit(f"Expected exactly one occurrence ({count}): {old[:100]}")
    text = text.replace(old, new, 1)
cpp.write_text(text, encoding="utf-8")

kt = root / "java/com/arm/aichat/internal/InferenceEngineImpl.kt"
if not kt.is_file():
    raise SystemExit("Pinned llama.cpp Kotlin engine source was not found.")
ktext = kt.read_text(encoding="utf-8")
old = "    private external fun load(modelPath: String): Int"
new = old + "\n\n    private external fun lastLoadError(): String"
if ktext.count(old) != 1:
    raise SystemExit("Could not uniquely locate native load declaration.")
ktext = ktext.replace(old, new, 1)

old = """                    if (it != 0) throw UnsupportedArchitectureException()"""
new = """                    if (it != 0) {
                        val detail = lastLoadError().trim()
                        val message = buildString {
                            append("llama.cpp no pudo abrir el modelo (código nativo: ")
                            append(it)
                            append(").")
                            if (detail.isNotBlank()) {
                                append("\\nDetalle nativo: ")
                                append(detail.takeLast(6000))
                            }
                        }
                        throw IOException(message)
                    }"""
if ktext.count(old) != 1:
    raise SystemExit("Could not uniquely locate generic architecture exception mapping.")
ktext = ktext.replace(old, new, 1)
kt.write_text(ktext, encoding="utf-8")

print("Applied mobile-safe defaults and native GGUF load diagnostics.")
