# Android — V5.8 testing beta

DocuMind AI is a standalone, local-first document assistant for Android. This beta targets Android 10 (API 29) or later on ARM64 devices. Compatibility beyond the development phone is not yet established.

## Installation

Download [the published APK](https://github.com/ashstrc/DocuMind-AI/releases/download/v5.8.0-beta/DocuMind-AI-Android-v5.8.0-beta.apk) (81.48 MiB) from the [beta release](https://github.com/ashstrc/DocuMind-AI/releases/tag/v5.8.0-beta). SHA-256: `40c2ae3103be6f994347ce4cf36901b77cb2278206ed9411d2041a9dad8a6100`. Open the APK and allow installation from that trusted source if Android asks; revoke that permission afterward. This is a debug-signed testing build, not a Play Store release. Do not uninstall an existing copy merely to resolve a signature mismatch: uninstalling removes local data and keys.

## Getting started

1. Open Docs and import a non-sensitive PDF, or scan a page using the camera.
2. Run OCR on scanned pages and inspect the extracted text.
3. Open Chat and select a document or workspace. Start with Lite mode, which needs no model download.
4. For generated answers, use Models to download Fast (Qwen2.5 0.5B Q4_K_M) or Quality (1.5B Q4_K_M). Internet is required for acquisition; inference is local after installation. Use Wi-Fi and ensure sufficient free storage.
5. Try airplane mode after setup. Check answers against the original page.

Settings provides appearance and privacy controls, including app locking and optional screenshot protection. Workspaces organize documents and chats. Keep original documents separately: uninstalling or losing the device's encryption keys can make stored content unrecoverable.

## Beta testing

Use fictional or public documents only. Test import, camera capture, OCR, factual questions, summaries, unsupported questions, workspace switching, app restart, model download/recovery and airplane-mode operation. Report device model, Android version, app version, steps, expected and actual results, and approximate response time. Remove personal text, file names and identifiers from screenshots and logs. Report privately to the developer or use [GitHub Issues](https://github.com/ashstrc/DocuMind-AI/issues) for sanitized reports.

## Known limitations

OCR can misread symbols and tables; AI may hallucinate or truncate answers. Model files disappeared on the development device; a recovery/diagnostics patch was installed but its recovery behavior is unverified. Unexpected reopening was reported and is not conclusively resolved. Encryption is not independently audited; temporary plaintext during processing, exported files and clipboard content are not covered by the vault guarantee. The final combined regression suite, peak memory, battery usage and cross-device compatibility remain pending. Do not use this beta for sensitive or consequential decisions.

See [Android engineering history](development/android-v5.md).
