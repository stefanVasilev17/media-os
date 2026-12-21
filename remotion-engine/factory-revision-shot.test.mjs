import {strict as assert} from 'node:assert';
import {createHash} from 'node:crypto';
import {test} from 'node:test';
import {readFileSync} from 'node:fs';
import {FACTORY_REVISION_SHOT,PREMIUM_SHAPES,revisionBeatAtFrame,revisionTimeline} from './src/factory/revision-shot-contract.mjs';
import {verifyRevisionVoiceBytes,verifyRevisionVoiceProbe,decodeLockedRsaVoice} from './factory-revision-audio.mjs';
import {validateRevisionRenderJob} from './revision-worker-preflight.mjs';

const box={shape:'box',x:1,y:2,z:3,color:'#27dce7'};
const sphere={shape:'sphere',x:-2,y:0,z:0,color:'#ffd078'};
const props={episodeKey:'EP009',shotKey:'SHOT99',durationInFrames:48,verifiedCues:[
  {beatId:'b',anchor:'storage',startFrame:25,endFrame:35},
  {beatId:'a',anchor:'request',startFrame:5,endFrame:20},
],nativeBeats:[{anchor:'storage',objects:[sphere]},{anchor:'request',objects:[box]}]};

test('revision objects appear at their matched cues and hold through spoken pauses',()=>{
  const timeline=revisionTimeline(props);
  assert.deepEqual(timeline.map(({startFrame,endFrame})=>[startFrame,endFrame]),[[5,20],[25,35]]);
  assert.equal(revisionBeatAtFrame(timeline,4),null);
  assert.equal(revisionBeatAtFrame(timeline,5).beat.objects[0],box);
  assert.equal(revisionBeatAtFrame(timeline,24).beat.objects[0],box);
  assert.equal(revisionBeatAtFrame(timeline,25).beat.objects[0],sphere);
  assert.equal(revisionBeatAtFrame(timeline,47).scale,1);
  assert.equal(revisionBeatAtFrame(timeline,25).scale,0.83);
});

test('rejects protected episodes, missing or ambiguous cues, and invalid geometry',()=>{
  assert.doesNotThrow(()=>revisionTimeline({...props,episodeKey:'EP999',shotKey:'SHOT01'}));
  for (const episodeKey of ['EP008','EP0072','EP1000'])
    assert.throws(()=>revisionTimeline({...props,episodeKey}),/EPISODE_OR_SHOT_INVALID/);
  assert.throws(()=>revisionTimeline({...props,shotKey:'SHOT00'}),/EPISODE_OR_SHOT_INVALID/);
  assert.throws(()=>revisionTimeline({...props,verifiedCues:props.verifiedCues.slice(1)}),/MISSING_VERIFIED_CUE/);
  assert.throws(()=>revisionTimeline({...props,verifiedCues:[...props.verifiedCues,props.verifiedCues[0]]}),/AMBIGUOUS/);
  assert.throws(()=>revisionTimeline({...props,durationInFrames:10}),/CUE_INVALID/);
  assert.throws(()=>revisionTimeline({...props,nativeBeats:[{anchor:'request',objects:[{...box,x:Infinity}]}]}),/OBJECT_INVALID/);
});

test('revision voice must match the pinned bytes and be linear PCM WAV of the declared length',()=>{
  const audio=Buffer.alloc(100);
  audio.write('RIFF',0); audio.write('WAVE',8);
  const sha=createHash('sha256').update(audio).digest('hex');
  verifyRevisionVoiceBytes('audio/wav; charset=binary',audio,sha);
  assert.throws(()=>verifyRevisionVoiceBytes('audio/wav',audio,'0'.repeat(64)),/SHA256_MISMATCH/);
  assert.throws(()=>verifyRevisionVoiceBytes('audio/wav',audio,undefined),/SHA256_REQUIRED/);
  assert.throws(()=>verifyRevisionVoiceBytes('audio/mpeg',audio,sha),/MUST_BE_PCM_WAV/);
  assert.throws(()=>verifyRevisionVoiceBytes('audio/wav',Buffer.alloc(100),sha),/MUST_BE_PCM_WAV/);
  const probe={format:{format_name:'wav'},streams:[{codec_type:'audio',codec_name:'pcm_s16le',duration:'1.58'}]};
  verifyRevisionVoiceProbe(probe,48);
  for (const codec_name of ['mp3','adpcm_ima_wav','pcm_mulaw'])
    assert.throws(()=>verifyRevisionVoiceProbe({...probe,streams:[{...probe.streams[0],codec_name}]},48),/MUST_BE_PCM_WAV/);
  assert.throws(()=>verifyRevisionVoiceProbe(probe,60),/DURATION_MISMATCH/);
});

test('revision worker preflight preserves source attestation and output format',()=>{
  const sha='a'.repeat(40);
  const job={compositionId:FACTORY_REVISION_SHOT,width:1920,height:1080,fps:30,durationInFrames:48,
    inputProps:{...props,expectedSourceCommit:sha}};
  assert.ok(validateRevisionRenderJob(job,sha));
  assert.throws(()=>validateRevisionRenderJob(job,'b'.repeat(40)),/WORKER_SHA_NOT_PINNED/);
  assert.throws(()=>validateRevisionRenderJob({...job,width:1280},sha),/REQUIRES_1920X1080_30FPS/);
  assert.throws(()=>validateRevisionRenderJob({...job,durationInFrames:49},sha),/FRAME_MISMATCH/);
});


test('all declared premium IDs correspond to the real V4 model registry',()=>{
  const geometry=readFileSync(new URL('./src/cinematic-v4/geometry.ts',import.meta.url),'utf8');
  const registry=[...geometry.matchAll(/^  '([^']+@\d+)':/gm)].map(m=>m[1]);
  assert.deepEqual([...PREMIUM_SHAPES].sort(),registry.sort());
});

test('premium states and camera zoom remain bounded and cue-driven',()=>{
  const asset={shape:'bank-issuer@1',x:0,y:0,z:0,color:'#27dce7',state:'quiet',scale:.7,yaw:.3};
  const next={...asset,state:'active'};
  const premium={...props,nativeBeats:[{anchor:'request',objects:[asset],cameraZoom:1},{anchor:'storage',objects:[next],cameraZoom:1.08}]};
  const timeline=revisionTimeline(premium);
  assert.equal(revisionBeatAtFrame(timeline,24).beat.objects[0].state,'quiet');
  assert.equal(revisionBeatAtFrame(timeline,25).zoom,1);
  assert.equal(revisionBeatAtFrame(timeline,35).zoom,1.08);
  assert.equal(revisionBeatAtFrame(timeline,35).phase,1);
  for(const invalid of [{...asset,shape:'../../evil'},{...asset,state:'verified'},{...asset,scale:3},{...asset,yaw:4},{...asset,x:6},{...asset,code:'anything'}])
    assert.throws(()=>revisionTimeline({...premium,nativeBeats:[{anchor:'request',objects:[invalid]}]}),/OBJECT_INVALID/);
  assert.throws(()=>revisionTimeline({...premium,nativeBeats:[{anchor:'request',objects:[asset],cameraZoom:4}]}),/BEAT_INVALID/);
});

test('RSA historical admission is exact package SHOT06, not a general legacy bypass',()=>{
  const rsa={...props,episodeKey:'EP007',shotKey:'SHOT06',packageSceneRevision:true,
    packageId:'11111111-2222-3333-4444-555555555555',
    sourceSha256:'7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104'};
  assert.doesNotThrow(()=>revisionTimeline(rsa));
  for (const invalid of [{...rsa,shotKey:'SHOT05'},{...rsa,episodeKey:'EP008'},
    {...rsa,sourceSha256:'0'.repeat(64)},{...rsa,packageId:'wrong'},
    {...rsa,packageSceneRevision:false},{...rsa,episodeKey:'EP009'}])
    assert.throws(()=>revisionTimeline(invalid),/EPISODE_OR_SHOT_INVALID/);
});

test('RSA render worker requires exact predecessor and selected audio proof, never client-supplied frame',()=>{
  const sha='a'.repeat(40),uuid='11111111-2222-3333-4444-555555555555';
  const rsa={...props,episodeKey:'EP007',shotKey:'SHOT06',packageSceneRevision:true,packageId:uuid,
    sourceSha256:'7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104',
    previousRenderId:uuid,voiceTakeId:uuid,previousVideoSha256:'a'.repeat(64),audioSha256:'b'.repeat(64),
    inputFingerprint:'c'.repeat(64),previousSourceCommit:'b20d9386b269049c673ac2051236d3ccc13f55f8',
    previousFrameCount:900,previousLastEncodedFrame:899,directorCpuApproved:true,previewOnly:false,expectedSourceCommit:sha};
  const job={compositionId:FACTORY_REVISION_SHOT,width:1920,height:1080,fps:30,durationInFrames:48,inputProps:rsa};
  assert.ok(validateRevisionRenderJob(job,sha));
  for (const patch of [{previousFrameCount:89},{previousLastEncodedFrame:900},{previousVideoSha256:'bad'},
    {voiceTakeId:null},{directorCpuApproved:false},{previousSourceCommit:'b'.repeat(40)}])
    assert.throws(()=>validateRevisionRenderJob({...job,inputProps:{...rsa,...patch}},sha),/PACKAGE_REVISION_SIGNED_INPUTS_REQUIRED/);
  assert.throws(()=>validateRevisionRenderJob({...job,inputProps:{...rsa,previousLastFrameDataUri:'data:image/png;base64,abc'}},sha),/WORKER_DERIVED/);
});


test('only exact historical RSA package decodes pinned original MP3, native strict PCM is unchanged',async()=>{
  const {execFileSync}=await import('node:child_process');
  const {mkdtemp,readFile,rm}=await import('node:fs/promises');
  const {join}=await import('node:path');
  const {tmpdir}=await import('node:os');
  const dir=await mkdtemp(join(tmpdir(),'rsa-voice-test-'));
  try {
    const original=join(dir,'original.mp3'),output=join(dir,'decoded.wav');
    execFileSync('ffmpeg',['-v','error','-f','lavfi','-i','sine=frequency=440:sample_rate=44100:duration=1','-c:a','libmp3lame',original]);
    const audio=await readFile(original),audioSha256=createHash('sha256').update(audio).digest('hex');
    const rsa={episodeKey:'EP007',shotKey:'SHOT06',packageSceneRevision:true,
      sourceSha256:'7a57d14b7ac3ef7eafbbc06eafca4700a48231245648887806a72ad392bd9104',audioSha256};
    await decodeLockedRsaVoice('audio/mpeg',audio,rsa,output);
    const probe=JSON.parse(execFileSync('ffprobe',['-v','error','-show_streams','-show_format','-of','json',output]));
    verifyRevisionVoiceProbe(probe,30);
    assert.deepEqual(await readFile(original),audio);
    await assert.rejects(decodeLockedRsaVoice('audio/mpeg',audio,{...rsa,audioSha256:'0'.repeat(64)},join(dir,'wrong.wav')),/SHA256_MISMATCH/);
    await assert.rejects(decodeLockedRsaVoice('audio/mpeg',audio,{...rsa,shotKey:'SHOT05'},join(dir,'other.wav')),/MUST_BE_PCM_WAV/);
    await assert.rejects(decodeLockedRsaVoice('audio/mpeg',audio,{...rsa,episodeKey:'EP009'},join(dir,'native.wav')),/MUST_BE_PCM_WAV/);
    await assert.rejects(decodeLockedRsaVoice('audio/mpeg',audio,{...rsa,sourceSha256:'0'.repeat(64)},join(dir,'source.wav')),/MUST_BE_PCM_WAV/);
  } finally {await rm(dir,{recursive:true,force:true});}
});
