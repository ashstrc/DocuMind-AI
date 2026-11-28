# Architecture

## Historical V2 (stable release)
```mermaid
flowchart TD
 A[PDF uploads] --> B[PyMuPDF extraction]
 B --> C{Low text and OCR enabled?}
 C -->|Yes| D[Tesseract OCR]
 C -->|No| E[Word chunks]
 D --> E
 E --> F[MiniLM embeddings]
 F --> G[FAISS index]
 H[Question and recent history] --> I[Retrieval and broad-query heuristic]
 G --> I
 I --> J[Ollama generation]
 J --> K[Streamlit answer and source passages]
```

## Initial V3 design (historical)
```mermaid
flowchart TD
 A[Streamlit / future API] --> B[Intent router]
 B --> C[Document analysis and retrieval]
 C --> D[Ollama]
 D --> E[Coverage and citation checks]
 E --> A
```

FastAPI will expose typed request/response schemas, with Swagger UI at `/docs`, ReDoc at `/redoc` and OpenAPI JSON at `/openapi.json`. These routes are not implemented in V3.2. Future browser and Android clients must not require the desktop app; local lightweight processing and optional inference providers are planned.

## Implemented V3.2 (development preview)

```mermaid
flowchart TD
 A[Streamlit app] --> B[PDF extraction and optional OCR]
 B --> C[180-word passages, stride 140]
 C --> D[MiniLM embeddings and FAISS]
 Q[Question] --> R[Rule-based intent router]
 R -->|Compare or summary| S[Per-document bounded passage coverage]
 R -->|QA or extract| T[Semantic top six, threshold 0.25]
 C --> S
 D --> T
 S --> U[Ollama structured JSON]
 U --> V[Field and reference validation, one retry]
 V --> W[Python table or sections]
 T --> X[Ollama free-text answer]
 X --> Y[Reference membership warning]
 W --> Z[Streamlit answer and sources]
 Y --> Z
```

| Module | Responsibility |
|---|---|
| app.py | Uploads, session state, model selection and rendering |
| core/documents.py | PyMuPDF, English Tesseract fallback and chunking |
| core/retrieval.py | Normalized MiniLM embeddings and FAISS inner product |
| core/query_router.py | Regex-based intent classification |
| core/engine.py | Coverage, structured validation, QA and citations |
| core/llm.py | Local Ollama HTTP API and output-length detection |

Comparison uses up to 2400 words per document, with type, purpose and focus fields. QA uses semantic retrieval only; hybrid search is not implemented. Reference membership does not establish factual support. Filename collisions, long-document coverage, prompt injection resistance and QA scope remain limitations. Session state is not persistent storage.

## Proposed V3.3

BM25 and semantic retrieval with reciprocal rank fusion, document scope filtering before ranking, improved follow-up handling and citation repair. These are targets, not implemented features. See [roadmap](roadmap.md) and [evaluation](experiments/v3.2-evaluation.md).

## V3.8 current architecture

Streamlit and FastAPI share the core engine and SQLite workspace format. Use one writer at a time. BM25 and FAISS ranks are fused for scoped QA; structured Ollama responses are validated for reference membership. Comparison uses bounded per-document coverage. SQLite stores plaintext extracted text, vectors and chat. API is loopback-only and unauthenticated.

## V4.8 standalone browser architecture

The preceding Python architecture describes V3.8. The browser client is independent: PDF.js extracts pages, Tesseract.js provides English OCR, BM25 ranks local passages, IndexedDB persists workspaces and conversations, and WebLLM uses WebGPU for local model inference. No Python API is required. Model downloads require network access.

See [browser installation and limitations](browser.md).


## Browser processing flow

```mermaid
flowchart LR
 A[PDF upload] --> B[PDF.js extraction]
 B --> C[Optional English OCR]
 C --> D[Passages and IndexedDB]
 D --> E[BM25 retrieval]
 E --> F[WebLLM / WebGPU]
 F --> G[Answer and sources]
```
