# Roadmap

Status as of 28 November 2026. V2 remains stable; V3.2 is a development prerelease.

| Phase | Scope | Status |
|---|---|---|
| V1 | Local PDF RAG | Released |
| V2 | OCR, model discovery, coverage-aware retrieval | Stable release |
| V3 | Modular engine and initial per-document experiment | Implemented; superseded by V3.2 |
| V3.2 | Structured analysis, coverage and reference validation | Published preview |
| V3.3 | BM25, FAISS fusion, scope filtering, QA citation repair and initial synthetic fixtures | Next |
| V3.4 | Answer verification, reranking and controlled benchmarks | Planned |
| V3.5 | Persistent storage and conversation memory | Planned |
| V3.6 | FastAPI, Swagger, ReDoc and OpenAPI | Planned |
| V3.7 | GitHub Actions and automated quality checks | Planned |
| V3.8 | Engineering documentation website | Planned |
| V4 | Independent browser extension | Planned |
| V5 | Lightweight independent Android application | Planned |
| V6 | Desktop workspace | Planned |
| V7 | Optional AI gateway and n8n | Deferred |
| V8 | Optional hardware hub | Deferred |

Current budget: zero additional spending. No paid cloud services or hardware are required for V3. Browser and Android clients should not require the desktop application.

## Release checklist

Update architecture, roadmap, README, changelog, development diary, evaluation and release notes before publication. Record limitations and distinguish mocked tests from live model results. Keep private documents out of Git. Do not promote previews to stable without appropriate regression evidence.
