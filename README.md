# DocuMind AI
Local PDF question answering using retrieval-augmented generation (RAG).

## Setup
Python 3.11 or 3.12 recommended. Install Ollama separately.

```sh
python -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
ollama pull qwen2.5:1.5b
streamlit run app.py
```
Run `ollama serve` in another terminal if the server is not already running.
The first embedding model download requires internet access. Subsequent inference is local.

## Architecture
PDF extraction → overlapping word chunks → normalized MiniLM embeddings → FAISS cosine-similarity retrieval → Ollama generation → numbered evidence with document/page metadata.

## Evaluation checklist
- Ask a question with a known answer and verify the cited passage.
- Upload two PDFs and verify source filenames and pages.
- Ask an unrelated question and check abstention.
- Replace uploaded documents and verify old context is cleared.

## Limitations
Text-based PDFs only; no OCR. Chat history is displayed but follow-up questions are retrieved independently. Similarity scores are not calibrated confidence. The retrieval threshold is heuristic and generated citations require verification. No benchmark accuracy is claimed.
