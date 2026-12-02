export const EVENTS=['SHOT11_E01','SHOT11_E02','SHOT11_E03','SHOT11_E04','SHOT11_E05','SHOT11_E06','SHOT11_E07','SHOT11_E08','SHOT11_E09','SHOT11_E10','SHOT11_E11','SHOT11_E12'] as const;
export type Clock=Record<typeof EVENTS[number],number>;
export const PREVIEW_CLOCK:Clock={SHOT11_E01:2,SHOT11_E02:380,SHOT11_E03:470,SHOT11_E04:650,SHOT11_E05:800,SHOT11_E06:960,SHOT11_E07:1140,SHOT11_E08:1330,SHOT11_E09:1450,SHOT11_E10:1550,SHOT11_E11:1660,SHOT11_E12:1840};
export const VOLUME=Object.freeze({userPB:200,cacheRatio:.95,cachePB:190,upstreamPB:10});
const clamp=(t:number)=>Math.max(0,Math.min(1,t));
const range=(f:number,a:number,b:number)=>clamp((f-a)/Math.max(1,b-a));
const ease=(f:number,a:number,b:number)=>{const t=range(f,a,b);return t*t*(3-2*t);};
export function validateClock(c:Clock,duration:number){
 if(!Number.isInteger(duration)||duration<600||duration>9000||!c||Object.keys(c).length!==EVENTS.length)throw Error('SHOT11_DURATION_OR_CUE_CLOCK');
 let prev=-1;for(const id of EVENTS){const f=c[id];if(!Number.isInteger(f)||f<=prev||f>=duration-15)throw Error('SHOT11_CUE_ORDER '+id);prev=f;}
 if(c.SHOT11_E04-c.SHOT11_E03<18||c.SHOT11_E06-c.SHOT11_E05<18||c.SHOT11_E09-c.SHOT11_E08<12||duration-c.SHOT11_E12<30)throw Error('SHOT11_REAL_EVENT_PACING_REQUIRED');
}
export function volumeState(frame:number,c:Clock,duration:number){
 const f=Math.max(0,Math.min(duration-1,frame));
 const [intro,route,ratio,upstream,extra,pay,delay,measure,completion,time,load,final]=EVENTS.map(id=>c[id]);
 const handoff=ease(f,1,Math.max(2,Math.min(84,route)));
 const routeReveal=ease(f,route,route+24),ratioReveal=ease(f,ratio,ratio+24),upstreamReveal=ease(f,upstream,upstream+24),extraReveal=ease(f,extra,extra+24);
 const cost=ease(f,pay,pay+24),delayReveal=ease(f,delay,delay+24),outcomes=ease(f,measure,measure+24);
 return {...VOLUME,f,handoff,routeReveal,ratioReveal,upstreamReveal,extraReveal,cost,delayReveal,outcomes,completion:ease(f,completion,completion+18),time:ease(f,time,time+18),load:ease(f,load,load+18),final:ease(f,final,final+24),trafficOpacity:clamp(1-2*cost),costOpacity:clamp(2*cost-1)*clamp(1-2*outcomes),outcomeOpacity:clamp(2*outcomes-1),oldLabOpacity:clamp(1-2*handoff),newLabOpacity:clamp(2*handoff-1)};
}
