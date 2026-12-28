# Multi-GGUF model selector

## Behavior

- The existing `model_path` preference remains the active-model setting and is migrated into the installed-model list the first time the selector is opened.
- Imported GGUF files are copied into `filesDir/models`; existing files are never overwritten or deleted by switching models.
- **Cambiar modelo instalado** lists files already imported into private app storage.
- **Añadir modelo GGUF** imports another model and activates it after validation.
- The active model is persisted across app restarts.
- Chat history is stored per model path. The old `chat_history` value remains a fallback for the legacy model.
- If a candidate fails to load, the app attempts to reload the previously active model. The candidate is not marked active unless loading succeeds.

## Initial architecture allowlist

The first selector release deliberately enables only architectures needed by the reviewed candidate list:

| GGUF architecture | Example model family |
|---|---|
| `qwen2` | Qwen2, Qwen2.5, Dolphin Qwen2, Orion Qwen2.5 |
| `llama` | Llama 3.1, Lexi |
| `mistral` | Mistral-based Dolphin |

The app reads GGUF structured metadata before attempting native load. Unknown or missing architecture metadata is rejected with an explicit message rather than being passed blindly to the engine. This is a conservative app-level allowlist, not a claim that llama.cpp supports only these architectures.

## Android/runtime constraints

- The project currently packages `arm64-v8a` only and uses the pinned llama.cpp Android binding.
- Models remain app-private; they are not bundled in the APK and are not downloaded by the app.
- Start with the project's 4096-token context profile. The llama.cpp Android documentation recommends beginning with a reasonable context such as 4096 because larger contexts can cause memory spikes.
- A GGUF file can be structurally valid and still fail to load due to unsupported architecture details, tokenizer/template metadata, quantization, RAM pressure, or engine-version differences.
- Successful CI compilation validates the app build, not runtime compatibility of every third-party GGUF. Each candidate must be loaded and tested on a physical ARM64 device.

## Redmi Note 14 Pro+ 5G test plan

1. Keep the currently working Qwen2.5-Coder GGUF installed as the recovery model.
2. Import one candidate at a time (first Qwen2.5-based model, then Llama 3.1 Lexi).
3. Confirm metadata shows the expected architecture (`qwen2` or `llama`).
4. Load, generate a short response, run the built-in benchmark, then switch back to the original model.
5. Repeat after a cold app restart to confirm the active selection and per-model history persist.
6. If Android reports an out-of-memory failure or the process is killed, reduce context / model size before trying again; do not delete the recovery model.

## Not included yet

- Remote model downloads or Hugging Face account integration.
- Automatic discovery of models outside app-private storage.
- Automatic compatibility certification for a model based only on its repository name.
- Deleting installed models (intentionally omitted to protect the recovery model).


## Import integrity and chat-format diagnostics

- Imported model copies are streamed to private storage while calculating SHA-256.
- If Android reports a source size, the import is rejected unless the copied byte count matches it exactly.
- The stored filename uses a stable SHA-256 prefix, so importing identical content again resolves to the same model file rather than creating a random duplicate.
- The app keeps `tokenizer.chat_template` when reading structured metadata (while still skipping large token arrays) and exposes tokenizer, BOS/EOS, GGUF version, tensor count, context length, and chat-template presence in the model diagnostic.
- A missing chat template is reported as a compatibility warning, not an automatic rejection. This alone does not prove why generation is malformed; the native runtime and actual model output still need to be tested on-device.
