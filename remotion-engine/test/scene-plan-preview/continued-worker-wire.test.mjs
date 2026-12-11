import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {createHash} from 'node:crypto';
import {validateScenePlanJob,scenePlanCompletionEvidence,scenePlanCompletionHeader,SCENE_PLAN_COMPOSITION} from '../../scene-plan-execution.mjs';
const fixture=JSON.parse(fs.readFileSync(new URL('./continued-production-wire-fixture.json',import.meta.url),'utf8'));
const sha=x=>createHash('sha256').update(x).digest('hex'),commit='a'.repeat(40),id='00000000-0000-4000-8000-000000000001';
const audio=Buffer.alloc(1024,23),video=Buffer.alloc(1024,42);
const build=i=>{const props=structuredClone(fixture.shots[i]);if(i>0)props.predecessorLocks=fixture.shots.slice(1,i+1).map(s=>{const {shotKey,renderId,videoSha256,reviewSha256,planWireSha256}=JSON.parse(s.scenePlanJson).predecessor;return {shotKey,renderId,videoSha256,reviewSha256,planWireSha256};});return {renderId:id,episodeId:null,compositionId:SCENE_PLAN_COMPOSITION,profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:90,inputProps:{...props,packageId:id,renderRequestId:id,auditId:id,expectedSourceCommit:commit,referenceCommit:'24f537d7eab6f819261edb649c41a93d2ce7c844',previewOnly:false,directorCpuApproved:true,prototypeBytesVerified:true,voiceTakeId:id,scriptRevision:1,audioBytes:audio.length,measuredSeconds:'3.000',durationInFrames:90,maximumFrames:90,sourceSha256:'c'.repeat(64),previewSha256:'d'.repeat(64),scenePlanSha256:sha(props.scenePlanJson),catalogSha256:'e'.repeat(64),referenceDependencySha256:'f'.repeat(64),narrationSha256:'1'.repeat(64),audioSha256:sha(audio),alignmentMetadataSha256:'2'.repeat(64),candidatePrototypeSha256s:['1'.repeat(64),'2'.repeat(64),'3'.repeat(64)],selectedPrototypeSha256:'2'.repeat(64)}};};
const verify=j=>validateScenePlanJob(j,commit,SCENE_PLAN_COMPOSITION);
const alter=mutate=>{const j=build(1),w=JSON.parse(j.inputProps.scenePlanJson);mutate(w);j.inputProps.scenePlanJson=JSON.stringify(w);j.inputProps.scenePlanSha256=sha(j.inputProps.scenePlanJson);return j;};
for(let i=0;i<3;i++)test('actual worker parser accepts exact Java wire '+(i+1),()=>assert.equal(verify(build(i)).seconds,3));
for(const [name,mutate] of [
 ['changed predecessor video identity',w=>w.predecessor.videoSha256='4'.repeat(64)],['changed predecessor plan fingerprint',w=>w.predecessor.plan.fingerprint='4'.repeat(64)],['wrong digest',w=>w.predecessorStateSha256='4'.repeat(64)],['wrong previous shot',w=>w.predecessor.shotKey='SHOT02'],['phase tamper',w=>w.predecessor.phaseOffset=1],['unknown field',w=>w.override=true],['moving a locked node',w=>w.plan.nodes[0].centerX+=10],['changed prior geometry',w=>w.predecessor.plan.nodes[0].label='Fake'],['missing predecessor flow',w=>w.plan.flows.shift()],['new element at seam',w=>w.plan.nodes[2].revealStart=0]
])test('recomputed outer SHA still rejects '+name,()=>assert.throws(()=>verify(alter(mutate))));
test('V1 remains restricted to SHOT01',()=>{let j=build(0);j.inputProps.shotKey='SHOT02';assert.throws(()=>verify(j));});
test('scope downgrade rejected',()=>{let j=build(1);j.inputProps.scope='ADMITTED_SCENE_PLAN_V1';assert.throws(()=>verify(j));});
test('stale outer wire hash rejected',()=>{let j=build(1);j.inputProps.scenePlanJson+=' ';assert.throws(()=>verify(j));});
test('no CPU consent rejected',()=>{let j=build(1);j.inputProps.directorCpuApproved=false;assert.throws(()=>verify(j));});
test('protected EP007 rejected',()=>{let j=build(1);j.inputProps.episodeKey='EP007';assert.throws(()=>verify(j));});
test('existing receipt binds complete V2 wire and exact MP4 bytes',()=>{let j=build(1);verify(j);const probe={streams:[{codec_type:'video',codec_name:'h264',width:1920,height:1080,r_frame_rate:'30/1',nb_read_frames:'90',duration:'3.0',start_time:'0.0'},{codec_type:'audio',codec_name:'aac',sample_rate:'48000',duration:'3.0',start_time:'0.0'}]};const e=scenePlanCompletionEvidence(j,probe,video,3);assert.equal(e.planWireSha256,sha(j.inputProps.scenePlanJson));assert.notEqual(e.planWireSha256,sha(JSON.stringify(JSON.parse(j.inputProps.scenePlanJson).plan)));assert.deepEqual(JSON.parse(Buffer.from(scenePlanCompletionHeader(e,video),'base64url').toString('utf8')),e);});
