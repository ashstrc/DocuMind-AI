import os
import tempfile
import unittest
from unittest.mock import patch
from fastapi.testclient import TestClient
import api

class ReliabilityTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.env = patch.dict(os.environ, {'DOCUMIND_DB':self.tmp.name+'/test.sqlite3'})
        self.env.start(); api.store.cache_clear()
        self.client = TestClient(api.app)
        self.addCleanup(self.tmp.cleanup)
        self.addCleanup(self.env.stop)
        self.addCleanup(api.store.cache_clear)
        self.addCleanup(self.client.close)
        self.root = '/api/v1/workspaces'
    def test_untrusted_host(self):
        self.assertEqual(self.client.get('/api/v1/health', headers={'Host':'example.com'}).status_code,403)
    def test_invalid_workspace(self):
        for name in (' ', 'a/b', 'a'*101):
            self.assertEqual(self.client.post(self.root,json={'name':name}).status_code,422)
    def test_empty_workspace_chat(self):
        self.client.post(self.root,json={'name':'empty'}).raise_for_status()
        self.assertEqual(self.client.post(self.root+'/empty/chat',json={'question':'hello'}).status_code,409)
    def test_workspace_isolation(self):
        for name in ('a','b'):
            self.client.post(self.root,json={'name':name}).raise_for_status()
        api.store().save('a',{'messages':[{'role':'user','text':'synthetic secret'}]},None)
        self.assertEqual(self.client.get(self.root+'/b/chat').json(),{'messages':[]})
        self.client.delete(self.root+'/a').raise_for_status()
        self.assertEqual(self.client.get(self.root+'/a/chat').status_code,404)
