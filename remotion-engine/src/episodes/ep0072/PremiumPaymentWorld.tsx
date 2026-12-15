import React from 'react';
import {ATBackground,AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {ATCameraRig} from '../../components/architectural-thinking/ATArchitecturePrimitives';
import {P2Definitions,P2Coffee} from './P2World';
import {clamp01,ease,premiumMotion,recoveryStages,readerActivation,TOY_RSA} from './premiumMotion';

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
// Physically layered assets. Motion is frame-driven; no runtime timers or external assets.
function ModernCard({frame,near}:{frame:number;near:number}){
 return <g transform={'rotate('+lerp(-13,-3,near)+')'}>
  <ellipse cx="0" cy="145" rx="226" ry="28" fill="#02060C" opacity=".8"/>
  <rect x="-216" y="-120" width="432" height="270" rx="28" fill="#101D30" stroke="#607C99" strokeWidth="2"/>
  <rect x="-218" y="-132" width="436" height="270" rx="28" fill="url(#v3CardEdge)" stroke="#B8DBF0" strokeWidth="1.5"/>
  <rect x="-214" y="-128" width="428" height="262" rx="25" fill="url(#v3CardFace)"/>
  <g clipPath="url(#v3CardClip)">
   {Array.from({length:11},(_,i)=><path key={i} d={'M-250 '+(12+i*14)+' C-48 '+(-225+i*15)+' 68 '+(168+i*12)+' 260 '+(-80+i*9)} fill="none" stroke="#86C8FF" strokeWidth="1.5" opacity=".13"/>)}
   <path d="M-225 -115 H225 L-60 140 H-225Z" fill="#99D4FF" opacity=".055"/>
   <rect x={-410+((frame*.9)%650)} y="-165" width="110" height="350" fill="url(#v3Sheen)" transform="rotate(28)" opacity=".35"/>
  </g>
  <g transform="translate(-166 -37)">
   <rect width="76" height="61" rx="12" fill="url(#v3Gold)" stroke="#F2D79D" strokeWidth="1.5"/>
   <path d="M25 0 V19 H51 V0 M0 20 H25 V41 H0 M76 20 H51 V41 H76 M25 61 V41 H51 V61" stroke="#5C472F" strokeWidth="2.5" fill="none"/>
  </g>
  <g transform="translate(-53 -15)" fill="none" stroke={near>.3?CY:'#A0B9D2'} strokeWidth="3.6" strokeLinecap="round">
   {[0,1,2].map(i=><path key={i} d={'M'+i*10+' '+(-12-i*5)+' Q'+(18+i*14)+' 0 '+i*10+' '+(12+i*5)} opacity={.45+.55*near}/>)}
  </g>
  <text x="-174" y="-77" fontSize="27" fontWeight="730" letterSpacing="3" fill="#DAE8F6">NOVA</text>
  <text x="-174" y="95" fontSize="31" fontWeight="650" fill="#D1E0F1">•••• 8241</text>
  <text x="179" y="95" textAnchor="end" fontSize="63" fontStyle="italic" fontWeight="850" letterSpacing="-3" fill={WHITE}>VISA</text>
  <path d="M-190 -116 H180" stroke="#E4F6FF" strokeWidth="1.6" opacity=".52"/>
 </g>;
}
function Terminal({tap,verdict,frame,reader}:{tap:number;verdict:number;frame:number;reader:number}){
 const ready=1-tap,processing=tap*(1-verdict);
 const led=reader*(1-verdict);
 return <g>
  <ellipse cy="270" rx="232" ry="35" fill="#01050A" opacity=".84"/>
  <path d="M-172 203 L160 203 209 251 158 282 -198 273 -218 248Z" fill="url(#v3Body)" stroke="#526F87" strokeWidth="1.8"/>
  <path d="M-182 -239 L129 -272 Q183 -267 192 -218 L220 193 Q225 234 179 251 L-128 280 -181 241Z" fill="url(#v3Body)" stroke="#7493AA" strokeWidth="2"/>
  <g transform="skewX(-4)">
   <rect x="-177" y="-260" width="354" height="515" rx="43" fill="url(#v3Bevel)" stroke="#C1DFF0" strokeWidth="1.6"/>
   <rect x="-169" y="-252" width="338" height="499" rx="36" fill="#070D17" stroke="#425C75" strokeWidth="2"/>
   <rect x="-157" y="-240" width="314" height="475" rx="29" fill="url(#v3Glass)" stroke="#203C51" strokeWidth="1.4"/>
   <path d="M-132 -228 H129 Q143 -228 145 -213" stroke="#E0F7FF" strokeWidth="2" opacity=".4" fill="none"/>
   <text x="0" y="-186" fontSize="24" fontWeight="720" letterSpacing="3" textAnchor="middle" fill={MUTED}>COFFEE</text>
   <text x="0" y="-112" fontSize="76" fontWeight="820" letterSpacing="-4" textAnchor="middle" fill={WHITE}>$4.50</text>
   <path d="M-111 -82 H111" stroke="#779CB9" opacity=".25" strokeWidth="1.5"/>
   <g opacity={ready}><Label x={0} y={5} size={33}>Tap to pay</Label></g>
   <g opacity={processing}>
    <circle cy="-12" r="44" stroke="#29485D" strokeWidth="5" fill="none"/>
    <circle cy="-12" r="44" stroke={CY} strokeWidth="5" fill="none" strokeDasharray="72 205" strokeLinecap="round" transform={'rotate('+(frame*7)+' 0 -12)'}/>
    <Label x={0} y={67} size={32}>Processing</Label>
   </g>
   <g opacity={verdict}>
    <circle cy="-12" r="49" fill="#123B34" stroke={MINT} strokeWidth="3"/>
    <path d="M-23 -12 l15 18 35 -39" stroke={MINT} strokeWidth="8" strokeLinecap="round" strokeLinejoin="round" fill="none" pathLength={1} strokeDasharray={verdict+' 1'}/>
    <Label x={0} y={69} size={37} color={MINT}>APPROVED</Label>
   </g>
   <g transform="translate(0 157)">
    <ellipse rx="117" ry="64" fill={CY} opacity={led*.08}/>
    <rect x="-118" y="-49" width="236" height="100" rx="25" fill="#0C1B29" stroke={led>.04?CY:'#38526B'} strokeWidth={2+led*2}/>
    <rect x="-103" y="-35" width="206" height="72" rx="19" fill="url(#v3Glass)" stroke="#35516A"/>
    {[0,1,2,3].map(i=>{const pulse=(frame*.034+i*.24)%1;return <path key={i} d={'M'+(-37+i*16)+' '+(-15-i*5)+' Q'+(-15+i*19)+' 1 '+(-37+i*16)+' '+(17+i*5)} fill="none" stroke={CY} strokeWidth="4.3" strokeLinecap="round" opacity={.2+.8*led*(1-pulse)}/>;})}
    <rect x="-80" y="44" width="160" height="3" rx="1.5" fill={verdict>.5?MINT:CY} opacity={.25+.75*Math.max(led,verdict)}/>
   </g>
   <rect x="-63" y="224" width="126" height="4" rx="2" fill="#A4C7DD" opacity=".32"/>
  </g>
  <path d="M188 -191 L212 189" stroke="#80C4E8" strokeWidth="2.5" opacity={.25+.5*led}/>
 </g>;
}
function CryptoEngine({frame,keys,alpha}:{frame:number;keys:number;alpha:number}){
 // Toy RSA example: n=61*53=3233, e=17, phi=3120, d=2753. Not a real key or attack.
 const {split,derive,output}=recoveryStages(keys);
 const color=lerp(0,1,keys)>.5?CORAL:CY;
 return <g opacity={alpha}>
  <ellipse cy="233" rx="650" ry="48" fill="#01050A" opacity=".85"/>
  <path d="M-612 -193 L-553 -238 H630 L575 -193Z" fill="url(#v3Body)" stroke="#8BAAC0" strokeWidth="2"/>
  <path d="M575 -193 L630 -238 V185 L575 229Z" fill="url(#v3Body)" stroke="#58788F" strokeWidth="2"/>
  <rect x="-612" y="-193" width="1187" height="422" rx="30" fill="url(#v3Bevel)" stroke="#6F99B4" strokeWidth="2.5"/>
  <rect x="-598" y="-180" width="1159" height="394" rx="22" fill="#080F1D" stroke="#365C78" strokeWidth="2"/>
  {Array.from({length:16},(_,i)=><g key={i} opacity=".7"><rect x={-563+i*71} y="-212" width="35" height="10" rx="3" fill="#90AEC5"/><rect x={-563+i*71} y="222" width="35" height="10" rx="3" fill="#516F85"/></g>)}
  <text x="-551" y="-131" fontSize="33" fontWeight="780" letterSpacing="2" fill={WHITE}>RSA ENGINE</text>
  <text x="515" y="-132" fontSize="26" textAnchor="end" fontWeight="700" fill={AMBER}>HYPOTHETICAL · TOY EXAMPLE</text>
  <g transform="translate(0 10)">
   <path d="M-520 0 H518" fill="none" stroke="#224B61" strokeWidth="18" strokeLinecap="round"/>
   {[-353,0,350].map((x,i)=><g key={i} transform={'translate('+x+' 0)'}>
    <rect x="-152" y="-105" width="304" height="210" rx="19" fill="url(#v3Glass)" stroke="#4E7895" strokeWidth="2"/>
    <path d="M-140 -88 H140" stroke="#A3D3EF" strokeWidth="1.6" opacity=".45"/>
    {Array.from({length:8},(_,j)=><path key={j} d={'M'+(-123+j*35)+' -70 V70'} stroke="#76C9F0" strokeWidth="1" opacity=".055"/>)}
    <rect x="-126" y="77" width="252" height="4" rx="2" fill="#213B52"/>
    <rect x="-126" y="77" width={252*(i===0?1:i===1?split:derive)} height="4" rx="2" fill={i===2?CORAL:CY}/>
   </g>)}
   <g transform="translate(-353 0)">
    <Label x={0} y={-46} size={28} color={CY}>PUBLIC KEY</Label>
    <Label x={0} y={14} size={53}>n = {TOY_RSA.n}</Label>
    <Label x={0} y={53} size={32} color={MUTED}>e = {TOY_RSA.e}</Label>
   </g>
   <g transform="translate(0 0)">
    <g opacity={1-split}>
     <Label x={0} y={-47} size={28} color={CY}>FACTOR SEARCH</Label>
     {Array.from({length:9},(_,i)=><rect key={i} x={-110+i*26} y="-16" width="18" height="42" rx="4" fill={CY} opacity={.13+.66*Math.sin(frame*.13+i*.7)**2}/>)}
     <Label x={0} y={58} size={27} color={MUTED}>n = p × q</Label>
    </g>
    <g opacity={split}>
     <Label x={0} y={-47} size={28} color={CY}>FACTORS FOUND</Label>
     <Label x={0} y={14} size={52}>{TOY_RSA.p} × {TOY_RSA.q}</Label>
     <Label x={0} y={56} size={30} color={MUTED}>φ(n) = {TOY_RSA.phi}</Label>
    </g>
   </g>
   <g transform="translate(350 0)">
    <g opacity={1-derive}>
     <Label x={0} y={-47} size={28} color={MUTED}>PRIVATE EXPONENT</Label>
     <Label x={0} y={12} size={58} color={MUTED}>••••</Label>
     <Label x={0} y={56} size={28} color={MUTED}>Not yet recovered</Label>
    </g>
    <g opacity={derive}>
     <Label x={0} y={-47} size={28} color={CORAL}>MODULAR INVERSE</Label>
     <Label x={0} y={14} size={53}>d = {TOY_RSA.d}</Label>
     <Label x={0} y={56} size={28} color={CORAL}>{TOY_RSA.e}d ≡ 1 (mod {TOY_RSA.phi})</Label>
    </g>
   </g>
   <Rail from={{x:-199,y:0}} to={{x:-153,y:0}} alpha={split} frame={frame} color={CY}/>
   <Rail from={{x:153,y:0}} to={{x:198,y:0}} alpha={derive} frame={frame} color={CORAL}/>
   {Array.from({length:12},(_,i)=>{const t=(frame*.012+i/12)%1;const x=-525+t*1050;return <circle key={i} cx={x} cy={-82+3*Math.sin(frame*.11+i)} r="3.5" fill={x>170?CORAL:CY} opacity={.22+.7*Math.sin(Math.PI*t)}/>;})}
  </g>
  <g opacity={output}>
   <rect x="-438" y="145" width="876" height="46" rx="12" fill="#391D28" stroke={CORAL} strokeWidth="1.5"/>
   <Label x={0} y={177} size={30} color={CORAL}>PRIVATE KEY RECOVERED IN THIS ASSUMED BREAK</Label>
  </g>
 </g>;
}
function Infrastructure({frame,alpha}:{frame:number;alpha:number}){
 return <g opacity={alpha}>
  <ellipse cy="248" rx="402" ry="40" fill="#02070E" opacity=".8"/>
  <path d="M-322 175 L-235 222 308 222 365 175 275 148 -264 148Z" fill="url(#v3Body)" stroke="#6688A3" strokeWidth="2"/>
  {[0,1,2].map(i=>{const r=ease((alpha-i*.18)/.64),y=-156+i*112;return <g key={i} opacity={r} transform={'translate(0 '+(y+28*(1-r))+')'}>
   <path d="M-287 -37 L-225 -69 H329 L267 -37Z" fill="url(#v3Bevel)" stroke="#8AAAC1" strokeWidth="1.8"/>
   <path d="M267 -37 L329 -69 V20 L267 58Z" fill="url(#v3Body)" stroke="#62839C" strokeWidth="1.8"/>
   <rect x="-287" y="-37" width="554" height="95" rx="12" fill="url(#v3Body)" stroke="#799DB6" strokeWidth="1.8"/>
   <rect x="-270" y="-23" width="520" height="67" rx="9" fill="#091522" stroke="#35536E" strokeWidth="1.6"/>
   <g transform="translate(-244 0)">
    {Array.from({length:7},(_,k)=><rect key={k} x={k*28} y="-12" width="20" height="36" rx="4" fill="#203B51" stroke="#416881" strokeWidth="1.2"/>)}
    {Array.from({length:7},(_,k)=><rect key={k} x={k*28+5} y="4" width="10" height="3" rx="1.5" fill={CY} opacity={.2+.8*Math.sin(frame*.14-k*.7-i*.8)**2}/>)}
   </g>
   <path d="M-18 10 H215" stroke="#315D75" strokeWidth="5" strokeLinecap="round"/>
   {Array.from({length:4},(_,j)=>{const t=(frame*.025+j*.25+i*.12)%1;return <rect key={j} x={-18+t*214} y="6" width="19" height="8" rx="4" fill={i===2?MINT:CY} opacity={Math.min(1,t*8,(1-t)*8)}/>;})}
   <circle cx="229" cy="10" r="5" fill={MINT} opacity={.4+.6*Math.sin(frame*.08+i)**2}/>
  </g>;})}
  <path d="M-312 -142 V89" stroke="#466F89" strokeWidth="4" fill="none"/>
  {Array.from({length:3},(_,i)=><g key={i}><path d={'M-312 '+(-146+i*112)+' H-288'} stroke={CY} strokeWidth="4"/><circle cx="-312" cy={-146+i*112} r="5" fill={CY} opacity={.3+.7*Math.sin(frame*.12+i)**2}/></g>)}
  <Label x={0} y={305} size={40}>Payment infrastructure</Label>
 </g>;
}
const beats=[
 {title:'A normal payment',sub:'One everyday purchase',term:'',detail:''},
 {title:'Tap your Visa card',sub:'A payment request begins',term:'CONTACTLESS',detail:'Card and terminal exchange payment data.'},
 {title:'What if RSA breaks?',sub:'HYPOTHETICAL SCENARIO',term:'RSA',detail:'A public-key cryptographic algorithm.'},
 {title:'Recovering the private key',sub:'HYPOTHETICAL SCENARIO',term:'KEY RECOVERY',detail:'The assumed break exposes the private key.'},
 {title:'Still approved.',sub:'HYPOTHETICAL SCENARIO',term:'APPROVAL',detail:'A successful payment is not proof of security.'},
 {title:'Is your money safe?',sub:'HYPOTHETICAL SCENARIO',term:'TRUST',detail:'The terminal cannot answer that question alone.'},
 {title:'Only RSA is broken',sub:'HYPOTHETICAL SCENARIO',term:'',detail:''},
 {title:'Follow the payment',sub:'HYPOTHETICAL SCENARIO',term:'PAYMENT PATH',detail:'The next step is inside the infrastructure.'},
] as const;
export function PremiumPaymentWorld({frame,cues,duration}:{frame:number;cues:readonly number[];duration:number}){
 const s=premiumMotion(frame,cues,duration);
 const beat=s.stage>=0?beats[s.stage]:null;
 const next=s.stage<0?duration:cues[s.stage+1]??duration;
 const textAlpha=s.titleAlpha*(s.stage===7?1:ease((next-frame)/Math.max(1,Math.min(10,next-(cues[s.stage]??0)-1))));
 const coffeeX=lerp(830,235,s.tap),coffeeY=lerp(600,756,s.tap),coffeeScale=lerp(3.2,1.35,s.tap);
 const cardX=lerp(485,905,s.tap),cardY=lerp(570,670,s.tap);
 const terminalX=lerp(1320,lerp(960,505,s.handoff),s.verdict),terminalY=lerp(552,550,s.verdict);
 const terminalAlpha=s.pos*(1-s.rsa);
 const cardAlpha=s.tap*s.checkout;
 const reader=readerActivation(s.tap,s.pos);
 const routeAlpha=s.flow*s.checkout*reader;
 return <ATBackground>
  <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0,fontFamily:AT_FONT}}>
   <P2Definitions/>
   <defs>
    <radialGradient id="premiumAmbient"><stop stopColor="#15415B" stopOpacity=".68"/><stop offset="1" stopColor="#06101C" stopOpacity="0"/></radialGradient>
    <radialGradient id="premiumPool"><stop stopColor={CY} stopOpacity=".2"/><stop offset="1" stopColor={CY} stopOpacity="0"/></radialGradient>
    <linearGradient id="premiumSide" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#638194"/><stop offset=".24" stopColor="#334B60"/><stop offset="1" stopColor="#0A1522"/></linearGradient>
    <linearGradient id="premiumScreen" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#163D54"/><stop offset="1" stopColor="#091828"/></linearGradient>
    <linearGradient id="premiumGreen" x1="0" y1="0" x2="0" y2="1"><stop stopColor="#164C43"/><stop offset="1" stopColor="#0A242A"/></linearGradient>
    <linearGradient id="v3Bevel" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#D0E5F4"/><stop offset=".09" stopColor="#7893AD"/><stop offset=".28" stopColor="#263E55"/><stop offset=".72" stopColor="#102335"/><stop offset="1" stopColor="#698DA8"/></linearGradient>
    <linearGradient id="v3Body" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#526C84"/><stop offset=".25" stopColor="#293F56"/><stop offset=".7" stopColor="#0C1828"/><stop offset="1" stopColor="#203C55"/></linearGradient>
    <linearGradient id="v3Glass" x1="0" y1="0" x2=".8" y2="1"><stop stopColor="#214660"/><stop offset=".32" stopColor="#112B42"/><stop offset="1" stopColor="#080F1D"/></linearGradient>
    <linearGradient id="v3CardEdge"><stop stopColor="#BBDFFF"/><stop offset=".44" stopColor="#345D96"/><stop offset="1" stopColor="#829FC0"/></linearGradient>
    <linearGradient id="v3CardFace" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#3B608D"/><stop offset=".35" stopColor="#1B385D"/><stop offset=".77" stopColor="#101D3A"/><stop offset="1" stopColor="#122A4B"/></linearGradient>
    <linearGradient id="v3Gold" x1="0" y1="0" x2="1" y2="1"><stop stopColor="#FFF1C7"/><stop offset=".5" stopColor="#BFA16D"/><stop offset="1" stopColor="#826C4B"/></linearGradient>
    <linearGradient id="v3Sheen"><stop stopColor="#B8DEFF" stopOpacity="0"/><stop offset=".5" stopColor="#B8DEFF" stopOpacity=".4"/><stop offset="1" stopColor="#B8DEFF" stopOpacity="0"/></linearGradient>
    <clipPath id="v3CardClip"><rect x="-214" y="-128" width="428" height="262" rx="25"/></clipPath>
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
    <Rail from={{x:cardX+202,y:cardY}} to={{x:terminalX-174,y:terminalY+153}} alpha={routeAlpha} frame={frame}/>
    <StageLayer x={cardX} y={cardY} scale={1.06} alpha={cardAlpha}><ModernCard frame={frame} near={reader}/></StageLayer>
    <StageLayer x={terminalX} y={terminalY} scale={lerp(1,1.08,s.verdict)-.05*s.handoff} alpha={terminalAlpha}><Terminal tap={s.tap} verdict={s.verdict} frame={frame} reader={reader}/></StageLayer>
    <StageLayer x={960} y={535} scale={1.14} alpha={s.rsa}><CryptoEngine alpha={1} keys={s.keys} frame={frame}/></StageLayer>
    <Rail from={{x:terminalX+198,y:terminalY+20}} to={{x:1043,y:570}} alpha={s.handoffAlpha} frame={frame} color={CY}/>
    <Rail from={{x:1043,y:595}} to={{x:terminalX+198,y:terminalY+45}} alpha={s.handoffAlpha*.75} frame={frame} color={MINT}/>
    <StageLayer x={1395} y={555} scale={1.13} alpha={s.handoffAlpha}><Infrastructure frame={frame} alpha={s.handoffAlpha}/></StageLayer>
   </svg>
  </ATCameraRig>
  {beat&&<div style={{position:'absolute',left:100,right:100,top:82,fontFamily:AT_FONT,opacity:textAlpha,transform:'translateY('+((1-textAlpha)*12)+'px)'}}>
   <div style={{fontSize:27,fontWeight:700,letterSpacing:2,color:s.stage>=2?AMBER:CY}}>{beat.sub.toUpperCase()}</div>
   <div style={{fontSize:82,lineHeight:1.04,fontWeight:800,letterSpacing:'-.045em',color:WHITE,marginTop:16,textShadow:'0 6px 24px #02070D'}}>{beat.title}</div>
   <div style={{width:138,height:3,marginTop:24,background:s.stage===4?MINT:s.stage>=2?AMBER:CY,borderRadius:3}}/>
  </div>}
  {beat?.term&&<div style={{position:'absolute',left:100,right:100,bottom:58,display:'flex',alignItems:'center',gap:26,border:'2px solid '+AMBER,borderRadius:18,background:'linear-gradient(115deg,#302218,#141C28 54%)',padding:'21px 30px',boxShadow:'0 12px 40px #0008',opacity:textAlpha,transform:'translateY('+((1-textAlpha)*14)+'px)',fontFamily:AT_FONT}}>
   <div style={{borderRight:'1px solid #B47749',paddingRight:28,flexShrink:0,fontSize:34,fontWeight:750,letterSpacing:'.025em',whiteSpace:'nowrap',color:AMBER}}>{beat.term}</div>
   <div style={{fontSize:35,fontWeight:550,color:WHITE,lineHeight:1.18,letterSpacing:'-.015em'}}>{beat.detail}</div>
  </div>}
 </ATBackground>;
}
