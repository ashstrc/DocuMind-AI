"""Local API; run one worker on loopback, without concurrent Streamlit writes."""
import os
from pathlib import Path
from functools import lru_cache
from threading import RLock
from fastapi import FastAPI, HTTPException, UploadFile, File, Request
from pydantic import BaseModel, Field
from core.storage import Store

app = FastAPI(title='DocuMind AI', version='3.8.0', description='Local document intelligence. Private plaintext data; loopback only.')
lock = RLock()
PREFIX = '/api/v1'

@lru_cache(maxsize=1)
def store():
    return Store(Path(os.environ.get('DOCUMIND_DB', str(Path.home()/'.local/share/documind-ai/workspaces.sqlite3'))))

@lru_cache(maxsize=1)
def encoder():
    from sentence_transformers import SentenceTransformer
    return SentenceTransformer('sentence-transformers/all-MiniLM-L6-v2', device='cpu')

@app.middleware('http')
async def local_only(request: Request, call_next):
    from starlette.responses import JSONResponse
    if request.url.hostname not in ('localhost','127.0.0.1','::1','testserver'):
        return JSONResponse({'detail':'Local host required'}, status_code=403)
    origin = request.headers.get('origin')
    if origin and origin != str(request.base_url).rstrip('/'):
        return JSONResponse({'detail':'Cross-origin access denied'}, status_code=403)
    return await call_next(request)

class Workspace(BaseModel):
    name: str = Field(min_length=1,max_length=100,pattern=r'^[^/\\]+$')

class Question(BaseModel):
    question: str = Field(min_length=1,max_length=4000)
    model: str = 'qwen2.5:3b'

def load(name):
    payload, blob = store().load(name)
    if payload is None: raise HTTPException(404,'Workspace not found')
    return payload, blob

@app.get(PREFIX+'/health',tags=['System'])
def health():
    return {'status':'ok','version':'3.8.0'}

@app.get(PREFIX+'/models',tags=['System'])
def models():
    from core.llm import models as available
    try: return {'models':available()}
    except Exception: raise HTTPException(503,'Ollama unavailable')

@app.get(PREFIX+'/workspaces',tags=['Workspaces'])
def workspaces():
    return {'workspaces':store().names()}

@app.post(PREFIX+'/workspaces',status_code=201,tags=['Workspaces'])
def create(body: Workspace):
    name=body.name.strip()
    if not name: raise HTTPException(422,'Empty name')
    with lock:
        if name in store().names(): raise HTTPException(409,'Workspace exists')
        store().save(name,{},None)
    return {'name':name}

@app.delete(PREFIX+'/workspaces/{name}',tags=['Workspaces'])
def delete(name: str):
    with lock:
        load(name); store().delete(name)
    return {'deleted':name}

@app.get(PREFIX+'/workspaces/{name}/documents',tags=['Documents'])
def documents(name: str):
    payload,_=load(name)
    return {'documents':payload.get('stats',[])}

@app.post(PREFIX+'/workspaces/{name}/documents',tags=['Documents'])
def replace_documents(name: str, files: list[UploadFile]=File(...), ocr: bool=True):
    from core.retrieval import index_documents
    if not 1<=len(files)<=10: raise HTTPException(400,'Upload 1–10 PDFs')
    inputs=[]; used=set(); total=0
    for f in files:
        data=f.file.read(20*1024*1024+1); total+=len(data)
        if len(data)>20*1024*1024 or total>50*1024*1024: raise HTTPException(413,'Upload limit exceeded')
        if not data.startswith(b'%PDF-'): raise HTTPException(400,'Expected PDF')
        base=Path(f.filename or 'document.pdf').name; n=base; i=2
        while n in used: n=f'{base} [upload {i}]'; i+=1
        used.add(n); inputs.append((n,data))
    with lock:
        load(name)
        try:
            chunks,index,stats=index_documents(inputs,ocr,encoder())
            if index is None: raise HTTPException(422,'No readable passages; existing documents retained')
            vectors=index.reconstruct_n(0,index.ntotal).astype('<f4').tobytes()
            store().save(name,dict(chunks=chunks,stats=stats,messages=[],dimension=index.d,encoder='all-MiniLM-L6-v2',ocr=ocr),vectors)
        except HTTPException: raise
        except Exception: raise HTTPException(500,'Indexing failed; existing documents retained')
    return {'documents':stats,'passages':len(chunks)}

@app.get(PREFIX+'/workspaces/{name}/chat',tags=['Chat'])
def history(name: str):
    payload,_=load(name); return {'messages':payload.get('messages',[])}

@app.delete(PREFIX+'/workspaces/{name}/chat',tags=['Chat'])
def clear(name: str):
    with lock:
        payload,blob=load(name); payload['messages']=[]; store().save(name,payload,blob)
    return {'cleared':True}

@app.post(PREFIX+'/workspaces/{name}/chat',tags=['Chat'])
def chat(name: str, body: Question):
    import faiss
    import numpy as np
    from core.engine import answer
    with lock:
        payload,blob=load(name)
        if not blob or not payload.get('dimension'): raise HTTPException(409,'Index documents first')
        try:
            dim=payload['dimension']; vectors=np.frombuffer(blob,dtype='<f4').reshape(-1,dim).astype('float32')
            idx=faiss.IndexFlatIP(dim); idx.add(vectors)
            messages=payload.get('messages',[])
            result,hits=answer(body.question,payload['chunks'],idx,body.model,messages,encoder(),payload['stats'])
            msg={'role':'assistant','text':result,'hits':[(list(c),None if s is None else float(s)) for c,s in hits]}
            payload['messages']=messages+[{'role':'user','text':body.question},msg]; store().save(name,payload,blob)
        except Exception: raise HTTPException(503,'Answer generation failed')
    return msg

@app.get('/', include_in_schema=False)
def homepage():
    from fastapi.responses import RedirectResponse
    return RedirectResponse('/docs')
