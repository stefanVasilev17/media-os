export const EVENTS=['SHOT09_E01','SHOT09_E02','SHOT09_E03','SHOT09_E04','SHOT09_E05','SHOT09_E06','SHOT09_E07','SHOT09_E08','SHOT09_E09','SHOT09_E10','SHOT09_E11','SHOT09_E12'] as const;
export type EventId=typeof EVENTS[number];
export type Clock=Record<EventId,number>;
export const PREVIEW_CLOCK:Clock={SHOT09_E01:2,SHOT09_E02:138,SHOT09_E03:235,SHOT09_E04:450,SHOT09_E05:655,SHOT09_E06:940,SHOT09_E07:1085,SHOT09_E08:1180,SHOT09_E09:1340,SHOT09_E10:1510,SHOT09_E11:1680,SHOT09_E12:1810};
export const FAILOVER_TITLE='Failover',FAILOVER_BODY='Switching work to another destination when the original cannot serve it.';
export const FAILOVER_MIN=192;
export function validateClock(c:Clock,duration:number){
 if(!Number.isInteger(duration)||duration<600||duration>9000||!c||Object.keys(c).length!==EVENTS.length)throw Error('SHOT09_DURATION_OR_CUE_CLOCK');
 let prev=-1;for(const id of EVENTS){const f=c[id];if(!Number.isInteger(f)||f<=prev||f>=duration-15)throw Error('SHOT09_CUE_ORDER '+id);prev=f;}
 if(c.SHOT09_E03-c.SHOT09_E02<24||c.SHOT09_E04-c.SHOT09_E03<48||c.SHOT09_E05-c.SHOT09_E04<48||c.SHOT09_E06-c.SHOT09_E05<48||c.SHOT09_E07-c.SHOT09_E06<24||c.SHOT09_E08-c.SHOT09_E07<12||c.SHOT09_E09-c.SHOT09_E08<24||duration-c.SHOT09_E09<FAILOVER_MIN)throw Error('SHOT09_REAL_EVENT_PACING_REQUIRED');
}
const clamp=(t:number)=>Math.max(0,Math.min(1,t));
const range=(f:number,a:number,b:number)=>clamp((f-a)/Math.max(1,b-a));
const smooth=(f:number,a:number,b:number)=>{const t=range(f,a,b);return t*t*(3-2*t);};
export function failoverState(frame:number,c:Clock,duration:number){
 const f=Math.max(0,Math.min(duration-1,frame));
 const [rollout,aDown,hit,miss,bOld,bMissing,toC,cReady,failover,routing,healthy,both]=EVENTS.map(id=>c[id]);
 const later=smooth(f,rollout,Math.min(rollout+72,aDown));
 const aUnavailable=f>=aDown,bStale=f>=bOld,cVerified=f>=cReady;
 const hitActive=f>=hit&&f<miss;
 const missActive=f>=miss&&f<bOld;
 const bActive=f>=bOld&&f<toC;
 const cActive=f>=toC;
 const aT=range(f,miss,Math.max(miss+1,bOld-12));
 const bT=range(f,bOld,bMissing),bError=f>=bMissing&&f<toC;
 const cT=range(f,toC,Math.max(cReady+1,failover-12));
 const cArrived=cVerified&&cT>=1;
 const cResponding=cArrived&&f>=failover-12;
 const hitCycle=hitActive?(f-hit)%96:0;
 const cacheSuccess=hitActive&&hitCycle>=42;
 const responseT=cResponding?clamp((f-Math.max(cReady+1,failover-12))/72):0;
 const regionOnline=[!aUnavailable,true,true],versionPresent=[true,!bStale,true];
 const eligible=[!aUnavailable,!bStale,cVerified];
 const termEnd=Math.min(duration,Math.max(routing,failover+FAILOVER_MIN));
 return {f,later,aUnavailable,bStale,cVerified,hitActive,missActive,bActive,cActive,aT,bT,bError,cT,cArrived,cResponding,responseT,hitCycle,cacheSuccess,regionOnline,versionPresent,eligible,termEnd,compare:smooth(f,healthy,Math.min(healthy+24,both)),both:smooth(f,both,Math.min(both+24,duration-1)),routingOnly:f>=routing&&f<healthy};
}
