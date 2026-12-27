import {createHash} from 'node:crypto';
import {syntheticSimpleProofPlan} from './scene-plan-schema.mjs';
import {v8BaseNodes,v8Cues} from './package-v8-graph.mjs';
import {COMPOSITION} from './ep0072-shot04-worker.mjs';
export const sha='a'.repeat(40);
const uid=n=>String(n).padStart(8,'0')+'-1111-4111-8111-111111111111';
export function seal(p,key,value){p[key+'Json']=JSON.stringify(value);p[key+'Sha256']=createHash('sha256').update(p[key+'Json']).digest('hex');}
export function fixture(){
 const plan={...syntheticSimpleProofPlan(),resultWidth:360};
 const cueFrames=Object.fromEntries(Array.from({length:6},(_,i)=>['SHOT04-B0'+(i+1),90+i*30]));
 const cues=v8Cues(cueFrames,270);
 const graph={version:uid(1),parentVersion:uid(2),shot:uid(3),voiceSha256:'b'.repeat(64),frames:270,cueIds:cues.map(c=>c.id),nodes:v8BaseNodes(plan)};
 const p={episodeKey:'EP0072',shotKey:'SHOT04',packageId:'9dac04aa-6177-4a24-8f82-3b76d9242c68',sourceSha256:'acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b',narrationSha256:'ac26a52d1c64429f04a5108a1d82930bd4d17c66ada4bc7f941a470ab38dc762',visualContract:'CHALLENGE-PROOF-V1',
 renderPurpose:'DIRECTOR_REVIEW',directorCpuApproved:true,previewOnly:false,voiceTakeId:uid(4),renderRequestId:uid(5),preflightAuditId:uid(6),expectedSourceCommit:sha,audioSha256:graph.voiceSha256,
 durationInFrames:270,audioOffsetFrames:54,cueFrames,previousRenderId:'78328b4d-6d3f-48e9-8ea9-5dc4beb86500',previousSourceCommit:'201ae58d7c65018858e13118af43aa2956e3be0f',previousVideoSha256:'bf5b578ae084992b96b40009d56f75b600d9308857692be26d42c313ba29eecf',previousPngSha256:'28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239',previousFrameCount:846,previousLastEncodedFrame:845,
 universalVersionId:graph.version,universalStreamId:graph.shot,universalReviewRunId:uid(7),universalCpuApproved:true,universalPackageOriginRenderId:'18fb8b32-b538-40c9-bc83-fb8c79680129'};
 seal(p,'universalGraph',graph);seal(p,'universalPackagePlan',plan);seal(p,'universalTiming',cues.map(c=>({beatId:c.id,anchor:c.id,startFrame:c.startFrame,endFrame:c.endFrame+1})));
 return {compositionId:COMPOSITION,renderId:uid(8),profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:270,inputProps:p};
}
