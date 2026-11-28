import subprocess
import fitz

def extract_documents(files, ocr):
    chunks, stats = [], []
    for name, data in files:
        count = scanned = 0
        warnings = []
        with fitz.open(stream=data, filetype='pdf') as doc:
            pages = len(doc)
            for page in doc:
                text = page.get_text(sort=True).strip()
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
                for start in range(0, len(words), 140):
                    chunks.append((name, page.number+1, ' '.join(words[start:start+180])))
                    count += 1
        stats.append(dict(document=name, pages=pages, passages=count, OCR_pages=scanned, warnings=warnings))
    return chunks, stats
