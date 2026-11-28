import re

def route(question):
    if re.search(r'\b(compare|comparison|differences?|similarities|versus|vs|contrast)\b', question,re.I): return 'compare'
    if re.search(r'\b(summari[sz]e|summary|overview)\b|\b(each|every|all)\s+(uploaded\s+)?(documents?|files?)\b',question,re.I): return 'summary'
    if re.search(r'\b(extract|list|identify)\b',question,re.I): return 'extract'
    return 'qa'
