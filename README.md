# DocuMind AI

Local-first PDF intelligence with hybrid retrieval, OCR, persistent workspaces and local Ollama inference. V3.8 is a release candidate; V2 remains the published stable release until promotion.

## Quick start

Install Python 3.12, uv, Ollama and Tesseract with English language data. Start Ollama separately if needed.

```sh
uv venv --python 3.12
uv pip install -r requirements.txt -r requirements-api.txt
ollama pull qwen2.5:3b
.venv/bin/streamlit run app.py
```

For the API, stop Streamlit and run:

```sh
.venv/bin/python -m uvicorn api:app --host 127.0.0.1 --port 8000
```

Swagger: http://127.0.0.1:8000/docs · ReDoc: http://127.0.0.1:8000/redoc

## Engineering evidence

V3.7 local run: 23/23 regression tests; 3/3 synthetic expected phrases; 2/2 relevant-document retrieval checks (metadata excluded). AI query latency 3.98 and 2.43 seconds. These are small smoke benchmarks, not general accuracy claims.

```sh
.venv/bin/python -m unittest discover -s tests -v
.venv/bin/python -m benchmarks.run
```

## Documentation

- [Architecture](docs/architecture.md)
- [Roadmap](docs/roadmap.md)
- [API reference](docs/api.md)
- [Development history](docs/index.md)
- [Changelog](CHANGELOG.md)

## Limitations and privacy

Initial model downloads and default Swagger assets need internet. Workspaces contain private plaintext data. Do not expose the unauthenticated API publicly or run concurrent Streamlit/API writers. OCR can miss text; citations require human verification. Long documents may receive partial coverage. Never commit private documents or databases. Browser and Android clients are planned.
