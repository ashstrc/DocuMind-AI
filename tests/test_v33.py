import unittest
from core.hybrid import bm25, scope, fuse

class HybridTests(unittest.TestCase):
    def test_keyword(self):
        self.assertGreater(bm25('Python',['Python SQL','gardening'])[0],0)
        self.assertEqual(bm25('Python',['gardening'])[0],0)
    def test_scope(self):
        chunks=[('sample_resume.pdf',1,'Python'),('cover_letter.pdf',1,'Java')]
        self.assertEqual(scope('skills in resumes',chunks),['sample_resume.pdf'])
        self.assertEqual(scope('certificate details',chunks),[])
    def test_fusion(self):
        self.assertEqual(fuse([1,2],[2,3])[0],2)
    def test_empty(self):
        self.assertEqual(bm25('test',[]),[])
        self.assertEqual(fuse([],[]),[])
