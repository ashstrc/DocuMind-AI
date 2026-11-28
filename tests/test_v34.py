import unittest
from core.validation import meaningful
from core.hybrid import scope

class V34Tests(unittest.TestCase):
    def test_citation_only(self):
        self.assertFalse(meaningful('[1] [2].'))
    def test_answer(self):
        self.assertTrue(meaningful('Anthropic [1]'))
    def test_passport_scope(self):
        self.assertEqual(scope('What identification document?', [('a.pdf',1,'Passport'),('resume.pdf',1,'Python')]), ['a.pdf'])
