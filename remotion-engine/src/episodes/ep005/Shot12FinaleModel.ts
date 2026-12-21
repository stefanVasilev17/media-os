export const EVENTS=['SHOT12_E01','SHOT12_E02','SHOT12_E03','SHOT12_E04','SHOT12_E05','SHOT12_E06','SHOT12_E07','SHOT12_E08','SHOT12_E09','SHOT12_E10','SHOT12_E11','SHOT12_E12','SHOT12_E13','SHOT12_E14'] as const;
export type Clock=Record<typeof EVENTS[number],number>;
export const PREVIEW_CLOCK:Clock={SHOT12_E01:2,SHOT12_E02:125,SHOT12_E03:235,SHOT12_E04:350,SHOT12_E05:475,SHOT12_E06:590,SHOT12_E07:690,SHOT12_E08:795,SHOT12_E09:915,SHOT12_E10:1040,SHOT12_E11:1250,SHOT12_E12:1400,SHOT12_E13:1680,SHOT12_E14:1810};
const clamp=(t:number)=>Math.max(0,Math.min(1,t));
const ease=(f:number,a:number,b:number)=>{const t=clamp((f-a)/Math.max(1,b-a));return t*t*(3-2*t);};
export function validateClock(c:Clock,duration:number){
 if(!Number.isInteger(duration)||duration<600||duration>9000||!c||Object.keys(c).length!==EVENTS.length)throw Error('SHOT12_DURATION_OR_CUE_CLOCK');
 let prev=-1;for(const id of EVENTS){const f=c[id];if(!Number.isInteger(f)||f<=prev||f>=duration-15)throw Error('SHOT12_CUE_ORDER '+id);prev=f;}
 if(c.SHOT12_E05-c.SHOT12_E04<18||c.SHOT12_E06-c.SHOT12_E05<18||c.SHOT12_E12-c.SHOT12_E11<18||duration-c.SHOT12_E14<60)throw Error('SHOT12_REAL_EVENT_PACING_REQUIRED');
}
export function finaleState(frame:number,c:Clock,duration:number){
 const f=Math.max(0,Math.min(duration-1,frame));
 const [intro,preloadWindow,permission,verify,release,journey,preload,cdn,shared,access,version,transfer,infra,repeat]=EVENTS.map(id=>c[id]);
 const handoff=ease(f,1,Math.min(72,preloadWindow)),home=ease(f,1,Math.min(105,preloadWindow));
 const recap=ease(f,journey,journey+36),pullback=ease(f,journey,Math.min(journey+90,cdn));
 const applications=ease(f,transfer,transfer+36),conclusion=ease(f,repeat,repeat+36);
 const step=f>=version?4:f>=access?3:f>=shared?2:f>=cdn?1:f>=preload?0:-1;
 const oldOpacity=clamp(1-2*handoff),consoleOpacity=clamp(2*handoff-1)*clamp(1-2*recap),recapOpacity=clamp(2*recap-1)*clamp(1-2*applications),applicationOpacity=clamp(2*applications-1)*clamp(1-2*conclusion),closingOpacity=clamp(2*conclusion-1);
 return {f,handoff,home,recap,pullback,applications,conclusion,step,oldOpacity,consoleOpacity,recapOpacity,applicationOpacity,closingOpacity,preloadWindow:ease(f,preloadWindow,preloadWindow+24),permission:ease(f,permission,permission+18),verify:ease(f,verify,verify+24),release:ease(f,release,release+24),infra:ease(f,infra,infra+24),downloadComplete:true,playAuthorized:false};
}
