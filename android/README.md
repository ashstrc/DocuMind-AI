# DocuMind AI Android V5.8 beta

Standalone Kotlin/Compose app with PDFBox, CameraX, OpenCV, bundled ML Kit OCR, BM25, llama.cpp and encrypted local workspaces. Internet permission supports model acquisition; local inference does not require a server.

## Build

Use JDK 17 or compatible newer JDK, Gradle 9.3.1, Android SDK 36, NDK 28.2.13676358 and SDK CMake 3.22.1. Configure ANDROID_HOME or local.properties locally. Target ABI is arm64-v8a; minimum API 29.

From repository root:

```sh
git clone --depth 1 --branch b5046 https://github.com/ggml-org/llama.cpp.git android/vendor/llama.cpp
cd android
gradle assembleDebug
```

APK: app/build/outputs/apk/debug/app-debug.apk. The published beta is debug-signed; do not uninstall an existing installation to resolve signing conflicts without preserving original documents. Models are separate downloads. Build caches and model weights are excluded from Git. See [user guide](../docs/android.md) and [architecture](../docs/architecture.md). Cross-device, recovery and security verification remain pending.
