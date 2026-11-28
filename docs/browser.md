# Browser extension V4.8

The standalone Chromium extension uses React, TypeScript, Manifest V3, PDF.js, Tesseract.js, BM25 retrieval, IndexedDB and WebLLM/WebGPU. It does not require Ollama or the Python API.

## Installation

1. Download the ZIP from the [V4.8 prerelease](https://github.com/ashstrc/DocuMind-AI/releases/tag/v4.8.0).
2. Extract the archive into a permanent folder.
3. Open `brave://extensions` or `chrome://extensions` and enable Developer mode.
4. Select Load unpacked and choose the extracted folder containing `manifest.json`.
5. Open the extension, import a PDF, and select and load an AI model when needed.

Brave was tested locally. Other Chromium browsers require compatible WebGPU support. Initial model downloads require internet and additional storage. The extension is not published in a browser store.

## Development

From `extension/`, use a compatible Node.js version (Node 22 with type stripping support), then run `npm ci`, `npm test` and `npm run build`. Load the resulting `dist` directory as an unpacked extension.

## Engineering evidence and limitations

Nine local regression tests and four pull-request CI checks passed. The production directory was approximately 40 MB before compression, excluding model downloads. A local quality-mode summary took 24.4 seconds (17.4 seconds to first text); this is an observation, not a performance guarantee. OCR is English-only in this release. Retrieval and generated answers can omit or misstate facts. Local browser storage is not a substitute for encryption or backups. No comprehensive security or accuracy audit has been completed.
