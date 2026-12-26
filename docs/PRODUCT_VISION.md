# AI Code Offline — Product Vision

## Mission

A private Android coding workshop that runs text-only AI inference locally. The user supplies a GGUF model; no model weights are packaged in the APK and no cloud AI service is required.

## Main workspaces

1. **Chat** — conversations, code blocks, copy actions, editable system instructions, generation controls, and persistent local history.
2. **Models** — import/select GGUF files, inspect metadata, remember model settings, validate available storage and RAM, and unload models safely.
3. **Projects** — import ZIP archives or folders, browse files, search text, inspect project structure, and ask questions grounded in selected project files.
4. **Improvement Lab** — create a proposed change set, review a unified diff, apply selected changes to a working copy, run available checks, and export a new ZIP.
5. **Workbench** — generation settings, context budget, logs, diagnostics, backups, and app preferences.

## Non-negotiable principles

- Offline-first: no INTERNET permission in the production app unless a future feature is separately proposed and explicitly approved.
- User-owned model: GGUF weights stay outside the APK and are selected by the user.
- Additive-first editing: never silently remove features, files, dependencies, or user data.
- Preserve originals: imported source archives are immutable; edits happen in a separate working copy.
- Review before mutation: AI suggestions are proposals until the user applies them.
- Traceability: every applied change records the files, reason, timestamp, and before/after hashes.
- Reversibility: snapshots and an undo/restore path exist before applying a change set.
- Honest capability reporting: the app distinguishes generated suggestions, static checks, and successful builds.
- Text-only product: no image, voice, or video generation features.

## Improvement workflow

1. Import an archive using Android's Storage Access Framework.
2. Validate archive paths and reject path traversal, absolute paths, symlinks, and unsafe expansion ratios.
3. Extract into an app-managed project workspace without altering the original archive.
4. Build a project index: file tree, languages, build files, manifests, dependency declarations, and bounded text excerpts.
5. Ask the local model for a plan with evidence and file references.
6. Generate a patch proposal rather than overwriting files directly.
7. Validate patch paths and show a readable diff.
8. Snapshot the working copy, then apply only user-approved hunks/files.
9. Run available local checks or GitHub Actions only when the user later chooses to publish; the app itself remains offline.
10. Export a new ZIP and retain the original project.

## Resource-aware inference

- Start with conservative context and generation defaults.
- Display model metadata and estimated memory needs when available.
- Allow the user to reduce context, batch size, and thread count.
- Never promise that every GGUF model will fit or run well on a particular phone.
- Cancel generation and release native resources cleanly when the user unloads a model or leaves the inference screen.

## Future extensions

- Local project symbol index and chunked retrieval.
- Build-log diagnosis and test-plan generation.
- Multi-step agent plans with explicit approval at each write boundary.
- Optional Git patch import/export.
- Model benchmark screen for comparing speed and memory use on the device.
