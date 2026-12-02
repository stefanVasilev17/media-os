import {rise} from './Shot01State.ts';
import {clamp,lerp,span,ORIGIN_PORT} from './Shot04State.ts';
import {cachePort} from './Shot05State.ts';
import {shot07State,validateShot07,PREVIEW as PRIOR_PREVIEW} from './Shot07State.ts';
import type {Shot07Props} from './Shot07State.ts';
import {lockedShot07End,SHOT08_PREDECESSOR} from './Shot08Continuity.ts';
import type {Shot08ContinuityInput} from './Shot08Continuity.ts';
import type {V3} from './Shot03State.ts';
import {SOURCE_SHA} from './Shot03State.ts';
export const EP005_SHOT08_COMPOSITION='EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL';
export const NARRATION_WHITESPACE_SHA='584c8429c870e019339c2f11df5111a7a3fe1790660fea38a0a837b3e2f0b93e';
export const EVENTS=['SHOT08_E01','SHOT08_E02','SHOT08_E03','SHOT08_E04','SHOT08_E05','SHOT08_E06','SHOT08_E07','SHOT08_E08','SHOT08_E09','SHOT08_E10','SHOT08_E11','SHOT08_E12','SHOT08_E13'] as const;
export type EventId=typeof EVENTS[number];
export type Shot08Props={durationInFrames:number;cueFrames:Record<EventId,number>;previousProps:Shot07Props;previewOnly:boolean;expectedSourceCommit?:string;sourceSha256?:string;assetSha256?:string;directorCpuApproved?:boolean;voiceTakeId?:string;narrationSha256?:string}&Partial<Omit<Shot08ContinuityInput,'previousProps'>>;
export const MRAP_TITLE='S3 Multi-Region Access Point',MRAP_BODY='One global endpoint for storage in multiple AWS Regions.';
export const REPLICATION_TITLE='Replication',REPLICATION_BODY='Copying objects between storage regions as a separate process.';
export const MRAP_MIN=204,REPLICATION_MIN=174;
export const REGION_A:V3=[10.7,1.45,1.2],REGION_B:V3=[17.4,1.45,-4.8],REGION_C:V3=[17.4,1.45,5.9],ENDPOINT:V3=[7.2,.72,-5.7];
export const REGION_LABEL_OFFSETS:readonly [number,number][]=[[200,-30],[0,-150],[280,0]];
export const REGION_LABEL_WIDTH=224,REGION_LABEL_PATCH_MAX_HEIGHT=98,REGION_LABEL_BASE_MAX_HEIGHT=70;
export const REQUEST_ROUTES:V3[][]=[
 [cachePort,[5.15,.055,-5.7],[6.05,.055,-5.7],[8.35,.055,-5.7],[8.35,.055,1.7],ORIGIN_PORT],
 [cachePort,[5.15,.055,-5.7],[6.05,.055,-5.7],[8.35,.055,-5.7],[15.95,.055,-5.7],[15.95,.055,-4.8]],
 [cachePort,[5.15,.055,-5.7],[6.05,.055,-5.7],[8.35,.055,-5.7],[8.35,.055,5.9],[15.95,.055,5.9]]
];
export const REPLICATION_ROUTES:V3[][]=[
 [[12.12,.055,1.2],[20.15,.055,1.2],[20.15,.055,-4.8],[18.82,.055,-4.8]],
 [[12.12,.055,1.2],[20.15,.055,1.2],[20.15,.055,5.9],[18.82,.055,5.9]]
];
export const PREVIEW:Shot08Props={durationInFrames:2100,previewOnly:true,previousProps:PRIOR_PREVIEW,cueFrames:{SHOT08_E01:2,SHOT08_E02:170,SHOT08_E03:300,SHOT08_E04:470,SHOT08_E05:620,SHOT08_E06:720,SHOT08_E07:850,SHOT08_E08:1000,SHOT08_E09:1160,SHOT08_E10:1300,SHOT08_E11:1510,SHOT08_E12:1700,SHOT08_E13:1870}};
export function validateShot08(p:Shot08Props,production=false){
 if(!Number.isInteger(p.durationInFrames)||p.durationInFrames<600||p.durationInFrames>9000||!p.cueFrames||Object.keys(p.cueFrames).length!==EVENTS.length)throw Error('SHOT08_DURATION_OR_EVENT_CLOCK');
 let prev=-1;for(const id of EVENTS){const f=p.cueFrames[id];if(!Number.isInteger(f)||f<=prev||f>=p.durationInFrames-15)throw Error('SHOT08_EVENT_ORDER '+id);prev=f;}
 const c=p.cueFrames;
 if(c.SHOT08_E04-c.SHOT08_E02<MRAP_MIN||c.SHOT08_E09-c.SHOT08_E07<REPLICATION_MIN||c.SHOT08_E03-c.SHOT08_E02<24||c.SHOT08_E05-c.SHOT08_E04<24||c.SHOT08_E10-c.SHOT08_E09<36||c.SHOT08_E11-c.SHOT08_E10<36||c.SHOT08_E12-c.SHOT08_E11<24)throw Error('SHOT08_REAL_EVENT_PACING_REQUIRED');
 validateShot07(p.previousProps,false);
 if(production){
  if(p.previewOnly!==false||p.directorCpuApproved!==true||p.sourceSha256!==SOURCE_SHA||!p.voiceTakeId||!/^[a-f0-9]{64}$/.test(p.narrationSha256??'')||!/^[a-f0-9]{64}$/.test(p.assetSha256??'')||!/^[a-f0-9]{40}$/.test(p.expectedSourceCommit??''))throw Error('SHOT08_APPROVED_REAL_SOURCE_REQUIRED');
  lockedShot07End(p as Shot08ContinuityInput);
 }
}
export function shot08State(frame:number,p:Shot08Props){
 const c=p.cueFrames,f=Math.max(0,Math.min(p.durationInFrames-1,frame));
 const prior=shot07State(p.previousProps.durationInFrames-1,p.previousProps);
 const settle=Math.min(75,Math.max(3,c.SHOT08_E02));
 const intro=.12*rise(f,0,settle)+.88*rise(f,settle,Math.max(1,c.SHOT08_E03-settle));
 const reveal=rise(f,c.SHOT08_E02,Math.min(36,c.SHOT08_E03-c.SHOT08_E02));
 const overview=rise(f,c.SHOT08_E02,Math.max(1,c.SHOT08_E03-c.SHOT08_E02));
 const pose={lookX:lerp(prior.pose.lookX,10.8,intro),zoom:lerp(prior.pose.zoom,47,intro),wide:lerp(prior.pose.wide,.90,intro),handoff:lerp(prior.pose.handoff,.04,intro),offsetY:lerp(prior.pose.offsetY,1.0,intro)};
 const oldReplay=1-rise(f,Math.max(1,c.SHOT08_E02-36),36);
 const patch=rise(f,c.SHOT08_E04,Math.min(24,c.SHOT08_E05-c.SHOT08_E04));
 const separate=rise(f,c.SHOT08_E06,20),replication=rise(f,c.SHOT08_E07,24),identity=rise(f,c.SHOT08_E08,20);
 const copyT=span(f,c.SHOT08_E09,c.SHOT08_E10),copies=[1,clamp(copyT*1.35),clamp((copyT-.18)/.82)];
 const copied=[patch>=1,copies[1]>=1,copies[2]>=1];
 const checks=[span(f,c.SHOT08_E10,c.SHOT08_E10+Math.floor((c.SHOT08_E11-c.SHOT08_E10)*.65)),span(f,c.SHOT08_E10+Math.floor((c.SHOT08_E11-c.SHOT08_E10)*.15),c.SHOT08_E11-1),span(f,c.SHOT08_E10+Math.floor((c.SHOT08_E11-c.SHOT08_E10)*.28),c.SHOT08_E11-1)];
 const ready=copied.map((v,i)=>v&&f>=c.SHOT08_E10&&checks[i]>=1);
 const allReady=ready.every(Boolean),published=allReady&&f>=c.SHOT08_E11;
 const publish=published?rise(f,c.SHOT08_E11,20):0,conclusion=rise(f,c.SHOT08_E12,24),readinessContrast=rise(f,c.SHOT08_E13,20);
 const routeCycle=f>=c.SHOT08_E03?(f-c.SHOT08_E03)%108:-1;
 const routeRegion=routeCycle<0?0:Math.floor((f-c.SHOT08_E03)/108)%3;
 const routeT=routeCycle<0?0:clamp(routeCycle/78);
 return {f,prior,pose,intro,reveal,overview,oldReplay,patch,separate,replication,identity,copies,copied,checks,ready,allReady,published,publish,conclusion,readinessContrast,routeRegion,routeT,routeActive:routeCycle>=0&&routeCycle<78,requestedVersion:published?'1.1':'1.0',manifestVersion:published?'1.1':'1.0',retainedVersion:'1.0',downloadVerified:prior.verified};
}
