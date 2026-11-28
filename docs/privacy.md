# Security and privacy

The Python engine stores extracted text, embeddings and conversations locally in SQLite. The browser uses local IndexedDB storage. Local storage is not a guarantee of encryption or protection from other software on the device.

Initial model downloads require network access. Do not expose the unauthenticated Python API publicly or run concurrent Streamlit/API writers. Never commit private documents, credentials or databases.

OCR can miss text, retrieval may provide partial coverage, and generated answers can be inaccurate even with citations. Verify important claims against the original document. Browser performance depends on hardware and model choice. The V4.8 build occupies about 40 MB before compression and excludes downloaded model weights.

The project is experimental and has not undergone a comprehensive security audit.


## Android V5.8 testing beta

See the [Android beta guide](android.md) and [engineering history](development/android-v5.md) for setup, observed results and outstanding limitations.
