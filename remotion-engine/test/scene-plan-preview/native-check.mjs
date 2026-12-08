// Explicit local-only smoke: no queue, remote API, source repin or production entry point.
import fs from 'node:fs/promises';
import path from 'node:path';
import os from 'node:os';
import {fileURLToPath} from 'node:url';
import {execFileSync} from 'node:child_process';
import {createHash} from 'node:crypto';
const dir=path.dirname(fileURLToPath(import.meta.url));
const engine=path.resolve(dir,'../..');
const root=path.dirname(engine);
const git=(...args)=>execFileSync('git',['-C',root,...args],{encoding:'utf8'}).trim();
const arch='remotion-engine/src/components/architectural-thinking/ATArchitecturePrimitives.tsx';
const visual='remotion-engine/src/components/architectural-thinking/ATVisualPrimitives.tsx';
const legacy='54203dca0680da3f80ccb10e9cf3868378192778';
const current='26e6af031e1413e44955d40bf6147d199e89a02c';
const expected={
  [arch]:current,[visual]:'f815c849d1b77c7cbe609f74a15b8104e88a2ffe',
  'remotion-engine/src/components/architectural-thinking/registry.ts':'6debe2c89c6d8e2634043bea64985602eddf657d',
  'remotion-engine/src/factory/FactoryRoot.tsx':'dddfe87eb7168988c5d4ab2e4b925a64d69adf3f',
  'remotion-engine/src/factory/index.ts':'cabb6cabc6c5d66fb11a5c272c3adc0c0df87a19',
  'remotion-engine/package.json':'ada9be96360acb6e961a4a8c2cb36e17e04f84bb',
};
// Only the explicitly compared V139 files may be used for this synthetic check.
for(const [file,sha] of Object.entries(expected))if(git('hash-object',file)!==sha)throw Error('Unexpected local source drift: '+file);
const old=execFileSync('git',['-C',root,'cat-file','blob',legacy],{encoding:'utf8'});
const now=await fs.readFile(path.join(root,arch),'utf8');
const expectedLines=old.split('\n');
expectedLines[177]=expectedLines[177].replace('unhealthy?:number};','unhealthy?:number;hidePrimaryPacket?:boolean};');
expectedLines[251]=expectedLines[251].replace('          {(()=>{','          {!balancerIntro.hidePrimaryPacket&&(()=>{');
if(expectedLines.join('\n')!==now)throw Error('Historical/V139 compatibility comparison differs; review required.');
const preview=JSON.parse(await fs.readFile(path.join(dir,'java-preview.json'),'utf8'));
// The only allowed fixture in this script. Shape validation is also executed inside the adapter.
if(preview.scope!=='SYNTHETIC_LOCAL_ONLY'||preview.episodeKey!=='EP900'||preview.shotKey!=='SHOT01'||preview.result?.plan?.durationInFrames!==90||preview.result.canQueueRender!==false||preview.result.canDispatchAi!==false)throw Error('Not the expected synthetic scope');
const browser=process.env.MEDIAOS_LOCAL_CHROMIUM||'/usr/bin/chromium';
await fs.access(browser);
const {bundle}=await import('@remotion/bundler');
const {selectComposition,renderStill}=await import('@remotion/renderer');
const scratch=await fs.mkdtemp(path.join(os.tmpdir(),'mediaos-local-scene-'));
try{
  const serveUrl=await bundle({entryPoint:path.join(engine,'src/factory/scene-plan-preview/local-entry.tsx'),outDir:path.join(scratch,'bundle')});
  const inputProps={preview};
  const composition=await selectComposition({serveUrl,id:'AT-LOCAL-SCENE-PLAN-PREVIEW',inputProps,browserExecutable:browser});
  if(composition.durationInFrames!==90||composition.fps!==30||composition.width!==1920||composition.height!==1080)throw Error('Unexpected native composition metadata');
  const receipts=[];
  for(const frame of [0,2,3,23,32,33,49,65,66,89]){
    const output=path.join(scratch,`frame-${frame}.png`);
    await renderStill({serveUrl,composition,inputProps,frame,output,imageFormat:'png',browserExecutable:browser});
    const bytes=await fs.readFile(output);
    if(bytes.subarray(0,8).toString('hex')!=='89504e470d0a1a0a'||bytes.readUInt32BE(16)!==1920||bytes.readUInt32BE(20)!==1080)throw Error('Bad native PNG');
    receipts.push({frame,bytes:bytes.length,sha256:createHash('sha256').update(bytes).digest('hex')});
  }
  console.log(JSON.stringify({scope:'LOCAL_SYNTHETIC_STILLS_ONLY',receipts,visualApproval:false,productionAttestation:false},null,2));
}finally{await fs.rm(scratch,{recursive:true,force:true});}
