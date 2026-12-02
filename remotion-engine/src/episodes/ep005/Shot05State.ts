import {rise} from './Shot01State.ts';
import {shot04State,validateShot04,PREVIEW as PRIOR_PREVIEW,span,lerp,clamp} from './Shot04State.ts';
import {SOURCE_SHA} from './Shot03State.ts';
import type {Shot04Props} from './Shot04State.ts';
import type {V3} from './Shot03State.ts';
export const EP005_SHOT05_COMPOSITION='EP005-SHOT05-RIGHT-TO-DOWNLOAD-V1-VISUAL';
export const PREVIOUS_RENDER='b3962798-aee2-41f1-9dda-9ff10394424e',PREVIOUS_SOURCE='ccdc01ac2558da2d288091d5441769df849e0136';
export const NARRATION_SHA='72777ba74fb58f4db54a21a2a92c87d548dbba067cce7866e6f053ed0bef1c3d';
export const BEATS=['SHOT05_B01','SHOT05_B02','SHOT05_B03','SHOT05_B04','SHOT05_B05','SHOT05_B06','SHOT05_B07','SHOT05_B08'] as const;
export type Shot05Props={durationInFrames:number;cueFrames:Record<typeof BEATS[number],number>;termStartFrame:number;previewOnly:boolean;previousProps:Shot04Props;previousRenderId?:string;previousSourceCommit?:string;previousVideoSha256?:string;previousLastFrameDataUri?:string;expectedSourceCommit?:string;sourceSha256?:string;assetSha256?:string;directorCpuApproved?:boolean;voiceTakeId?:string};
export const SIGNED_TITLE='Signed URL',SIGNED_BODY='A link with cryptographic proof of permission under specified conditions.';
export const TERM_MIN=193;
export const PREVIEW:Shot05Props={durationInFrames:1920,cueFrames:{SHOT05_B01:0,SHOT05_B02:120,SHOT05_B03:510,SHOT05_B04:690,SHOT05_B05:960,SHOT05_B06:1110,SHOT05_B07:1290,SHOT05_B08:1650},termStartFrame:720,previewOnly:true,previousProps:PRIOR_PREVIEW};
export const A:V3=[-8.5,0,-3.6],B:V3=[-8.5,0,3.8],C:V3=[-8.5,0,0.2];
export const SERVICE:V3=[-.8,1.4,-7.2],CACHE:V3=[6.5,1.06,0],GATE:V3=[-.8,.75,.2];
export const gateIn=(i:number):V3=>[-1.85,.055,[-2.35,2.65,.2][i]];
export const gateOut=(i:number):V3=>[.25,.055,[-2.35,2.65,.2][i]];
export const cachePort:V3=[5.15,.055,0];
export const clientPort=(p:V3):V3=>[p[0]+1.8,.055,p[2]];
export const deniedPort:V3=[-1.85,.055,5.25];
export function mix(a:V3,b:V3,t:number):V3{return [lerp(a[0],b[0],t),lerp(a[1],b[1],t),lerp(a[2],b[2],t)];}
export function validateShot05(p:Shot05Props,production=false){
 if(!Number.isInteger(p.durationInFrames)||p.durationInFrames<600||p.durationInFrames>9000||!p.cueFrames||Object.keys(p.cueFrames).length!==8)throw Error('SHOT05_DURATION_OR_EIGHT_CUES');
 let previous=-1;for(const id of BEATS){const f=p.cueFrames[id];if(!Number.isInteger(f)||f<=previous||f>=p.durationInFrames-15)throw Error('SHOT05_CUE_ORDER '+id);previous=f;}
 const c=p.cueFrames;
 if(!Number.isInteger(p.termStartFrame)||p.termStartFrame<c.SHOT05_B04||c.SHOT05_B06-p.termStartFrame<TERM_MIN)throw Error('SHOT05_TERM_READING_WINDOW');
 validateShot04(p.previousProps,false);
 if(production&&(!p.directorCpuApproved||p.previewOnly!==false||p.sourceSha256!==SOURCE_SHA||p.previousRenderId!==PREVIOUS_RENDER||p.previousSourceCommit!==PREVIOUS_SOURCE||p.previousProps.durationInFrames!==1970||p.previousProps.expectedSourceCommit!==PREVIOUS_SOURCE||p.previousProps.directorCpuApproved!==true||p.previousProps.previewOnly!==false||p.previousProps.sourceSha256!==SOURCE_SHA||!/^[a-f0-9]{64}$/.test(p.previousVideoSha256??'')||!p.previousLastFrameDataUri?.startsWith('data:image/png;base64,')||!p.voiceTakeId||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??'')))throw Error('SHOT05_EXACT_PREDECESSOR_AND_TAKE_REQUIRED');
}
export function shot05State(frame:number,p:Shot05Props){
 const c=p.cueFrames,f=Math.max(0,Math.min(p.durationInFrames-1,frame)),prior=shot04State(p.previousProps.durationInFrames-1,p.previousProps);
 const focus=rise(f,1,Math.max(1,Math.min(84,c.SHOT05_B02-1)));
 const rights=rise(f,c.SHOT05_B02,16),service=rise(f,c.SHOT05_B03,22),proof=rise(f,c.SHOT05_B04,16),gate=rise(f,c.SHOT05_B05-12,12);
 const thirdLayout=rise(f,c.SHOT05_B07,18),third=rise(f,c.SHOT05_B07+18,18),identity=rise(f,c.SHOT05_B08,18);
 const query=span(f,c.SHOT05_B03+20,c.SHOT05_B04);
 const signReturn=span(f,c.SHOT05_B04,c.SHOT05_B04+Math.max(1,Math.round((c.SHOT05_B05-c.SHOT05_B04)*.35)));
 const approach=span(f,c.SHOT05_B05,c.SHOT05_B05+Math.max(1,Math.round((c.SHOT05_B06-c.SHOT05_B05)*.55)));
 const allowed=approach>=1,denied=f>=c.SHOT05_B06;
 const lookup=span(f,c.SHOT05_B05+Math.max(1,Math.round((c.SHOT05_B06-c.SHOT05_B05)*.55)),c.SHOT05_B06);
 const reject=span(f,c.SHOT05_B06,c.SHOT05_B06+Math.max(1,Math.round((c.SHOT05_B07-c.SHOT05_B06)*.35)));
 const delivery=span(f,c.SHOT05_B06,c.SHOT05_B07);
 const thirdT=span(f,c.SHOT05_B07+36,c.SHOT05_B08),thirdQuery=clamp(thirdT*5),thirdProof=clamp((thirdT-.20)*5),thirdApproach=clamp((thirdT-.40)*5),thirdAllowed=thirdApproach>=1;
 const thirdLookup=clamp((thirdT-.60)*7),thirdDelivery=clamp((thirdT-.75)*4);
 // No data bytes are emitted to player B; each response requires its own valid proof and shared slot.
 const aBytes=allowed&&lookup>=1?delivery:0,cBytes=thirdAllowed&&thirdLookup>=1?thirdDelivery:0;
 const aPos=mix([-12.6,0,2.4],A,focus),bPos=mix([-12.6,0,-1.7],B,focus);
 // Temporarily separate the two devices in x while their screen order changes.
 aPos[0]+=2.8*Math.sin(Math.PI*focus);bPos[0]-=2.8*Math.sin(Math.PI*focus);
 aPos[2]=lerp(aPos[2],-5.5,thirdLayout);bPos[2]=lerp(bPos[2],5.5,thirdLayout);
 const deviceScale=lerp(lerp(.52,.61,focus),.49,thirdLayout);
 const camera={lookX:lerp(prior.lookX,lerp(-1.6,-.8,identity),focus),zoom:lerp(prior.zoom,lerp(lerp(64,60,thirdLayout),62,identity),focus),wide:lerp(prior.wide,lerp(.68,.85,thirdLayout),focus),handoff:lerp(prior.handoff,.04,focus)};
 return {f,prior,focus,rights,service,proof,gate,thirdLayout,third,identity,deviceScale,query,signReturn,approach,allowed,denied,lookup,reject,delivery,thirdT,thirdQuery,thirdProof,thirdApproach,thirdAllowed,thirdLookup,thirdDelivery,aBytes,bBytes:0,cBytes,aPos,bPos,camera,cacheFilled:true,contentId:'FILE A',cacheCopies:1};
}
