# Roadmap

| Phase | Status |
|---|---|
| V1 | Released |
| V2 | Published stable |
| V3.0–3.2 | Modular and structured intelligence; V3.2 published preview |
| V3.3 | Hybrid retrieval implemented |
| V3.4 | Document awareness implemented |
| V3.5 | Persistence tested |
| V3.6 | API integration tested |
| V3.7 | Local regression and synthetic benchmarks passed |
| V3.8 | Engine implementation complete; merged into main |
| V4 | V4.8 prerelease published; standalone browser extension |
| V5 | V5.8 Android testing beta published |
| V6 | Desktop planned; Linux first, Windows second, macOS deferred |
| V7 | Gateway and n8n deferred |
| V8 | Hardware deferred |

Budget: zero additional spending.


## Android V5.8 testing beta

See the [Android beta guide](android.md) and [engineering history](development/android-v5.md) for setup, observed results and outstanding limitations.

## V6 proposed milestones

| Milestone | Scope |
|---|---|
| 6.0 | Desktop foundation and native window |
| 6.1 | Document library, drag-and-drop and PDF viewer |
| 6.2 | Integrate V3 retrieval engine |
| 6.3 | Local inference and model management |
| 6.4 | OCR, comparison and extraction |
| 6.5 | Hardware detection and optimization |
| 6.6 | Persistent workspaces and encryption |
| 6.7 | Regression, security and platform testing |
| 6.8 | UI, packaging and release |

All V6 milestones are planned. Tauri and bundled Python are candidate choices, not validated architecture. Keep clients independent, prioritize CPU fallback and zero additional spending. Linux packaging precedes Windows; macOS requires testing hardware. Android beta feedback and unresolved model recovery remain separate maintenance work.
