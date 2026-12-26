import React from 'react';
import {AbsoluteFill} from 'remotion';
import {ATPremiumTypographyGate} from '../src/components/architectural-thinking/ATPremiumTypographyGate';
import {lesson} from '../src/episodes/ep0072/shot04Architecture';
import type {shot04State} from '../src/episodes/ep0072/shot04Timing';
import type {ReferenceArchitectureScenePlan} from '../scene-plan-schema.mjs';
import {architectureState} from '../premium-architecture-v3/choreography.mjs';

// Director-approved visual reference, 1536x864 design space scaled to 1920x1080.
// All geometry is editable native SVG, no screenshot, external artwork or remote font.
const CYAN='#70F2F6', WHITE='#F4F7FF', GOLD='#FFE28A', BORDER='#73C9DF';
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
type IconKind='card'|'signature'|'shield'|'decision'|'key';
function Icon({kind,x,y,size=44,color=CYAN}:{kind:IconKind;x:number;y:number;size?:number;color?:string}){
 const paths:Record<IconKind,React.ReactNode>={
  card:<><rect x="3" y="9" width="42" height="30" rx="4"/><path d="M4 19H44 M10 30H18"/></>,
  signature:<path d="M2 36C7 38 16 15 23 10C29 5 29 13 22 25C16 36 22 36 31 25C35 30 39 28 46 23"/>,
  shield:<><path d="M24 3Q33 10 43 12V24Q42 36 24 46Q6 36 5 24V12Q16 10 24 3Z"/><path d="M16 24L22 30L34 17"/></>,
  decision:<><path d="M24 3C28 3 30 8 34 8L39 8L41 15L46 21V27L41 33L39 40H32L24 45L17 40H9L7 33L2 27V21L7 15L9 8H16Z"/><path d="M15 24L22 31L34 17"/></>,
  key:<><circle cx="31" cy="15" r="12"/><path d="M23 24L5 42H1V36L7 30H13L16 25"/></>,
 };
 return <g transform={'translate('+x+' '+y+') scale('+size/48+')'} fill="none" stroke={color} strokeWidth="4" strokeLinecap="round" strokeLinejoin="round">{paths[kind]}</g>;
}
function Label({x,y,children,size=24,weight=600,color=WHITE,center=false}:{x:number;y:number;children:React.ReactNode;size?:number;weight?:number;color?:string;center?:boolean}){
 return <text x={x} y={y} fill={color} fontSize={size} fontWeight={weight} textAnchor={center?'middle':'start'}>{children}</text>;
}
function Panel({x,y,w,h,r=22,stroke=BORDER,fill='url(#ref-panel)',sw=1.8}:{x:number;y:number;w:number;h:number;r?:number;stroke?:string;fill?:string;sw?:number}){
 return <rect x={x} y={y} width={w} height={h} rx={r} fill={fill} stroke={stroke} strokeWidth={sw}/>;
}
function Chip({x,y,scale=1,signing=false,frame=0}:{x:number;y:number;scale?:number;signing?:boolean;frame?:number}){
 return <g transform={'translate('+x+' '+y+') scale('+scale+')'}>
  {signing&&<rect x="-4" y="-4" width="68" height="52" rx="11" fill="none" stroke={GOLD} strokeWidth="2" opacity={.35+.4*Math.sin(frame*.09)**2}/>}
  <rect width="60" height="44" rx="7" fill="url(#ref-gold)" stroke="#936819" strokeWidth="1.5"/>
  <path d="M21 1V43 M39 1V43 M1 15H21 M39 15H59 M1 29H21 M39 29H59" stroke="#A67823" strokeWidth="1.15" fill="none"/>
  <rect x="21" y="1" width="18" height="42" rx="3" fill="url(#ref-gold-mid)" stroke="#BC9137"/>
  <path d="M6 3H17 M42 3H54" stroke="#FFF4C7" strokeWidth="1.1" opacity=".8"/>
 </g>;
}
function Contactless({x,y,scale=1}:{x:number;y:number;scale?:number}){
 return <g transform={'translate('+x+' '+y+') scale('+scale+')'} stroke={WHITE} strokeWidth="2.7" fill="none" strokeLinecap="round">
  <path d="M1 9Q8 16 1 23 M9 5Q19 16 9 27 M17 0Q31 16 17 32"/>
 </g>;
}
function PaymentCard({x,y,scale=1,compact=false,signing=false,frame=0}:{x:number;y:number;scale?:number;compact?:boolean;signing?:boolean;frame?:number}){
 return <g transform={'translate('+x+' '+y+') scale('+scale+')'}>
  <Panel x={0} y={0} w={280} h={160} r={compact?20:19} stroke={compact?BORDER:GOLD} fill="url(#ref-card)" sw={compact?4:1.9}/>
  <path d="M18 2H173L56 158H18Q2 158 2 142V18Q2 2 18 2Z" fill="#70C5FF" opacity=".055"/>
  <Chip x={29} y={25} scale={compact?1.12:1} signing={signing} frame={frame}/>
  <Contactless x={230} y={29}/>
  {!compact&&<><text x="30" y="100" fill={WHITE} fontSize="22" fontWeight="650" letterSpacing="3">• • • • 4821</text>
    <text x="260" y="137" textAnchor="end" fill={WHITE} fontSize="27" fontWeight="800" fontStyle="italic">VISA</text></>}
 </g>;
}
function Arrow({from,to,y,active,progress,color}:{from:number;to:number;y:number;active:boolean;progress:number;color:string}){
 const end=to-3,start=from+3;
 return <g strokeLinecap="round" strokeLinejoin="round" fill="none">
  <path d={'M'+start+' '+y+'H'+end+' M'+(end-8)+' '+(y-8)+'L'+end+' '+y+'L'+(end-8)+' '+(y+8)} stroke={color} strokeWidth="3.1"/>
  {active&&<circle cx={start+(end-start-8)*clamp(progress)} cy={y} r="4" fill="#EBFFFF" stroke={color} strokeWidth="1.5"/>}
 </g>;
}
const modules=[{x:473,w:302,kind:'signature'},{x:820,w:304,kind:'shield'},{x:1168,w:315,kind:'decision'}] as const;
function ProcessPanel({index,title,status,detail,tone}:{index:0|1|2;title:string;status:string;detail:string;tone:string}){
 const {x,w,kind}=modules[index];
 const color=tone==='failure'?'#F18C97':tone==='success'?'#78EBC4':tone==='waiting'?GOLD:CYAN;
 return <g>
  <Panel x={x} y={247} w={w} h={258} stroke={tone==='failure'?color:BORDER}/>
  <Icon kind={kind} x={x+27} y={263} size={47}/>
  <Label x={x+98} y={295} size={28} weight={800}>{title}</Label>
  <path d={'M'+(x+10)+' 323H'+(x+w-10)} stroke="url(#ref-divider)" strokeWidth="1.2"/>
  <circle cx={x+39} cy={348} r="6" fill={color}/>
  <Label x={x+62} y={355} size={20} weight={600} color={tone==='failure'?color:WHITE}>{status}</Label>
  <path d={'M'+(x+27)+' 375H'+(x+w-26)} stroke="#4E91AF" strokeWidth="1.3"/>
  <Panel x={x+27} y={405} w={w-53} h={61} r={15} stroke="#73C6E5" fill="url(#ref-pill)" sw={1.5}/>
  <Label x={x+w/2} y={443} size={24} weight={720} center>{detail}</Label>
 </g>;
}
export function ReferenceArchitectureSceneV7({p,frame,s}:{p:ReferenceArchitectureScenePlan;frame:number;s:ReturnType<typeof shot04State>}){
 const phase=s.phase,c=clamp(s.clock),a=architectureState(phase,c),detail=lesson(phase);
 const signing=phase===1||phase===4&&c>=.38&&c<.60;
 const branch=phase===3;
 return <AbsoluteFill style={{background:'#00102A',overflow:'hidden',fontFamily:'Manrope Variable, sans-serif'}}>
  <ATPremiumTypographyGate/>
  <svg width="1920" height="1080" viewBox="0 0 1536 864" style={{display:'block',fontFamily:'Manrope Variable, sans-serif'}}>
   <defs>
    <radialGradient id="ref-bg" cx="48%" cy="37%" r="77%"><stop stopColor="#041E40"/><stop offset="1" stopColor="#000D26"/></radialGradient>
    <linearGradient id="ref-panel" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#0A2941"/><stop offset=".48" stopColor="#031D35"/><stop offset="1" stopColor="#041226"/></linearGradient>
    <linearGradient id="ref-card" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#153E5D"/><stop offset=".5" stopColor="#06233C"/><stop offset="1" stopColor="#030E24"/></linearGradient>
    <linearGradient id="ref-pill" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#103850"/><stop offset="1" stopColor="#03182E"/></linearGradient>
    <linearGradient id="ref-gold" x1="0" y1="0" x2=".9" y2="1"><stop stopColor="#FFF1A5"/><stop offset=".48" stopColor="#E9C45D"/><stop offset="1" stopColor="#B88328"/></linearGradient>
    <linearGradient id="ref-gold-mid" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#FFECB1"/><stop offset="1" stopColor="#D0A343"/></linearGradient>
    <linearGradient id="ref-divider"><stop stopColor="#28617D" stopOpacity=".2"/><stop offset=".5" stopColor="#528EAD"/><stop offset="1" stopColor="#28617D" stopOpacity=".2"/></linearGradient>
    <linearGradient id="ref-heading-line"><stop stopColor="#28E5F8" stopOpacity="0"/><stop offset=".3" stopColor="#28E5F8"/><stop offset=".7" stopColor="#28E5F8"/><stop offset="1" stopColor="#28E5F8" stopOpacity="0"/></linearGradient>
   </defs>
   <rect width="1536" height="864" fill="url(#ref-bg)"/>
   <Label x={768} y={95} size={43} weight={800} center>{p.heading}</Label>
   <rect x="338" y="118" width="860" height="5" rx="2.5" fill="url(#ref-heading-line)"/>
   <Panel x={64} y={203} w={359} h={407} r={23}/>
   <Icon kind="card" x={107} y={218} size={46}/>
   <Label x={175} y={249} size={29} weight={800}>Card Identity</Label>
   <path d="M75 274H412" stroke="url(#ref-divider)" strokeWidth="1.3"/>
   <circle cx="111" cy="297" r="6" fill={CYAN}/>
   <Label x={130} y={304} size={20}>SECURE PAYMENT CARD</Label>
   <PaymentCard x={105} y={329} signing={signing} frame={frame}/>
   <g opacity={phase===0?.35:phase===1?.35+.65*s.key:1}>
    <Panel x={94} y={509} w={304} h={71} r={17} stroke={GOLD} fill="url(#ref-pill)" sw={1.9}/>
    <Icon kind="key" x={136} y={526} size={40} color={GOLD}/>
    <Label x={202} y={539} size={23} weight={800} color={GOLD}>PRIVATE KEY</Label>
    <Label x={202} y={563} size={17}>Protected inside chip</Label>
   </g>
   {modules.map((m,i)=><ProcessPanel key={m.kind} index={i as 0|1|2} title={p.modules[i].title} detail={p.modules[i].detail} status={a.statuses[i]} tone={a.tones[i]}/>)}
   {[[423,473],[775,820],[1124,1168]].map(([from,to],i)=><Arrow key={i} from={from} to={to} y={389} active={a.flow&&a.segment===i&&a.progress<.99} progress={a.local} color={phase===5&&i>=1&&a.checked?'#F18C97':i===2&&a.verified?'#78EBC4':'#A2EDF4'}/>)}
   {(phase===4||phase===5)&&<g>
    <path d="M986 247V194Q986 180 972 180H257Q243 180 243 194V201" fill="none" stroke={CYAN} strokeWidth="2.6" strokeLinecap="round" opacity={a.challenge?1:.35}/>
    <path d="M235 191L243 201L251 191" fill="none" stroke={CYAN} strokeWidth="2.6" strokeLinecap="round" strokeLinejoin="round" opacity={a.challenge?1:.35}/>
    <Label x={615} y={166} center size={20} color={CYAN} weight={720}>{phase===5?'NEW CHALLENGE':'FRESH CHALLENGE'}</Label>
    {a.challenge&&<circle cx={986-743*clamp(c/.38)} cy="180" r="4" fill={WHITE}/>}
   </g>}
   {branch&&<g opacity={Math.min(1,.35+.65*s.blend)}>
    <path d="M986 507V539Q986 555 970 555H592Q576 555 576 572V590 M759 555V590" fill="none" stroke="#36F0F2" strokeWidth="3.4" strokeLinecap="round" strokeLinejoin="round"/>
    <circle cx="576" cy="590" r="6" fill="#36F0F2"/><circle cx="759" cy="590" r="6" fill="#36F0F2"/>
    <PaymentCard x={520} y={602} scale={.38} compact/><PaymentCard x={710} y={602} scale={.38} compact/>
    {[650,666,682].map(x=><circle key={x} cx={x} cy="634" r="3.6" fill={WHITE}/>)}
    <path d="M858 600V654" stroke="#36F0F2" strokeWidth="2.5"/>
    <Label x={893} y={635} size={23} weight={650}>Independent signed proofs — one verifier</Label>
    {c<.36&&<circle cx={576+(986-576)*clamp(c/.36)} cy="555" r="3.6" fill={WHITE}/>}
   </g>}
   <Panel x={62} y={703} w={1414} h={116} r={22} stroke="#70B8DD" fill="url(#ref-panel)" sw={1.7}/>
   <Label x={768} y={754} size={37} weight={800} center color={detail.warm?GOLD:'#3CF3F5'}>{detail.title}</Label>
   <Label x={768} y={794} size={27} weight={600} center>{detail.description}</Label>
  </svg>
 </AbsoluteFill>;
}
