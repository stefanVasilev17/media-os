import {bundle} from '@remotion/bundler';
import {selectComposition,renderStill,renderMedia} from '@remotion/renderer';
import {mkdir,readFile,writeFile} from 'node:fs/promises';
import {createHash} from 'node:crypto';
import path from 'node:path';
const out=path.resolve('evidence/motion');await mkdir(out,{recursive:true});
const serveUrl=await bundle({entryPoint:path.resolve('src/cinematic-motion/index.tsx'),outDir:path.join(out,'bundle')});
const common={serveUrl,browserExecutable:process.env.CHROMIUM_PATH||'/usr/bin/chromium',chromiumOptions:{gl:process.env.CHROMIUM_GL||'swangle'},timeoutInMilliseconds:90000,logLevel:'warn'};
const work=[['AT-Motion-Request',[0,15,42,66,95,132,155]],['AT-Motion-Recovery',[12,24,61,83,110,135]],['AT-Motion-Legacy',[12,60]]];
const results=[];
async function record(id,kind,frame,output,start){
 const bytes=await readFile(output);const entry={id,kind,frame,file:path.basename(output),bytes:bytes.length,sha256:createHash('sha256').update(bytes).digest('hex'),ms:Date.now()-start};
 results.push(entry);console.log(JSON.stringify(entry));await writeFile(path.join(out,'manifest.json'),JSON.stringify(results,null,2));
}
for(const [id,frames] of work){
 const composition=await selectComposition({...common,id});
 for(const frame of frames){const output=path.join(out,id+'-f'+frame+'.png');const start=Date.now();await renderStill({...common,composition,frame,output,imageFormat:'png'});await record(id,'still',frame,output,start);}
 if(id==='AT-Motion-Request'){
  const output=path.join(out,'request-transfer.mp4'),start=Date.now();
  await renderMedia({...common,composition,codec:'h264',outputLocation:output,frameRange:[78,101],concurrency:2,muted:true});
  await record(id,'video',[78,101],output,start);
  const still=path.join(out,id+'-f95-repeat.png'),repeat=Date.now();await renderStill({...common,composition,frame:95,output:still,imageFormat:'png'});await record(id,'determinism-repeat',95,still,repeat);
 }
}
