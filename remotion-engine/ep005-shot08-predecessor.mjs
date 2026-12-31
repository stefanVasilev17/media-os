import fs from 'node:fs/promises';
import path from 'node:path';
import {createHash} from 'node:crypto';

export const SHOT08_LOCKED_SOURCE=Object.freeze({
  renderId:'c53ac399-d60b-4a1c-aa2e-429c06fd6688',
  commit:'ae4d3cfabad2c6e813b044b1bd4bf3a3c23473f1',
  frames:1730,lastFrame:1729,bytes:6405303,width:1920,height:1080,fps:30
});
const PNG_SIGNATURE=Buffer.from([137,80,78,71,13,10,26,10]);
async function readFrame(file){
  const png=await fs.readFile(file);
  if(png.length<10000||png.length>9000000||!png.subarray(0,8).equals(PNG_SIGNATURE)||
     png.toString('ascii',12,16)!=='IHDR'||png.readUInt32BE(16)!==1920||png.readUInt32BE(20)!==1080)
    throw Error('SHOT08_INVALID_FULL_HD_DECODED_FRAME');
  return png;
}
export async function extractShot08LockedPredecessor({renderId,sourceCommit,bytes,expectedSha256,directory},{captureNative,runProcess}){
  const l=SHOT08_LOCKED_SOURCE;
  if(renderId!==l.renderId||sourceCommit!==l.commit||!Buffer.isBuffer(bytes)||bytes.length!==l.bytes||
     !/^[a-f0-9]{64}$/.test(expectedSha256??''))throw Error('SHOT08_LOCKED_SHOT07_V2_SOURCE_REQUIRED');
  const sha=createHash('sha256').update(bytes).digest('hex');
  if(sha!==expectedSha256)throw Error('SHOT08_PREDECESSOR_ACTUAL_SHA256_MISMATCH');
  const source=path.join(directory,'verified-shot07-1730-frames.mp4');
  const last=path.join(directory,'source-last-real-encoded-frame-1729.png');
  await fs.writeFile(source,bytes,{flag:'wx'});
  const probe=await captureNative('ffprobe',['-v','error','-select_streams','v:0','-count_frames',
    '-show_entries','stream=codec_name,nb_read_frames,width,height,r_frame_rate','-of','json',source]);
  const streams=JSON.parse(probe.stdout).streams;
  const stream=streams?.[0];
  if(!stream||stream.codec_name!=='h264'||stream.width!==l.width||stream.height!==l.height||
     stream.r_frame_rate!=='30/1'||Number(stream.nb_read_frames)!==l.frames)
    throw Error('SHOT08_PREDECESSOR_ACTUAL_1730_FRAMES_OR_FORMAT_CHANGED');
  await runProcess('ffmpeg',['-hide_banner','-loglevel','error','-xerror','-nostdin',
    '-i',source,'-vf','select=eq(n\\,1729)','-frames:v','1','-fps_mode:v','passthrough','-n',last]);
  const png=await readFrame(last);
  return {source,last,sha256:sha,sourceBytes:bytes.length,lastFrameBytes:png.length,
    previousLastFrameDataUri:'data:image/png;base64,'+png.toString('base64')};
}
export async function verifyShot08EncodedSeam({outputPath,sourcePNG,directory},{captureNative,runProcess}){
  await readFrame(sourcePNG);
  const first=path.join(directory,'shot08-first-encoded-frame0.png');
  await runProcess('ffmpeg',['-hide_banner','-loglevel','error','-xerror','-nostdin',
    '-i',outputPath,'-vf','select=eq(n\\,0)','-frames:v','1','-fps_mode:v','passthrough','-n',first]);
  await readFrame(first);
  const actual=await captureNative('ffmpeg',['-hide_banner','-i',sourcePNG,'-i',first,
    '-filter_complex','[0:v][1:v]psnr','-f','null','-']);
  const match=actual.stderr.match(/average:(inf|[0-9]+(?:\.[0-9]+)?)(?=\s|$)/i);
  const psnr=match?.[1].toLowerCase()==='inf'?Infinity:Number(match?.[1]);
  if(!(psnr>=34))throw Error('EP005_SHOT08_FRAME0_ACTUAL_ENCODED_SEAM_PSNR_FAILED');
  const frames=await captureNative('ffmpeg',['-hide_banner','-loglevel','error','-i',outputPath,
    '-map','0:v:0','-an','-frames:v','30','-f','framemd5','-']);
  const hashes=frames.stdout.split('\n').filter(line=>line.trim()&&!line.startsWith('#'))
    .map(line=>line.split(',').at(-1)?.trim());
  const unique=new Set(hashes).size;
  if(hashes.length!==30||hashes.some(h=>!h||!/^[a-f0-9]{32}$/i.test(h))||unique<5)
    throw Error('EP005_SHOT08_FRAME1_TO30_STATIC_PREDECESSOR_COVER_PROHIBITED');
  return {psnrDb:psnr===Infinity?'inf':psnr,animatedUniqueFrames:unique,framesChecked:30};
}
