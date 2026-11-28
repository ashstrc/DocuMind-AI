import os
import tempfile
import unittest
from unittest.mock import patch
from fastapi.testclient import TestClient
import api

class APITests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory(); self.env=patch.dict(os.environ,{'DOCUMIND_DB':self.tmp.name+'/test.sqlite3'}); self.env.start(); api.store.cache_clear(); self.client=TestClient(api.app)
    def tearDown(self):
        api.store.cache_clear(); self.env.stop(); self.tmp.cleanup()
    def test_health(self):
        self.assertEqual(self.client.get('/api/v1/health').json()['version'],'3.8.0')
    def test_workspace(self):
        p='/api/v1/workspaces'; self.assertEqual(self.client.post(p,json={'name':'demo'}).status_code,201); self.assertEqual(self.client.post(p,json={'name':'demo'}).status_code,409); self.assertEqual(self.client.get(p).json(),{'workspaces':['demo']}); self.assertEqual(self.client.get(p+'/demo/documents').json(),{'documents':[]}); self.assertEqual(self.client.delete(p+'/demo').status_code,200); self.assertEqual(self.client.get(p+'/demo/chat').status_code,404)
    def test_chat_clear(self):
        p='/api/v1/workspaces'; self.client.post(p,json={'name':'demo'}); self.assertEqual(self.client.delete(p+'/demo/chat').status_code,200); self.assertEqual(self.client.get(p+'/demo/chat').json(),{'messages':[]})
    def test_openapi(self):
        self.assertEqual(self.client.get('/openapi.json').status_code,200)
    def test_cross_origin(self):
        self.assertEqual(self.client.get('/api/v1/health',headers={'Origin':'https://example.com'}).status_code,403)
