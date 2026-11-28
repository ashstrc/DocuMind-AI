import re

def meaningful(text):
    return bool(re.search(r'\w', re.sub(r'\[\d+\]', '', text)))
