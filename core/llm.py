import requests
API = 'http://127.0.0.1:11434/api'

def models():
    r = requests.get(API+'/tags', timeout=10); r.raise_for_status()
    return [m['name'] for m in r.json()['models']]

def generate(model, system, prompt, *, schema=None, limit=1200):
    payload = {'model':model,'stream':False,'options':{'temperature':0.1,'num_ctx':8192,'num_predict':limit},'messages':[{'role':'system','content':system},{'role':'user','content':prompt}]}
    if schema is not None: payload['format'] = schema
    r = requests.post(API+'/chat', json=payload, timeout=300); r.raise_for_status()
    data = r.json()
    if data.get('done_reason') == 'length':
        raise ValueError('Model output reached its token limit.')
    return data['message']['content']
