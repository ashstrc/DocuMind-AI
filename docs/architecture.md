# Architecture

## Current V2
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

## Planned V3
```mermaid
flowchart TD
 A[Streamlit / future API] --> B[Intent router]
 B --> C[Document analysis and retrieval]
 C --> D[Ollama]
 D --> E[Coverage and citation checks]
 E --> A
```

FastAPI will expose typed request/response schemas, with Swagger UI at `/docs`, ReDoc at `/redoc` and OpenAPI JSON at `/openapi.json`. These routes are not implemented in V2. Future browser and Android clients must not require the desktop app; local lightweight processing and optional inference providers are planned.
