import {createHash} from 'node:crypto';

// Candidate worker adapter. No network, job claim, or render authorization here.
const VIDEO_SHA='facb82054e666f068315b3e694e8a3fa232cbdeea32dfb801cadbe832186e90a';
const PNG_SHA='9eb3c672299b76b18dbfa946effc4604c60c1c4325d2ffdc370f9e7a42ffd063';
export const LEAD_FRAMES=54, FPS=30, SAMPLE_RATE=48000;
const sha=bytes=>createHash('sha256').update(bytes).digest('hex');
export function lockedVideoProbeArgs(source){
 if(typeof source!=='string'||!source)throw Error('EP0072_SHOT03_INVALID_PROBE_PATH');
 return ['-v','error','-count_frames','-select_streams','v:0','-show_entries','stream=codec_type,width,height,r_frame_rate,nb_read_frames','-of','json',source];
}
export function verifyLockedVideo(bytes,probe){
 if(!Buffer.isBuffer(bytes)||bytes.length!==6781914||sha(bytes)!==VIDEO_SHA)
  throw Error('EP0072_SHOT03_LOCKED_VIDEO_SHA_OR_LENGTH_MISMATCH');
 const streams=probe?.streams;
 if(!Array.isArray(streams)||streams.length!==1||streams[0].codec_type!=='video'||streams[0].width!==1920||
  streams[0].height!==1080||streams[0].r_frame_rate!=='30/1'||Number(streams[0].nb_read_frames)!==1594)
  throw Error('EP0072_SHOT03_LOCKED_VIDEO_PROBE_MISMATCH');
}
export function verifyLockedPng(bytes){
 if(!Buffer.isBuffer(bytes)||bytes.length<1024||bytes.length>9000000||sha(bytes)!==PNG_SHA||
  bytes.subarray(0,8).toString('hex')!=='89504e470d0a1a0a'||bytes.readUInt32BE(16)!==1920||bytes.readUInt32BE(20)!==1080)
  throw Error('EP0072_SHOT03_LOCKED_PNG_MISMATCH');
}
// Preserve the original extraction invocation, including PNG codec and single encoder thread.
export function lastFrameArgs(source,output){
 if(!source||!output||source===output)throw Error('EP0072_SHOT03_INVALID_EXTRACTION_PATH');
 return ['-v','error','-i',source,'-map','0:v:0','-vf','select=eq(n\\,1593)','-frames:v','1','-c:v','png','-threads','1',output];
}
export function verifyVoiceBytes(bytes,expectedSha){
 if(!Buffer.isBuffer(bytes)||bytes.length<512||bytes.length>25165824||typeof expectedSha!=='string'||
  !/^[a-f0-9]{64}$/.test(expectedSha)||sha(bytes)!==expectedSha)throw Error('EP0072_SHOT03_APPROVED_AUDIO_SHA_MISMATCH');
}
export function verifyApprovedVoiceProbe(probe,contentType,frames){
 const stream=probe?.streams?.[0],format=probe?.format?.format_name,duration=Number(probe?.format?.duration);
 const supported=contentType==='audio/wav'?format==='wav'&&String(stream?.codec_name).startsWith('pcm_'):
  contentType==='audio/mpeg'&&format==='mp3'&&stream?.codec_name==='mp3';
 const expected=(frames-LEAD_FRAMES)/FPS;
 if(!Number.isInteger(frames)||frames<=LEAD_FRAMES||frames>9054||probe?.streams?.length!==1||stream?.codec_type!=='audio'||
  !supported||!Number.isFinite(duration)||duration<=0||duration>expected+.002||expected-duration>1/FPS+.002)
  throw Error('EP0072_SHOT03_APPROVED_AUDIO_PROBE_MISMATCH');
 return duration;
}
export function muxApprovedVoiceArgs(video,voice,output,frames){
 if(!video||!voice||!output||new Set([video,voice,output]).size!==3||!Number.isInteger(frames)||frames<=LEAD_FRAMES||frames>9054)
  throw Error('EP0072_SHOT03_INVALID_MUX_CONTRACT');
 const leadSamples=LEAD_FRAMES*SAMPLE_RATE/FPS,totalSamples=frames*SAMPLE_RATE/FPS;
 const filter='[1:a:0]aresample=48000,adelay='+leadSamples+'S:all=1,apad=whole_len='+totalSamples+',atrim=end_sample='+totalSamples+'[a]';
 return ['-hide_banner','-loglevel','error','-nostdin','-i',video,'-i',voice,'-filter_complex',filter,
  '-map','0:v:0','-map','[a]','-c:v','copy','-c:a','aac','-b:a','160k','-ar','48000','-movflags','+faststart',output];
}
