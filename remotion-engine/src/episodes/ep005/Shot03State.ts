import {rise,validateShot01} from './Shot01State.ts';
import {shot02State,validateShot02,PREVIEW as PREVIOUS_PREVIEW} from './Shot02State.ts';
import type {Shot02Props} from './Shot02State.ts';
export const EP005_SHOT03_COMPOSITION='EP005-SHOT03-COLD-CACHE-V1-VISUAL';
export const PREVIOUS_RENDER='a0b1c5cc-9c52-42b5-bc35-ca58d7df5076';
export const PREVIOUS_SOURCE='989250d7e3bec7bdc35598b75ab77cdc92ea6e06';
export const SOURCE_SHA='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f';
export const NARRATION_SHA='e40583d41990b45fa290db48328cb07ce02b6ff33fe68b8970d884c470601b9a';
export const BEATS=['SHOT03_B01','SHOT03_B02','SHOT03_B03','SHOT03_B04','SHOT03_B05','SHOT03_B06','SHOT03_B07'] as const;
export type Shot03Props={durationInFrames:number;cueFrames:Record<typeof BEATS[number],number>;termStartFrame:number;prewarmStartFrame:number;previewOnly:boolean;previousProps:Shot02Props;previousRenderId?:string;previousSourceCommit?:string;previousVideoSha256?:string;previousLastFrameDataUri?:string;expectedSourceCommit?:string;sourceSha256?:string;assetSha256?:string;directorCpuApproved?:boolean;voiceTakeId?:string};
export const CDN_TITLE='Content Delivery Network (CDN)',CDN_BODY='Distributed servers that deliver content closer to users.';
export const PREWARM_TITLE='Cache Pre-warming',PREWARM_BODY='Loading content into caches before user requests arrive.';
export const CDN_MIN=204,PREWARM_MIN=181;
export const PREVIEW:Shot03Props={durationInFrames:1920,cueFrames:{SHOT03_B01:0,SHOT03_B02:360,SHOT03_B03:540,SHOT03_B04:930,SHOT03_B05:1200,SHOT03_B06:1440,SHOT03_B07:1710},termStartFrame:690,prewarmStartFrame:1560,previewOnly:true,previousProps:PREVIOUS_PREVIEW};
export function validateShot03(p:Shot03Props,production=false){
 if(!Number.isInteger(p.durationInFrames)||p.durationInFrames<600||p.durationInFrames>9000)throw Error('SHOT03_DURATION');
 if(!p.cueFrames||Object.keys(p.cueFrames).length!==7)throw Error('SHOT03_SEVEN_CUES');
 let prior=-1;
 for(const id of BEATS){const v=p.cueFrames[id];if(!Number.isInteger(v)||v<=prior||v>=p.durationInFrames-15)throw Error('SHOT03_CUE_ORDER '+id);prior=v;}
 const c=p.cueFrames;
 if(!Number.isInteger(p.termStartFrame)||p.termStartFrame<c.SHOT03_B03||c.SHOT03_B05-p.termStartFrame<CDN_MIN||!Number.isInteger(p.prewarmStartFrame)||p.prewarmStartFrame<c.SHOT03_B06||p.prewarmStartFrame>=c.SHOT03_B07||p.durationInFrames-p.prewarmStartFrame<PREWARM_MIN)throw Error('SHOT03_TERM_READING_WINDOW');
 validateShot02(p.previousProps,false);
 if(production){
  validateShot01(p.previousProps.previousProps,true);
  if(p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==SOURCE_SHA||p.previousRenderId!==PREVIOUS_RENDER||p.previousSourceCommit!==PREVIOUS_SOURCE||p.previousProps.durationInFrames!==1649||p.previousProps.expectedSourceCommit!==PREVIOUS_SOURCE||p.previousProps.previewOnly!==false||p.previousProps.directorCpuApproved!==true||p.previousProps.sourceSha256!==SOURCE_SHA||!/^[a-f0-9]{64}$/.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,')||!p.voiceTakeId||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??''))throw Error('SHOT03_EXACT_PREDECESSOR_AND_TAKE_REQUIRED');
 }
}
export type V3=[number,number,number];
export const CLIENT_PORT:V3=[-.6,.055,1.7],EDGE_IN:V3=[3.45,.055,1.7],EDGE_OUT:V3=[6.15,.055,1.7],ORIGIN_PORT:V3=[9.4,.055,1.7];
const span=(f:number,a:number,b:number)=>Math.max(0,Math.min(1,(f-a)/Math.max(1,b-a)));
export function shot03State(frame:number,p:Shot03Props){
 const c=p.cueFrames,f=Math.max(0,Math.min(p.durationInFrames-1,frame)),previous=shot02State(p.previousProps.durationInFrames-1,p.previousProps);
 const scope=rise(f,c.SHOT03_B01,24),origin=rise(f,c.SHOT03_B02,24),edge=rise(f,c.SHOT03_B03,24);
 const hit=f>=c.SHOT03_B04&&f<c.SHOT03_B05,miss=f>=c.SHOT03_B05&&f<c.SHOT03_B06;
 const comparison=f>=c.SHOT03_B06&&f<c.SHOT03_B07,prewarm=comparison&&f>=p.prewarmStartFrame,preload=comparison&&!prewarm;
 const demand=f>=c.SHOT03_B07,hitT=span(f,c.SHOT03_B04,c.SHOT03_B04+34),hitReturn=span(f,c.SHOT03_B04+34,c.SHOT03_B04+70),missT=span(f,c.SHOT03_B05,c.SHOT03_B05+34),fetchT=span(f,c.SHOT03_B05+34,c.SHOT03_B05+90);
 const prewarmT=span(f,p.prewarmStartFrame,p.prewarmStartFrame+45);
 const blend=rise(f,c.SHOT03_B02,35),fit=rise(f,c.SHOT03_B03,35),focus=rise(f,c.SHOT03_B04,18)*(1-rise(f,c.SHOT03_B06,18)),close=rise(f,c.SHOT03_B07,24);
 const zoom=previous.zoom+(82-previous.zoom)*blend+(78-82)*fit+8*focus+8*close;
 const lookX=previous.lookX+(5.2-previous.lookX)*blend-.7*fit+.35*focus+.2*close;
 const progress=Math.min(.99,previous.progress+.035*rise(f,c.SHOT03_B06,45));
 const disk=rise(f,c.SHOT03_B06,18)*(1-rise(f,p.prewarmStartFrame,18));
 const waiting=demand?Math.min(5,1+Math.floor((f-c.SHOT03_B07)/18)):0;
 const pendingFetch=demand?.15+.68*span(f,c.SHOT03_B07,p.durationInFrames):0;
 const arrival=demand?span(f,c.SHOT03_B07+(waiting-1)*18,c.SHOT03_B07+waiting*18):0;
 return {f,previous,scope,origin,edge,hit,miss,comparison,prewarm,preload,demand,hitT,hitReturn,missT,fetchT,prewarmT,zoom,lookX,progress,disk,waiting,pendingFetch,arrival,phase:p.previousProps.durationInFrames-1+f};
}
export function pointAlong(a:V3,b:V3,t:number):V3{if(t<=0)return [...a];if(t>=1)return [...b];return [a[0]+(b[0]-a[0])*t,a[1]+(b[1]-a[1])*t,a[2]+(b[2]-a[2])*t];}
