import fs from 'node:fs/promises';
import path from 'node:path';
import {createHash} from 'node:crypto';

export const SHOT10_PREDECESSOR_SOURCE=Object.freeze({
  episodeKey:'EP005',shotKey:'SHOT09',packageId:'b6a83708-8549-4ff9-8091-ffabccfc2f4a',
  composition:'EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL',
  sourceCommit:'b45162d77c6cad4781a664ae06202a044013ba8f',width:1920,height:1080,fps:30
});
const UUID=/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}$/i;
const SHA=/^[a-f0-9]{64}$/;
const PNG=Buffer.from([137,80,78,71,13,10,26,10]);

// The lock receipt must be resolved by the authenticated backend from the
// Director-selected render and its private object metadata, never client input.
export function validateShot10Predecessor(locked,requested){
  if(!locked||!requested||locked.status!=='SUCCEEDED'||locked.profile!=='REVIEW'||
      locked.directorCpuApproved!==true||locked.previewOnly!==false||
      !UUID.test(locked.renderId??'')||!SHA.test(locked.videoSha256??'')||
      !Number.isInteger(locked.frameCount)||locked.frameCount<600||locked.frameCount>9000||
      !Number.isInteger(locked.videoBytes)||locked.videoBytes<1024||locked.videoBytes>33554432)
    throw Error('SHOT10_AUTHENTIC_DIRECTOR_SELECTED_SHOT09_RECEIPT_REQUIRED');
  for(const [key,value] of Object.entries(SHOT10_PREDECESSOR_SOURCE)){
    if(locked[key]!==value)throw Error('SHOT10_LOCKED_PREDECESSOR_SOURCE_CHANGED_'+key);
  }
  if(requested.previousRenderId!==locked.renderId||requested.previousSourceCommit!==locked.sourceCommit||
      requested.previousVideoSha256!==locked.videoSha256||requested.previousFrameCount!==locked.frameCount||
      requested.previousLastEncodedFrame!==locked.frameCount-1)
    throw Error('SHOT10_EXACT_PREDECESSOR_LINEAGE_REQUIRED');
  return Object.freeze({renderId:locked.renderId,sha256:locked.videoSha256,videoBytes:locked.videoBytes,
    frameCount:locked.frameCount,lastFrame:locked.frameCount-1});
}

async function readFrame(file){
  const png=await fs.readFile(file);
  if(png.length<10000||png.length>9000000||!png.subarray(0,8).equals(PNG)||
      png.toString('ascii',12,16)!=='IHDR'||png.readUInt32BE(16)!==1920||png.readUInt32BE(20)!==1080)
    throw Error('SHOT10_INVALID_FULL_HD_DECODED_FRAME');
  return png;
}

export async function extractShot10Predecessor({locked,requested,bytes,directory},{captureNative,runProcess}){
  const receipt=validateShot10Predecessor(locked,requested);
  if(!Buffer.isBuffer(bytes)||bytes.length!==receipt.videoBytes||
      createHash('sha256').update(bytes).digest('hex')!==receipt.sha256)
    throw Error('SHOT10_PREDECESSOR_BYTES_OR_SHA_CHANGED');
  const source=path.join(directory,'verified-shot09.mp4');
  const last=path.join(directory,'verified-shot09-last-frame.png');
  await fs.writeFile(source,bytes,{flag:'wx'});
  const probe=await captureNative('ffprobe',['-v','error','-select_streams','v:0','-count_frames',
    '-show_entries','stream=codec_name,nb_read_frames,width,height,r_frame_rate','-of','json',source]);
  const stream=JSON.parse(probe.stdout).streams?.[0];
  if(!stream||stream.codec_name!=='h264'||stream.width!==1920||stream.height!==1080||
      stream.r_frame_rate!=='30/1'||Number(stream.nb_read_frames)!==receipt.frameCount)
    throw Error('SHOT10_PREDECESSOR_ACTUAL_DECODED_FORMAT_OR_FRAME_COUNT_CHANGED');
  await runProcess('ffmpeg',['-hide_banner','-loglevel','error','-xerror','-nostdin','-i',source,
    '-vf','select=eq(n\\,'+receipt.lastFrame+')','-frames:v','1','-fps_mode:v','passthrough','-n',last]);
  const png=await readFrame(last);
  return {...receipt,source,last,previousLastFrameDataUri:'data:image/png;base64,'+png.toString('base64')};
}

export async function verifyShot10EncodedSeam({outputPath,sourcePNG,directory},{captureNative,runProcess}){
  await readFrame(sourcePNG);
  const first=path.join(directory,'shot10-first-encoded-frame.png');
  await runProcess('ffmpeg',['-hide_banner','-loglevel','error','-xerror','-nostdin','-i',outputPath,
    '-vf','select=eq(n\\,0)','-frames:v','1','-fps_mode:v','passthrough','-n',first]);
  await readFrame(first);
  const compare=await captureNative('ffmpeg',['-hide_banner','-i',sourcePNG,'-i',first,
    '-filter_complex','[0:v][1:v]psnr','-f','null','-']);
  const match=compare.stderr.match(/average:(inf|[0-9]+(?:\.[0-9]+)?)(?=\s|$)/i);
  const psnr=match?.[1].toLowerCase()==='inf'?Infinity:Number(match?.[1]);
  if(!(psnr>=34))throw Error('SHOT10_FRAME0_ACTUAL_ENCODED_SEAM_PSNR_FAILED');
  const frames=await captureNative('ffmpeg',['-hide_banner','-loglevel','error','-i',outputPath,
    '-map','0:v:0','-an','-frames:v','30','-f','framemd5','-']);
  const hashes=frames.stdout.split('\n').filter(line=>line.trim()&&!line.startsWith('#'))
    .map(line=>line.split(',').at(-1)?.trim());
  const unique=new Set(hashes).size;
  if(hashes.length!==30||hashes.some(h=>!h||!/^[a-f0-9]{32}$/i.test(h))||unique<5)
    throw Error('SHOT10_FIRST_30_FRAMES_MUST_SHOW_LIVING_MOTION');
  return {psnrDb:psnr===Infinity?'inf':psnr,animatedUniqueFrames:unique,framesChecked:30};
}
