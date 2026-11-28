# DocuMind AI Android V5.0
Native Compose foundation. Build using Gradle 9.3.1 and SDK 36. No network permission. PDF, OCR, storage and AI are future milestones. Device diagnostics and theme selection are implemented; theme selection is session state, not durable settings.

## Native AI dependency

From the repository root, clone the pinned llama.cpp dependency before building Android:

```bash
git clone --depth 1 --branch b5046 https://github.com/ggml-org/llama.cpp.git android/vendor/llama.cpp
```
