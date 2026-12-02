import {rise} from './Shot01State.ts';
import {shot03State,validateShot03,PREVIEW as PRIOR_PREVIEW,SOURCE_SHA,CLIENT_PORT,EDGE_IN,EDGE_OUT,ORIGIN_PORT,pointAlong} from './Shot03State.ts';
import type {Shot03Props,V3} from './Shot03State.ts';
export const EP005_SHOT04_COMPOSITION='EP005-SHOT04-DUPLICATE-WORK-V1-VISUAL';
export const PREVIOUS_RENDER='91c7c539-3d98-4462-b1f3-8cbc2930e52e',PREVIOUS_SOURCE='88ff029cfcf6d63f425e20c46aa5b08c914fa58e';
export const NARRATION_SHA='55beafd010fe7d7891eab427201295f8a88771430dc788717718b8893d5486fc';
export const BEATS=['SHOT04_B01','SHOT04_B02','SHOT04_B03','SHOT04_B04','SHOT04_B05','SHOT04_B06','SHOT04_B07','SHOT04_B08','SHOT04_B09'] as const;
export type Shot04Props={durationInFrames:number;cueFrames:Record<typeof BEATS[number],number>;termStartFrame:number;shieldStartFrame:number;previewOnly:boolean;previousProps:Shot03Props;previousRenderId?:string;previousSourceCommit?:string;previousVideoSha256?:string;previousLastFrameDataUri?:string;expectedSourceCommit?:string;sourceSha256?:string;assetSha256?:string;directorCpuApproved?:boolean;voiceTakeId?:string};
export const COLLAPSE_TITLE='Request Collapsing',COLLAPSE_BODY='Matching requests share a fetch that is already in progress.';
export const SHIELD_TITLE='Origin Shield',SHIELD_BODY='An extra shared cache layer that reduces repeated origin requests.';
export const TERM_MIN=193;
export const PREVIEW:Shot04Props={durationInFrames:2100,cueFrames:{SHOT04_B01:0,SHOT04_B02:180,SHOT04_B03:330,SHOT04_B04:480,SHOT04_B05:870,SHOT04_B06:1010,SHOT04_B07:1480,SHOT04_B08:1740,SHOT04_B09:1940},termStartFrame:620,shieldStartFrame:1240,previewOnly:true,previousProps:PRIOR_PREVIEW};
export const clamp=(n:number)=>Math.max(0,Math.min(1,n));
export const span=(f:number,a:number,b:number)=>clamp((f-a)/Math.max(1,b-a));
export const lerp=(a:number,b:number,t:number)=>a+(b-a)*t;
export const regions:V3[]=Array.from({length:4},(_,i)=>[1.8,.055,-7.2+i*4.8] as V3);
export const edgeSlots:V3[]=Array.from({length:40},(_,i)=>[-5.0,.055,-9.135+Math.floor(i/10)*4.8+(i%10)*.43] as V3);
export const shield:V3=[6.7,.055,0];
export const viewer=(i:number):V3=>[-11.3,.055,regions[i][2]];
export const selectedEdgeIndex=27;
export function validateShot04(p:Shot04Props,production=false){
 if(!Number.isInteger(p.durationInFrames)||p.durationInFrames<600||p.durationInFrames>9000||!p.cueFrames||Object.keys(p.cueFrames).length!==9)throw Error('SHOT04_DURATION_OR_NINE_CUES');
 let previous=-1;for(const id of BEATS){const f=p.cueFrames[id];if(!Number.isInteger(f)||f<=previous||f>=p.durationInFrames-15)throw Error('SHOT04_CUE_ORDER '+id);previous=f;}
 const c=p.cueFrames;
 if(!Number.isInteger(p.termStartFrame)||p.termStartFrame<c.SHOT04_B04||c.SHOT04_B06-p.termStartFrame<TERM_MIN||!Number.isInteger(p.shieldStartFrame)||p.shieldStartFrame<c.SHOT04_B06||c.SHOT04_B09-p.shieldStartFrame<TERM_MIN)throw Error('SHOT04_TERM_READING_WINDOW');
 validateShot03(p.previousProps,false);
 if(production&&(!p.directorCpuApproved||p.previewOnly!==false||p.sourceSha256!==SOURCE_SHA||p.previousRenderId!==PREVIOUS_RENDER||p.previousSourceCommit!==PREVIOUS_SOURCE||p.previousProps.durationInFrames!==1740||p.previousProps.expectedSourceCommit!==PREVIOUS_SOURCE||p.previousProps.directorCpuApproved!==true||p.previousProps.previewOnly!==false||p.previousProps.sourceSha256!==SOURCE_SHA||!/^[a-f0-9]{64}$/.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,')||!p.voiceTakeId||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')))throw Error('SHOT04_EXACT_PREDECESSOR_AND_TAKE_REQUIRED');
}
export function shot04State(frame:number,p:Shot04Props){
 const c=p.cueFrames,f=Math.max(0,Math.min(p.durationInFrames-1,frame)),prior=shot03State(p.previousProps.durationInFrames-1,p.previousProps);
 const naive=f>=c.SHOT04_B02&&f<c.SHOT04_B03,replay=f>=c.SHOT04_B03&&f<c.SHOT04_B05,failed=f>=c.SHOT04_B05&&f<c.SHOT04_B06,global=f>=c.SHOT04_B06;
 const localBlend=rise(f,c.SHOT04_B01+2,24),wide=rise(f,c.SHOT04_B06,36),handoff=rise(f,c.SHOT04_B09+10,45);
 const localT=naive?span(f,c.SHOT04_B02,c.SHOT04_B03):replay?span(f,c.SHOT04_B03,c.SHOT04_B04):0;
 const naiveProgress=Array.from({length:3},(_,i)=>clamp(localT*1.65-i*.24));
 const upstream=span(f,c.SHOT04_B06+36,c.SHOT04_B07);
 const edges=Array.from({length:40},(_,i)=>clamp(upstream*2.7-(i%10)*.055-Math.floor(i/10)*.09));
 const shieldReveal=rise(f,p.shieldStartFrame,24);
 const regionalT=span(f,p.shieldStartFrame+24,c.SHOT04_B07);
 const regional=Array.from({length:4},(_,i)=>clamp(regionalT*1.8-i*.11));
 const originT=span(f,c.SHOT04_B07,c.SHOT04_B07+Math.max(1,Math.floor((c.SHOT04_B08-c.SHOT04_B07)*.78)));
 const response=span(f,c.SHOT04_B08,c.SHOT04_B09);
 const shieldFill=response>=.23,regionFill=response>=.46,edgeFill=response>=.72;
 const groupDelivered=Array.from({length:4},(_,i)=>response>=.89+i*.035);
 const served=global?groupDelivered.filter(Boolean).length*2500:0;
 const priorPacket=lerp(prior.pendingFetch,Math.min(.98,prior.pendingFetch+.10),localBlend);
 const followerProgress=Array.from({length:2},(_,i)=>span(f,c.SHOT04_B04+i*7,c.SHOT04_B04+28+i*7));
 const waitingFollowers=followerProgress.filter(v=>v>=1).length;
 const lookX=lerp(lerp(prior.lookX,3.8,localBlend),0,wide);
 const zoom=lerp(lerp(prior.zoom,79,localBlend),42,wide);
 return {f,prior,naive,replay,failed,global,localBlend,wide,handoff,localT,naiveProgress,upstream,edges,regional,shieldReveal,originT,response,shieldFill,regionFill,edgeFill,served,groupDelivered,priorPacket,followerProgress,waitingFollowers,lookX:lerp(lookX,-7.8,handoff),zoom:lerp(zoom,83,handoff),originCount:global?Number(originT>=1):naive?naiveProgress.filter(x=>x>=1).length:0,edgeCount:edges.filter(x=>x>=1).length,regionalCount:regional.filter(x=>x>=1).length};
}
export function edgeCenter(i:number):V3{return [edgeSlots[i][0],.47,edgeSlots[i][2]];}
export function edgePort(i:number,side:-1|1):V3{return [edgeSlots[i][0]+side*.39,.055,edgeSlots[i][2]];}
export function regionPort(i:number,side:-1|1):V3{return [regions[i][0]+side*.83,.055,regions[i][2]];}
export const shieldIn:V3=[5.7,.055,0],shieldOut:V3=[7.7,.055,0];
export {CLIENT_PORT,EDGE_IN,EDGE_OUT,ORIGIN_PORT,pointAlong};
