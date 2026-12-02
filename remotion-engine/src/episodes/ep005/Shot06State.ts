import {rise} from './Shot01State.ts';
import {clamp,lerp,span} from './Shot04State.ts';
import {shot05State,validateShot05,PREVIEW as PRIOR_PREVIEW,mix,C,SERVICE,CACHE,GATE,gateIn,gateOut,clientPort,cachePort,deniedPort} from './Shot05State.ts';
import type {Shot05Props} from './Shot05State.ts';
import type {V3} from './Shot03State.ts';
import {SOURCE_SHA} from './Shot03State.ts';
export const EP005_SHOT06_COMPOSITION='EP005-SHOT06-CACHE-KEY-TRAP-V1-VISUAL';
export const PREVIOUS_RENDER='70d0641e-df98-4c7a-933c-3d342ccdecfb',PREVIOUS_SOURCE='0634a96bb1e57a99bbc043d2c8835e7585555701';
export const NARRATION_SHA='a2dfb637f4706ee183521668b8be56509b40fdeb7758c3d3879dc88f714a17c5';
export const BEATS=['SHOT06_B01','SHOT06_B02','SHOT06_B03','SHOT06_B04','SHOT06_B05','SHOT06_B06','SHOT06_B07','SHOT06_B08'] as const;
export type Shot06Props={durationInFrames:number;cueFrames:Record<typeof BEATS[number],number>;termStartFrame:number;previewOnly:boolean;previousProps:Shot05Props;previousRenderId?:string;previousSourceCommit?:string;previousVideoSha256?:string;previousLastFrameDataUri?:string;expectedSourceCommit?:string;sourceSha256?:string;assetSha256?:string;directorCpuApproved?:boolean;voiceTakeId?:string};
export const CACHE_KEY_TITLE='Cache Key',CACHE_KEY_BODY='The identity that determines whether a stored response can be reused.';
export const TERM_MIN=210;
export const PREVIEW:Shot06Props={durationInFrames:1920,cueFrames:{SHOT06_B01:0,SHOT06_B02:105,SHOT06_B03:300,SHOT06_B04:450,SHOT06_B05:630,SHOT06_B06:900,SHOT06_B07:1200,SHOT06_B08:1560},termStartFrame:125,previewOnly:true,previousProps:PRIOR_PREVIEW};
export const INDEX:V3=[2.6,.81,0];
export const keySlot=(i:number):V3=>[INDEX[0],INDEX[1],[-3.15,0,3.15][i]];
export const keyIn=(i:number):V3=>[1.52,.055,keySlot(i)[2]];
export const keyOut=(i:number):V3=>[3.68,.055,keySlot(i)[2]];
export const COLLISION_STOP:V3=[4.5,1.1,3.55];
export function termEnd(p:Shot06Props){return Math.min(p.cueFrames.SHOT06_B05,Math.max(p.cueFrames.SHOT06_B04,p.termStartFrame+TERM_MIN));}
export function validateShot06(p:Shot06Props,production=false){
 if(!Number.isInteger(p.durationInFrames)||p.durationInFrames<600||p.durationInFrames>9000||!p.cueFrames||Object.keys(p.cueFrames).length!==8)throw Error('SHOT06_DURATION_OR_EIGHT_CUES');
 let previous=-1;for(const id of BEATS){const f=p.cueFrames[id];if(!Number.isInteger(f)||f<=previous||f>=p.durationInFrames-15)throw Error('SHOT06_CUE_ORDER '+id);previous=f;}
 if(!Number.isInteger(p.termStartFrame)||p.termStartFrame<p.cueFrames.SHOT06_B02||termEnd(p)-p.termStartFrame<TERM_MIN)throw Error('SHOT06_TERM_READING_WINDOW');
 validateShot05(p.previousProps,false);
 if(production&&(!p.directorCpuApproved||p.previewOnly!==false||p.sourceSha256!==SOURCE_SHA||p.previousRenderId!==PREVIOUS_RENDER||p.previousSourceCommit!==PREVIOUS_SOURCE||p.previousProps.durationInFrames!==1745||p.previousProps.expectedSourceCommit!==PREVIOUS_SOURCE||p.previousProps.directorCpuApproved!==true||p.previousProps.previewOnly!==false||p.previousProps.sourceSha256!==SOURCE_SHA||!/^[a-f0-9]{64}$/.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,')||!p.voiceTakeId||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')))throw Error('SHOT06_EXACT_PREDECESSOR_AND_TAKE_REQUIRED');
}
export function shot06State(frame:number,p:Shot06Props){
 const c=p.cueFrames,f=Math.max(0,Math.min(p.durationInFrames-1,frame)),prior=shot05State(p.previousProps.durationInFrames-1,p.previousProps);
 const settleEnd=Math.max(2,c.SHOT06_B02),focusEnd=Math.max(settleEnd+1,c.SHOT06_B03-24);
 const focus=.12*rise(f,1,settleEnd-1)+.88*rise(f,settleEnd,focusEnd-settleEnd);
 const opening=1-rise(f,c.SHOT06_B02,12);
 const keyReveal=rise(f,c.SHOT06_B02+12,18),fields=rise(f,c.SHOT06_B03,22);
 const shared=rise(f,c.SHOT06_B04,18),split=rise(f,c.SHOT06_B05,22)*(1-rise(f,c.SHOT06_B07,20));
 const collision=rise(f,c.SHOT06_B07+82,20)*(1-rise(f,c.SHOT06_B08,18)),correct=rise(f,c.SHOT06_B08,20);
 const splitMode=f>=c.SHOT06_B05&&f<c.SHOT06_B07,collisionMode=f>=c.SHOT06_B07&&f<c.SHOT06_B08,correctMode=f>=c.SHOT06_B08;
 const endStart=Math.min(p.durationInFrames-2,Math.max(c.SHOT06_B08+36,p.durationInFrames-102)),summaryDismiss=rise(f,endStart-24,24),handoff=rise(f,endStart,Math.max(1,p.durationInFrames-1-endStart));
 const mode=splitMode?'fragmented':collisionMode?'collision':correctMode?'corrected':'shared';
 const aPos=mix(prior.aPos,[-9,0,-4.8],focus),bPos=mix(prior.bPos,[-12.4,0,4.35],focus),cPos=mix(C,[-9,0,1.35],focus);
 const pose={lookX:lerp(prior.camera.lookX,lerp(-.6,-5,handoff),focus),zoom:lerp(prior.camera.zoom,lerp(lerp(57,60,collision+correct*(1-collision)),68,handoff),focus),wide:lerp(prior.camera.wide,lerp(.90,.85,handoff),focus),handoff:lerp(prior.camera.handoff,lerp(.02,.05,handoff),focus),offsetY:lerp(0,lerp(2.15,1.2,handoff),focus)};
 const lookupStart=splitMode?c.SHOT06_B05+22:collisionMode?c.SHOT06_B07+22:correctMode?c.SHOT06_B08+20:c.SHOT06_B03+22,cycle=126;
 const sample=(i:number)=>{const elapsed=f-lookupStart-i*18;if(elapsed<0||!fields)return -1;return (elapsed%cycle)/cycle;};
 const samples=[sample(0),sample(1),sample(2)];
 const showMetric=f>=Math.max(c.SHOT06_B04,termEnd(p))&&summaryDismiss<.999;
 const countRevealed=f>=c.SHOT06_B06;
 const potentialKeys=splitMode?10000:collisionMode?1:correctMode?2:1;
 return {f,prior,focus,opening,keyReveal,fields,shared,split,collision,correct,handoff,summaryDismiss,countRevealed,mode,splitMode,collisionMode,correctMode,aPos,bPos,cPos,pose,samples,showMetric,potentialKeys,authorizedPlayers:10000,proofSeparate:true,wrongContentDelivered:false,deniedBytes:0,allowSharedDelivery:!splitMode&&!collisionMode&&!correctMode&&f>=c.SHOT06_B03+22,termEnd:termEnd(p)};
}
