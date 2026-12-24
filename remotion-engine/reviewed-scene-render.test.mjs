import {test} from 'node:test';
import assert from 'node:assert/strict';
import {requireReviewedScene,reviewedEnvironment,runBoundedChild} from './reviewed-scene-render.mjs';
const sha='a'.repeat(40);
const id='00000000-0000-4000-8000-000000000001';
const job={compositionId:'AT-FACTORY-REVISION-SHOT',renderId:id,profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:150,
  inputProps:{sourceRevisionId:id,expectedSourceCommit:sha,directorCpuApproved:true,previewOnly:false}};
test('legacy jobs retain their existing render path',()=>assert.equal(requireReviewedScene({inputProps:{}},sha,''),false));
test('selected revisions need exact owner-reviewed running SHA and CPU approval',()=>{
  assert.equal(requireReviewedScene(job,sha,sha),true);
  for(const [j,s,p] of [[job,sha,''],[job,sha,'b'.repeat(40)],[job,'b'.repeat(40),sha],[{...job,inputProps:{...job.inputProps,sourceRevisionId:null}},sha,sha],
    [{...job,inputProps:{...job.inputProps,directorCpuApproved:false}},sha,sha],[{...job,inputProps:{...job.inputProps,previewOnly:true}},sha,sha],
    [{...job,compositionId:'AT-FACTORY-MASTER'},sha,sha],[{...job,durationInFrames:9055},sha,sha],[{...job,profile:'MASTER'},sha,sha]])
    assert.throws(()=>requireReviewedScene(j,s,p),/EXACT_OWNER_SOURCE/);
});
test('child environment is allowlisted and display validated',()=>{
  const env=reviewedEnvironment('/tmp/synthetic',':99');
  assert.deepEqual(Object.keys(env).sort(),['DISPLAY','HOME','NODE_ENV','PATH','TMPDIR','VK_ICD_FILENAMES','XDG_CACHE_HOME','XDG_RUNTIME_DIR'].sort());
  assert.throws(()=>reviewedEnvironment('/tmp/synthetic','remote:99'));
});
test('actual child runs with only passed environment and input',async()=>{
  const old=process.env.MEDIAOS_SYNTHETIC_SECRET;process.env.MEDIAOS_SYNTHETIC_SECRET='synthetic-only';
  try{await runBoundedChild(process.execPath,['-e','let s="";process.stdin.on("data",b=>s+=b);process.stdin.on("end",()=>{if(s!=="fixture"||process.env.MEDIA_OS_RENDER_WORKER_KEY||process.env.DEEPSEEK_API_KEY||process.env.MEDIAOS_SYNTHETIC_SECRET)process.exit(3);});'],{env:{PATH:process.env.PATH},input:'fixture',timeout:3000});}finally{if(old===undefined)delete process.env.MEDIAOS_SYNTHETIC_SECRET;else process.env.MEDIAOS_SYNTHETIC_SECRET=old;}
});
test('actual child timeout and nonzero exit reject',async()=>{
  await assert.rejects(runBoundedChild(process.execPath,['-e','setInterval(()=>{},1000)'],{env:{},input:'',timeout:200}),/TIMEOUT/);
  await assert.rejects(runBoundedChild(process.execPath,['-e','process.exit(7)'],{env:{},input:'',timeout:3000}),/CHILD_FAILED/);
});
test('a different registered imported composition needs an exact reviewed release receipt',()=>{
  const selected={...job,compositionId:'EP0072-SHOT03-LOCAL-TRUST-V1-VISUAL',inputProps:{...job.inputProps,reviewedReleaseId:id}};
  assert.equal(requireReviewedScene(selected,sha,sha),true);
  assert.throws(()=>requireReviewedScene({...selected,inputProps:{...selected.inputProps,reviewedReleaseId:'invalid'}},sha,sha));
  assert.throws(()=>requireReviewedScene({...selected,inputProps:{...selected.inputProps,reviewedReleaseId:undefined}},sha,sha));
  assert.throws(()=>requireReviewedScene(selected,sha,'b'.repeat(40)));
});

test('isolated numeric progress is bounded and monotonic; arbitrary text is ignored',async()=>{
 const values=[];
 const script="const fs=require('node:fs');fs.writeSync(3,'P:12\\nP:8\\nP:999\\nP:44');fs.writeSync(3,'\\nP:42\\n'+('x'.repeat(100))+'P:70\\nP:89\\n');";
 await runBoundedChild(process.execPath,['-e',script],{env:{},input:'',timeout:3000,onProgress:n=>values.push(n)});
 assert.deepEqual(values,[12,44,89]);
});
