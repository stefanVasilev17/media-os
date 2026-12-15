/** Presentation only; provider cue identities and render admission stay in p2Timing.ts. */
export const clamp01=(n:number)=>Math.max(0,Math.min(1,n));
export const ease=(n:number)=>{const t=clamp01(n);return t*t*(3-2*t);};
export function reveal(frame:number,start:number,end:number,max=22){
 return ease((frame-start)/Math.max(1,Math.min(max,end-start-1)));
}
export function premiumMotion(frame:number,cues:readonly number[],duration:number){
 if(cues.length!==8||cues.some((n,i)=>!Number.isInteger(n)||n<0||n>=duration||(i>0&&n<=cues[i-1]))||!Number.isInteger(frame)||frame<0||frame>=duration)throw Error('EP0072_PREMIUM_TIMELINE_INVALID');
 const [coffee,card,hypothesis,recovery,approval,question,scope,follow]=cues;
 const c=reveal(frame,coffee,card,30),tap=reveal(frame,card,hypothesis,32);
 const threat=reveal(frame,hypothesis,recovery,22),keys=reveal(frame,recovery,approval,30);
 const verdict=reveal(frame,approval,question,24),ask=reveal(frame,question,scope,18);
 const boundary=reveal(frame,scope,follow,18),handoff=reveal(frame,follow,duration,26);
 const posStart=card+Math.floor(Math.min(10,Math.max(0,(hypothesis-card-2)*.24)));
 const pos=reveal(frame,posStart,hypothesis,24);
 const routeStart=posStart+Math.floor(Math.min(8,Math.max(0,(hypothesis-posStart-2)*.28)));
 const flow=reveal(frame,routeStart,hypothesis,20);
 const rsa=threat*(1-verdict);
 const checkout=(1-threat)*(1-handoff);
 const result=verdict*(1-handoff);
 const handoffAlpha=handoff;
 // Camera motion and title opacity are separate from semantic admission.
 const stage=cues.reduce((n,start,i)=>frame>=start?i:n,-1);
 const titleAlpha=stage<0?0:reveal(frame,cues[stage],cues[stage+1]??duration,12);
 const drift=Math.sin(frame*.022);
 return {c,tap,pos,flow,threat,keys,verdict,ask,boundary,handoff,checkout,rsa,result,handoffAlpha,stage,titleAlpha,
 cameraX:18*drift+35*threat*(1-verdict)-26*handoff,
 cameraY:8*Math.cos(frame*.018)-14*rsa,
 cameraScale:1+.035*c*(1-tap)+.045*rsa+.025*result-.018*handoff};
}

/** V3 keeps the approved semantic timing while exposing ordered internal visual stages. */
export const TOY_RSA=Object.freeze({p:61,q:53,n:3233,e:17,phi:3120,d:2753});
export function recoveryStages(keys:number){
 return {split:ease(keys*2.7),derive:ease((keys-.38)*2.5),output:ease((keys-.78)/.22)};
}
export function readerActivation(tap:number,terminalReveal:number){
 return ease((tap-.45)/.55)*clamp01(terminalReveal);
}
