# Desktop V6.0 foundation

Linux-first Tauri 2 + React/TypeScript shell. Native Rust diagnostics, navigation and session-only theme toggle. Document processing, inference, persistence and packaging are not implemented. Run `npm install` then `npm run tauri dev` from desktop/. Requires Node, Rust, WebKitGTK 4.1 and Tauri Linux build dependencies. No external server is required beyond the local development frontend. Commit generated lockfiles after successful testing. Native build and Wayland validation pending.

## V6.1 document library
PDF.js 4.10.38 renders local PDFs. IndexedDB stores original bytes, SHA-256 ID and metadata. Import via file picker or HTML drag/drop (native Tauri drop disabled). Limit 20 MiB/file, 10 files/batch. Duplicate content skipped. Removal deletes the library copy only. Storage is plaintext, tied to the WebView origin/profile; development and packaged builds may not share it. No OCR, retrieval, encryption or AI yet. Native integration and persistence tests pending.
