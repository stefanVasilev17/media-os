// EP0072 SHOT03: original cue order and approved transition; candidate only.
import {COMPOSITION} from '../../components/architectural-thinking/EP0072Shot03Composition.mjs';
export {COMPOSITION};
export const PACKAGE = '9dac04aa-6177-4a24-8f82-3b76d9242c68';
export const SOURCE = 'acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b';
export const NARRATION = '9a1258647d84c540ced49771ac50de5ade12284db6f3af42d2069bd9e5522b82';
export const PREVIOUS_RENDER = '2c67e4b3-45e2-4fc5-a479-a233ba4005ec';
export const PREVIOUS_COMMIT = '6d05981aba95d94a7a4d7468763fdc578f796a04';
export const PREVIOUS_VIDEO_SHA = 'facb82054e666f068315b3e694e8a3fa232cbdeea32dfb801cadbe832186e90a';
export const PREVIOUS_PNG_SHA = '9eb3c672299b76b18dbfa946effc4604c60c1c4325d2ffdc370f9e7a42ffd063';
export const HOLD = 18, LEAD = 54;
export const IDS = ['SHOT03-B01','SHOT03-B02','SHOT03-B03','SHOT03-B04'] as const;
export type Timeline = {duration:number; cueFrames:Record<string,number>};
export type Props = {episodeKey:string;shotKey:string;packageId:string;sourceSha256:string;narrationSha256:string;
 durationInFrames:number;audioOffsetFrames:number;cueFrames:Record<string,number>;voiceTakeId:string;audioSha256:string;
 expectedSourceCommit:string;directorCpuApproved:boolean;previewOnly:boolean;renderPurpose:string;
 previousRenderId:string;previousSourceCommit:string;previousVideoSha256:string;previousPngSha256:string;
 previousFrameCount:number;previousLastEncodedFrame:number;previousLastFrameDataUri:string};
const sha64 = /^[a-f0-9]{64}$/;
const uuid = /^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/;
export const ease = (n:number) => {const a=Math.max(0,Math.min(1,n));return a*a*(3-2*a);};
export function requireTimeline(c:Record<string,number>, duration:number):Timeline {
 if(!Number.isInteger(duration)||duration<=LEAD||duration>9054||!c||Object.keys(c).length!==IDS.length||
  !IDS.every((id,i)=>Number.isInteger(c[id])&&c[id]>=LEAD&&c[id]<duration&&(i===0||c[id]>c[IDS[i-1]])))
  throw Error('EP0072_SHOT03_INVALID_PROVIDER_TIMELINE');
 return {duration,cueFrames:{...c}};
}
// Structural validation only. Private retrieval, hash verification, owner checks and admission are worker/backend responsibilities.
export function requireProps(p:Props,duration:number,fps:number,width:number,height:number):Timeline {
 if(!p||p.episodeKey!=='EP0072'||p.shotKey!=='SHOT03'||p.packageId!==PACKAGE||p.sourceSha256!==SOURCE||p.narrationSha256!==NARRATION||
  fps!==30||width!==1920||height!==1080||duration!==p.durationInFrames||p.audioOffsetFrames!==LEAD||
  p.renderPurpose!=='DIRECTOR_REVIEW'||p.directorCpuApproved!==true||p.previewOnly!==false||!uuid.test(p.voiceTakeId)||
  !sha64.test(p.audioSha256)||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit)||p.previousRenderId!==PREVIOUS_RENDER||
  p.previousSourceCommit!==PREVIOUS_COMMIT||p.previousVideoSha256!==PREVIOUS_VIDEO_SHA||p.previousPngSha256!==PREVIOUS_PNG_SHA||
  p.previousFrameCount!==1594||p.previousLastEncodedFrame!==1593||typeof p.previousLastFrameDataUri!=='string'||
  !/^data:image\/png;base64,[A-Za-z0-9+/=]+$/.test(p.previousLastFrameDataUri)||p.previousLastFrameDataUri.length>12000032)
  throw Error('EP0072_SHOT03_INVALID_PRIVATE_INPUT');
 return requireTimeline(p.cueFrames,duration);
}
export function shot03State(frame:number,t:Timeline){
 if(!Number.isInteger(frame)||frame<0||frame>=t.duration)throw Error('EP0072_SHOT03_FRAME_INVALID');
 const c=t.cueFrames;
 const transition=ease((frame-(HOLD-1))/(LEAD-HOLD));
 const reveal=(i:number)=>ease((frame-c[IDS[i]]+1)/Math.min(24,Math.max(1,(i===3?t.duration:c[IDS[i+1]])-c[IDS[i]])));
 const chip=reveal(0), distinction=reveal(1), chain=reveal(2), rsa=reveal(3);
 return {transition,predecessorOpacity:1-transition,chip,distinction,chain,rsa,
  focus:frame<c[IDS[0]]?'opening':frame<c[IDS[1]]?'local':frame<c[IDS[2]]?'boundary':frame<c[IDS[3]]?'certificates':'rsa',
  narrationAllowed:frame>=LEAD};
}
