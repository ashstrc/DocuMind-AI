# DocuMind AI

Local-first PDF intelligence using retrieval-augmented generation (RAG), OCR and Ollama. The current V2 prototype runs in Streamlit; V3 is under development.

## Quick start
Use Python 3.11 or 3.12, install Ollama and Tesseract with English language data, then run:

```sh
python -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
ollama pull qwen2.5:3b
streamlit run app.py
```
Start `ollama serve` separately if the service is not running. Initial model downloads require internet. Document inference uses the local Ollama endpoint.

## Engineering journey
- [V1: RAG foundation](docs/development/v1.md)
- [V2: OCR and document coverage](docs/development/v2.md)
- [V3: modular intelligence](docs/development/v3.md)
- [Architecture](docs/architecture.md)
- [Roadmap](docs/roadmap.md)
- [Architecture decisions](docs/decisions/001-local-first.md)
- [Changelog](CHANGELOG.md)

## Limitations
Generated citations require human verification. Similarity scores are not calibrated confidence. V2 may omit documents in comparisons. No benchmark accuracy is claimed. Do not upload sensitive documents to a public repository. Swagger and mobile/browser clients are planned, not available yet.
