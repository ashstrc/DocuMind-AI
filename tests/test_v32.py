import unittest
from unittest.mock import patch
import json
from core.engine import coverage,validate
from core.query_router import route
class TestCoverage(unittest.TestCase):
    def test_three_documents(self):
        chunks=[('a',1,'one'),('a',1,'two'),('b',1,'three'),('c',1,'four')]
        stats=[{'document':n} for n in 'abc']
        def fake(*args,**kwargs):
            import re
            ref=int(re.search(r'\[(\d+)\] Page',args[2])[1])
            return json.dumps({k:{'text':'example','refs':[ref]} for k in ('type','purpose','focus')})
        with patch('core.engine.generate',side_effect=fake) as g:
            text,hits=coverage('compare',chunks,stats,'mock','compare')
        self.assertEqual(g.call_count,3); self.assertEqual(len(hits),4)
        for i,n in enumerate('abc',1): self.assertEqual(text.count(f'| D{i}: {n} |'),1)
    def test_invalid_ref(self):
        with self.assertRaises(ValueError): validate(json.dumps({k:{'text':'x','refs':[99]} for k in ('type','purpose','focus')}),{1})
    def test_route(self): self.assertEqual(route('tell the difference between these three files'),'compare')
    def test_failed_analysis(self):
        with patch('core.engine.generate',return_value='bad') as g:
            text,_=coverage('compare',[('a',1,'x')],[{'document':'a'}],'mock','compare')
        self.assertEqual(g.call_count,2); self.assertIn('failed validation',text)
