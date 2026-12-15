import React from 'react';
import {ATBackground,AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {ATCameraRig} from '../../components/architectural-thinking/ATArchitecturePrimitives';
import {P2Definitions,P2Coffee,P2VisaCard,P2DownstreamRack} from './P2World';
import {clamp01,ease,premiumMotion} from './premiumMotion';

const CY='#81E6F2',MINT='#75E8B4',AMBER='#FFB06A',WHITE='#F2F7FC',MUTED='#A9C3D5',CORAL='#FF9A94';
const lerp=(a:number,b:number,t:number)=>a+(b-a)*t;
type Point={x:number;y:number};
function Rail({from,to,alpha,frame,color=CY,reverse=false}:{from:Point;to:Point;alpha:number;frame:number;color?:string;reverse?:boolean}){
 if(alpha<=0)return null;
 const dx=to.x-from.x,dy=to.y-from.y;
 const x=(t:number)=>from.x+dx*t,y=(t:number)=>from.y+dy*t;
 return <g opacity={alpha}>
  <path d={'M'+from.x+' '+from.y+' L'+to.x+' '+to.y} stroke={color} strokeWidth={12} opacity=".08" strokeLinecap="round"/>
  <path d={'M'+from.x+' '+from.y+' L'+to.x+' '+to.y} stroke={color} strokeWidth={3.5} opacity=".58" strokeLinecap="round" pathLength={1} strokeDasharray={alpha+' 1'}/>
  {Array.from({length:5},(_,i)=>{const t=((frame*.018+i*.2)%1);const p=reverse?1-t:t;const tail=clamp01(p+(reverse?.12:-.12));const light=Math.min(1,t*8,(1-t)*8)*alpha;return <g key={i} opacity={light}>
   <line x1={x(tail)} y1={y(tail)} x2={x(p)} y2={y(p)} stroke={color} strokeWidth={6} strokeLinecap="round"/>
   <circle cx={x(p)} cy={y(p)} r={7} fill={color} opacity=".2"/><circle cx={x(p)} cy={y(p)} r={3.8} fill={WHITE}/>
  </g>;})}
 </g>;
}
function Label({x,y,children,color=WHITE,size=39,opacity=1}:{x:number;y:number;children:React.ReactNode;color?:string;size?:number;opacity?:number}){
 return <text x={x} y={y} textAnchor="middle" fill={color} fontSize={size} fontWeight={730} opacity={opacity} letterSpacing="-.7">{children}</text>;
}
function StageLayer({x,y,scale,alpha,children}:{x:number;y:number;scale:number;alpha:number;children:React.ReactNode}){
 if(alpha<=0)return null;
 return <g opacity={alpha} transform={'translate('+x+' '+(y+32*(1-alpha))+') scale('+scale+')'}>{children}</g>;
}
function Pad({rx=210}:{rx?:number}){return <><ellipse cx="0" cy="250" rx={rx} ry="42" fill="#02070E" opacity=".8"/><ellipse cx="0" cy="246" rx={rx*.84} ry="22" fill="url(#premiumPool)"/></>;}
function Terminal({tap,verdict,frame}:{tap:number;verdict:number;frame:number}){
 const ready=1-tap,processing=tap*(1-verdict);
 return <g>
  <Pad rx={210}/>
  <g transform="translate(-174 -269)">
   <path d="M22 18 L335 0 Q358 0 370 34 L392 476 Q395 514 363 535 L320 552 L22 530Z" fill="url(#premiumSide)" stroke="#668396" strokeWidth="2"/>
   <rect x="0" y="0" width="344" height="536" rx="38" fill="url(#metal)" stroke="#B4D3E5" strokeWidth="1.8"/>
   <rect x="8" y="8" width="328" height="520" rx="32" fill="#0B1725" stroke="#516C80" strokeWidth="2"/>
   <rect x="19" y="20" width="306" height="362" rx="24" fill="#050C16" stroke="#5C8093" strokeWidth="2"/>
   <rect x="27" y="28" width="290" height="346" rx="19" fill="url(#premiumScreen)"/>
   <rect x="27" y="28" width="290" height="346" rx="19" fill="url(#premiumGreen)" opacity={verdict}/>
   <path d="M45 52 H298" stroke="#A8D9E5" strokeWidth="2" opacity=".38"/>
   <text x="172" y="100" textAnchor="middle" fill={MUTED} fontSize="27" fontWeight="650">COFFEE</text>
   <text x="172" y="174" textAnchor="middle" fill={WHITE} fontSize="66" fontWeight="800" letterSpacing="-2">$4.50</text>
   <g opacity={ready}><path d="M143 223 Q180 250 143 277 M160 215 Q208 250 160 285 M178 204 Q236 250 178 296" stroke={CY} strokeWidth="4" fill="none" strokeLinecap="round"/><Label x={172} y={343} size={34}>Tap card</Label></g>
   <g opacity={processing}><circle cx="172" cy="250" r="44" stroke="#285060" strokeWidth="7" fill="none"/><circle cx="172" cy="250" r="44" stroke={CY} strokeWidth="7" strokeLinecap="round" strokeDasharray="80 197" transform={'rotate('+(frame*8)+' 172 250)'} fill="none"/><Label x={172} y={343} size={32}>Processing</Label></g>
   <g opacity={verdict}><circle cx="172" cy="250" r="48" stroke={MINT} strokeWidth="4" fill="#103A32"/><path d="M146 250 l18 19 35 -42" fill="none" stroke={MINT} strokeWidth="9" strokeLinecap="round" strokeLinejoin="round" pathLength={1} strokeDasharray={verdict+' 1'}/><Label x={172} y={343} size={37} color={MINT}>APPROVED</Label></g>
   {[0,1,2].map(i=><g key={i} transform={'translate('+(31+i*99)+' 410)'}><rect width="84" height="72" rx="14" fill="url(#premiumSide)" stroke="#526E82" strokeWidth="1.4"/><path d={i===0?'M30 25 l24 24 m0 -24 l-24 24':i===1?'M52 24 L32 36 L52 48':'M28 37 l12 12 20 -25'} fill="none" stroke={i===2?MINT:'#A8C6D9'} strokeWidth="5" strokeLinecap="round" strokeLinejoin="round"/></g>)}
   <path d="M30 501 H314" stroke="#80BDD4" strokeWidth="2" opacity=".32"/>
  </g>
 </g>;
}
function KeyAsset({secret=false,alpha,frame}:{secret?:boolean;alpha:number;frame:number}){
 const color=secret?CORAL:CY;
 return <g opacity={alpha}>
  <ellipse cy="94" rx="178" ry="28" fill="#02060D" opacity=".8"/>
  <g transform={'translate(-132 '+(-15+5*Math.sin(frame*.042))+')'}>
   <path d="M11 7 A65 65 0 1 1 126 36 H263 V62 H238 V80 H210 V62 H122 A65 65 0 0 1 11 7Z" transform="translate(0 11)" fill="#152332" stroke="#486C81" strokeWidth="2"/>
   <path d="M11 7 A65 65 0 1 1 126 36 H263 V62 H238 V80 H210 V62 H122 A65 65 0 0 1 11 7Z" fill="url(#premiumKey)" stroke={color} strokeWidth="2.7"/>
   <circle cx="63" cy="16" r="25" fill="#0A1825" stroke="#A1CBDE" strokeWidth="3"/>
   <path d="M133 42 H256" stroke={WHITE} opacity=".6" strokeWidth="2.5"/>
  </g>
  <Label x={0} y={166} color={color} size={42}>{secret?'PRIVATE KEY':'PUBLIC KEY'}</Label>
 </g>;
}
function CryptoChip({alpha,keys,frame}:{alpha:number;keys:number;frame:number}){
 const color=lerp(0,1,keys)>.5?CORAL:AMBER;
 return <g opacity={alpha}>
  <ellipse cy="187" rx="195" ry="36" fill="#02070D" opacity=".74"/>
  <path d="M-148 -130 L-105 -170 H181 L138 -130Z" fill="url(#premiumSide)" stroke="#69899D" strokeWidth="2"/>
  <path d="M138 -130 L181 -170 V114 L138 156Z" fill="#101D2B" stroke="#557183" strokeWidth="2"/>
  <rect x="-148" y="-130" width="286" height="286" rx="24" fill="url(#premiumScreen)" stroke={color} strokeWidth="2.5"/>
  {Array.from({length:8},(_,i)=><g key={i} stroke="#8EADBE" strokeWidth="8" strokeLinecap="round"><path d={'M-174 '+(-105+i*34)+' H-149'}/><path d={'M140 '+(-105+i*34)+' H163'}/></g>)}
  <rect x="-103" y="-85" width="196" height="196" rx="15" fill="#0A1423" stroke="#35536A" strokeWidth="2"/>
  {Array.from({length:5},(_,i)=><path key={i} d={'M-83 '+(-58+i*34)+' H-60 M60 '+(-58+i*34)+' H79'} stroke={color} strokeWidth="4" opacity={.2+.65*Math.sin(frame*.09-i*.65)**2}/>)}
  <text x="-5" y="28" textAnchor="middle" fontSize="76" fontWeight="800" fill={WHITE}>RSA</text>
  <path d="M-50 67 H40" stroke={color} strokeWidth="4" strokeLinecap="round" opacity=".9"/>
  <g opacity={keys}><path d="M-65 -62 L-21 -12 -39 7 28 50 13 78 57 112" fill="none" stroke={CORAL} strokeWidth="6" strokeLinecap="round" strokeLinejoin="round" pathLength={1} strokeDasharray={keys+' 1'}/></g>
 </g>;
}
const beats=[
 {title:'A normal payment',sub:'One everyday purchase',term:'',detail:''},
 {title:'Tap your Visa card',sub:'A payment request begins',term:'CONTACTLESS',detail:'Card and terminal exchange payment data.'},
 {title:'What if RSA breaks?',sub:'HYPOTHETICAL SCENARIO',term:'RSA',detail:'A public-key cryptographic algorithm.'},
 {title:'Public key → private key',sub:'HYPOTHETICAL SCENARIO',term:'KEY RECOVERY',detail:'The assumed break exposes the private key.'},
 {title:'Still approved.',sub:'HYPOTHETICAL SCENARIO',term:'APPROVAL',detail:'A successful payment is not proof of security.'},
 {title:'Is your money safe?',sub:'HYPOTHETICAL SCENARIO',term:'TRUST',detail:'The terminal cannot answer that question alone.'},
 {title:'Only RSA is broken',sub:'HYPOTHETICAL SCENARIO',term:'SCOPE',detail:'Other mechanisms are not assumed to be broken.'},
 {title:'Follow the payment',sub:'HYPOTHETICAL SCENARIO',term:'PAYMENT PATH',detail:'The next step is inside the infrastructure.'},
] as const;
export function PremiumPaymentWorld({frame,cues,duration}:{frame:number;cues:readonly number[];duration:number}){
 const s=premiumMotion(frame,cues,duration);
 const beat=s.stage>=0?beats[s.stage]:null;
 const next=s.stage<0?duration:cues[s.stage+1]??duration;
 const textAlpha=s.titleAlpha*(s.stage===7?1:ease((next-frame)/Math.max(1,Math.min(10,next-(cues[s.stage]??0)-1))));
 const coffeeX=lerp(830,235,s.tap),coffeeY=lerp(600,756,s.tap),coffeeScale=lerp(3.2,1.35,s.tap);
 const cardX=lerp(540,810,s.tap),cardY=lerp(620,560,s.tap);
 const terminalX=lerp(1255,lerp(960,590,s.handoff),s.verdict),terminalY=lerp(575,568,s.verdict);
 const terminalAlpha=s.pos*(1-s.rsa);
 const cardAlpha=s.tap*s.checkout;
 const publicAlpha=ease(s.keys*1.6),privateAlpha=ease((s.keys-.24)/.76);
 const routeAlpha=s.flow*s.checkout;
 return <ATBackground>
  <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0,fontFamily:AT_FONT}}>
   <P2Definitions/>
   <defs>
    <radialGradient id="premiumAmbient"><stop stopColor="#15415B" stopOpacity=".68"/><stop offset="1" stopColor="#06101C" stopOpacity="0"/></radialGradient>
    <radialGradient id="premiumPool"><stop stopColor={CY} stopOpacity=".2"/><stop offset="1" stopColor={CY} stopOpacity="0"/></radialGradient>
    <linearGradient id="premiumSide" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#638194"/><stop offset=".24" stopColor="#334B60"/><stop offset="1" stopColor="#0A1522"/></linearGradient>
    <linearGradient id="premiumScreen" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#163D54"/><stop offset="1" stopColor="#091828"/></linearGradient>
    <linearGradient id="premiumGreen" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#164C43"/><stop offset="1" stopColor="#0A242A"/></linearGradient>
    <linearGradient id="premiumKey" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#B9D9E5"/><stop offset=".42" stopColor="#628DA3"/><stop offset="1" stopColor="#20394A"/></linearGradient>
   </defs>
   <ellipse cx="960" cy="550" rx="900" ry="620" fill="url(#premiumAmbient)"/>
   <g opacity=".17" stroke="#38617A" strokeWidth="1.2">
    {Array.from({length:13},(_,i)=><path key={i} d={'M960 526 L'+(-850+i*310)+' 1080'}/>)}
    {[740,800,875,980].map(y=><path key={y} d={'M0 '+y+' H1920'}/>)}
   </g>
  </svg>
  <ATCameraRig x={s.cameraX} y={s.cameraY} scale={s.cameraScale}>
   <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{fontFamily:AT_FONT,overflow:'hidden'}}>
    <StageLayer x={coffeeX} y={coffeeY} scale={coffeeScale} alpha={s.c*s.checkout*(1-.45*s.tap)}>
     <g transform="translate(-637 -880)"><P2Coffee/></g>
     {Array.from({length:3},(_,i)=>{const p=((frame*.024+i*.31)%1);return <path key={i} d={'M'+(-32+i*32)+' '+(-77-p*55)+' q-16 -23 3 -44 t0 -44'} stroke="#C1DBE7" strokeWidth="2.5" opacity={.28*Math.sin(Math.PI*p)} fill="none" strokeLinecap="round"/>;})}
    </StageLayer>
    <Rail from={{x:cardX+220,y:cardY}} to={{x:terminalX-175,y:terminalY-8}} alpha={routeAlpha} frame={frame} />
    <StageLayer x={cardX} y={cardY} scale={1.18} alpha={cardAlpha}><g transform="translate(-567 -609)"><P2VisaCard progress={s.tap}/></g></StageLayer>
    <StageLayer x={terminalX} y={terminalY} scale={lerp(1,1.08,s.verdict)-.05*s.handoff} alpha={terminalAlpha}><Terminal tap={s.tap} verdict={s.verdict} frame={frame}/></StageLayer>
    <g opacity={s.rsa}>
     <Rail from={{x:580,y:560}} to={{x:790,y:560}} alpha={publicAlpha} color={CY} frame={frame}/>
     <Rail from={{x:1130,y:560}} to={{x:1360,y:560}} alpha={privateAlpha} color={CORAL} frame={frame}/>
     <StageLayer x={435} y={560} scale={1.05} alpha={publicAlpha}><KeyAsset alpha={1} frame={frame}/></StageLayer>
     <StageLayer x={960} y={550} scale={1.25} alpha={s.threat}><CryptoChip alpha={1} keys={s.keys} frame={frame}/></StageLayer>
     <StageLayer x={1480} y={560} scale={1.05} alpha={privateAlpha}><KeyAsset secret alpha={1} frame={frame}/></StageLayer>
    </g>
    <g opacity={s.result*(1-s.ask*.7)}><ellipse cx={terminalX} cy={terminalY+8} rx="250" ry="318" fill="none" stroke={MINT} strokeWidth="2" opacity=".12" strokeDasharray="5 13"/></g>
    <Rail from={{x:terminalX+190,y:terminalY}} to={{x:1290,y:590}} alpha={s.handoffAlpha} frame={frame} color={CY}/>
    <StageLayer x={1440} y={570} scale={1.3} alpha={s.handoffAlpha}><g transform="translate(-1610 -595)"><P2DownstreamRack/></g></StageLayer>
    <g opacity={s.handoffAlpha}><Label x={1440} y={849} size={38}>Payment infrastructure</Label>{[0,1,2].map(i=><circle key={i} cx="1285" cy={485+i*91} r="5" fill={MINT} opacity={.32+.68*Math.sin(frame*.13+i)**2}/>)}</g>
   </svg>
  </ATCameraRig>
  {beat&&<div style={{position:'absolute',left:100,right:100,top:82,fontFamily:AT_FONT,opacity:textAlpha,transform:'translateY('+((1-textAlpha)*12)+'px)'}}>
   <div style={{fontSize:27,fontWeight:700,letterSpacing:2,color:s.stage>=2?AMBER:CY}}>{beat.sub.toUpperCase()}</div>
   <div style={{fontSize:82,lineHeight:1.04,fontWeight:800,letterSpacing:'-.045em',color:WHITE,marginTop:16,textShadow:'0 6px 24px #02070D'}}>{beat.title}</div>
   <div style={{width:138,height:3,marginTop:24,background:s.stage===4?MINT:s.stage>=2?AMBER:CY,borderRadius:3}}/>
  </div>}
  {beat?.term&&<div style={{position:'absolute',left:100,right:100,bottom:63,display:'flex',alignItems:'center',gap:26,opacity:textAlpha,transform:'translateY('+((1-textAlpha)*14)+'px)',fontFamily:AT_FONT}}>
   <div style={{border:'2px solid '+AMBER,borderRadius:13,background:'linear-gradient(120deg,#2B211C,#171B26)',padding:'15px 24px',fontSize:34,fontWeight:750,letterSpacing:'.025em',whiteSpace:'nowrap',color:AMBER}}>{beat.term}</div>
   <div style={{fontSize:35,fontWeight:550,color:WHITE,lineHeight:1.18,letterSpacing:'-.015em'}}>{beat.detail}</div>
  </div>}
 </ATBackground>;
}
