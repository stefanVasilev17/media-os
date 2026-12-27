import {createHash} from 'node:crypto';
import {v8BaseNodes,v8Cues} from './package-v8-graph.mjs';
import {syntheticSimpleProofPlan} from './scene-plan-schema.mjs';
export const digest=value=>createHash('sha256').update(value,'utf8').digest('hex');
export const plan={...syntheticSimpleProofPlan(),resultWidth:360};
export const cueFrames=Object.fromEntries(Array.from({length:6},(_,i)=>['SHOT04-B0'+(i+1),90+i*30]));
const anchors=['Initial approved visual phase','a private key stays protected inside the chip','verify a signature using the corresponding public key','One terminal can verify many cards without storing their signing secrets.','a fresh challenge from the terminal','an old response','Authenticity and confidentiality are different jobs.'];
export function graphFixture(edited=false){
 const graph={version:'11111111-1111-4111-8111-111111111111',parentVersion:'99999999-9999-4999-8999-999999999999',shot:'22222222-2222-4222-8222-222222222222',voiceSha256:'a'.repeat(64),frames:270,cueIds:v8Cues(cueFrames,270).map(c=>c.id),nodes:v8BaseNodes(plan)};
 if(edited){const n=graph.nodes.find(n=>n.id==='v8-verifier');n.properties.scale=1.2;n.properties.color='#FF00AA';}
 return graph;
}
export function renderFixture(edited=false){
 const graph=graphFixture(edited),timing=v8Cues(cueFrames,270).map((c,i)=>({beatId:c.id,anchor:anchors[i],startFrame:c.startFrame,endFrame:c.endFrame+1}));
 const p={episodeKey:'EP0072',shotKey:'SHOT04',packageId:'9dac04aa-6177-4a24-8f82-3b76d9242c68',sourceSha256:'acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b',narrationSha256:'ac26a52d1c64429f04a5108a1d82930bd4d17c66ada4bc7f941a470ab38dc762',visualContract:'CHALLENGE-PROOF-V1',durationInFrames:270,audioOffsetFrames:54,cueFrames,voiceTakeId:'33333333-3333-4333-8333-333333333333',audioSha256:graph.voiceSha256,expectedSourceCommit:'a'.repeat(40),directorCpuApproved:true,previewOnly:false,renderPurpose:'DIRECTOR_REVIEW',previousRenderId:'78328b4d-6d3f-48e9-8ea9-5dc4beb86500',previousSourceCommit:'201ae58d7c65018858e13118af43aa2956e3be0f',previousVideoSha256:'bf5b578ae084992b96b40009d56f75b600d9308857692be26d42c313ba29eecf',previousPngSha256:'28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239',previousFrameCount:846,previousLastEncodedFrame:845,renderRequestId:'44444444-4444-4444-8444-444444444444',preflightAuditId:'55555555-5555-4555-8555-555555555555',universalVersionId:graph.version,universalStreamId:graph.shot,universalReviewRunId:'66666666-6666-4666-8666-666666666666',universalCpuApproved:true,universalHistoricalRenderId:'18fb8b32-b538-40c9-bc83-fb8c79680129',universalGraphJson:JSON.stringify(graph),universalTimingJson:JSON.stringify(timing),universalPackagePlanJson:JSON.stringify(plan)};
 for(const key of ['Graph','Timing','PackagePlan'])p['universal'+key+'Sha256']=digest(p['universal'+key+'Json']);
 return p;
}
