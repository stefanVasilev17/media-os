import {rise} from './Shot01State.ts';
import {clamp,lerp,span} from './Shot04State.ts';
import {shot06State,validateShot06,PREVIEW as PRIOR_PREVIEW} from './Shot06State.ts';
import type {Shot06Props} from './Shot06State.ts';
import {mix} from './Shot05State.ts';
import type {V3} from './Shot03State.ts';
import {SOURCE_SHA} from './Shot03State.ts';
export const EP005_SHOT07_COMPOSITION='EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL';
export const PREVIOUS_RENDER='0fe022bd-4142-4ddd-8069-4bba604b7d5f',PREVIOUS_SOURCE='c321d8a97335b76d387a892413ccc8b32ff58539';
export const NARRATION_SHA='166c8972833d3a544e8e74687bb3d529086bcbdb2bc485e93455553fc936c819';
export const BEATS=['SHOT07_B01','SHOT07_B02','SHOT07_B03','SHOT07_B04','SHOT07_B05','SHOT07_B06','SHOT07_B07','SHOT07_B08'] as const;
export type Shot07Props={durationInFrames:number;cueFrames:Record<typeof BEATS[number],number>;termStartFrame:number;manifestStartFrame:number;percentFrame:number;dropFrame:number;verifiedStartFrame:number;previousProps:Shot06Props;previewOnly:boolean;previousRenderId?:string;previousSourceCommit?:string;previousVideoSha256?:string;previousLastFrameDataUri?:string;expectedSourceCommit?:string;sourceSha256?:string;assetSha256?:string;directorCpuApproved?:boolean;voiceTakeId?:string};
export const CHUNK_TITLE='Content Chunk',CHUNK_BODY='A smaller part of a package that can be retrieved independently.';
export const MANIFEST_TITLE='Manifest',MANIFEST_BODY='A description of required files, versions and integrity information.';
export const CHUNK_MIN=204,MANIFEST_MIN=174;
export const PREVIEW:Shot07Props={durationInFrames:2100,cueFrames:{SHOT07_B01:2,SHOT07_B02:205,SHOT07_B03:400,SHOT07_B04:605,SHOT07_B05:940,SHOT07_B06:1250,SHOT07_B07:1580,SHOT07_B08:1840},termStartFrame:400,manifestStartFrame:648,percentFrame:103,dropFrame:175,verifiedStartFrame:1130,previousProps:PRIOR_PREVIEW,previewOnly:true};
export const TOTAL_CHUNKS=200,RETAINED_CHUNKS=198;
export const CHUNK_IDS=[199,200] as const;
export const manifestCardStart=(p:Shot07Props)=>Math.max(p.manifestStartFrame,p.termStartFrame+CHUNK_MIN);
export const manifestEnd=(p:Shot07Props)=>Math.min(p.cueFrames.SHOT07_B06,Math.max(p.cueFrames.SHOT07_B05,manifestCardStart(p)+MANIFEST_MIN));
export function validateShot07(p:Shot07Props,production=false){
 if(!Number.isInteger(p.durationInFrames)||p.durationInFrames<600||p.durationInFrames>9000||!p.cueFrames||Object.keys(p.cueFrames).length!==8)throw Error('SHOT07_DURATION_OR_EIGHT_CUES');
 let prev=-1;for(const id of BEATS){const f=p.cueFrames[id];if(!Number.isInteger(f)||f<=prev||f>=p.durationInFrames-15)throw Error('SHOT07_CUE_ORDER '+id);prev=f;}
 const c=p.cueFrames;
 for(const f of [p.termStartFrame,p.manifestStartFrame,p.percentFrame,p.dropFrame,p.verifiedStartFrame])if(!Number.isInteger(f))throw Error('SHOT07_REAL_EVENT_REQUIRED');
 if(p.percentFrame<c.SHOT07_B01||p.dropFrame<=p.percentFrame||p.dropFrame>=c.SHOT07_B02||p.termStartFrame!==c.SHOT07_B03||p.manifestStartFrame<c.SHOT07_B04||manifestEnd(p)-manifestCardStart(p)<MANIFEST_MIN||p.verifiedStartFrame<c.SHOT07_B05||p.verifiedStartFrame>=c.SHOT07_B06||c.SHOT07_B07-c.SHOT07_B06<96)throw Error('SHOT07_REAL_PACING_REQUIRED');
 validateShot06(p.previousProps,false);
 if(production&&(!p.directorCpuApproved||p.previewOnly!==false||p.sourceSha256!==SOURCE_SHA||p.previousRenderId!==PREVIOUS_RENDER||p.previousSourceCommit!==PREVIOUS_SOURCE||p.previousProps.durationInFrames!==1728||p.previousProps.expectedSourceCommit!==PREVIOUS_SOURCE||p.previousProps.directorCpuApproved!==true||p.previousProps.previewOnly!==false||p.previousProps.sourceSha256!==SOURCE_SHA||!/^[a-f0-9]{64}$/.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,')||!p.voiceTakeId||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')))throw Error('SHOT07_EXACT_PREDECESSOR_AND_TAKE_REQUIRED');
}
export function shot07State(frame:number,p:Shot07Props){
 const c=p.cueFrames,f=Math.max(0,Math.min(p.durationInFrames-1,frame)),prior=shot06State(p.previousProps.durationInFrames-1,p.previousProps);
 const settle=Math.min(p.percentFrame,Math.max(30,Math.min(96,c.SHOT07_B02-36)));
 const focus=.12*rise(f,1,Math.max(1,settle-1))+.88*rise(f,settle,Math.max(1,c.SHOT07_B02-12-settle));
 const outage=f>=p.dropFrame&&f<c.SHOT07_B06;
 const progressBefore=lerp(.88,.99,rise(f,c.SHOT07_B01,Math.max(1,p.percentFrame-c.SHOT07_B01)));
 const grid=rise(f,c.SHOT07_B03,24),manifest=rise(f,c.SHOT07_B04,24),check=span(f,c.SHOT07_B05,Math.max(c.SHOT07_B05+1,p.verifiedStartFrame)),retainedShown=f>=p.verifiedStartFrame;
 const ghost=rise(f,c.SHOT07_B02,18)*(1-rise(f,c.SHOT07_B03-24,24));
 const resume=f>=c.SHOT07_B06,resumeFrames=c.SHOT07_B07-c.SHOT07_B06;
 const reconnect=rise(f,c.SHOT07_B06,Math.max(1,Math.floor(resumeFrames*.12)));
 const transfers=CHUNK_IDS.map((id,i)=>{const t=clamp((f-c.SHOT07_B06-resumeFrames*(.12+i*.40))/(resumeFrames*.39));const stage=t<=0?'missing':t<.67?'fetching':t<.88?'checking':'verified';return {id,t,stage,request:clamp(t/.25),response:clamp((t-.25)/.42),verification:clamp((t-.67)/.21)};});
 const verified=RETAINED_CHUNKS+transfers.filter(t=>t.stage==='verified').length;
 const allVerified=verified===TOTAL_CHUNKS;
 const displayPercent=resume?(verified===199?'99.5':String(verified/TOTAL_CHUNKS*100)):String(Math.floor(progressBefore*100+1e-8));
 const gridDismiss=rise(f,c.SHOT07_B07,14),trade=rise(f,c.SHOT07_B07+14,22),trace=rise(f,c.SHOT07_B08,36),traceTravel=span(f,c.SHOT07_B08+36,Math.max(c.SHOT07_B08+37,p.durationInFrames-30));
 const cutaway=grid*(1-gridDismiss)*(1-trace),showManifest=manifest*(1-gridDismiss)*(1-trace);
 const localPose={lookX:-4.3,zoom:90,wide:.65,handoff:.11,offsetY:2.6};
 const focusPose={lookX:lerp(prior.pose.lookX,localPose.lookX,focus),zoom:lerp(prior.pose.zoom,localPose.zoom,focus),wide:lerp(prior.pose.wide,localPose.wide,focus),handoff:lerp(prior.pose.handoff,localPose.handoff,focus),offsetY:lerp(prior.pose.offsetY,localPose.offsetY,focus)};
 const pose={lookX:lerp(focusPose.lookX,5.1,trace),zoom:lerp(focusPose.zoom,57,trace),wide:lerp(focusPose.wide,.86,trace),handoff:lerp(focusPose.handoff,.04,trace),offsetY:lerp(focusPose.offsetY,1.1,trace)};
 return {f,prior,focus,outage,ghost,grid,manifest,check,retainedShown,resume,reconnect,transfers,verified,allVerified,cutaway,showManifest,trade,trace,traceTravel,pose,progress:resume?verified/TOTAL_CHUNKS:progressBefore,deniedBytes:0,requestedIds:transfers.filter(t=>t.t>0).map(t=>t.id),replayOnly:trace>0,manifestTrusted:true,displayPercent,remaining:TOTAL_CHUNKS-verified};
}
