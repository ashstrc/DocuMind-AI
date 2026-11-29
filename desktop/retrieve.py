"""Offline development bridge: one bounded request over stdin, no server or disk index."""
import sys, json, os, base64, time
from pathlib import Path
os.environ['HF_HUB_OFFLINE']='1'
os.environ['TRANSFORMERS_OFFLINE']='1'
sys.path.insert(0,str(Path(__file__).resolve().parent.parent))
def run(r):
    from intelligence import route, coverage, fields
    from core.retrieval import index_documents
    from core.hybrid import retrieve
    from sentence_transformers import SentenceTransformer
    q=r['question'].strip()
    if not q or len(q)>4000: raise ValueError('Invalid question')
    files=r['files']
    if not 1<=len(files)<=10: raise ValueError('Select 1–10 PDFs')
    inputs=[]; total=0
    for f in files:
        b=base64.b64decode(f['data'],validate=True); total+=len(b)
        if not b.startswith(b'%PDF-') or len(b)>20*1024**2 or total>50*1024**2: raise ValueError('PDF size or format limit exceeded')
        inputs.append((f['name'],b))
    start=time.monotonic()
    encoder=SentenceTransformer('sentence-transformers/all-MiniLM-L6-v2',device='cpu',local_files_only=True)
    chunks,index,stats=index_documents(inputs,bool(r.get('ocr')),encoder)
    indexed=time.monotonic()
    hits,_=retrieve(q,q,chunks,index,encoder) if index is not None else ([],[])
    intent=route(q)
    rows=[]
    if intent in ("compare","summary","extract"):
        hits,rows=coverage(chunks,[name for name,_ in inputs],limit=12)
    return dict(intent=intent,coverage=rows,fields=fields(hits) if intent=="extract" else [],stats=stats,passages=len(chunks),hits=[dict(name=c[0],page=c[1],text=c[2],similarity=s) for c,s in hits],index_ms=round((indexed-start)*1000),search_ms=round((time.monotonic()-indexed)*1000))
if __name__=='__main__':
    try:
        raw=sys.stdin.buffer.read(72*1024**2+1)
        if len(raw)>72*1024**2: raise ValueError('Request too large')
        print(json.dumps(run(json.loads(raw))))
    except Exception as e:
        print(json.dumps({'error':str(e)}))
