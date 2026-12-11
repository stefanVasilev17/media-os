import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {createHash} from 'node:crypto';
import {execFile} from 'node:child_process';
import {promisify} from 'node:util';
import {validateScenePlanJob,prepareScenePlanVoice,muxScenePlanVoice,scenePlanCompletionHeader,SCENE_PLAN_COMPOSITION} from '../../scene-plan-execution.mjs';
const fixture=JSON.parse(await fs.readFile(new URL('./continued-production-wire-fixture.json',import.meta.url),'utf8'));
const sha=x=>createHash('sha256').update(x).digest('hex'),commit='a'.repeat(40),id='00000000-0000-4000-8000-000000000001';
// Real, deterministic 3-second PCM WAV; no external provider or production media.
function wav(){const samples=48000*3,bytes=Buffer.alloc(44+samples*2);bytes.write('RIFF',0);bytes.writeUInt32LE(bytes.length-8,4);bytes.write('WAVEfmt ',8);bytes.writeUInt32LE(16,16);bytes.writeUInt16LE(1,20);bytes.writeUInt16LE(1,22);bytes.writeUInt32LE(48000,24);bytes.writeUInt32LE(96000,28);bytes.writeUInt16LE(2,32);bytes.writeUInt16LE(16,34);bytes.write('data',36);bytes.writeUInt32LE(samples*2,40);return bytes;}
const audio=wav(),videoId='00000000-0000-4000-8000-000000000007';
function build(i){const p=structuredClone(fixture.shots[i]);if(i>0)p.predecessorLocks=fixture.shots.slice(1,i+1).map(s=>{const {shotKey,renderId,videoSha256,reviewSha256,planWireSha256}=JSON.parse(s.scenePlanJson).predecessor;return {shotKey,renderId,videoSha256,reviewSha256,planWireSha256};});return {renderId:videoId,episodeId:null,compositionId:SCENE_PLAN_COMPOSITION,profile:'REVIEW',width:1920,height:1080,fps:30,durationInFrames:90,inputProps:{...p,packageId:id,renderRequestId:id,auditId:id,expectedSourceCommit:commit,referenceCommit:'24f537d7eab6f819261edb649c41a93d2ce7c844',previewOnly:false,directorCpuApproved:true,prototypeBytesVerified:true,voiceTakeId:id,scriptRevision:1,audioBytes:audio.length,measuredSeconds:'3.000',durationInFrames:90,maximumFrames:90,sourceSha256:'c'.repeat(64),previewSha256:'d'.repeat(64),scenePlanSha256:sha(p.scenePlanJson),catalogSha256:'e'.repeat(64),referenceDependencySha256:'f'.repeat(64),narrationSha256:'1'.repeat(64),audioSha256:sha(audio),alignmentMetadataSha256:'2'.repeat(64),candidatePrototypeSha256s:['1'.repeat(64),'2'.repeat(64),'3'.repeat(64)],selectedPrototypeSha256:'2'.repeat(64)}};}
const verify=j=>validateScenePlanJob(j,commit,SCENE_PLAN_COMPOSITION);
for(const i of [1,2])test(`V2 SHOT0${i+1} accepts the exact compact admission prefix`,()=>assert.equal(verify(build(i)).seconds,3));
for(const [name,mutate] of [
 ['missing prefix',p=>delete p.predecessorLocks],['truncated prefix',p=>p.predecessorLocks.pop()],['duplicate render',p=>p.predecessorLocks[1].renderId=p.predecessorLocks[0].renderId],['reordered locks',p=>p.predecessorLocks.reverse()],['changed last review',p=>p.predecessorLocks[1].reviewSha256='0'.repeat(64)],['changed last plan wire',p=>p.predecessorLocks[1].planWireSha256='0'.repeat(64)],['changed last video',p=>p.predecessorLocks[1].videoSha256='0'.repeat(64)],['extra fields',p=>p.predecessorLocks[0].fake=true],['bad earlier hash',p=>p.predecessorLocks[0].videoSha256='invalid']
])test(`reject ${name}`,()=>{let j=build(2);mutate(j.inputProps);assert.throws(()=>verify(j),/ADMISSION_/);});
test('V1 does not accept a continuation prefix',()=>{let j=build(0);j.inputProps.predecessorLocks=[];assert.throws(()=>verify(j),/UNEXPECTED_V1_PREFIX/);});
test('invalid prefix stops actual worker before requesting audio',async()=>{let j=build(1),calls=0;delete j.inputProps.predecessorLocks;await assert.rejects(prepareScenePlanVoice(j,commit,SCENE_PLAN_COMPOSITION,async()=>{calls++;throw Error('must not fetch')}),/ADMISSION_PREFIX_COUNT/);assert.equal(calls,0);});
test('actual V2 worker prepares exact voice, muxes synthetic H264 and binds receipt to complete wire',async()=>{
 let folder=await fs.mkdtemp(path.join(os.tmpdir(),'mediaos-v2-write-test-')),prepared;const j=build(2),file=path.join(folder,'video.mp4');let calls=0;
 const fetchVoice=async render=>{assert.equal(render,videoId);calls++;return new Response(audio,{headers:{'content-length':String(audio.length),'content-type':'audio/wav'}});};
 try{await promisify(execFile)('ffmpeg',['-hide_banner','-loglevel','error','-nostdin','-f','lavfi','-i','color=c=black:s=1920x1080:r=30','-frames:v','90','-c:v','libx264','-preset','ultrafast','-pix_fmt','yuv420p','-y',file],{timeout:30000});prepared=await prepareScenePlanVoice(j,commit,SCENE_PLAN_COMPOSITION,fetchVoice);let receipt=await muxScenePlanVoice(j,file,prepared,fetchVoice);let result=await fs.readFile(file);assert.equal(calls,2);assert.equal(receipt.planWireSha256,sha(j.inputProps.scenePlanJson));assert.equal(receipt.videoSha256,sha(result));assert.equal(receipt.audioSha256,sha(audio));assert.equal(receipt.frames,90);assert.equal(receipt.audioSampleRate,48000);assert.deepEqual(JSON.parse(Buffer.from(scenePlanCompletionHeader(receipt,result),'base64url').toString('utf8')),receipt);console.log('V2_SYNTHETIC_MUX_RECEIPT',JSON.stringify({frames:receipt.frames,bytes:result.length,videoSha256:receipt.videoSha256,wireSha256:receipt.planWireSha256,audioSha256:receipt.audioSha256}));}
 finally{if(prepared)await fs.rm(prepared.scratch,{recursive:true,force:true});await fs.rm(folder,{recursive:true,force:true});}
});
