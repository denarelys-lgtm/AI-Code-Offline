# AI Code Offline

Android application for a private, fully on-device coding assistant.

## Project principles

- Text-only interaction.
- Local inference with llama.cpp.
- User-selected GGUF model stored outside the APK.
- Editable system instructions.
- ZIP project import and code analysis.
- Additive-first project improvements with backups and reviewable changes.
- No network permission in the Android app.

## Build

The GitHub Actions workflow builds a debug APK on pushes to `main` and on manual dispatch.

The initial version is a minimal Android shell. llama.cpp inference and project editing are planned follow-up stages.
