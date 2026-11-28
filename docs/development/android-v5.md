# Android engineering history — V5

| Milestone | Implementation and rationale |
| --- | --- |
| V5.0 | Kotlin/Compose standalone foundation; mobile navigation and diagnostics. |
| V5.1 | PDFBox Android native PDF extraction and page preview; sparse pages identified for OCR. |
| V5.2 | CameraX multi-page scanning, rotation and PDF creation. |
| V5.3 | OpenCV page detection and perspective correction, capture feedback, filters, ML Kit offline OCR and text editing/export. |
| V5.4 | BM25 passage retrieval with document/page references and workspace scope. |
| V5.5 | ARM64 llama.cpp inference with optional quantized Qwen models; model caching and deterministic factual extraction before generative fallback. |
| V5.6 | Persistent chat, workspaces, app lock and Android Keystore AES-GCM document/metadata/chat storage. |
| V5.7 | Evidence validation, incomplete-answer handling and regression checks; combined device verification pending. |
| V5.8 | Branded Compose interface, appearance settings and model recovery diagnostics; beta packaging. |

## Architecture

PDF import or camera scan → native extraction / OCR → local document vault → BM25 retrieval → deterministic fact extraction or optional llama.cpp inference → answer and evidence → encrypted chat history.

The Android product does not require the Python API or browser extension. The app uses a separate model download flow; weights are not intended to be bundled in the APK.

## Observed development-device results

Realme GT Master Edition, Snapdragon 778G, Android 13, 6 GB physical RAM. These are individual development observations, not controlled cross-device benchmarks.

| Measurement | Result |
| --- | ---: |
| Baseline proportional memory (PSS) | 86.2 MiB |
| Quality model loaded PSS | 594.4 MiB |
| Quality cold model loading | 1.037 s |
| Setup | 0.036 s |
| Prompt processing (492 tokens) | 13.468 s |
| Generation (96 tokens) | 8.532 s |
| Total native stages | 23.073 s |
| V5.6 functional vault checks | 7/7 user-confirmed |
| Encrypted document pairs observed | 3 |

Earlier Fast-mode optimization reduced two sampled inference times from 128.199/166.340 s to 5.540/6.042 s; one optimized answer was still incorrect. This is not an accuracy or general speed claim. Direct factual extraction later answered three sample questions correctly. The 96-token Quality run may have hit the output cap. PSS is a snapshot, not peak memory.

## Release gate

V5.8 is a testing beta. Final combined regression testing, recovery testing, unexpected-reopening diagnosis, third-party redistribution/license review and independent security review are outstanding. Debug signing is suitable only for limited testing; use a dedicated protected signing key for future production distribution.
