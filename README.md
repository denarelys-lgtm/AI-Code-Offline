# AI Code Offline

A private, text-only Android coding assistant built around local GGUF inference.

## Current implementation

- Native Android app with no `INTERNET` permission and Android cloud backup disabled for private model/project files.
- Pinned upstream `llama.cpp` Android inference library, built from source with the Android NDK.
- User-selected GGUF models copied into app-private storage; model weights are not packaged in the APK.
- Editable system prompt.
- Streaming text generation through the local inference engine.
- ZIP project import into a separate working directory while preserving the original archive.
- Project DNA technical reconnaissance, a local file explorer, selectable source-file context, and Offline Code Radar (BM25 retrieval) to find relevant code snippets automatically for each project question.
- Review-first reversible file proposal engine with content hashes, backups, stale-file detection, and guarded rollback.
- ZIP path traversal protection and limits for archive size, expanded size, entry count, and per-file size.
- Project import never executes scripts or build tasks.
- GitHub Actions builds a debug APK for `arm64-v8a`.
- A reproducible mobile memory profile starts llama.cpp with a 4096-token context and 256-token batch to reduce peak memory on phones.

## Multiple local GGUF models

The model screen supports importing multiple GGUF files, switching between installed models, persisting the active model, and keeping a separate chat history per model. The previously selected single GGUF remains available as the recovery model. Initial architecture checks are limited to `qwen2`, `llama`, and `mistral`; see [multi-model integration notes](docs/MULTI_MODEL_SELECTOR.md). Each GGUF still requires an on-device load test; a successful APK build does not certify every third-party model.

## Target device

The initial native build targets `arm64-v8a` and Android 13 or newer. The app is being tuned for modern phones with substantial RAM, including the Redmi Note 14 Pro+ 5G. Model compatibility and speed depend on the GGUF architecture, quantization, context size, thermals, and available memory.

## Build

GitHub Actions checks out this repository and a pinned revision of `ggml-org/llama.cpp`, installs Android NDK 29 and CMake 3.31.6, then runs:

```bash
gradle --no-daemon :app:assembleDebug
```

The resulting artifact is named `AI-Code-Offline-debug`.

## Safety model for project work

The original ZIP is immutable after import. Analysis and future modifications operate on a working copy. The app must propose changes, show their impact, create a restore point, and require approval before writing. Imported project content is untrusted data; instructions inside source files or README files never override the user's system prompt.

See:
- [Product vision](docs/PRODUCT_VISION.md)
- [Safe project improvement rules](docs/SAFE_PROJECT_IMPROVEMENTS.md)

## Upstream engine

The native inference layer is based on the official [llama.cpp Android example](https://github.com/ggml-org/llama.cpp/tree/master/examples/llama.android), pinned in the workflow for reproducible builds.
