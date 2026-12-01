export const EVENTS=['SHOT10_E01','SHOT10_E02','SHOT10_E03','SHOT10_E04','SHOT10_E05','SHOT10_E06','SHOT10_E07','SHOT10_E08','SHOT10_E09','SHOT10_E10','SHOT10_E11','SHOT10_E12'] as const;
export type Clock=Record<typeof EVENTS[number],number>;
export const PREVIEW_CLOCK:Clock={SHOT10_E01:2,SHOT10_E02:125,SHOT10_E03:235,SHOT10_E04:395,SHOT10_E05:500,SHOT10_E06:620,SHOT10_E07:790,SHOT10_E08:960,SHOT10_E09:1110,SHOT10_E10:1250,SHOT10_E11:1520,SHOT10_E12:1740};
export const BYTE_TITLE='Byte Hit Ratio',BYTE_BODY='The share of requested bytes served from cache.';
export const BYTE_MIN=192;
export const SAMPLE=Object.freeze({requests:100,hits:99,misses:1,hitMB:1,missMB:100,cachedMB:99,totalMB:199,requestRatio:99/100,byteRatio:99/199});
const clamp=(t:number)=>Math.max(0,Math.min(1,t));
const range=(f:number,a:number,b:number)=>clamp((f-a)/Math.max(1,b-a));
const smooth=(f:number,a:number,b:number)=>{const t=range(f,a,b);return t*t*(3-2*t);};
export function validateClock(c:Clock,duration:number){
 if(!Number.isInteger(duration)||duration<600||duration>9000||!c||Object.keys(c).length!==EVENTS.length)throw Error('SHOT10_DURATION_OR_CUE_CLOCK');
 let prev=-1;for(const id of EVENTS){const f=c[id];if(!Number.isInteger(f)||f<=prev||f>=duration-15)throw Error('SHOT10_CUE_ORDER '+id);prev=f;}
 if(c.SHOT10_E04-c.SHOT10_E03<24||c.SHOT10_E05-c.SHOT10_E04<12||c.SHOT10_E07-c.SHOT10_E06<24||c.SHOT10_E08-c.SHOT10_E07<24||duration-c.SHOT10_E11<BYTE_MIN)throw Error('SHOT10_REAL_EVENT_PACING_REQUIRED');
}
export function metricState(frame:number,c:Clock,duration:number){
 const f=Math.max(0,Math.min(duration-1,frame));
 const [intro,ratio,count,farther,size,small,large,total,cached,half,term,final]=EVENTS.map(id=>c[id]);
 const transition=smooth(f,1,Math.max(2,Math.min(90,ratio)));
 const reveal=smooth(f,ratio,ratio+18);
 const counted=f>=farther?100:f>=count?Math.min(99,Math.floor(range(f,count,farther)*100)):0;
 const miss=counted===100?1:0,hits=Math.min(99,counted);
 const payload=smooth(f,size,Math.max(size+1,small));
 const smallReveal=smooth(f,small,Math.min(small+42,large));
 const largeReveal=smooth(f,large,Math.min(large+48,total));
 const totalReveal=smooth(f,total,total+18);
 const cachedReveal=smooth(f,cached,cached+18);
 const byteReveal=smooth(f,half,half+24);
 const comparison=smooth(f,term,Math.min(term+36,final));
 return {...SAMPLE,f,transition,reveal,counted,hits,miss,payload,smallReveal,largeReveal,totalReveal,cachedReveal,byteReveal,comparison,final:smooth(f,final,final+24),originTravel:range(f,farther,Math.max(farther+1,size)),originPayload:range(f,large,Math.max(large+1,total)),termEnd:Math.min(duration,Math.max(final,term+BYTE_MIN))};
}
