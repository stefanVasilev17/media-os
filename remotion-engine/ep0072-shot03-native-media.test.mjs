import {test} from 'node:test';
import assert from 'node:assert/strict';
import {execFileSync} from 'node:child_process';
import {mkdtemp,readFile,rm} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import path from 'node:path';
import {createHash} from 'node:crypto';
import {lastFrameArgs,muxApprovedVoiceArgs,verifyLockedVideo,verifyLockedPng,verifyVoiceBytes,verifyApprovedVoiceProbe,lockedVideoProbeArgs} from './ep0072-shot03-native-media.mjs';
const exec=(bin,args)=>execFileSync(bin,args,{timeout:120000,maxBuffer:16*1024*1024});
const ff=args=>exec('ffmpeg',args);
const hash=b=>createHash('sha256').update(b).digest('hex');
const hashes=b=>b.toString().split('\n').filter(l=>l&&!l.startsWith('#')).map(l=>l.split(',').at(-1).trim());
const rgbHashes=file=>hashes(ff(['-v','error','-i',file,'-map','0:v:0','-an','-vf','format=rgb24','-fps_mode:v','passthrough','-f','framemd5','-']));
test('synthetic or corrupted predecessor cannot enter production validation',()=>{
 assert.throws(()=>verifyLockedVideo(Buffer.alloc(6781914),{}),/SHA_OR_LENGTH/);
 assert.throws(()=>verifyLockedPng(Buffer.alloc(2048)),/PNG_MISMATCH/);
 assert.throws(()=>lastFrameArgs('same','same'));
 assert.throws(()=>muxApprovedVoiceArgs('video','voice','video',114));
 assert.throws(()=>muxApprovedVoiceArgs('video','voice','out',54));
});
test('native FFmpeg extracts exact index 1593 in isolated synthetic fixture',async()=>{
 const dir=await mkdtemp(path.join(tmpdir(),'shot03-frame-fixture-'));
 try{
  const src=path.join(dir,'source.mp4'),out=path.join(dir,'last.png');
  ff(['-v','error','-f','lavfi','-i','testsrc2=size=160x90:rate=30','-frames:v','1594','-c:v','libx264','-preset','ultrafast','-pix_fmt','yuv420p',src]);
  const raw=JSON.parse(exec('ffprobe',lockedVideoProbeArgs(src)));assert.equal(Number(raw.streams[0].nb_read_frames),1594);
  const expected=rgbHashes(src);assert.equal(expected.length,1594);assert.notEqual(expected[1592],expected[1593]);
  ff(lastFrameArgs(src,out));assert.deepEqual(rgbHashes(out),[expected[1593]]);
  assert.throws(()=>verifyLockedPng(Buffer.alloc(2048)));
 }finally{await rm(dir,{recursive:true,force:true});}
});
test('native mux preserves encoded video and exact source voice bytes with 54-frame silence',async()=>{
 const dir=await mkdtemp(path.join(tmpdir(),'shot03-mux-fixture-'));
 try{
  const video=path.join(dir,'video.mp4'),voice=path.join(dir,'voice.wav'),out=path.join(dir,'mux.mp4');
  ff(['-v','error','-f','lavfi','-i','testsrc2=size=320x180:rate=30','-frames:v','114','-c:v','libx264','-preset','ultrafast','-pix_fmt','yuv420p',video]);
  ff(['-v','error','-f','lavfi','-i','sine=frequency=600:sample_rate=48000','-t','2','-c:a','pcm_s16le',voice]);
  const original=await readFile(voice),digest=hash(original);verifyVoiceBytes(original,digest);
  const audioProbe=JSON.parse(exec('ffprobe',['-v','error','-show_entries','stream=codec_name,codec_type:format=duration,format_name','-of','json',voice]));
  assert.equal(verifyApprovedVoiceProbe(audioProbe,'audio/wav',114),2);
  assert.throws(()=>verifyApprovedVoiceProbe(audioProbe,'audio/mpeg',114));assert.throws(()=>verifyApprovedVoiceProbe(audioProbe,'audio/wav',113));
  assert.throws(()=>verifyApprovedVoiceProbe(audioProbe,'audio/wav',116));
  const altered=Buffer.from(original);altered[100]^=1;assert.throws(()=>verifyVoiceBytes(altered,digest));
  ff(muxApprovedVoiceArgs(video,voice,out,114));assert.equal(hash(await readFile(voice)),digest);
  assert.deepEqual(rgbHashes(out),rgbHashes(video));
  const probe=JSON.parse(exec('ffprobe',['-v','error','-count_frames','-show_entries','stream=codec_name,codec_type,r_frame_rate,nb_read_frames:format=duration','-of','json',out]));
  assert.equal(probe.streams[0].codec_name,'h264');assert.equal(probe.streams[0].r_frame_rate,'30/1');assert.equal(Number(probe.streams[0].nb_read_frames),114);
  assert.equal(probe.streams[1].codec_name,'aac');assert.ok(Math.abs(Number(probe.format.duration)-3.8)<.034);
  const pcm=ff(['-v','error','-i',out,'-map','0:a:0','-f','s16le','-ac','1','-ar','48000','-']);
  const peak=(start,end)=>{let p=0;for(let i=start;i<end;i++)p=Math.max(p,Math.abs(pcm.readInt16LE(i*2)));return p;};
  // AAC encoder pre-echo can affect the final codec block before onset; the first 53 frames must remain silent.
  assert.ok(peak(0,53*1600)<20);assert.ok(peak(55*1600,60*1600)>1000);
 }finally{await rm(dir,{recursive:true,force:true});}
});
