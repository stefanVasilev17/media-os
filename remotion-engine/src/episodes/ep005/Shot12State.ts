import {shot11State,validateShot11,PREVIEW as PRIOR_PREVIEW} from './Shot11State.ts';
import type {Shot11Props} from './Shot11State.ts';
import {finaleState,validateClock,PREVIEW_CLOCK} from './Shot12FinaleModel.ts';
import type {Clock} from './Shot12FinaleModel.ts';
import {SOURCE_SHA} from './Shot03State.ts';
export const EP005_SHOT12_COMPOSITION='EP005-SHOT12-REUSE-FINALE-V1-VISUAL';
export const PREDECESSOR_SOURCE='428bee6dcab2f5995def651562e2726806a55810';
export const NARRATION_WHITESPACE_SHA='1a4fb5dded3fd87446b46f26a1879a373f2e89f05baf716e2d55948f6d2916e4';
export type Shot12Props={durationInFrames:number;cueFrames:Clock;previousProps:Shot11Props;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;narrationSha256?:string;sourceSha256?:string;expectedSourceCommit?:string;assetSha256?:string;previousRenderId?:string;previousSourceCommit?:string;previousFrameCount?:number;previousLastEncodedFrame?:number;previousVideoSha256?:string;previousLastFrameDataUri?:string;};
export const PREVIEW:Shot12Props={durationInFrames:1980,cueFrames:PREVIEW_CLOCK,previousProps:PRIOR_PREVIEW,previewOnly:true};
export function validateShot12(p:Shot12Props,production=false){
 validateClock(p.cueFrames,p.durationInFrames);validateShot11(p.previousProps,false);
 const last=shot11State(p.previousProps.durationInFrames-1,p.previousProps);
 if(last.userPB!==200||last.cachePB!==190||last.upstreamPB!==10||last.final!==1)throw Error('SHOT12_PREDECESSOR_SERVICE_STATE_REQUIRED');
 if(production){const prior=p.previousProps;
 if(p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==SOURCE_SHA||!p.voiceTakeId||!/^[a-f0-9]{64}$/.test(p.narrationSha256??'')||!/^[a-f0-9]{64}$/.test(p.assetSha256??'')||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||p.previousSourceCommit!==PREDECESSOR_SOURCE||prior.expectedSourceCommit!==PREDECESSOR_SOURCE||prior.sourceSha256!==SOURCE_SHA||prior.previewOnly!==false||prior.directorCpuApproved!==true||prior.assetSha256!==p.assetSha256||!prior.voiceTakeId||p.previousFrameCount!==prior.durationInFrames||p.previousLastEncodedFrame!==prior.durationInFrames-1||!/^[a-f0-9-]{36}$/i.test(p.previousRenderId??'')||!/^[a-f0-9]{64}$/.test(p.previousVideoSha256??'')||!/^data:image\/png;base64,[A-Za-z0-9+/=]+$/.test(p.previousLastFrameDataUri??''))throw Error('SHOT12_AUTHENTIC_PREDECESSOR_AND_APPROVED_VOICE_REQUIRED');
 }
}
export function shot12State(frame:number,p:Shot12Props){
 const prior=shot11State(p.previousProps.durationInFrames-1,p.previousProps);
 return {...finaleState(frame,p.cueFrames,p.durationInFrames),prior,pose:prior.pose};
}
