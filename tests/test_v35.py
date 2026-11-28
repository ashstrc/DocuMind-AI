import tempfile
import unittest
from pathlib import Path
from core.storage import Store
class PersistenceTests(unittest.TestCase):
    def test_restart(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d)/'db'; Store(p).save('one',{'messages':[{'text':'hello'}]},b'123')
            self.assertEqual(Store(p).load('one'),({'messages':[{'text':'hello'}]},b'123'))
    def test_isolation_and_delete(self):
        with tempfile.TemporaryDirectory() as d:
            s=Store(Path(d)/'db'); s.save('one',{},None); s.save('two',{'x':2},None); s.delete('one')
            self.assertEqual(s.names(),['two']); self.assertEqual(s.load('one'),(None,None))
    def test_replace(self):
        with tempfile.TemporaryDirectory() as d:
            s=Store(Path(d)/'db'); s.save('one',{'x':1},b'a'); s.save('one',{'x':2},b'b'); self.assertEqual(s.load('one'),({'x':2},b'b'))
