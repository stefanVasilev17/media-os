// Exact EP007 V2 source; production cue positions are never editorial estimates.
import {COMPOSITION} from '../../components/architectural-thinking/EP0072Shot04Composition.mjs';
export {COMPOSITION};
export const PACKAGE='9dac04aa-6177-4a24-8f82-3b76d9242c68';
export const SOURCE='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b';
export const NARRATION='ac26a52d1c64429f04a5108a1d82930bd4d17c66ada4bc7f941a470ab38dc762';
export const PREVIOUS_RENDER='78328b4d-6d3f-48e9-8ea9-5dc4beb86500';
export const PREVIOUS_COMMIT='201ae58d7c65018858e13118af43aa2956e3be0f';
export const PREVIOUS_VIDEO_SHA='bf5b578ae084992b96b40009d56f75b600d9308857692be26d42c313ba29eecf';
export const PREVIOUS_FRAMES=846, PREVIOUS_BYTES=2044877;
export const PREVIOUS_PNG_SHA='28672b36ef94dd31114814824351737888a5f314f8f1cf67564ecda048501239';
export const HOLD=18,LEAD=54,FPS=30;
export const VISUAL_CONTRACT='CHALLENGE-PROOF-V1';
export const IDS=['SHOT04-B01','SHOT04-B02','SHOT04-B03','SHOT04-B04','SHOT04-B05','SHOT04-B06'] as const;
export type Timeline={duration:number;cueFrames:Record<string,number>};
export type Props={episodeKey:string;shotKey:string;packageId:string;sourceSha256:string;narrationSha256:string;
 visualContract:string;durationInFrames:number;audioOffsetFrames:number;cueFrames:Record<string,number>;voiceTakeId:string;audioSha256:string;
 expectedSourceCommit:string;directorCpuApproved:boolean;previewOnly:boolean;renderPurpose:string;
 previousRenderId:string;previousSourceCommit:string;previousVideoSha256:string;previousPngSha256:string;
 previousFrameCount:number;previousLastEncodedFrame:number;previousLastFrameDataUri:string};
const sha64=/^[a-f0-9]{64}$/,uuid=/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/;
export function ease(n:number){const x=Math.max(0,Math.min(1,n));return x*x*(3-2*x);}
export function requireTimeline(c:Record<string,number>,duration:number):Timeline{
 if(!Number.isInteger(duration)||duration<=LEAD||duration>9054||!c||Object.keys(c).length!==6||
   !IDS.every((id,i)=>Number.isInteger(c[id])&&c[id]>=LEAD&&c[id]<duration&&(i===0||c[id]>c[IDS[i-1]])))
  throw Error('EP0072_SHOT04_INVALID_PROVIDER_TIMELINE');
 return {duration,cueFrames:{...c}};
}
// Structural scene guard only. Exact predecessor bytes/PNG and current approved voice must also pass the private worker admission path.
export function requireProps(p:Props,duration:number,fps:number,width:number,height:number):Timeline{
 if(!p||p.episodeKey!=='EP0072'||p.shotKey!=='SHOT04'||p.packageId!==PACKAGE||p.sourceSha256!==SOURCE||p.narrationSha256!==NARRATION||
 p.visualContract!==VISUAL_CONTRACT||fps!==FPS||width!==1920||height!==1080||duration!==p.durationInFrames||p.audioOffsetFrames!==LEAD||
 p.renderPurpose!=='DIRECTOR_REVIEW'||p.directorCpuApproved!==true||p.previewOnly!==false||!uuid.test(p.voiceTakeId)||
 !sha64.test(p.audioSha256)||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit)||p.previousRenderId!==PREVIOUS_RENDER||
 p.previousSourceCommit!==PREVIOUS_COMMIT||p.previousVideoSha256!==PREVIOUS_VIDEO_SHA||!sha64.test(p.previousPngSha256)||
 p.previousFrameCount!==PREVIOUS_FRAMES||p.previousLastEncodedFrame!==PREVIOUS_FRAMES-1||typeof p.previousLastFrameDataUri!=='string'||
 !/^data:image\/png;base64,[A-Za-z0-9+/=]+$/.test(p.previousLastFrameDataUri)||p.previousLastFrameDataUri.length>12000032)
  throw Error('EP0072_SHOT04_INVALID_PRIVATE_INPUT');
 return requireTimeline(p.cueFrames,duration);
}
export function shot04State(frame:number,t:Timeline){
 if(!Number.isInteger(frame)||frame<0||frame>=t.duration)throw Error('EP0072_SHOT04_FRAME_INVALID');
 const transition=ease((frame-(HOLD-1))/(LEAD-HOLD));
 const phase=IDS.filter(id=>frame>=t.cueFrames[id]).length;
 const start=phase===0?LEAD:t.cueFrames[IDS[phase-1]];
 const end=phase===6?t.duration:t.cueFrames[IDS[phase]];
 const ramp=Math.max(1,Math.min(24,end-start-1));
 const blend=phase===0?1:ease((frame-start)/ramp);
 const key=phase===0?0:phase===1?blend:1;
 return {transition,predecessorOpacity:1-transition,phase,blend,key,
  clock:Math.max(0,Math.min(1,(frame-start)/Math.max(1,Math.min(96,end-start-1)))),
  narrationAllowed:frame>=LEAD};
}
