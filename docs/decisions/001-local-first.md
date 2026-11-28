# ADR 001 — Local-first and lightweight clients

Status: accepted design direction; future clients not implemented.

Use local Ollama inference for the current Python prototype. Keep basic OCR and document operations independent of generative models in future clients. Avoid mandatory multi-gigabyte model downloads on Android. Optional cloud providers must respect user consent, costs and quotas. Browser and mobile clients should not depend on a running desktop application. Defer n8n and hardware until resources permit. Trade-offs include hardware-dependent performance, platform-specific implementations and optional provider configuration.
