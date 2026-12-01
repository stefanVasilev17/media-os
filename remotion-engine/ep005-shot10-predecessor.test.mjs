import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {createHash} from 'node:crypto';
import {execFile} from 'node:child_process';
import {promisify} from 'node:util';
import {SHOT10_PREDECESSOR_SOURCE as source,validateShot10Predecessor,extractShot10Predecessor,verifyShot10EncodedSeam} from './ep005-shot10-predecessor.mjs';
const call=promisify(execFile);
const native={captureNative:(program,args)=>call(program,args,{timeout:60000,maxBuffer:4*1024*1024}),
  runProcess:(program,args)=>call(program,args,{timeout:60000,maxBuffer:4*1024*1024})};
const hash=bytes=>createHash('sha256').update(bytes).digest('hex');
function fixture(bytes=Buffer.alloc(1024),frameCount=600){
  const locked={...source,renderId:'00000000-0000-4000-8000-000000000001',status:'SUCCEEDED',profile:'REVIEW',
    directorCpuApproved:true,previewOnly:false,frameCount,videoBytes:bytes.length,videoSha256:hash(bytes)};
  const requested={previousRenderId:locked.renderId,previousSourceCommit:locked.sourceCommit,
    previousFrameCount:locked.frameCount,previousLastEncodedFrame:locked.frameCount-1,previousVideoSha256:locked.videoSha256};
  return {locked,requested,bytes};
}
async function scratch(t){const dir=await fs.mkdtemp(path.join(os.tmpdir(),'shot10-test-'));t.after(()=>fs.rm(dir,{recursive:true,force:true}));return dir;}

test('last encoded frame is derived from the exact selected receipt, not estimated',()=>{
  for(const count of [600,1730,9000]){const {locked,requested}=fixture(undefined,count);assert.equal(validateShot10Predecessor(locked,requested).lastFrame,count-1);}
});
test('reject mismatched receipt, selected render, source, frame, profile and unauthorized inputs',()=>{
  const {locked,requested}=fixture();
  for(const bad of [{status:'RUNNING'},{profile:'DRAFT'},{directorCpuApproved:false},{previewOnly:true},
    {sourceCommit:'a'.repeat(40)},{packageId:'other'},{composition:'other'},{frameCount:599},{videoBytes:33554433},{videoSha256:'unknown'}])
    assert.throws(()=>validateShot10Predecessor({...locked,...bad},requested));
  for(const bad of [{previousRenderId:'00000000-0000-4000-8000-000000000002'},
    {previousLastEncodedFrame:600},{previousVideoSha256:'a'.repeat(64)},{previousSourceCommit:'a'.repeat(40)},{previousFrameCount:601}])
    assert.throws(()=>validateShot10Predecessor(locked,{...requested,...bad}),/LINEAGE/);
});
test('reject corrupt source before decoding or writing',async t=>{
  const directory=await scratch(t),input=fixture();
  await assert.rejects(extractShot10Predecessor({...input,bytes:Buffer.alloc(1024,1),directory},
    {captureNative:()=>assert.fail('native process must not start'),runProcess:()=>assert.fail('native process must not start')}),/BYTES_OR_SHA/);
  assert.deepEqual(await fs.readdir(directory),[]);
});
test('actual ffmpeg synthetic predecessor checks frame count and decodes final 1080p frame',async t=>{
  const directory=await scratch(t),video=path.join(directory,'fixture.mp4');
  await native.runProcess('ffmpeg',['-hide_banner','-loglevel','error','-f','lavfi','-i','testsrc2=size=1920x1080:rate=30',
    '-frames:v','600','-c:v','libx264','-preset','ultrafast','-crf','30','-threads','2','-pix_fmt','yuv420p','-y',video]);
  const bytes=await fs.readFile(video),wrong=path.join(directory,'wrong');await fs.mkdir(wrong);
  await assert.rejects(extractShot10Predecessor({...fixture(bytes,601),directory:wrong},native),/FRAME_COUNT_CHANGED/);
  const good=path.join(directory,'good');await fs.mkdir(good);
  const result=await extractShot10Predecessor({...fixture(bytes),directory:good},native);
  assert.equal(result.lastFrame,599);assert.equal(result.sha256,hash(bytes));
  const png=await fs.readFile(result.last);assert.equal(png.readUInt32BE(16),1920);assert.equal(png.readUInt32BE(20),1080);
});
test('actual ffmpeg synthetic seam rejects wrong first frame and frozen opening',async t=>{
  const directory=await scratch(t),moving=path.join(directory,'moving.mp4'),first=path.join(directory,'first.png');
  await native.runProcess('ffmpeg',['-hide_banner','-loglevel','error','-f','lavfi','-i','testsrc2=size=1920x1080:rate=30',
    '-frames:v','30','-c:v','libx264','-preset','ultrafast','-threads','2','-pix_fmt','yuv420p','-y',moving]);
  await native.runProcess('ffmpeg',['-hide_banner','-loglevel','error','-i',moving,'-frames:v','1','-y',first]);
  const good=path.join(directory,'good');await fs.mkdir(good);
  const receipt=await verifyShot10EncodedSeam({outputPath:moving,sourcePNG:first,directory:good},native);
  assert.equal(receipt.framesChecked,30);assert.ok(receipt.animatedUniqueFrames>=5);
  const wrong=path.join(directory,'wrong.png'),wrongDir=path.join(directory,'wrong');await fs.mkdir(wrongDir);
  await native.runProcess('ffmpeg',['-hide_banner','-loglevel','error','-i',first,'-vf','hflip','-frames:v','1','-y',wrong]);
  await assert.rejects(verifyShot10EncodedSeam({outputPath:moving,sourcePNG:wrong,directory:wrongDir},native),/PSNR_FAILED/);
  const still=path.join(directory,'still.mp4'),stillDir=path.join(directory,'still');await fs.mkdir(stillDir);
  await native.runProcess('ffmpeg',['-hide_banner','-loglevel','error','-loop','1','-framerate','30','-i',first,
    '-frames:v','30','-c:v','libx264','-preset','ultrafast','-threads','2','-crf','0','-pix_fmt','yuv420p','-y',still]);
  await assert.rejects(verifyShot10EncodedSeam({outputPath:still,sourcePNG:first,directory:stillDir},native),/LIVING_MOTION/);
});
