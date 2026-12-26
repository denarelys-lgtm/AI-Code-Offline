from pathlib import Path

source = Path("llama.cpp/examples/llama.android/lib/src/main/cpp/ai_chat.cpp")
if not source.is_file():
    raise SystemExit("Pinned llama.cpp Android source was not checked out.")

text = source.read_text(encoding="utf-8")
replacements = {
    "constexpr int   DEFAULT_CONTEXT_SIZE    = 8192;":
        "constexpr int   DEFAULT_CONTEXT_SIZE    = 4096;",
    "constexpr int   BATCH_SIZE              = 512;":
        "constexpr int   BATCH_SIZE              = 256;",
}
for old, new in replacements.items():
    count = text.count(old)
    if count != 1:
        raise SystemExit("Expected exactly one occurrence of: " + old)
    text = text.replace(old, new, 1)

source.write_text(text, encoding="utf-8")
print("Applied mobile-safe llama.cpp defaults: context=4096, batch=256.")
