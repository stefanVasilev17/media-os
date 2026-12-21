import {shot10State,validateShot10,PREVIEW as PRIOR_PREVIEW} from './Shot10State.ts';
import type {Shot10Props} from './Shot10State.ts';
import {volumeState,validateClock,PREVIEW_CLOCK} from './Shot11VolumeModel.ts';
import type {Clock} from './Shot11VolumeModel.ts';
import {SOURCE_SHA} from './Shot03State.ts';
export const EP005_SHOT11_COMPOSITION='EP005-SHOT11-DELIVERY-COST-V1-VISUAL';
export const PREDECESSOR_SOURCE='3e7009e708193b0eb8fd50ba935b2dd44a8a18eb';
export const NARRATION_WHITESPACE_SHA='18618bef13112b8b71915bc08a795ae4b00d62803f2bee6baa69bfe463d0ae28';
export type Shot11Props={durationInFrames:number;cueFrames:Clock;previousProps:Shot10Props;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;narrationSha256?:string;sourceSha256?:string;expectedSourceCommit?:string;assetSha256?:string;previousRenderId?:string;previousSourceCommit?:string;previousFrameCount?:number;previousLastEncodedFrame?:number;previousVideoSha256?:string;previousLastFrameDataUri?:string;};
export const PREVIEW:Shot11Props={durationInFrames:1980,cueFrames:PREVIEW_CLOCK,previousProps:PRIOR_PREVIEW,previewOnly:true};
export function validateShot11(p:Shot11Props,production=false){
 validateClock(p.cueFrames,p.durationInFrames);validateShot10(p.previousProps,false);
 const last=shot10State(p.previousProps.durationInFrames-1,p.previousProps);
 if(last.counted!==100||last.hits!==99||last.miss!==1||last.totalMB!==199||last.comparison!==1||last.byteReveal!==1)throw Error('SHOT11_PREDECESSOR_METRIC_STATE_REQUIRED');
 if(production){const prior=p.previousProps;
 if(p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==SOURCE_SHA||!p.voiceTakeId||!/^[a-f0-9]{64}$/.test(p.narrationSha256??'')||!/^[a-f0-9]{64}$/.test(p.assetSha256??'')||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||p.previousSourceCommit!==PREDECESSOR_SOURCE||prior.expectedSourceCommit!==PREDECESSOR_SOURCE||prior.sourceSha256!==SOURCE_SHA||prior.previewOnly!==false||prior.directorCpuApproved!==true||prior.assetSha256!==p.assetSha256||!prior.voiceTakeId||p.previousFrameCount!==prior.durationInFrames||p.previousLastEncodedFrame!==prior.durationInFrames-1||!/^[a-f0-9-]{36}$/i.test(p.previousRenderId??'')||!/^[a-f0-9]{64}$/.test(p.previousVideoSha256??'')||!/^data:image\/png;base64,[A-Za-z0-9+/=]+$/.test(p.previousLastFrameDataUri??''))throw Error('SHOT11_AUTHENTIC_PREDECESSOR_AND_APPROVED_VOICE_REQUIRED');
 }
}
export function shot11State(frame:number,p:Shot11Props){
 const prior=shot10State(p.previousProps.durationInFrames-1,p.previousProps);
 return {...volumeState(frame,p.cueFrames,p.durationInFrames),prior,pose:prior.pose};
}
