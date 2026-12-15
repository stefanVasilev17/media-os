import {test} from 'node:test';
import assert from 'node:assert/strict';
import {COMPOSITION,PACKAGE,SOURCE,NARRATION,PREVIOUS_RENDER,PREVIOUS_COMMIT,PREVIOUS_VIDEO_SHA,PREVIOUS_PNG_SHA,IDS,LEAD} from './src/episodes/ep0072/shot03Timing.ts';
import {COMPOSITION as WORKER_COMPOSITION,validateShot03Job} from './ep0072-shot03-worker.mjs';
import {requireSupportedTargetComposition} from './worker-claim-authorization.mjs';
const uuid='00000000-0000-4000-8000-000000000001',source='a'.repeat(40);
const job={compositionId:COMPOSITION,profile:'REVIEW',renderId:uuid,fps:30,width:1920,height:1080,durationInFrames:655};
const props={episodeKey:'EP0072',shotKey:'SHOT03',packageId:PACKAGE,sourceSha256:SOURCE,narrationSha256:NARRATION,visualContract:'LOCAL-TRUST-V1',renderPurpose:'DIRECTOR_REVIEW',directorCpuApproved:true,previewOnly:false,voiceTakeId:uuid,renderRequestId:uuid,preflightAuditId:uuid,expectedSourceCommit:source,audioSha256:'b'.repeat(64),previousRenderId:PREVIOUS_RENDER,previousSourceCommit:PREVIOUS_COMMIT,previousVideoSha256:PREVIOUS_VIDEO_SHA,previousPngSha256:PREVIOUS_PNG_SHA,previousFrameCount:1594,previousLastEncodedFrame:1593,audioOffsetFrames:LEAD,durationInFrames:655,cueFrames:Object.fromEntries(IDS.map((x,i)=>[x,55+i*120]))};
test('worker, composition and target scope identity agree',()=>{assert.equal(WORKER_COMPOSITION,COMPOSITION);assert.equal(requireSupportedTargetComposition(COMPOSITION),COMPOSITION);assert.throws(()=>requireSupportedTargetComposition(COMPOSITION+'/extra'));assert.equal(validateShot03Job(job,props,source),655);});
test('worker rejects tampered render, predecessor, approval and timing fields',()=>{
 for(const [key,value] of Object.entries({episodeKey:'EP007',shotKey:'SHOT02',packageId:uuid,sourceSha256:'0'.repeat(64),narrationSha256:'0'.repeat(64),renderPurpose:'PUBLICATION',visualContract:'other',directorCpuApproved:false,previewOnly:true,voiceTakeId:null,preflightAuditId:null,renderRequestId:null,previousRenderId:uuid,previousSourceCommit:source,previousVideoSha256:'0'.repeat(64),previousPngSha256:'0'.repeat(64),previousFrameCount:1593,previousLastEncodedFrame:1592,audioOffsetFrames:0,cueFrames:{...props.cueFrames,'SHOT03-B01':53},audioSha256:'bad',durationInFrames:654,expectedSourceCommit:'f'.repeat(40)}))assert.throws(()=>validateShot03Job(job,{...props,[key]:value},source),/EXACT_APPROVED_JOB_REQUIRED/,key);
 for(const [key,value] of Object.entries({compositionId:'AT-FACTORY-SHOT',profile:'FAST_PREVIEW',width:1080,height:1920,fps:25,durationInFrames:54,renderId:null}))assert.throws(()=>validateShot03Job({...job,[key]:value},props,source),/EXACT_APPROVED_JOB_REQUIRED/,key);
 assert.throws(()=>validateShot03Job(job,props,'f'.repeat(40)));
});
