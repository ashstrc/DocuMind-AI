# Local API

Run one Uvicorn worker on 127.0.0.1:8000. Stop Streamlit before writing through the API. Swagger `/docs`, ReDoc `/redoc`, OpenAPI `/openapi.json`. All endpoints below use `/api/v1`.

| Method | Path | Purpose |
|---|---|---|
| GET | `/health` | Version and status |
| GET | `/models` | Installed Ollama models |
| GET | `/workspaces` | List |
| POST | `/workspaces` | Create with name |
| DELETE | `/workspaces/{name}` | Delete |
| GET | `/workspaces/{name}/documents` | Metadata |
| POST | `/workspaces/{name}/documents` | Replace via multipart PDFs |
| GET | `/workspaces/{name}/chat` | History |
| POST | `/workspaces/{name}/chat` | Question and model JSON |
| DELETE | `/workspaces/{name}/chat` | Clear history |

Uploads: up to 10 PDFs, 20 MiB each, 50 MiB combined. Replacement clears chat. API is unauthenticated; never expose publicly.
