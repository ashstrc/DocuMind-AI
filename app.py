import hashlib
import requests
import streamlit as st
from sentence_transformers import SentenceTransformer
from core.llm import models
from core.retrieval import index_documents
from core.engine import answer

st.set_page_config(page_title='DocuMind AI', page_icon='📚', layout='wide')

@st.cache_resource
def encoder():
    return SentenceTransformer('sentence-transformers/all-MiniLM-L6-v2', device='cpu')

st.title('📚 DocuMind AI V3.2')
st.caption('Local document intelligence · RAG · OCR · Source citations')
st.session_state.setdefault('messages', [])
with st.sidebar:
    st.header('Workspace')
    try:
        available = models()
    except (requests.RequestException, ValueError, KeyError):
        available = []
    if not available:
        st.error('No Ollama models found. Check the Ollama service and installed models.')
        st.stop()
    model = st.selectbox('Local AI model', available, index=available.index('qwen2.5:3b') if 'qwen2.5:3b' in available else 0)
    ocr = st.toggle('OCR for low-text pages (English)', value=True)
    uploads = st.file_uploader('Upload PDFs', type=['pdf'], accept_multiple_files=True)
    if st.button('Clear conversation', use_container_width=True):
        st.session_state.messages = []
files = [(f.name,f.getvalue()) for f in uploads]
seen = {}
unique_files = []
for name, data in files:
    seen[name] = seen.get(name, 0) + 1
    unique_files.append((f'{name} [upload {seen[name]}]' if seen[name]>1 else name, data))
files = unique_files
fingerprint = (ocr, tuple((n,hashlib.sha256(b).hexdigest()) for n,b in files))
if fingerprint != st.session_state.get('fingerprint'):
    st.session_state.pop('index',None)
    st.session_state.messages=[]
    st.session_state.fingerprint=fingerprint
if not files:
    st.info('Upload PDFs to begin. Try asking for a summary or comparison.')
    st.stop()
if 'index' not in st.session_state:
    try:
        with st.spinner('Extracting text, running OCR and indexing documents...'):
            st.session_state.chunks, st.session_state.index, st.session_state.stats = index_documents(files, ocr, encoder())
    except Exception as e:
        st.error(f'Document processing failed: {e}'); st.stop()
chunks, index, stats = st.session_state.chunks, st.session_state.index, st.session_state.stats
with st.sidebar:
    st.success(f'{len(files)} files · {len(chunks)} passages')
    for item in stats:
        with st.expander(item['document']):
            st.write(f"Pages: {item['pages']} | Passages: {item['passages']} | OCR pages: {item['OCR_pages']}")
            if not item['passages']: st.warning('No readable text extracted.')
            for warning in item['warnings']: st.warning(warning)
if index is None:
    st.warning('No readable passages. Check OCR and the PDF files.'); st.stop()

def render(msg):
    with st.chat_message(msg['role']):
        st.markdown(msg['text'])
        for j,(c,s) in enumerate(msg.get('hits',[]),1):
            with st.expander(f'[{j}] {c[0]} · page {c[1]} · ' + ('document coverage' if s is None else f'similarity {s:.2f}')):
                st.write(c[2])
for msg in st.session_state.messages: render(msg)
if question := st.chat_input('Ask, summarize or compare your documents'):
    history = list(st.session_state.messages)
    msg={'role':'user','text':question}; st.session_state.messages.append(msg); render(msg)
    try:
        with st.spinner('Retrieving evidence and generating answer...'):
            result,hits=answer(question,chunks,index,model,history,encoder(),stats)
        msg={'role':'assistant','text':result,'hits':hits}; st.session_state.messages.append(msg); render(msg)
    except Exception as e:
        st.error(f'Answer generation failed: {e}')
