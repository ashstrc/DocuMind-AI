"""Local workspace persistence; database contains private plaintext data."""
import json
import os
import sqlite3
from pathlib import Path
from contextlib import closing

class Store:
    def __init__(self, path):
        self.path = Path(path)
        self.path.parent.mkdir(parents=True, exist_ok=True, mode=0o700)
        fd = os.open(self.path, os.O_CREAT | os.O_RDWR, 0o600)
        os.close(fd)
        with closing(self.connect()) as db, db:
            db.execute('CREATE TABLE IF NOT EXISTS workspaces (name TEXT PRIMARY KEY, payload TEXT NOT NULL, vectors BLOB)')
    def connect(self):
        db = sqlite3.connect(self.path, timeout=10)
        db.execute('PRAGMA secure_delete=ON')
        return db
    def names(self):
        with closing(self.connect()) as db:
            return [r[0] for r in db.execute('SELECT name FROM workspaces ORDER BY name')]
    def load(self, name):
        with closing(self.connect()) as db:
            row = db.execute('SELECT payload,vectors FROM workspaces WHERE name=?',(name,)).fetchone()
        return (json.loads(row[0]),row[1]) if row else (None,None)
    def save(self,name,payload,vectors):
        with closing(self.connect()) as db, db:
            db.execute('INSERT INTO workspaces VALUES (?,?,?) ON CONFLICT(name) DO UPDATE SET payload=excluded.payload,vectors=excluded.vectors',(name,json.dumps(payload),vectors))
    def delete(self,name):
        with closing(self.connect()) as db, db:
            db.execute('DELETE FROM workspaces WHERE name=?',(name,))
