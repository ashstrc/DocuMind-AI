import hashlib
from pathlib import Path
import faiss
import numpy as np
import requests
import streamlit as st
from sentence_transformers import SentenceTransformer
from core.llm import models
from core.retrieval import index_documents
from core.engine import answer
from core.storage import Store

st.set_page_config(page_title='DocuMind AI',page_icon='📚',layout='wide')
@st.cache_resource
def encoder():
    return SentenceTransformer('sentence-transformers/all-MiniLM-L6-v2',device='cpu')

store=Store(Path.home()/'.local/share/documind-ai/workspaces.sqlite3')
st.title('📚 DocuMind AI V3.8 preview')
st.caption('Local persistent workspaces · RAG · OCR · Source citations')
with st.sidebar:
    st.header('Workspace')
    st.caption('Extracted text, vectors and chats are stored locally in plaintext. Original PDF bytes are not saved.')
    new=st.text_input('New workspace name')
    if st.button('Create workspace') and new.strip():
        if new.strip() not in store.names(): store.save(new.strip(),{},None)
        st.rerun()
    names=store.names()
    if not names:
        st.info('Create a workspace to begin.'); st.stop()
    name=st.selectbox('Saved workspace',names)
    if st.checkbox('Confirm workspace deletion') and st.button('Delete workspace'):
        store.delete(name); st.rerun()
    payload,blob=store.load(name)
    payload=payload or {}
    ocr=st.toggle('OCR for low-text pages (English)',value=True)
    uploads=st.file_uploader('Replace workspace PDFs',type=['pdf'],accept_multiple_files=True,key='upload_'+name)
    if st.button('Index and replace documents',disabled=not uploads):
        files=[]; used=set()
        for f in uploads:
            n=f.name; i=2
            while n in used: n=f'{f.name} [upload {i}]'; i+=1
            used.add(n); files.append((n,f.getvalue()))
        try:
            with st.spinner('Extracting and indexing...'):
                chunks,index,stats=index_documents(files,ocr,encoder())
                vectors=index.reconstruct_n(0,index.ntotal).astype('<f4').tobytes() if index is not None else None
                payload=dict(chunks=chunks,stats=stats,messages=[],dimension=index.d if index is not None else 0,encoder='all-MiniLM-L6-v2',ocr=ocr)
                store.save(name,payload,vectors)
            st.rerun()
        except Exception as e: st.error(f'Indexing failed: {e}')
    if st.button('Clear conversation'):
        payload['messages']=[]; store.save(name,payload,blob); st.rerun()
    try: available=models()
    except (requests.RequestException,ValueError,KeyError): available=[]
    model=st.selectbox('Local AI model',available) if available else None
    for item in payload.get('stats',[]):
        with st.expander(item['document']):
            st.write(f"Pages: {item['pages']} | Passages: {item['passages']} | OCR pages: {item['OCR_pages']}")
            st.write(item.get('page_diagnostics',[]))
            for warning in item['warnings']: st.warning(warning)
chunks=payload.get('chunks',[]); stats=payload.get('stats',[])
@st.cache_resource(max_entries=3)
def restore_index(data,dimension):
    vectors=np.frombuffer(data,dtype='<f4').reshape(-1,dimension).astype('float32')
    idx=faiss.IndexFlatIP(dimension); idx.add(vectors); return idx
index=restore_index(blob,payload['dimension']) if blob and payload.get('dimension') else None

def render(msg):
    with st.chat_message(msg['role']):
        st.markdown(msg['text'])
        for j,(c,s) in enumerate(msg.get('hits',[]),1):
            with st.expander(f'[{j}] {c[0]} · page {c[1]} · '+('document coverage' if s is None else f'semantic similarity {s:.2f}')): st.write(c[2])
messages=payload.get('messages',[])
for msg in messages: render(msg)
if not stats: st.info('Upload and index PDFs to begin.'); st.stop()
if not model: st.warning('Start Ollama to ask questions. Saved chats remain readable.'); st.stop()
if index is None: st.warning('No readable passages.'); st.stop()
if question:=st.chat_input('Ask, summarize or compare your documents'):
    history=list(messages)
    msg={'role':'user','text':question}; messages.append(msg); render(msg)
    payload['messages']=messages; store.save(name,payload,blob)
    try:
        with st.spinner('Retrieving evidence and generating answer...'):
            result,hits=answer(question,chunks,index,model,history,encoder(),stats)
        msg={'role':'assistant','text':result,'hits':[(list(c),None if s is None else float(s)) for c,s in hits]}
        messages.append(msg); store.save(name,payload,blob); render(msg)
    except Exception as e: st.error(f'Answer generation failed: {e}')
