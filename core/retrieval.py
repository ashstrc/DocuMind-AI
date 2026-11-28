import faiss
import numpy as np
from .documents import extract_documents

def index_documents(files, ocr, encoder):
    chunks, stats = extract_documents(files, ocr)
    if not chunks:
        return chunks, None, stats
    vectors = np.asarray(encoder.encode([c[0]+' '+c[2] for c in chunks], normalize_embeddings=True), dtype='float32')
    index = faiss.IndexFlatIP(vectors.shape[1]); index.add(vectors)
    return chunks, index, stats
