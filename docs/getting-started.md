# Getting started

## Browser (V4.8 preview)

Follow the [browser installation guide](browser.md). No Python backend is required. Initial model downloads require internet and compatible WebGPU hardware.

## Python (V3.8)

Install Python 3.12, uv, Ollama and Tesseract with English language data. Start Ollama separately.

```sh
uv venv --python 3.12
uv pip install --python .venv/bin/python -r requirements.txt -r requirements-api.txt
ollama pull qwen2.5:3b
.venv/bin/streamlit run app.py
```

For the API, stop Streamlit first and follow the [API reference](api.md).


## Android V5.8 testing beta

See the [Android beta guide](android.md) and [engineering history](development/android-v5.md) for setup, observed results and outstanding limitations.
