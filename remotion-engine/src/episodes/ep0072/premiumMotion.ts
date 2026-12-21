/** Presentation only; provider cue identities and render admission stay in p2Timing.ts. */
export const clamp01=(n:number)=>Math.max(0,Math.min(1,n));
export const ease=(n:number)=>{const t=clamp01(n);return t*t*(3-2*t);};
export function reveal(frame:number,start:number,end:number,max=22){
 return ease((frame-start)/Math.max(1,Math.min(max,end-start-1)));
}
/** V10 presentation-only delay. Never move a provider cue or replay RSA recovery. */
export const V10_PRIVATE_KEY_EXTRA_FRAMES=60;
export const V10_APPROVAL_TRANSITION_FRAMES=24;
export function v10ApprovalBoundary(cues:readonly number[]){
 const end=cues[4]+V10_PRIVATE_KEY_EXTRA_FRAMES;
 // Preserve V8's 12-frame title entrance, 10-frame exit and 24-frame hardware crossfade.
 // Require at least one fully revealed terminal frame before the unchanged TRUST boundary.
 if(cues.length!==8||cues[4]-cues[3]<23||cues[5]-end<V10_APPROVAL_TRANSITION_FRAMES+1)throw Error('EP0072_V10_EDITORIAL_WINDOW_TOO_SHORT');
 return end;
}
export function premiumMotion(frame:number,cues:readonly number[],duration:number){
 if(cues.length!==8||cues.some((n,i)=>!Number.isInteger(n)||n<0||n>=duration||(i>0&&n<=cues[i-1]))||!Number.isInteger(frame)||frame<0||frame>=duration)throw Error('EP0072_PREMIUM_TIMELINE_INVALID');
 const [coffee,card,hypothesis,recovery,approval,question,scope,follow]=cues;
 const c=reveal(frame,coffee,card,30),tap=reveal(frame,card,hypothesis,32);
 const threat=reveal(frame,hypothesis,recovery,22),keys=reveal(frame,recovery,approval,30);
 const verdict=reveal(frame,approval,question,24),ask=reveal(frame,question,scope,18);
 const visualVerdict=reveal(frame,v10ApprovalBoundary(cues),question,V10_APPROVAL_TRANSITION_FRAMES);
 const boundary=reveal(frame,scope,follow,18),handoff=reveal(frame,follow,duration,26);
 const posStart=card+Math.floor(Math.min(10,Math.max(0,(hypothesis-card-2)*.24)));
 const pos=reveal(frame,posStart,hypothesis,24);
 const routeStart=posStart+Math.floor(Math.min(8,Math.max(0,(hypothesis-posStart-2)*.28)));
 const flow=reveal(frame,routeStart,hypothesis,20);
 const rsa=threat*(1-visualVerdict);
 const checkout=(1-threat)*(1-handoff);
 const result=visualVerdict*(1-handoff);
 const handoffAlpha=handoff;
 // Camera motion and title opacity are separate from semantic admission.
 const stage=cues.reduce((n,start,i)=>frame>=start?i:n,-1);
 const titleAlpha=stage<0?0:reveal(frame,cues[stage],cues[stage+1]??duration,12);
 const drift=Math.sin(frame*.022);
 return {c,tap,pos,flow,threat,keys,verdict,visualVerdict,ask,boundary,handoff,checkout,rsa,result,handoffAlpha,stage,titleAlpha,
 cameraX:18*drift+35*threat*(1-visualVerdict)-26*handoff,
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
 const terminalX=mix(3.85,mix(0,-4.20,s.handoff),s.visualVerdict);
 const cardX=mix(-3.9,.55,s.tap);
 const cameraX=.055*Math.sin(frame*.022)*s.tap+.32*s.handoff;
 return {
  camera:{x:cameraX,y:.10+.14*s.handoff,zoom:114+3*s.rsa+2*s.result-2*s.handoff},
  cup:pose(mix(-.8,-5.7,s.tap),mix(-1.3,-1.7,s.tap),.35,0,0,0,mix(1.43,.62,s.tap),s.c*s.checkout*(1-.55*s.tap)),
  card:pose(cardX,mix(-.38,-1.40,s.tap),mix(.6,1.43,s.tap),-.16,-.32,mix(.16,.035,s.tap),.82,s.tap*s.checkout),
  terminal:pose(terminalX,-.17,.25,-.08,-.10-.12*s.handoff,.008,mix(1,1.08,s.visualVerdict)-.05*s.handoff,s.pos*(1-s.rsa)),
  rsa:pose(0,-.13,0,-.12,-.14,0,1,s.rsa),
  rack:pose(3.46,-.30,0,-.025,-.10+.035*Math.sin(frame*.018)*s.handoff,0,1,s.handoffAlpha),
  reader:readerActivation(s.tap,s.pos),
  flow:s.flow*s.checkout*readerActivation(s.tap,s.pos),
  handoff:s.handoffAlpha
 };
}

/** The scope cue is still validated and narrated; the preceding editorial moment holds through it. */
export function editorialBeat(frame:number,cues:readonly number[],duration:number,state:ReturnType<typeof premiumMotion>){
 let stage=state.stage===6?5:state.stage;
 if(stage<0)return {stage,alpha:0};
 const approvalStart=v10ApprovalBoundary(cues);
 if(stage===4&&frame<approvalStart)stage=3;
 const end=stage===3?approvalStart:stage===5?cues[7]:cues[stage+1]??duration;
 const start=stage===4?approvalStart:cues[stage];
 const alpha=reveal(frame,start,end,12)*(stage===7?1:ease((end-frame)/Math.max(1,Math.min(10,end-start-1))));
 return {stage,alpha};
}

/** V6 semantic traffic: one ordered exchange, then idle. No looping false approvals. */
export function v6Traffic(frame:number,cues:readonly number[],duration:number){
 const start=cues[7],span=Math.max(1,duration-1-start);
 const t=clamp01((frame-start)/span);
 const step=(a:number,b:number)=>clamp01((t-a)/(b-a));
 return {request:step(.08,.26),ingress:step(.26,.35),compute:step(.35,.47),egress:step(.47,.59),response:step(.59,.98),visibility:ease(t/.08)};
}
export function v6Recovery(frame:number,cues:readonly number[]){
 const start=cues[3],span=Math.max(1,cues[4]-start-1);
 const t=clamp01((frame-start)/Math.min(80,span));
 return {input:ease(t/.18),split:ease((t-.18)/.30),derive:ease((t-.48)/.30),output:ease((t-.78)/.22)};
}
export function v6NearField(frame:number,cues:readonly number[],reader:number){
 const start=cues[1],end=cues[2],t=clamp01((frame-start)/Math.max(1,end-start-1));
 return {alpha:reader*ease(t/.18)*ease((1-t)/.16),phase:clamp01((t-.16)/.68)};
}

/** Subdivide each main traffic interval without overlapping the outgoing and returning carriers. */
export function v6TrafficSegments(t:ReturnType<typeof v6Traffic>){
 const sub=(p:number,a:number,b:number)=>clamp01((p-a)/(b-a));
 return [t.request,t.ingress,t.compute,sub(t.egress,0,.4),sub(t.egress,.4,1),
 sub(t.response,0,.15),sub(t.response,.15,.37),sub(t.response,.37,.49),sub(t.response,.49,1)];
}

/** V7 educational diagram, not a fictional physical RSA machine. */
export const V7_RSA_X=[300,740,1180,1620] as const;
export const V7_REQUEST='#27CFF5',V7_RESPONSE='#46DBA2';
export function v7Diagram(frame:number,cues:readonly number[]){
 const r=v6Recovery(frame,cues);
 const active=frame<cues[3]||r.input<1?0:r.split<1?1:r.derive<1?2:3;
 return {active,known:1,split:r.split,derive:r.derive,recovered:r.output};
}
/** Every adjacent segment shares the exact endpoint. All rack points are local coordinates. */
export const V7_RACK_POINTS={
 intake:[-2.785,1.02,.76],upperLeft:[-2.04,.77,.82],upperRight:[2.04,.77,.82],
 middleRight:[2.04,-.32,.82],middleLeft:[-2.04,-.32,.82],
 lowerLeft:[-2.04,-1.41,.82],lowerRight:[2.04,-1.41,.82],outlet:[-2.785,-1.16,.76]
} satisfies Record<string,V4Vec>;
export const V7_TERMINAL_PORTS={request:[1.535,.10,.25],response:[1.535,-.42,.25]} satisfies Record<string,V4Vec>;
export function v7PacketState(p:number){
 const progress=clamp01(p);
 return {progress,active:progress>0&&progress<1,rail:.64+.26*progress,head:progress>0&&progress<1?Math.min(1,.55+progress*5,.55+(1-progress)*5):0};
}

export const V7_RACK_ROUTE=[V7_RACK_POINTS.intake,V7_RACK_POINTS.upperLeft,V7_RACK_POINTS.upperRight,V7_RACK_POINTS.middleRight,V7_RACK_POINTS.middleLeft,V7_RACK_POINTS.lowerLeft,V7_RACK_POINTS.lowerRight,V7_RACK_POINTS.outlet];

/** Episode-local V8 grade: neutral graphite pool, near-black perimeter. No changes to shared backgrounds or lighting. */
export const V8_DARK_GRADE=Object.freeze({base:'#040609',mid:'#090C10',focus:'#11161B'});
