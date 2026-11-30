import {rise,shot01State,validateShot01,PREVIEW_PROPS as SHOT01_PREVIEW} from './Shot01State.ts';
import type {Shot01Props} from './Shot01State.ts';
export const EP005_SHOT02_COMPOSITION='EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL';
export const PREVIOUS_RENDER='9e9acdd9-7250-4bfe-85b9-7dbd880de694';
export const PREVIOUS_SOURCE='ef7e1167b4ed00ad551c92fa502be79664ec0e6f';
export const SOURCE_SHA='778074b573861dde75b79386a69d806963399a8a74263301057e331c54b5304f';
export const NARRATION_SHA='c59c9653840d1936713105ee23a067890c50ce1fa704bafe6edd6db388b518c9';
export const BEATS=['SHOT02_B01','SHOT02_B02','SHOT02_B03','SHOT02_B04','SHOT02_B05','SHOT02_B06','SHOT02_B07','SHOT02_B08'] as const;
export type Shot02Props={durationInFrames:number;cueFrames:Record<typeof BEATS[number],number>;termStartFrame:number;previewOnly:boolean;previousProps:Shot01Props;previousRenderId?:string;previousSourceCommit?:string;previousVideoSha256?:string;previousLastFrameDataUri?:string;expectedSourceCommit?:string;sourceSha256?:string;assetSha256?:string;directorCpuApproved?:boolean;voiceTakeId?:string};
export const PREVIEW:Shot02Props={durationInFrames:1800,cueFrames:{SHOT02_B01:0,SHOT02_B02:240,SHOT02_B03:510,SHOT02_B04:600,SHOT02_B05:900,SHOT02_B06:1230,SHOT02_B07:1350,SHOT02_B08:1650},termStartFrame:1350,previewOnly:true,previousProps:SHOT01_PREVIEW};
export const TOTAL_PB=200, LONG_HOURS=24,SHORT_HOURS=2,AVERAGE_LONG=TOTAL_PB*8000/(LONG_HOURS*3600),AVERAGE_SHORT=TOTAL_PB*8000/(SHORT_HOURS*3600);
export const TERM_MIN= Math.ceil(Math.max(5.5,1.8+14/2.6)*30);
export function validateShot02(p:Shot02Props,production=false){
 if(!Number.isInteger(p.durationInFrames)||p.durationInFrames<600||p.durationInFrames>9000)throw Error('SHOT02_DURATION');
 let prior=-1;
 if(!p.cueFrames||Object.keys(p.cueFrames).length!==8)throw Error('SHOT02_EIGHT_CUES');
 for(const id of BEATS){const v=p.cueFrames[id];if(!Number.isInteger(v)||v<=prior||v>=p.durationInFrames-15)throw Error('SHOT02_CUE_ORDER '+id);prior=v;}
 if(p.termStartFrame!==p.cueFrames.SHOT02_B07||p.cueFrames.SHOT02_B08-p.termStartFrame<TERM_MIN)throw Error('SHOT02_TERM_WINDOW');
 validateShot01(p.previousProps,production);
 if(production&&(p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==SOURCE_SHA||p.previousRenderId!==PREVIOUS_RENDER||p.previousSourceCommit!==PREVIOUS_SOURCE||p.previousProps.durationInFrames!==1675||p.previousProps.expectedSourceCommit!==PREVIOUS_SOURCE||!/^[a-f0-9]{64}$/.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,')||!p.voiceTakeId||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')))throw Error('SHOT02_EXACT_PREDECESSOR_AND_TAKE_REQUIRED');
}
export function shot02State(frame:number,p:Shot02Props){
 const c=p.cueFrames, f=Math.max(0,Math.min(p.durationInFrames-1,frame));
 const previous=shot01State(p.previousProps.durationInFrames-1,p.previousProps);
 const model=rise(f,c.SHOT02_B02,30),volume=rise(f,c.SHOT02_B03,24),long=rise(f,c.SHOT02_B04,30),short=rise(f,c.SHOT02_B05,30),payoff=rise(f,c.SHOT02_B06,22),term=rise(f,c.SHOT02_B07,18),exit=rise(f,c.SHOT02_B08,30);
 const initialCalendar=(1-model)*(1-exit),restored=term*(1-exit);
 const modelAlpha=model*(1-term);
 const calendar=Math.max(initialCalendar,restored);
 const zoom=previous.zoom-10*model+8*term-5*exit;
 const lookX=previous.lookX+.8*model-.65*term+1.35*exit;
 const progress=Math.min(.99,previous.progress+.02*rise(f,0,45)+.05*f/p.durationInFrames);
 return {previous,model,volume,long,short,payoff,term,exit,calendar,modelAlpha,zoom,lookX,progress,frame:f,request:exit,preloadFocus:rise(f,c.SHOT02_B01,18)};
}
export function timeWindowWidth(hours:number){return 660*hours/24;}
export function slotPositions(hours:number){return Array.from({length:12},(_,i)=>(i+.5)*timeWindowWidth(hours)/12);}
