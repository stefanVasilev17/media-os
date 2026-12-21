import {shot08State,validateShot08,PREVIEW as PRIOR_PREVIEW} from './Shot08State.ts';
import type {Shot08Props} from './Shot08State.ts';
import {failoverState,validateClock,PREVIEW_CLOCK} from './Shot09FailoverModel.ts';
import type {Clock} from './Shot09FailoverModel.ts';
import {SOURCE_SHA} from './Shot03State.ts';
export const EP005_SHOT09_COMPOSITION='EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL';
export const PREDECESSOR_SOURCE='9948c3e1d228a1c9dc0cde62d81b477d9732fe55';
export const NARRATION_WHITESPACE_SHA='268c2b9729c483df9f08c83222695f984880221cfb80939a613b331efd57b91d';
export type Shot09Props={durationInFrames:number;cueFrames:Clock;previousProps:Shot08Props;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;narrationSha256?:string;sourceSha256?:string;expectedSourceCommit?:string;assetSha256?:string;previousRenderId?:string;previousSourceCommit?:string;previousFrameCount?:number;previousLastEncodedFrame?:number;previousVideoSha256?:string;previousLastFrameDataUri?:string;};
export const PREVIEW:Shot09Props={durationInFrames:1980,cueFrames:PREVIEW_CLOCK,previousProps:PRIOR_PREVIEW,previewOnly:true};
export function validateShot09(p:Shot09Props,production=false){
 validateClock(p.cueFrames,p.durationInFrames);validateShot08(p.previousProps,false);
 const last=shot08State(p.previousProps.durationInFrames-1,p.previousProps);
 if(!last.published||!last.allReady||last.manifestVersion!=='1.1'||last.downloadVerified!==200)throw Error('SHOT09_PREDECESSOR_RELEASE_STATE_REQUIRED');
 if(production){
  const prior=p.previousProps;
  if(p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==SOURCE_SHA||!p.voiceTakeId||!/^[a-f0-9]{64}$/.test(p.narrationSha256??'')||!/^[a-f0-9]{64}$/.test(p.assetSha256??'')||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||p.previousSourceCommit!==PREDECESSOR_SOURCE||prior.expectedSourceCommit!==PREDECESSOR_SOURCE||prior.sourceSha256!==SOURCE_SHA||prior.previewOnly!==false||prior.directorCpuApproved!==true||prior.assetSha256!==p.assetSha256||!prior.voiceTakeId||p.previousFrameCount!==prior.durationInFrames||p.previousLastEncodedFrame!==prior.durationInFrames-1||!/^[a-f0-9-]{36}$/i.test(p.previousRenderId??'')||!/^[a-f0-9]{64}$/.test(p.previousVideoSha256??'')||!/^data:image\/png;base64,[A-Za-z0-9+/=]+$/.test(p.previousLastFrameDataUri??''))throw Error('SHOT09_AUTHENTIC_PREDECESSOR_AND_APPROVED_VOICE_REQUIRED');
 }
}
export function shot09State(frame:number,p:Shot09Props){
 const prior=shot08State(p.previousProps.durationInFrames-1,p.previousProps);
 const s=failoverState(frame,p.cueFrames,p.durationInFrames);
 const clock=p.previousProps.durationInFrames-1+s.f-p.previousProps.cueFrames.SHOT08_E03;
 const cycle=Math.max(0,clock)%108;
 return {...s,prior,pose:prior.pose,routeRegion:Math.floor(Math.max(0,clock)/108)%3,routeT:Math.min(1,cycle/78),routeActive:cycle<78};
}
