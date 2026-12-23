import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {readFileSync,mkdtempSync,mkdirSync,rmSync,existsSync} from 'node:fs';
import {spawnSync} from 'node:child_process';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {validateDynamicCandidate,validateDynamicJob,verifyDynamicIsolation,CGROUP_ENTER_SCRIPT} from './dynamic-scene-runtime.mjs';

const root='remotion-engine/src/episodes/ep0072/';
const wrapper="import React from 'react';\nimport {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';\nimport {COMPOSITION,HOLD,requireProps,shot04State,type Props} from './shot04Timing';\nimport {Shot04CreativeVisual} from './Shot04CreativeVisual';\nexport {COMPOSITION as EP0072_SHOT04_COMPOSITION};\nexport function Shot04GeneratedScene(props:Props){\n const frame=useCurrentFrame(),v=useVideoConfig(),t=requireProps(props,v.durationInFrames,v.fps,v.width,v.height),s=shot04State(frame,t);\n if(frame<HOLD)return <AbsoluteFill><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>;\n return <AbsoluteFill>\n  <Shot04CreativeVisual frame={frame} s={s}/>\n  {s.predecessorOpacity>0&&<AbsoluteFill style={{opacity:s.predecessorOpacity}}><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>}\n </AbsoluteFill>;\n}\n";
const old=Buffer.from('original');
const sha=s=>createHash('sha256').update(s).digest('hex');
const blob=createHash('sha1').update('blob '+old.length+'\0').update(old).digest('hex');
const base=p=>p===root+'Shot04GeneratedScene.tsx'?old:null;
const change=(path,content,originalBlob=null)=>({role:'remotion-engineering',path,content,originalBlob});
const files=[change(root+'Shot04GeneratedScene.tsx',wrapper,blob),change(root+'Shot04CreativeVisual.tsx','export function Shot04CreativeVisual(){return null;}')];
const check=(f,digest)=>{const json=JSON.stringify(f);return validateDynamicCandidate(json,digest??sha(json),base);};
test('exact local visual overlay and helper accepted without editing trusted runtime',()=>{
  assert.deepEqual(check(files),files);
  assert.equal(check([...files,change(root+'shot04-creative/new-model.tsx','export const Model=()=>null;')]).length,3);
});
test('rejects tampering, traversal, other shots, timing, global assets, duplicate and wrong original',()=>{
  assert.throws(()=>check(files,'a'.repeat(64)),/DIGEST/);
  for(const p of [root+'../other.tsx',root+'Shot03CreativeVisual.tsx',root+'shot04Timing.ts','remotion-engine/src/Root.tsx',
    'remotion-engine/src/cinematic-v4/Asset.tsx',root+'shot04-creative/../evil.tsx']){
    assert.throws(()=>check([...files,change(p,'export const bad=1;')]),/SCOPE/);
  }
  assert.throws(()=>check([...files,files[1]]),/SCOPE/);
  assert.throws(()=>check([{...files[0],originalBlob:null},files[1]]),/BASE_BLOB/);
  assert.throws(()=>check([{...files[0],content:'export const Scene=()=>null;'},files[1]]),/ENVELOPE/);
});
test('requires a separate exact runtime and reviewed candidate identity, forwards no arbitrary credentials',()=>{
  const id='00000000-0000-4000-8000-000000000001',runtime='a'.repeat(40),json=JSON.stringify(files);
  const p={sourceRevisionId:id,reviewedReleaseId:id,expectedSourceCommit:runtime,dynamicSceneCommit:'b'.repeat(40),
    dynamicRuntimeCommit:runtime,dynamicCandidateSha256:sha(json),directorCpuApproved:true,previewOnly:false,credential:'never'};
  const job={renderId:id,compositionId:'EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL',profile:'REVIEW',
    durationInFrames:1593,width:1920,height:1080,fps:30,inputProps:p};
  assert.equal(validateDynamicJob(job,runtime,json).expectedSourceCommit,p.expectedSourceCommit);
  assert.equal(Object.hasOwn(validateDynamicJob(job,runtime,json),'credential'),false);
  assert.throws(()=>validateDynamicJob(job,'c'.repeat(40),json),/REVIEWED_JOB/);
  assert.throws(()=>validateDynamicJob({...job,inputProps:{...p,reviewedReleaseId:null}},runtime,json),/REVIEWED_JOB/);
  assert.throws(()=>validateDynamicJob(job,runtime,json+' '),/REVIEWED_JOB/);
  assert.throws(()=>validateDynamicJob({...job,inputProps:{...p,expectedSourceCommit:p.dynamicSceneCommit}},runtime,json),/REVIEWED_JOB/);
  assert.throws(()=>validateDynamicJob({...job,inputProps:{...p,dynamicSceneCommit:null}},runtime,json),/REVIEWED_JOB/);
});
test('no host-side compiler or normal render fallback; dynamic admission is fail-closed',()=>{
  const s=readFileSync(new URL('./dynamic-scene-runtime.mjs',import.meta.url),'utf8');
  assert.match(s,/if\(!\(await verifyDynamicIsolation\(\)\)\.supported\)reject\('DYNAMIC_ISOLATION_NOT_PROVEN'\)/);
  assert.match(s,/withCgroup\(group=>isolatedRun/);
  assert.match(s,/memory\.max/);assert.match(s,/pids\.max/);assert.match(s,/cpu\.max/);assert.match(s,/cgroup\.kill/);
  assert.match(s,/--unshare-all/);assert.match(s,/--clearenv/);assert.match(s,/--remount-ro/);
  assert.match(s,/muted:true/);assert.match(s,/DYNAMIC_CHILD_ISOLATION/);
  const worker=readFileSync(new URL('./cpu-worker.mjs',import.meta.url),'utf8');
  assert.match(worker,/if\(!DYNAMIC_ENABLED\|\|!dynamicProof\.supported\|\|!reviewedScene\)/);
  assert.match(worker,/if\(dynamicScene\)\{\s*await renderDeclarativeScene/);
  assert.match(worker,/dynamicRuntimeReady:DYNAMIC_ENABLED&&dynamicProof\.supported/);
  const entry=readFileSync(new URL('../docker-entrypoint.sh',import.meta.url),'utf8');
  assert.match(entry,/dynamic-scene-runtime\.mjs --probe/);
  assert.match(entry,/MEDIAOS_DYNAMIC_ISOLATION_NOT_PROVEN/);
  assert.match(s,/DYNAMIC_CHILD_READ_ONLY_REQUIRED/);
});

test('actual synthetic isolation probe reports a bounded result without rendering',async()=>{
  const result=await verifyDynamicIsolation();
  assert.ok(['ISOLATION_PROBE_FAILED','DYNAMIC_MOUNT_PROBE_FAILED','DYNAMIC_RESOURCE_LIMITS_NOT_PROVEN','DYNAMIC_RUNTIME_PROVEN'].includes(result.reason));
  assert.equal(result.supported,result.reason==='DYNAMIC_RUNTIME_PROVEN');
});

test('cgroup launcher writes the real process PID before exec and refuses execution on write failure',()=>{
  const dir=mkdtempSync(join(tmpdir(),'mediaos-cgroup-entry-test-'));
  try{
    const childScript='printf "%s" "$$" > "$1/exec-pid"';
    const invoke=group=>spawnSync('/bin/sh',['-ec',CGROUP_ENTER_SCRIPT,'mediaos-cgroup',group,'/bin/sh','-ec',childScript,'child',dir],{encoding:'utf8'});
    assert.equal(invoke(dir).status,0);
    const pid=readFileSync(join(dir,'cgroup.procs'),'utf8');
    assert.match(pid,/^[1-9][0-9]*$/);
    assert.equal(pid,readFileSync(join(dir,'exec-pid'),'utf8'));
    rmSync(join(dir,'exec-pid'));
    const blocked=join(dir,'blocked');mkdirSync(blocked);mkdirSync(join(blocked,'cgroup.procs'));
    assert.notEqual(invoke(blocked).status,0);
    assert.equal(existsSync(join(dir,'exec-pid')),false);
  }finally{rmSync(dir,{recursive:true,force:true});}
});
