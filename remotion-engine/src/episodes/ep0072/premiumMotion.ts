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

/** EP005-compatible physical world positions. Values in world units, not screen pixels. */
export type V4Vec=[number,number,number];
export type V4Pose={position:V4Vec;rotation:V4Vec;scale:number;alpha:number};
const mix=(a:number,b:number,t:number)=>a+(b-a)*t;
export function physicalLayout(frame:number,s:ReturnType<typeof premiumMotion>){
 const pose=(x:number,y:number,z:number,rx:number,ry:number,rz:number,size:number,alpha:number):V4Pose=>({
  position:[x,y-.16*(1-alpha),z],rotation:[rx,ry,rz],scale:size*Math.max(.015,Math.sqrt(clamp01(alpha))),alpha:clamp01(alpha)
 });
 const terminalX=mix(3.85,mix(0,-4.20,s.handoff),s.verdict);
 const cardX=mix(-3.9,.05,s.tap);
 const cameraX=.055*Math.sin(frame*.022)*s.tap+.32*s.handoff;
 return {
  camera:{x:cameraX,y:.10+.14*s.handoff,zoom:114+3*s.rsa+2*s.result-2*s.handoff},
  cup:pose(mix(-.8,-5.7,s.tap),mix(-1.3,-1.7,s.tap),.35,0,0,0,mix(1.43,.62,s.tap),s.c*s.checkout*(1-.55*s.tap)),
  card:pose(cardX,mix(-.38,-1.05,s.tap),mix(.6,1.10,s.tap),-.10,-.13,mix(.16,.035,s.tap),1.02,s.tap*s.checkout),
  terminal:pose(terminalX,-.17,.25,-.08,-.10-.12*s.handoff,.008,mix(1,1.08,s.verdict)-.05*s.handoff,s.pos*(1-s.rsa)),
  rsa:pose(0,-.12,0,-.025,-.04,0,1,s.rsa),
  rack:pose(3.46,-.30,0,-.025,-.10+.035*Math.sin(frame*.018)*s.handoff,0,1,s.handoffAlpha),
  reader:readerActivation(s.tap,s.pos),
  flow:s.flow*s.checkout*readerActivation(s.tap,s.pos),
  handoff:s.handoffAlpha
 };
}

/** The scope cue is still validated and narrated; the preceding editorial moment holds through it. */
export function editorialBeat(frame:number,cues:readonly number[],duration:number,state:ReturnType<typeof premiumMotion>){
 const stage=state.stage===6?5:state.stage;
 if(stage<0)return {stage,alpha:0};
 const end=stage===5?cues[7]:cues[stage+1]??duration;
 const start=cues[stage];
 const alpha=reveal(frame,start,end,12)*(stage===7?1:ease((end-frame)/Math.max(1,Math.min(10,end-start-1))));
 return {stage,alpha};
}
