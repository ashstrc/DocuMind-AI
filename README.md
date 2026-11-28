# DocuMind AI

Local-first PDF intelligence using retrieval-augmented generation (RAG), OCR and Ollama. V2 is the stable release; this branch contains the V3.2 structured document intelligence preview running in Streamlit.

## Releases

- [Stable V2](https://github.com/ashstrc/DocuMind-AI/releases/tag/v2.0.0)
- [V3.2 development preview](https://github.com/ashstrc/DocuMind-AI/releases/tag/v3.2.0-alpha.1)

V3.2 adds modular processing, independent structured document analysis, Python-rendered comparisons, bounded passage coverage and reference validation. Four mocked tests passed locally; five live smoke tests yielded three structural passes and two partial passes.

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
- [V3.2: structured intelligence](docs/development/v3.2.md)
- [V3.2 evaluation](docs/experiments/v3.2-evaluation.md)
- [Architecture](docs/architecture.md)
- [Roadmap](docs/roadmap.md)
- [Architecture decisions](docs/decisions/001-local-first.md)
- [Changelog](CHANGELOG.md)

## Limitations
Generated citations require human verification. Similarity scores are not calibrated confidence. V3.2 QA citations and document filtering remain unreliable; long documents may receive partial coverage. No benchmark accuracy is claimed. Do not upload sensitive documents to a public repository. Swagger and mobile/browser clients are planned, not available yet.

## Regression tests

```sh
python -m unittest discover -s tests -v
```
