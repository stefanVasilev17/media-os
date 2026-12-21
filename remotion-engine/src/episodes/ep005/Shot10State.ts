import {shot09State,validateShot09,PREVIEW as PRIOR_PREVIEW} from './Shot09State.ts';
import type {Shot09Props} from './Shot09State.ts';
import {metricState,validateClock,PREVIEW_CLOCK} from './Shot10MetricModel.ts';
import type {Clock} from './Shot10MetricModel.ts';
import {SOURCE_SHA} from './Shot03State.ts';
export const EP005_SHOT10_COMPOSITION='EP005-SHOT10-BYTE-HIT-RATIO-V1-VISUAL';
export const PREDECESSOR_SOURCE='b45162d77c6cad4781a664ae06202a044013ba8f';
export const NARRATION_WHITESPACE_SHA='f3e0fec53e1716dfd07992c66d3b481492a3f41d08d7537c11511dcf4cd45248';
export type Shot10Props={durationInFrames:number;cueFrames:Clock;previousProps:Shot09Props;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;narrationSha256?:string;sourceSha256?:string;expectedSourceCommit?:string;assetSha256?:string;previousRenderId?:string;previousSourceCommit?:string;previousFrameCount?:number;previousLastEncodedFrame?:number;previousVideoSha256?:string;previousLastFrameDataUri?:string;};
export const PREVIEW:Shot10Props={durationInFrames:1920,cueFrames:PREVIEW_CLOCK,previousProps:PRIOR_PREVIEW,previewOnly:true};
export function validateShot10(p:Shot10Props,production=false){
 validateClock(p.cueFrames,p.durationInFrames);validateShot09(p.previousProps,false);
 const last=shot09State(p.previousProps.durationInFrames-1,p.previousProps);
 if(!last.cResponding||!last.cVerified||!last.aUnavailable||!last.bStale||last.eligible[0]||last.eligible[1]||!last.eligible[2])throw Error('SHOT10_PREDECESSOR_FAILOVER_STATE_REQUIRED');
 if(production){const prior=p.previousProps;
 if(p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==SOURCE_SHA||!p.voiceTakeId||!/^[a-f0-9]{64}$/.test(p.narrationSha256??'')||!/^[a-f0-9]{64}$/.test(p.assetSha256??'')||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')||p.previousSourceCommit!==PREDECESSOR_SOURCE||prior.expectedSourceCommit!==PREDECESSOR_SOURCE||prior.sourceSha256!==SOURCE_SHA||prior.previewOnly!==false||prior.directorCpuApproved!==true||prior.assetSha256!==p.assetSha256||!prior.voiceTakeId||p.previousFrameCount!==prior.durationInFrames||p.previousLastEncodedFrame!==prior.durationInFrames-1||!/^[a-f0-9-]{36}$/i.test(p.previousRenderId??'')||!/^[a-f0-9]{64}$/.test(p.previousVideoSha256??'')||!/^data:image\/png;base64,[A-Za-z0-9+/=]+$/.test(p.previousLastFrameDataUri??''))throw Error('SHOT10_AUTHENTIC_PREDECESSOR_AND_APPROVED_VOICE_REQUIRED');
 }
}
export function shot10State(frame:number,p:Shot10Props){
 const prior=shot09State(p.previousProps.durationInFrames-1,p.previousProps);
 return {...metricState(frame,p.cueFrames,p.durationInFrames),prior,pose:prior.pose};
}
