import {getDocument,GlobalWorkerOptions} from 'pdfjs-dist';
import workerUrl from 'pdfjs-dist/build/pdf.worker.min.mjs?url';
GlobalWorkerOptions.workerSrc=workerUrl;
export type Page={number:number;text:string;words:number;ocr?:boolean};
export async function extract(file:File):Promise<Page[]>{
 if(file.size>20*1024*1024) throw new Error('PDF exceeds 20 MB limit');
 const task=getDocument({data:new Uint8Array(await file.arrayBuffer()),isEvalSupported:false});
 try {const pdf=await task.promise;if(pdf.numPages>200)throw new Error('PDF exceeds 200 page limit');const pages:Page[]=[];
 for(let n=1;n<=pdf.numPages;n++){const page=await pdf.getPage(n);const content=await page.getTextContent();const text=content.items.map(i=>'str' in i?i.str+(i.hasEOL?'\n':' '):'').join('').trim();pages.push({number:n,text,words:text?text.split(/\s+/).length:0});page.cleanup();}return pages;
 }finally{await task.destroy();}
}

export async function recognizeSparse(file:File,pages:Page[],progress:(s:string)=>void):Promise<Page[]>{
 const {createWorker}=await import('tesseract.js');
 const task=getDocument({data:new Uint8Array(await file.arrayBuffer()),isEvalSupported:false});
 let worker:Awaited<ReturnType<typeof createWorker>>|undefined;
 try {const pdf=await task.promise; const out=[...pages];
 for(const p of pages){if(p.words>=35||p.ocr)continue;progress(`OCR page ${p.number} of ${pages.length}`);
 worker??=await createWorker('eng',1,{workerPath:new URL('ocr/worker.min.js',location.href).href,corePath:new URL('ocr/',location.href).href,langPath:new URL('ocr/',location.href).href,workerBlobURL:false});
 const page=await pdf.getPage(p.number);const base=page.getViewport({scale:1});const viewport=page.getViewport({scale:Math.min(2.5,2400/Math.max(base.width,base.height))});const canvas=document.createElement('canvas');canvas.width=Math.ceil(viewport.width);canvas.height=Math.ceil(viewport.height);
 try {await page.render({canvasContext:canvas.getContext('2d')!,viewport}).promise;const result=await worker.recognize(canvas);const text=result.data.text.trim();const words=text?text.split(/\s+/).length:0;if(words>p.words)out[out.findIndex(x=>x.number===p.number)]={...p,text,words,ocr:true};}finally{canvas.width=0;canvas.height=0;page.cleanup();}
 }return out;}finally{try{await worker?.terminate();}finally{await task.destroy();}}
}
