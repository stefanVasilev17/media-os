import {bundle} from '@remotion/bundler';
import {selectComposition,renderStill,renderMedia} from '@remotion/renderer';
import {mkdir,readFile,writeFile} from 'node:fs/promises';
import {createHash} from 'node:crypto';
import path from 'node:path';
const out=path.resolve('evidence/agent');
await mkdir(out,{recursive:true});
const plan=JSON.parse(await readFile(process.env.PHASE4_SCENE_PLAN||path.resolve('test-fixtures/cinematic-agent-scene.json'),'utf8'));
if(createHash('sha256').update(plan.compositionPayloadJson).digest('hex')!==plan.compositionSha256)throw Error('JAVA_PLAN_DIGEST_MISMATCH');
const inputProps={plan};
const serveUrl=await bundle({entryPoint:path.resolve('src/cinematic-agent/index.tsx'),outDir:path.join(out,'bundle')});
const common={serveUrl,browserExecutable:process.env.CHROMIUM_PATH||'/usr/bin/chromium',chromiumOptions:{gl:process.env.CHROMIUM_GL||'swangle'},timeoutInMilliseconds:90000,logLevel:'warn',inputProps};
const composition=await selectComposition({...common,id:'AT-Deterministic-Review'});
if(composition.durationInFrames!==plan.sceneSpec.durationInFrames)throw Error('NATIVE_DURATION_MISMATCH');
const results=[];
async function record(kind,frame,output,start){
 const bytes=await readFile(output);const entry={kind,frame,file:path.basename(output),bytes:bytes.length,sha256:createHash('sha256').update(bytes).digest('hex'),ms:Date.now()-start};
 results.push(entry);console.log(JSON.stringify(entry));await writeFile(path.join(out,'manifest.json'),JSON.stringify({compositionId:composition.id,compositionSha256:plan.compositionSha256,fixture:'isolated provider-format alignment fixture; no production voice used',fps:composition.fps,durationInFrames:composition.durationInFrames,results},null,2));
}
const flow=plan.sceneSpec.events.find(e=>e.preset==='request-travel@1');
const cue=plan.sceneSpec.cues.find(c=>c.id===flow.cueId);
const frames=[0,...plan.sceneSpec.cues.map(c=>Math.floor((c.startFrame+c.endFrame)/2)),plan.sceneSpec.durationInFrames-1];
for(const frame of frames){const output=path.join(out,'f'+frame+'.png');const start=Date.now();await renderStill({...common,composition,frame,output,imageFormat:'png'});await record('still',frame,output,start);}
const frame=Math.floor((cue.startFrame+cue.endFrame)/2),repeat=path.join(out,'f'+frame+'-repeat.png'),start=Date.now();
await renderStill({...common,composition,frame,output:repeat,imageFormat:'png'});await record('repeat',frame,repeat,start);
if(results.find(x=>x.kind==='still'&&x.frame===frame).sha256!==results.at(-1).sha256)throw Error('NONDETERMINISTIC_STILL');
const range=[cue.startFrame,Math.min(cue.endFrame-1,cue.startFrame+23)],output=path.join(out,'request-preview.mp4'),startVideo=Date.now();
await renderMedia({...common,composition,codec:'h264',outputLocation:output,frameRange:range,concurrency:2,muted:true});await record('video',range,output,startVideo);
