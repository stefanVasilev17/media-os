import {test} from 'node:test';
import assert from 'node:assert/strict';
import {COMPOSITION,PACKAGE,SOURCE,NARRATION,PREVIOUS_RENDER,PREVIOUS_COMMIT,PREVIOUS_VIDEO_SHA,PREVIOUS_PNG_SHA,IDS,LEAD} from './src/episodes/ep0072/shot04Timing.ts';
import {COMPOSITION as WORKER_COMPOSITION,validateShot04Job} from './ep0072-shot04-worker.mjs';
import {requireSupportedTargetComposition} from './worker-claim-authorization.mjs';
const uuid='00000000-0000-4000-8000-000000000001',source='a'.repeat(40);
const job={compositionId:COMPOSITION,profile:'REVIEW',renderId:uuid,fps:30,width:1920,height:1080,durationInFrames:900};
const props={episodeKey:'EP0072',shotKey:'SHOT04',packageId:PACKAGE,sourceSha256:SOURCE,narrationSha256:NARRATION,visualContract:'CHALLENGE-PROOF-V1',renderPurpose:'DIRECTOR_REVIEW',directorCpuApproved:true,previewOnly:false,voiceTakeId:uuid,renderRequestId:uuid,preflightAuditId:uuid,expectedSourceCommit:source,audioSha256:'b'.repeat(64),previousRenderId:PREVIOUS_RENDER,previousSourceCommit:PREVIOUS_COMMIT,previousVideoSha256:PREVIOUS_VIDEO_SHA,previousPngSha256:PREVIOUS_PNG_SHA,previousFrameCount:846,previousLastEncodedFrame:845,audioOffsetFrames:LEAD,durationInFrames:900,cueFrames:Object.fromEntries(IDS.map((x,i)=>[x,55+i*120]))};
test('worker, composition and target scope identity agree',()=>{assert.equal(WORKER_COMPOSITION,COMPOSITION);assert.equal(requireSupportedTargetComposition(COMPOSITION),COMPOSITION);assert.throws(()=>requireSupportedTargetComposition(COMPOSITION+'/extra'));assert.equal(validateShot04Job(job,props,source),900);});
test('worker rejects tampered render, predecessor, approval and timing fields',()=>{
 for(const [key,value] of Object.entries({episodeKey:'EP007',shotKey:'SHOT03',packageId:uuid,sourceSha256:'0'.repeat(64),narrationSha256:'0'.repeat(64),renderPurpose:'PUBLICATION',visualContract:'other',directorCpuApproved:false,previewOnly:true,voiceTakeId:null,preflightAuditId:null,renderRequestId:null,previousRenderId:uuid,previousSourceCommit:source,previousVideoSha256:'0'.repeat(64),previousPngSha256:'0'.repeat(64),previousFrameCount:845,previousLastEncodedFrame:844,audioOffsetFrames:0,cueFrames:{...props.cueFrames,'SHOT04-B01':53},audioSha256:'bad',durationInFrames:899,expectedSourceCommit:'f'.repeat(40)}))assert.throws(()=>validateShot04Job(job,{...props,[key]:value},source),/EXACT_APPROVED_JOB_REQUIRED/,key);
 for(const [key,value] of Object.entries({compositionId:'AT-FACTORY-SHOT',profile:'FAST_PREVIEW',width:1080,height:1920,fps:25,durationInFrames:54,renderId:null}))assert.throws(()=>validateShot04Job({...job,[key]:value},props,source),/EXACT_APPROVED_JOB_REQUIRED/,key);
 assert.throws(()=>validateShot04Job(job,props,'f'.repeat(40)));
});
