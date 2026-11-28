import {mkdirSync,copyFileSync,readdirSync} from 'node:fs';
import {join} from 'node:path';
const out='public/ocr';mkdirSync(out,{recursive:true});
copyFileSync('node_modules/tesseract.js/dist/worker.min.js',join(out,'worker.min.js'));
const core='node_modules/tesseract.js-core';for(const f of readdirSync(core))if(/^tesseract-core.*\.(js|wasm)$/.test(f))copyFileSync(join(core,f),join(out,f));
copyFileSync('node_modules/@tesseract.js-data/eng/4.0.0_best_int/eng.traineddata.gz',join(out,'eng.traineddata.gz'));
