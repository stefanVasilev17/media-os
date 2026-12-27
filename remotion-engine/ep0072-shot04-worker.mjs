import fs from 'node:fs/promises';
import {createHash} from 'node:crypto';
import {hasPackageGraph,verifyPackageV8Render} from './package-v8-render-contract.mjs';
import path from 'node:path';
import {COMPOSITION} from './src/components/architectural-thinking/EP0072Shot04Composition.mjs';
import {lockedVideoProbeArgs,verifyLockedVideo,verifyLockedPng,lastFrameArgs,verifyVoiceBytes,verifyApprovedVoiceProbe,muxApprovedVoiceArgs} from './ep0072-shot04-native-media.mjs';
export {COMPOSITION};
const PACKAGE='9dac04aa-6177-4a24-8f82-3b76d9242c68',SOURCE='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b',NARRATION='ac26a52d1c64429f04a5108a1d82930bd4d17c66ada4bc7f941a470ab38dc762';
const PREVIOUS='78328b4d-6d3f-48e9-8ea9-5dc4beb86500',PREVIOUS_COMMIT='201ae58d7c65018858e13118af43aa2956e3be0f',VIDEO='bf5b578ae084992b96b40009d56f75b600d9308857692be26d42c313ba29eecf',PNG='28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239';
const UUID=/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/;
export function validateShot04Job(job,p,source){
 const frames=Number(job?.durationInFrames),keys=Array.from({length:6},(_,i)=>'SHOT04-B0'+(i+1));
 if(job?.compositionId!==COMPOSITION||job.profile!=='REVIEW'||!UUID.test(job.renderId)||Number(job.fps)!==30||Number(job.width)!==1920||Number(job.height)!==1080||
 !Number.isInteger(frames)||frames<=54||frames>9054||!p||p.durationInFrames!==frames||p.audioOffsetFrames!==54||
 p.episodeKey!=='EP0072'||p.shotKey!=='SHOT04'||p.packageId!==PACKAGE||p.sourceSha256!==SOURCE||p.narrationSha256!==NARRATION||p.visualContract!=='CHALLENGE-PROOF-V1'||
 p.renderPurpose!=='DIRECTOR_REVIEW'||p.directorCpuApproved!==true||p.previewOnly!==false||!UUID.test(p.voiceTakeId)||!UUID.test(p.renderRequestId)||!UUID.test(p.preflightAuditId)||
 !/^[a-f0-9]{40}$/.test(source)||p.expectedSourceCommit!==source||!/^[a-f0-9]{64}$/.test(p.audioSha256)||
 p.previousRenderId!==PREVIOUS||p.previousSourceCommit!==PREVIOUS_COMMIT||p.previousVideoSha256!==VIDEO||p.previousPngSha256!==PNG||p.previousFrameCount!==846||p.previousLastEncodedFrame!==845||
 !p.cueFrames||Object.keys(p.cueFrames).length!==6||!keys.every((k,i)=>Number.isInteger(p.cueFrames[k])&&p.cueFrames[k]>=54&&p.cueFrames[k]<frames&&(i===0||p.cueFrames[k]>p.cueFrames[keys[i-1]])))
 throw Error('EP0072_SHOT04_EXACT_APPROVED_JOB_REQUIRED');
 if(hasPackageGraph(p))verifyPackageV8Render(p,value=>createHash('sha256').update(value,'utf8').digest('hex'));
 return frames;
}
async function body(response,min,max,code){
 if(!response.ok)throw Error(code+'_HTTP_'+response.status);
 const length=Number(response.headers.get('content-length')||0);
 if(length>max)throw Error(code+'_SIZE');
 const bytes=Buffer.from(await response.arrayBuffer());
 if(bytes.length<min||bytes.length>max)throw Error(code+'_SIZE');
 return bytes;
}
export async function prepareShot04(job,p,source,dir,tools){
 const frames=validateShot04Job(job,p,source);
 const video=path.join(dir,'locked-shot03.mp4'),last=path.join(dir,'frame845.png');
 const previous=await tools.get('ep0072-shot04-previous-video');
 const bytes=await body(previous,2044877,2044877,'EP0072_SHOT04_PREDECESSOR');
 await fs.writeFile(video,bytes,{flag:'wx'});
 verifyLockedVideo(bytes,JSON.parse((await tools.capture('ffprobe',lockedVideoProbeArgs(video))).stdout));
 await tools.run('ffmpeg',lastFrameArgs(video,last));
 const png=await fs.readFile(last);verifyLockedPng(png);
 const response=await tools.get('ep0072-shot04-selected-voice');
 const voice=await body(response,512,25165824,'EP0072_SHOT04_APPROVED_VOICE');verifyVoiceBytes(voice,p.audioSha256);
 const type=String(response.headers.get('content-type')||'').split(';',1)[0].trim().toLowerCase();
 if(type!=='audio/mpeg'&&type!=='audio/wav')throw Error('EP0072_SHOT04_APPROVED_AUDIO_TYPE');
 const audio=path.join(dir,type==='audio/mpeg'?'approved.mp3':'approved.wav');
 await fs.writeFile(audio,voice,{flag:'wx'});
 const probe=JSON.parse((await tools.capture('ffprobe',['-v','error','-show_entries','format=duration,format_name:stream=codec_type,codec_name','-of','json',audio])).stdout);
 verifyApprovedVoiceProbe(probe,type,frames);
 p.previousLastFrameDataUri='data:image/png;base64,'+png.toString('base64');
 return {last,audio,frames};
}
export async function finishShot04(job,p,source,output,prepared,dir,tools){
 const frames=validateShot04Job(job,p,source);
 if(!prepared||prepared.frames!==frames)throw Error('EP0072_SHOT04_PRECPU_PROOF_MISSING');
 verifyVoiceBytes(await fs.readFile(prepared.audio),p.audioSha256);
 const mux=path.join(dir,'final-review.mp4');
 await tools.run('ffmpeg',muxApprovedVoiceArgs(output,prepared.audio,mux,frames));
 const info=JSON.parse((await tools.capture('ffprobe',['-v','error','-count_frames','-show_entries','stream=codec_type,codec_name,width,height,r_frame_rate,nb_read_frames:format=duration','-of','json',mux])).stdout);
 const v=info.streams?.find(s=>s.codec_type==='video'),a=info.streams?.find(s=>s.codec_type==='audio');
 if(info.streams?.length!==2||v?.codec_name!=='h264'||v.width!==1920||v.height!==1080||v.r_frame_rate!=='30/1'||Number(v.nb_read_frames)!==frames||a?.codec_name!=='aac'||Math.abs(Number(info.format?.duration)-frames/30)>.08)
 throw Error('EP0072_SHOT04_FINAL_NATIVE_FORMAT_MISMATCH');
 for(const index of [0,17]){
  const frame=path.join(dir,'encoded-'+index+'.png');
  await tools.run('ffmpeg',['-v','error','-i',mux,'-map','0:v:0','-vf','select=eq(n\\,'+index+')','-frames:v','1','-c:v','png','-threads','1',frame]);
  const result=await tools.capture('ffmpeg',['-hide_banner','-i',prepared.last,'-i',frame,'-filter_complex','[0:v][1:v]psnr','-f','null','-']);
  const match=result.stderr.match(/average:(inf|[0-9.]+)/),psnr=match?.[1]==='inf'?Infinity:Number(match?.[1]);
  if(!(psnr>=34))throw Error('EP0072_SHOT04_ENCODED_SEAM_OR_HOLD_MISMATCH_'+index);
 }
 const motion=await tools.capture('ffmpeg',['-v','error','-i',mux,'-map','0:v:0','-an','-frames:v','54','-f','framemd5','-']);
 const hashes=motion.stdout.split('\n').filter(l=>l&&!l.startsWith('#')).map(l=>l.split(',').at(-1).trim());
 if(hashes.length!==54||new Set(hashes.slice(18,54)).size<5)throw Error('EP0072_SHOT04_CINEMATIC_TRANSITION_NOT_MOVING');
 await fs.rename(mux,output);
 console.log('EP0072_SHOT04_FINAL_NATIVE_SEAM_MOTION_AND_APPROVED_AUDIO_PASS renderId='+job.renderId);
}
