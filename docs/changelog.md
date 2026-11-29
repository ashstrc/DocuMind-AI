# Changelog

## V5.8.0-beta — 2026-11-29

- Published standalone Android testing APK with scanner, OCR, local AI and encrypted workspaces.
- APK size 81.48 MiB; documentation, browser and existing regression workflows passed. Android-specific final verification remains pending.
- [Release](https://github.com/ashstrc/DocuMind-AI/releases/tag/v5.8.0-beta) · [Engineering history](development/android-v5.md)

## V4.8.0 — 2026-11-28 (prerelease)

- Standalone browser extension with PDF extraction, English OCR, BM25, persistent workspaces, WebGPU inference and response caching.
- Nine browser regression tests passed; four pull-request CI checks passed.
- Published installable ZIP and preserved stable/v4.8 branch.
- Known limitations: OCR and answer reliability, model download size, inference latency and incomplete security validation.


## V3.8 — release candidate

- V3.3: hybrid BM25/FAISS retrieval and scope filtering.
- V3.4: page metadata, OCR diagnostics and answer validation.
- V3.5: SQLite workspaces and structured QA.
- V3.6: local FastAPI, Swagger and ReDoc.
- V3.7: 23 passing local tests and three synthetic benchmark cases.
- V3.8: version alignment, PDF import modernization and documentation site.

## v3.2.0-alpha.1 — 2026-11-28
Modular engine, structured per-document JSON analysis, deterministic comparison rendering, bounded coverage, reference membership checks, one validation retry and output-length detection. Four mocked tests passed locally. Live smoke tests: three structural passes and two partial passes. QA citation reliability and document scope remain open issues. See [evaluation](experiments/v3.2-evaluation.md).

## Initial V3 experiment (not separately released)
Modular processing and independent document analysis followed by synthesis. Live testing exposed passage/document confusion, truncated responses and invalid citations, motivating V3.2.

## v2.0.0
Added English OCR fallback, installed-model discovery, document statistics, coverage-aware retrieval and limited conversation context. Comparison completeness remains a known issue.

## v1.0.0
Initial local PDF RAG, FAISS retrieval, Ollama generation and source passage display.

Early release history is reconstructed from preserved source snapshots; Git commit timestamps represent reconstruction, not original development dates.


## Android V5.8 testing beta

See the [Android beta guide](android.md) and [engineering history](development/android-v5.md) for setup, observed results and outstanding limitations.
