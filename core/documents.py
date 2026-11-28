import subprocess
import pymupdf

def extract_documents(files, ocr):
    chunks, stats = [], []
    for name, data in files:
        count = scanned = 0
        warnings = []
        diagnostics = []
        with pymupdf.open(stream=data, filetype='pdf') as doc:
            pages = len(doc)
            for page in doc:
                text = page.get_text(sort=True).strip()
                native_words = len(text.split())
                if ocr and len(text.split()) < 35:
                    try:
                        pix = page.get_pixmap(dpi=200, alpha=False)
                        result = subprocess.run(['tesseract', 'stdin', 'stdout', '-l', 'eng'], input=pix.tobytes('png'), capture_output=True, timeout=90, check=True)
                        extracted = result.stdout.decode('utf-8', errors='replace').strip()
                        if len(extracted.split()) > len(text.split()):
                            text = extracted
                            scanned += 1
                    except (OSError, subprocess.SubprocessError) as e:
                        warnings.append(f'Page {page.number+1}: OCR failed ({e})')
                words = text.split()
                diagnostics.append(dict(page=page.number+1, native_words=native_words, extracted_words=len(words)))
                if not words: warnings.append(f"Page {page.number+1}: no readable text")
                for start in range(0, len(words), 140):
                    chunks.append((name, page.number+1, ' '.join(words[start:start+180])))
                    count += 1
        stats.append(dict(document=name, pages=pages, passages=count, OCR_pages=scanned, warnings=warnings, page_diagnostics=diagnostics))
    return chunks, stats
