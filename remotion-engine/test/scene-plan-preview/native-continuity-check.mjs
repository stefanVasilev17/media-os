// Execute only on an explicitly prepared local checkout with pinned dependencies.
// Offline synthetic stills through the actual AdmittedScenePlan component; no live episode, worker or API.
import fs from 'node:fs/promises';
import {createReadStream} from 'node:fs';
import path from 'node:path';
import os from 'node:os';
import {fileURLToPath} from 'node:url';
import {execFileSync} from 'node:child_process';
import {createHash} from 'node:crypto';
const dir=path.dirname(fileURLToPath(import.meta.url));
const engine=path.resolve(dir,'../..');
const root=path.dirname(engine);
const git=(...args)=>execFileSync('git',['-C',root,...args],{encoding:'utf8'}).trim();
const expectedBase='e602ea8f151a0ecb03e5ae007ba229d25cbb8985';
const releaseCommit=process.env.MEDIAOS_NATIVE_RELEASE_COMMIT;
const releaseTree=process.env.MEDIAOS_NATIVE_RELEASE_TREE;
if(!/^[a-f0-9]{40}$/.test(releaseCommit||'')||!/^[a-f0-9]{40}$/.test(releaseTree||'')||releaseCommit===expectedBase)
  throw Error('EXPLICIT_APPROVED_RELEASE_COMMIT_AND_TREE_REQUIRED');
async function verifyReleaseSource(){
  if(git('rev-parse','HEAD')!==releaseCommit||git('rev-parse','HEAD^{tree}')!==releaseTree)throw Error('EXACT_RELEASE_TREE_REQUIRED');
  git('merge-base','--is-ancestor',expectedBase,releaseCommit);
  if(git('status','--porcelain','--untracked-files=all'))throw Error('CLEAN_RELEASE_CHECKOUT_REQUIRED');
  const entries=git('ls-tree','-r','-z','HEAD').split('\0').filter(Boolean);
  for(const entry of entries){
    const tab=entry.indexOf('\t'),[mode,kind,identity]=entry.slice(0,tab).split(' '),file=entry.slice(tab+1);
    const full=path.resolve(root,file);
    if(tab<0||kind!=='blob'||!['100644','100755','120000'].includes(mode)||!full.startsWith(root+path.sep))throw Error('UNSUPPORTED_RELEASE_ENTRY '+file);
    const stat=await fs.lstat(full);
    const hash=createHash('sha1');
    if(mode==='120000'){
      if(!stat.isSymbolicLink())throw Error('RELEASE_TYPE_DRIFT '+file);
      const target=await fs.readlink(full,{encoding:'buffer'});hash.update(`blob ${target.length}\0`).update(target);
    }else{
      if(!stat.isFile()||stat.isSymbolicLink()||(process.platform!=='win32'&&Boolean(stat.mode&0o111)!==(mode==='100755')))throw Error('RELEASE_TYPE_OR_MODE_DRIFT '+file);
      hash.update(`blob ${stat.size}\0`);
      for await(const chunk of createReadStream(full))hash.update(chunk);
    }
    if(hash.digest('hex')!==identity)throw Error('RELEASE_TRACKED_BYTES_DRIFT '+file);
  }
  return entries.length;
}
const verifiedTrackedPaths=await verifyReleaseSource();
const pinned={
  'remotion-engine/src/components/architectural-thinking/ATArchitecturePrimitives.tsx':'26e6af031e1413e44955d40bf6147d199e89a02c',
  'remotion-engine/src/components/architectural-thinking/ATVisualPrimitives.tsx':'f815c849d1b77c7cbe609f74a15b8104e88a2ffe',
  'remotion-engine/package.json':'ada9be96360acb6e961a4a8c2cb36e17e04f84bb',
  'remotion-engine/src/factory/scene-plan-preview/scene-plan-adapter.ts':'dc85472ebffb758da433429d51c014b243dbaa1f',
  'remotion-engine/src/factory/scene-plan-preview/ScenePlanPreviewScene.tsx':'e45a2e36134113c11fdb3d36c3d8e46e2e2afa60',
  'remotion-engine/src/factory/scene-plan-preview/local-continuity-entry.tsx':'3a031179280f83862d4cdc273d129167098aad7d',
  'remotion-engine/test/scene-plan-preview/continuity-preview.json':'acba21f0a05023bb6c8799d9f887c721d9edf5df',
  'remotion-engine/test/scene-plan-preview/continued-production-wire-fixture.json':'c557073566b1c0a4952c868f0bac88662f3180b4',
};
for(const [file,sha] of Object.entries(pinned))if(git('hash-object','--no-filters',file)!==sha)throw Error('SOURCE_DRIFT '+file);
const fixture=JSON.parse(await fs.readFile(path.join(dir,'continued-production-wire-fixture.json'),'utf8'));
if(fixture.scope!=='OFFLINE_SYNTHETIC_PRODUCTION_WIRE_TEST'||fixture.shots?.length!==3||fixture.shots.some((p,i)=>p.episodeKey!=='EP008'||p.shotKey!==`SHOT0${i+1}`))throw Error('SYNTHETIC_FIXTURE_REQUIRED');
const browser=process.env.MEDIAOS_LOCAL_CHROMIUM||'/usr/bin/chromium';
await fs.access(browser);
const versions={};
for(const name of ['remotion','@remotion/bundler','@remotion/renderer']){
  const data=JSON.parse(await fs.readFile(path.join(engine,'node_modules',name,'package.json'),'utf8'));
  if(data.version!=='4.0.532')throw Error('REMOTION_VERSION_DRIFT '+name);
  versions[name]=data.version;
}
const {bundle}=await import('@remotion/bundler');
const {selectComposition,renderStill}=await import('@remotion/renderer');
const scratch=await fs.mkdtemp(path.join(os.tmpdir(),'mediaos-continuity-local-'));
try{
  const serveUrl=await bundle({entryPoint:path.join(engine,'src/factory/scene-plan-preview/local-continuity-entry.tsx'),outDir:path.join(scratch,'bundle')});
  const frames=[];
  for(const [shotIndex,frame] of [[0,89],[1,0],[1,25],[1,89],[2,0]]){
    const inputProps=fixture.shots[shotIndex];
    const composition=await selectComposition({serveUrl,id:'AT-LOCAL-ADMITTED-CONTINUITY',inputProps,browserExecutable:browser});
    if(composition.width!==1920||composition.height!==1080||composition.fps!==30||composition.durationInFrames!==90)throw Error('NATIVE_COMPOSITION_CLOCK');
    const output=path.join(scratch,`shot-${shotIndex}-frame-${frame}.png`);
    await renderStill({serveUrl,composition,inputProps,frame,output,imageFormat:'png',browserExecutable:browser});
    // Compare decoded RGB, not PNG compressed byte identities or layout hashes.
    const raw=execFileSync('ffmpeg',['-v','error','-i',output,'-frames:v','1','-f','rawvideo','-pix_fmt','rgb24','-threads','1','pipe:1'],{maxBuffer:8*1024*1024});
    if(raw.length!==1920*1080*3)throw Error('NATIVE_DECODED_FRAME_SIZE');
    frames.push({shotIndex,frame,pixelSha256:createHash('sha256').update(raw).digest('hex')});
  }
  if(frames[0].pixelSha256!==frames[1].pixelSha256||frames[3].pixelSha256!==frames[4].pixelSha256)throw Error('NATIVE_PIXEL_SEAM_MISMATCH '+JSON.stringify(frames));
  if(frames[1].pixelSha256===frames[2].pixelSha256)throw Error('NEW_ELEMENT_NOT_RENDERED');
  if(await verifyReleaseSource()!==verifiedTrackedPaths)throw Error('RELEASE_TREE_CHANGED_DURING_TEST');
  console.log(JSON.stringify({scope:'RELEASE_SYNTHETIC_ADMITTED_COMPONENT_STILLS_ONLY',releaseCommit,releaseTree,verifiedTrackedPaths,versions,frames,decodedPixelSeams:2,productionAttestation:false,directorApproval:false},null,2));
}finally{await fs.rm(scratch,{recursive:true,force:true});}
