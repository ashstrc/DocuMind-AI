import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
test('release version matches manifest',()=>{const read=p=>JSON.parse(readFileSync(new URL(p,import.meta.url)));assert.equal(read('../package.json').version,'4.8.0');assert.equal(read('../public/manifest.json').version,'4.8.0');});
