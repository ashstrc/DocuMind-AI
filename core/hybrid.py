"""Dependency-free lexical retrieval and reciprocal rank fusion."""
import math
import re
from collections import Counter


def tokens(text):
    return re.findall(r'[\w]+', text.casefold())


def bm25(query, texts):
    docs = [Counter(tokens(t)) for t in texts]
    lengths = [sum(d.values()) for d in docs]
    avg = sum(lengths) / max(1, len(docs)) or 1
    scores = [0.0] * len(docs)
    for term in set(tokens(query)) - {'the','a','an','is','are','of','in','to','what','which','and','for','me','tell','these','this'}:
        df = sum(term in d for d in docs)
        idf = math.log(1 + (len(docs)-df+.5)/(df+.5))
        for i,d in enumerate(docs):
            f = d[term]
            scores[i] += idf * f * 2.5 / (f + 1.5*(.25+.75*lengths[i]/avg))
    return scores


def scope(question, chunks):
    names = list(dict.fromkeys(c[0] for c in chunks))
    q = question.casefold()
    explicit = [n for n in names if n.casefold() in q]
    if explicit:
        return explicit
    kinds = [('resume',r'\b(resumes?|cvs?)\b',r'\b(resume|cv)\b'),('cover',r'\bcover[ _-]+letters?\b',r'\bcover[ _-]+letter\b'),('certificate',r'\bcertificates?\b',r'\bcertificate\b')]
    if re.search(r'\b(passports?|identification documents?)\b', q):
        return [n for n in names if re.search(r'passport|\bpass\b', re.sub(r'[_-]', ' ', n.casefold())) or any(c[0]==n and re.search(r'passport|P<IND',c[2],re.I) for c in chunks)]
    requested = [pattern for _,ask,pattern in kinds if re.search(ask,q)]
    if not requested:
        return names
    return [n for n in names if any(re.search(p,re.sub(r'[_-]',' ',n.casefold())) for p in requested)]


def fuse(semantic, lexical, k=60):
    scores = {}
    for ranking in (semantic, lexical):
        for rank,i in enumerate(ranking,1):
            scores[i] = scores.get(i,0) + 1/(k+rank)
    return sorted(scores,key=lambda i:(-scores[i],i))


def retrieve(question, query, chunks, index, encoder, limit=6):
    import numpy as np
    names = scope(question,chunks)
    allowed = [i for i,c in enumerate(chunks) if c[0] in names]
    if not allowed:
        return [], names
    q = np.asarray(encoder.encode([query],normalize_embeddings=True),dtype='float32')
    scores,ids = index.search(q,len(chunks))
    sem = {int(i):float(s) for i,s in zip(ids[0],scores[0]) if i>=0}
    lex = bm25(query,[chunks[i][0]+' '+chunks[i][2] for i in allowed])
    semantic = sorted((i for i in allowed if sem.get(i,-1)>=.25),key=lambda i:-sem[i])
    lexical = [allowed[j] for j in sorted(range(len(allowed)),key=lambda j:-lex[j]) if lex[j]>0]
    return [(chunks[i],sem.get(i,0.0)) for i in fuse(semantic,lexical)[:limit]],names
