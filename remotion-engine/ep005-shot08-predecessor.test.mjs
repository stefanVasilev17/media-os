import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs/promises';
import os from 'node:os';
import path from 'node:path';
import {createHash} from 'node:crypto';
import {execFile} from 'node:child_process';
import {promisify} from 'node:util';
import {SHOT08_LOCKED_SOURCE,extractShot08LockedPredecessor,verifyShot08EncodedSeam} from './ep005-shot08-predecessor.mjs';
const L=SHOT08_LOCKED_SOURCE;
const call=promisify(execFile);
const native={captureNative:(program,args)=>call(program,args,{timeout:60000,maxBuffer:4*1024*1024}),
  runProcess:(program,args)=>call(program,args,{timeout:60000,maxBuffer:4*1024*1024})};
async function scratch(t){const dir=await fs.mkdtemp(path.join(os.tmpdir(),'ep005-shot08-test-'));t.after(()=>fs.rm(dir,{recursive:true,force:true}));return dir;}

test('locked source rejects wrong version, bytes and SHA before any native process',async t=>{
  const directory=await scratch(t),bytes=Buffer.alloc(L.bytes),expectedSha256=createHash('sha256').update(bytes).digest('hex');
  const input={renderId:L.renderId,sourceCommit:L.commit,bytes,expectedSha256,directory};
  const never={captureNative:()=>assert.fail('native process must not start'),runProcess:()=>assert.fail('native process must not start')};
  for(const bad of [{renderId:'f9c5850d-ee47-4967-9cca-cbb5693646dd'},{sourceCommit:'a53edddb94842aabd3a9d4c4cf2ea9d95dbf2972'},{bytes:Buffer.alloc(1024)},{expectedSha256:'0'.repeat(64)}])
    await assert.rejects(extractShot08LockedPredecessor({...input,...bad},never),/SOURCE_REQUIRED|SHA256_MISMATCH/);
  assert.deepEqual(await fs.readdir(directory),[]);
});

test('synthetic native fixture checks exact decoded frame index and rejects wrong frame count',async t=>{
  const directory=await scratch(t),bytes=Buffer.alloc(L.bytes),expectedSha256=createHash('sha256').update(bytes).digest('hex');
  const input={renderId:L.renderId,sourceCommit:L.commit,bytes,expectedSha256,directory};
  const probe=frames=>({stdout:JSON.stringify({streams:[{codec_name:'h264',width:1920,height:1080,r_frame_rate:'30/1',nb_read_frames:String(frames)}]})});
  await assert.rejects(extractShot08LockedPredecessor(input,{captureNative:async()=>probe(1728),runProcess:()=>assert.fail('wrong count')}),/1730_FRAMES/);
  await fs.unlink(path.join(directory,'verified-shot07-1730-frames.mp4'));
  const png=Buffer.alloc(12000);Buffer.from([137,80,78,71,13,10,26,10]).copy(png);png.write('IHDR',12);png.writeUInt32BE(1920,16);png.writeUInt32BE(1080,20);
  const result=await extractShot08LockedPredecessor(input,{captureNative:async()=>probe(1730),runProcess:async(program,args)=>{
    assert.equal(program,'ffmpeg');assert.ok(args.includes('select=eq(n\\,1729)'));assert.ok(args.includes('-n'));await fs.writeFile(args.at(-1),png);
  }});
  assert.equal(result.sha256,expectedSha256);assert.equal(result.sourceBytes,L.bytes);assert.equal(result.lastFrameBytes,png.length);
  assert.ok(result.previousLastFrameDataUri.startsWith('data:image/png;base64,'));
});

test('actual ffmpeg synthetic motion and seam acceptance; wrong and static opening rejection',async t=>{
  const directory=await scratch(t),moving=path.join(directory,'moving.mp4'),sourcePNG=path.join(directory,'fixture-last.png');
  await native.runProcess('ffmpeg',['-hide_banner','-loglevel','error','-f','lavfi','-i','testsrc2=size=1920x1080:rate=30','-frames:v','30','-c:v','libx264','-preset','ultrafast','-threads','2','-pix_fmt','yuv420p','-y',moving]);
  await native.runProcess('ffmpeg',['-hide_banner','-loglevel','error','-i',moving,'-frames:v','1','-y',sourcePNG]);
  const good=path.join(directory,'good');await fs.mkdir(good);
  const receipt=await verifyShot08EncodedSeam({outputPath:moving,sourcePNG,directory:good},native);
  assert.equal(receipt.framesChecked,30);assert.ok(receipt.animatedUniqueFrames>=5);
  const wrong=path.join(directory,'wrong');await fs.mkdir(wrong);
  const wrongPNG=path.join(directory,'wrong.png');
  await native.runProcess('ffmpeg',['-hide_banner','-loglevel','error','-f','lavfi','-i','testsrc2=size=1920x1080:rate=30','-vf','hflip','-frames:v','1','-y',wrongPNG]);
  await assert.rejects(verifyShot08EncodedSeam({outputPath:moving,sourcePNG:wrongPNG,directory:wrong},native),/SEAM_PSNR_FAILED/);
  const still=path.join(directory,'still.mp4'),stillDir=path.join(directory,'still');await fs.mkdir(stillDir);
  await native.runProcess('ffmpeg',['-hide_banner','-loglevel','error','-loop','1','-framerate','30','-i',sourcePNG,'-frames:v','30','-c:v','libx264','-preset','ultrafast','-threads','2','-crf','0','-pix_fmt','yuv420p','-y',still]);
  const stillPNG=path.join(directory,'still-first.png');await native.runProcess('ffmpeg',['-hide_banner','-loglevel','error','-i',still,'-frames:v','1','-y',stillPNG]);
  await assert.rejects(verifyShot08EncodedSeam({outputPath:still,sourcePNG:stillPNG,directory:stillDir},native),/STATIC_PREDECESSOR_COVER_PROHIBITED/);
});
