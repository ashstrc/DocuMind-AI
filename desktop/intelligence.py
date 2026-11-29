import re
from collections import defaultdict

def route(q):
    if re.search(r'\b(compare|comparison|differences|similarities|versus)\b',q,re.I): return 'compare'
    if re.search(r'\b(summarize|summarise|summary|overview)\b',q,re.I): return 'summary'
    if re.search(r'\b(extract|list all)\b',q,re.I): return 'extract'
    return 'qa'

def coverage(chunks, names, limit=2):
    groups=defaultdict(list)
    for c in chunks: groups[c[0]].append(c)
    hits=[]; rows=[]
    for name in names:
        items=groups[name]; count=min(limit,len(items))
        chosen=[items[i] for i in ([0] if count==1 else [round(j*(len(items)-1)/(count-1)) for j in range(count)])] if count else []
        refs=[]
        for c in chosen:
            hits.append((c,0.0)); refs.append(len(hits))
        rows.append(dict(name=name,total=len(items),refs=refs))
    return hits,rows

def fields(hits):
    patterns={'Email':r'\b[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}\b','Date':r'\b(?:\d{4}-\d{2}-\d{2}|\d{1,2}[/-]\d{1,2}[/-]\d{2,4})\b','Amount':r'(?:₹|\$|€|£|\b(?:INR|USD|AED|EUR)\s*)\s*\d[\d,]*(?:\.\d+)?'}
    out=[]; seen=set()
    for i,(c,_) in enumerate(hits,1):
        for label,p in patterns.items():
            for m in re.finditer(p,c[2]):
                key=(label,m.group(),c[0],c[1])
                if key not in seen: out.append(dict(field=label,value=m.group(),ref=i)); seen.add(key)
    return out[:200]
