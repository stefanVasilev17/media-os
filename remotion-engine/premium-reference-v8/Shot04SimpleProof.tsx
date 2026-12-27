import React from 'react';
import {AbsoluteFill} from 'remotion';
import {ATPremiumTypographyGate} from '../src/components/architectural-thinking/ATPremiumTypographyGate';
import type {shot04State} from '../src/episodes/ep0072/shot04Timing';
import type {SimpleProofScenePlan} from '../scene-plan-schema.mjs';
import {architectureState} from '../premium-architecture-v3/choreography.mjs';
import type {V8Projection} from '../package-v8-graph.mjs';

// Native editable vector geometry measured from the Director's 1536 x 864 reference.
// Only frame-derived state; no image files, remote requests, fonts or timers.
const C='#4FEFF2',W='#F8FAFD',G='#51E4CB',B='#78CEE9',R='#FF8D99',Y='#F4C95B';
const clamp=(x:number)=>Math.max(0,Math.min(1,x));
const smooth=(x:number)=>{const t=clamp(x);return t*t*(3-2*t);};
type Point=[number,number];
const positions=[476,768,1060];
const paths:Point[][]=positions.map(x=>[[x,554],[x,465],[x,453],[x+(768-x)*.04,444],[x+(768-x)*.10,437],[768+(x-768)*.09,437],[768+(x-768)*.03,431],[768,410]]);
paths[1]=[[768,554],[768,410]];
function along(points:Point[],t:number):Point{
 const lengths=points.slice(1).map((p,i)=>Math.hypot(p[0]-points[i][0],p[1]-points[i][1]));
 let d=clamp(t)*lengths.reduce((a,b)=>a+b,0);
 for(let i=0;i<lengths.length;i++){if(d<=lengths[i]||i===lengths.length-1){const f=lengths[i]?clamp(d/lengths[i]):0;return [points[i][0]+(points[i+1][0]-points[i][0])*f,points[i][1]+(points[i+1][1]-points[i][1])*f];}d-=lengths[i];}
 return points[points.length-1];
}
function Text({x,y,children,size=30,color=W,weight=750,center=false}:{x:number;y:number;children:React.ReactNode;size?:number;color?:string;weight?:number;center?:boolean}){
 return <text x={x} y={y} fontSize={size} fill={color} fontWeight={weight} textAnchor={center?'middle':'start'}>{children}</text>;
}
function Box({x,y,w,h,r=20,color=B,fill='url(#simple-panel)',sw=2.2}:{x:number;y:number;w:number;h:number;r?:number;color?:string;fill?:string;sw?:number}){
 return <rect x={x} y={y} width={w} height={h} rx={r} fill={fill} stroke={color} strokeWidth={sw}/>;
}
function Icon({kind,x,y,size=48,color=C}:{kind:'card'|'shield'|'check'|'proof'|'request'|'cross';x:number;y:number;size?:number;color?:string}){
 return <g transform={'translate('+x+' '+y+') scale('+size/48+')'} fill="none" stroke={color} strokeWidth="3.6" strokeLinecap="round" strokeLinejoin="round">
 {kind==='card'?<><rect x="3" y="9" width="42" height="30" rx="4"/><path d="M4 20H44 M10 30H18"/></>:kind==='shield'?<><path d="M24 3Q33 10 43 12V24Q42 36 24 46Q6 36 5 24V12Q16 10 24 3Z"/><path d="M16 24L22 30L34 17"/></>:kind==='proof'?<><path d="M12 5H29L38 14V43H12Z M29 5V15H38 M18 23H32 M18 30H32"/></>:kind==='request'?<><rect x="5" y="10" width="38" height="28" rx="4"/><path d="M6 13L24 25L42 13"/></>:<><circle cx="24" cy="24" r="20"/>{kind==='cross'?<path d="M15 15L33 33M33 15L15 33"/>:<path d="M14 24L21 31L34 16"/>}</>}
 </g>;
}
function Arrow({x,y,color=C}:{x:number;y:number;color?:string}){return <path d={'M'+x+' '+y+'h36m-10 -10l10 10 -10 10'} stroke={color} strokeWidth="4" fill="none" strokeLinecap="round" strokeLinejoin="round"/>;}
function Card({x,index,active,border}:{x:number;index:number;active:boolean;border?:string}){
 const stroke=border??(index===2?'#A9A7EC':B);
 return <g opacity={active?1:.22}>
 <Box x={x-98} y={558} w={196} h={106} r={16} color={stroke} fill={'url(#simple-card-'+index+')'} sw={3}/>
 <path d={'M'+(x-83)+' 560H'+(x+17)+'L'+(x-57)+' 662H'+(x-83)+'Q'+(x-96)+' 662 '+(x-96)+' 649V573Q'+(x-96)+' 560 '+(x-83)+' 560Z'} fill="#D5F5FF" opacity=".055"/>
 <g transform={'translate('+(x-76)+' 578)'}>
 <rect width="41" height="32" rx="5" fill="url(#simple-chip)" stroke="#B4872F" strokeWidth="1.2"/>
 <path d="M14 1V31 M27 1V31 M1 11H14 M27 11H40 M1 21H14 M27 21H40" fill="none" stroke="#BC8D32" strokeWidth=".9"/>
 <rect x="14" y="1" width="13" height="30" rx="2" fill="#F9D77F" stroke="#CC9E41" strokeWidth=".8"/>
 </g>
 <path d={'M'+(x+58)+' 581q8 8 0 16m6 -20q12 12 0 24m6 -29q16 17 0 34'} fill="none" stroke={W} strokeWidth="2.6" strokeLinecap="round"/>
 {[x-51,x-32,x-13,x+6].map(cx=><circle key={cx} cx={cx} cy="637" r="3.4" fill={W}/>)}
 </g>;
}
function Packet({points,t,label,color=C}:{points:Point[];t:number;label:string;color?:string}){
 const p=along(points,smooth(t));const tail=along(points,smooth(Math.max(0,t-.11)));
 // A short luminous trail and a readable moving message, not a tiny particle.
 const opacity=Math.min(1,.45+Math.sin(Math.PI*clamp(t))*.55);
 return <g opacity={opacity}>
 <path d={'M'+tail.join(' ')+'L'+p.join(' ')} stroke={color} strokeWidth="12" opacity=".20" strokeLinecap="round"/>
 <g transform={'translate('+p[0]+' '+p[1]+')'}>
 <rect x="-79" y="-25" width="158" height="50" rx="14" fill={color} opacity=".16" filter="url(#simple-glow)"/>
 <rect x="-75" y="-22" width="150" height="44" rx="12" fill="#06304B" stroke={color} strokeWidth="2.5"/>
 <Icon kind={label==='Request'?'request':'proof'} x={-63} y={-15} size={30} color={color}/>
 <Text x={-26} y={7} size={20} color={W}>{label}</Text>
 </g></g>;
}
const captions=[
 ['A trusted public key','The system knows which public key to trust.','The system checks the card using a trusted public key.'],
 ['Your card keeps its secret','The chip signs without sharing its private key.','The private key never leaves the card.'],
 ['Your card sends proof','The system checks the signature, not the secret.','Only the signed proof is sent to the system.'],
 ['One system can verify many different cards','Each card keeps its own secret','Many cards can be checked by one system, but each card keeps its own secret.'],
 ['A new request for every check','The card signs the new request.','A fresh request needs a fresh proof.'],
 ['An old proof is not enough','The system checks this request, not the last one.','An old response is rejected when it does not match the new request.'],
 ['Signing is not encryption','Signing proves who sent it. Encryption hides the contents.','Signing proves authenticity. Encryption protects the contents.'],
] as const;
export function SimpleProofSceneV8({p,s,projection}:{p:SimpleProofScenePlan;frame:number;s:ReturnType<typeof shot04State>;projection?:V8Projection}){
 const phase=s.phase,c=clamp(s.clock),a=architectureState(phase,c),many=phase===3;
 const request=(phase===4||phase===5)&&a.challenge;
 const movingProof=a.flow&&a.progress<.67;
 const checked=a.checked,failed=phase===5&&checked,verified=a.verified;
 const highlight=failed?R:verified?G:C;
 const active=(i:number)=>many||i===1;
 const title=many?p.heading:"HOW YOUR CARD PROVES IT'S REAL";
 const result=failed?'Rejected':verified?(projection?.box('v8-result').text??p.modules[2].title):phase===6?'Authenticity':'Waiting';
 // With no graph, or an exact seed, emit the original visual children unchanged.
 const wrap=(id:string,children:React.ReactNode)=>{
  if(!projection)return children;
  const pose=projection.box(id);
  if(!pose.visible)return null;
  if(!pose.transform&&pose.opacity===1)return children;
  return <g transform={pose.transform} opacity={pose.opacity}>{children}</g>;
 };
 const color=(id:string,fallback:string)=>projection?.box(id).color??fallback;
 const label=(id:string,fallback:string)=>projection?.box(id).text??fallback;
 const line=(id:string,fallback=C)=>{
  const pose=projection?.link(id);
  return {visible:pose?.visible??true,color:pose?.color??fallback,scale:pose?.width??1,opacity:pose?.opacity??1};
 };
 const arrow=(index:number,x:number,fallback=C)=>{
  const pose=line('v8-arrow-'+index,fallback);
  if(!pose.visible)return null;
  const from=index===1?'v8-send':'v8-check',to=index===1?'v8-check':'v8-result';
  const a=projection?.point(from,x,162)??[x,162],b=projection?.point(to,x+36,162)??[x+36,162];
  const dx=b[0]-a[0],dy=b[1]-a[1],length=Math.hypot(dx,dy);
  if(length<.01)return null;
  const same=a[0]===x&&a[1]===162&&b[0]===x+36&&b[1]===162;
  if(same&&pose.scale===1&&pose.opacity===1)return <Arrow x={x} y={162} color={pose.color}/>;
  return <g transform={'translate('+a.join(' ')+') rotate('+(Math.atan2(dy,dx)*180/Math.PI)+')'} opacity={pose.opacity}>
   <path d={'M0 0H'+length+'m-10 -10l10 10 -10 10'} stroke={pose.color} strokeWidth={4*pose.scale} fill="none" strokeLinecap="round" strokeLinejoin="round"/>
  </g>;
 };
 const warped=(i:number,commands:[string,...number[]][],original:string)=>projection?.path(i,commands,original)??original;
 const packetPoints=(i:number):Point[]=>projection?paths[i].map(([x,y])=>projection.warp(i+1,x,y)):paths[i];
 const packet=(i:number,t:number,packetLabel:string,fallback=C,reverse=false)=>{
  const pose=line('v8-link-'+(i+1),fallback);
  if(!pose.visible)return null;
  const points=packetPoints(i);
  const child=<Packet points={reverse?[...points].reverse():points} t={t} label={packetLabel} color={pose.color}/>;
  return pose.opacity===1?child:<g opacity={pose.opacity}>{child}</g>;
 };
 const scene=(children:React.ReactNode)=>projection?.cameraTransform?<g transform={projection.cameraTransform}>{children}</g>:children;
 return <AbsoluteFill style={{background:'#00132F',overflow:'hidden',fontFamily:'Manrope Variable, sans-serif'}}>
 <ATPremiumTypographyGate/>
 <svg width="1920" height="1080" viewBox="0 0 1536 864" style={{display:'block',fontFamily:'Manrope Variable, sans-serif'}}>
 <defs>
 <radialGradient id="simple-bg" cx="48%" cy="37%" r="80%"><stop stopColor="#001633"/><stop offset="1" stopColor="#01112D"/></radialGradient>
 <linearGradient id="simple-panel" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#093858"/><stop offset=".55" stopColor="#04213D"/><stop offset="1" stopColor="#01162F"/></linearGradient>
 <linearGradient id="simple-card-0" x2="1" y2="1"><stop stopColor="#164C70"/><stop offset="1" stopColor="#062642"/></linearGradient>
 <linearGradient id="simple-card-1" x2="1" y2="1"><stop stopColor="#1B5073"/><stop offset="1" stopColor="#082943"/></linearGradient>
 <linearGradient id="simple-card-2" x2="1" y2="1"><stop stopColor="#383F84"/><stop offset="1" stopColor="#1C2965"/></linearGradient>
 <linearGradient id="simple-chip" x2=".8" y2="1"><stop stopColor="#FFE7A0"/><stop offset=".6" stopColor={Y}/><stop offset="1" stopColor="#C28F31"/></linearGradient>
 <linearGradient id="simple-line"><stop stopColor={C} stopOpacity="0"/><stop offset=".35" stopColor={C}/><stop offset=".65" stopColor={C}/><stop offset="1" stopColor={C} stopOpacity="0"/></linearGradient>
 <filter id="simple-glow" x="-35%" y="-70%" width="170%" height="240%"><feGaussianBlur stdDeviation="6"/></filter>
 </defs>
 <rect width="1536" height="864" fill="url(#simple-bg)"/>
 <Text x={768} y={67} center size={50} weight={800}>{title}</Text>
 <rect x="348" y="90" width="840" height="6" rx="3" fill="url(#simple-line)"/>
 {scene(<>
 {wrap('v8-send',<><Box x={166} y={124} w={381} h={77} color={color('v8-send',B)}/><Icon kind="card" x={202} y={141} size={49}/><Text x={285} y={172} size={29}>{request?'Card gets request':label('v8-send',p.modules[0].title)}</Text></>)}
 {arrow(1,570)}
 {wrap('v8-check',<><Box x={627} y={124} w={362} h={77} color={color('v8-check',B)}/><Icon kind="shield" x={673} y={138} size={47}/><Text x={744} y={172} size={29}>{label('v8-check',p.modules[1].title)}</Text></>)}
 {arrow(2,1015,highlight)}
 {wrap('v8-result',<><Box x={1078} y={124} w={p.resultWidth??291} h={77} color={color('v8-result',highlight)}/><Icon kind={failed?'cross':'check'} x={1124} y={139} size={46} color={highlight}/><Text x={1200} y={172} size={27} color={failed?R:W}>{result}</Text></>)} 
 <Text x={768} y={254} center size={34} color="#91EFF5">{captions[phase][0]}</Text>
 {wrap('v8-verifier',<>
 <Box x={446} y={284} w={645} h={117} color={color('v8-verifier',checked?highlight:B)} r={25} sw={2.8}/>
 <Icon kind={failed?'cross':'shield'} x={510} y={304} size={71} color={highlight}/>
 <path d="M622 305V379" stroke={C} strokeWidth="2"/>
 <Text x={658} y={330} size={31}>{label('v8-verifier','Bank or payment system')}</Text>
 <Text x={658} y={367} size={31}>{failed?'rejects the old proof':request?'sends a fresh request':'checks the proof'}</Text></>)} 
 {positions.map((x,i)=>{
 const n=i+1,pose=line('v8-link-'+n);
 const original=i===1?'M768 410V467':i===0?'M476 467V462Q476 437 505 437H738Q758 437 768 410':'M1060 467V462Q1060 437 1031 437H798Q778 437 768 410';
 const commands:[string,...number[]][]=i===1?[['M',768,410],['L',768,467]]:
 i===0?[['M',476,467],['L',476,462],['Q',476,437,505,437],['L',738,437],['Q',758,437,768,410]]:
 [['M',1060,467],['L',1060,462],['Q',1060,437,1031,437],['L',798,437],['Q',778,437,768,410]];
 const end=projection?.warp(n,x,554)??[x,554];
 const rail=<><path d={warped(n,commands,original)} fill="none" stroke={pose.color} strokeWidth={4*pose.scale} strokeLinecap="round"/>
 <path d={warped(n,[['M',x,520],['L',x,554]],'M'+x+' 520V554')} stroke={pose.color} strokeWidth={3.6*pose.scale}/><circle cx={end[0]} cy={end[1]} r="7" fill={pose.color}/></>;
 return <g key={i} opacity={active(i)?1:.22}>
 {pose.visible&&(pose.opacity===1?rail:<g opacity={pose.opacity}>{rail}</g>)}
 {wrap('v8-proof-'+n,<><Box x={x-70} y={467} w={142} h={52} r={14} color={color('v8-proof-'+n,C)} sw={2.2}/>
 <Icon kind="proof" x={x-48} y={477} size={33}/><Text x={x-3} y={501} size={22}>{label('v8-proof-'+n,'Proof')}</Text></>)}
 </g>;})}
 {line('v8-link-2').visible&&<path d={warped(2,[['M',760,421],['L',768,410],['L',776,421]],'M760 421L768 410L776 421')} fill="none" stroke={line('v8-link-2').color} strokeWidth={4*line('v8-link-2').scale} strokeLinecap="round" strokeLinejoin="round" opacity={(request?.2:1)*line('v8-link-2').opacity}/>}
 {request&&line('v8-link-2').visible&&<path d={warped(2,[['M',760,543],['L',768,554],['L',776,543]],'M760 543L768 554L776 543')} fill="none" stroke={line('v8-link-2').color} strokeWidth={4*line('v8-link-2').scale} strokeLinecap="round" strokeLinejoin="round" opacity={line('v8-link-2').opacity}/>}
 {positions.map((x,i)=><React.Fragment key={i}>{wrap('v8-card-'+(i+1),<Card x={x} index={i} active={active(i)} border={projection?.box('v8-card-'+(i+1)).color}/>)}</React.Fragment>)}
 {request&&packet(1,c/.38,'Request',C,true)}
 {movingProof&&(many?[0,1,2]:[1]).map(i=>{const t=clamp((a.progress/.67-(many?i*.12:0))/(many?.76:1));return t>0&&t<1?<React.Fragment key={i}>{packet(i,t,phase===5?'Old proof':'Proof',phase===5?Y:C)}</React.Fragment>:null;})}
 </>)}
 {many&&<path d="M373 681V697Q373 710 388 710H514M1163 681V697Q1163 710 1148 710H1023" fill="none" stroke={C} strokeWidth="3.7" strokeLinecap="round"/>}
 <Text x={768} y={718} size={many?32:27} center>{captions[phase][1]}</Text>
 <Box x={49} y={753} w={1439} h={85} r={24} sw={2.2}/>
 {many?<Text x={768} y={804} size={34} center><tspan fill={C}>Many cards can be checked by one system, </tspan>but each card keeps its own secret.</Text>:<Text x={768} y={804} size={32} color={failed?R:C} center>{captions[phase][2]}</Text>}
 </svg>
 </AbsoluteFill>;
}
