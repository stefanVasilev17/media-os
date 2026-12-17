import {bundle} from '@remotion/bundler';
import {selectComposition,renderStill} from '@remotion/renderer';
import {mkdir,readFile,writeFile} from 'node:fs/promises';
import {createHash} from 'node:crypto';
import path from 'node:path';
const out=path.resolve('evidence');await mkdir(out,{recursive:true});
const serveUrl=await bundle({entryPoint:path.resolve('src/cinematic-v4/index.tsx'),outDir:path.join(out,'bundle')});
const browserExecutable=process.env.CHROMIUM_PATH;
const common={serveUrl,browserExecutable,chromiumOptions:{gl:process.env.CHROMIUM_GL||'angle'},timeoutInMilliseconds:90000,logLevel:'warn'};
const ids=process.argv.includes('--closeups')?Array.from({length:21},(_,i)=>'AT-V4-Closeup-'+i):Array.from({length:4},(_,i)=>'AT-V4-Gallery-'+i).concat('AT-V4-Originals');
const manifest=[];
for(const id of ids){
 const t=Date.now(),composition=await selectComposition({...common,id});const output=path.join(out,id+'.png');
 await renderStill({...common,composition,frame:35,output,imageFormat:'png'});
 const b=await readFile(output);const meta={id,frame:35,width:composition.width,height:composition.height,sha256:createHash('sha256').update(b).digest('hex'),bytes:b.length,ms:Date.now()-t};manifest.push(meta);console.log(JSON.stringify(meta));await writeFile(path.join(out,process.argv.includes('--closeups')?'closeups.json':'gallery.json'),JSON.stringify(manifest,null,2))
}
