"""Opt-in live benchmark; uses a temporary database, never personal workspaces."""
import argparse
import json
import os
import tempfile
import time
from pathlib import Path

CASES = [
    ('What programming language is listed in the resume?', 'Python', 'synthetic_resume.pdf'),
    ('Which organization issued the certificate?', 'Example Learning Institute', 'synthetic_certificate.pdf'),
    ('How many pages does the certificate contain?', '1 pages', None),
]

def pdf(text):
    import fitz
    with fitz.open() as doc:
        doc.new_page().insert_text((72, 72), text, fontsize=11)
        return doc.tobytes()

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--model', default='qwen2.5:3b')
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as tmp:
        os.environ['DOCUMIND_DB'] = str(Path(tmp)/'benchmark.sqlite3')
        import api
        from fastapi.testclient import TestClient
        api.store.cache_clear()
        with TestClient(api.app) as client:
            root = '/api/v1/workspaces'
            client.post(root, json={'name':'synthetic'}).raise_for_status()
            path = root+'/synthetic'
            files = [('files', ('synthetic_resume.pdf', pdf('RESUME\nFictional candidate\nProgramming language: Python.'), 'application/pdf')), ('files', ('synthetic_certificate.pdf', pdf('CERTIFICATE\nIssued by Example Learning Institute.\nCourse: Data Fundamentals.'), 'application/pdf'))]
            client.post(path+'/documents?ocr=false', files=files).raise_for_status()
            results = []
            for question, expected, filename in CASES:
                start = time.perf_counter()
                response = client.post(path+'/chat', json={'question':question,'model':args.model})
                elapsed = time.perf_counter()-start
                data = response.json()
                hits = data.get('hits', [])
                results.append(dict(question=question, http_status=response.status_code, expected_phrase_present=expected.casefold() in data.get('text','').casefold(), relevant_document_retrieved=None if filename is None else any(h[0][0]==filename for h in hits), seconds=round(elapsed,2), answer=data.get('text','')))
            print(json.dumps(results, indent=2))
        api.store.cache_clear()
    return 0 if all(r['http_status']==200 and r['expected_phrase_present'] and r['relevant_document_retrieved'] is not False for r in results) else 1

if __name__ == '__main__':
    raise SystemExit(main())
