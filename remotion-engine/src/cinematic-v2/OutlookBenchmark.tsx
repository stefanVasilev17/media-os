import React from 'react';
import {AbsoluteFill,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {ATPremiumTypographyGate} from '../components/architectural-thinking/ATPremiumTypographyGate';
import {state,metrics,nodes,paths,cubic,packetPhase,WIDTH,HEIGHT,FPS} from './benchmarkState';
import {ServerRack} from './ServerRack';
const font='Manrope Variable';
const palette={white:'#eaf2f4',muted:'#90a6ae',green:'#79dfb3',cyan:'#7ccbf0',amber:'#f7c179',red:'#ff8a75'};
const routeData=paths();
const pathD=(p:typeof routeData[number])=>'M'+p.a.x+' '+p.a.y+'C'+p.b.x+' '+p.b.y+' '+p.c.x+' '+p.c.y+' '+p.d.x+' '+p.d.y;
function Environment(){
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 61% 40%,#203d49 0%,#142a34 32%,#0a1921 65%,#060e14 100%)'}}>
 <svg width={WIDTH} height={HEIGHT} aria-hidden="true">
  <defs><pattern id="grid" width="120" height="120" patternUnits="userSpaceOnUse"><path d="M120 0H0V120" fill="none" stroke="#90b4c0" strokeOpacity=".065" strokeWidth="1"/></pattern>
  <pattern id="grain" width="83" height="71" patternUnits="userSpaceOnUse"><circle cx="7" cy="12" r=".7" fill="#b5d3d9" opacity=".14"/><circle cx="42" cy="55" r=".55" fill="#b5d3d9" opacity=".12"/><circle cx="68" cy="28" r=".65" fill="#b5d3d9" opacity=".10"/></pattern>
  <radialGradient id="vignette"><stop offset=".54" stopColor="#030a10" stopOpacity="0"/><stop offset="1" stopColor="#030a10" stopOpacity=".62"/></radialGradient></defs>
  <rect width={WIDTH} height={HEIGHT} fill="url(#grid)"/><rect width={WIDTH} height={HEIGHT} fill="url(#grain)"/>
  <rect width={WIDTH} height={HEIGHT} fill="url(#vignette)"/>
 </svg></AbsoluteFill>;
}
function Label({x,y,children,size=26,color=palette.white,weight=650,anchor='start'}:{x:number;y:number;children:React.ReactNode;size?:number;color?:string;weight?:number;anchor?:'start'|'middle'|'end'}){
 return <text x={x} y={y} fontFamily={font} fontSize={size} fill={color} fontWeight={weight} textAnchor={anchor}>{children}</text>;
}
function Graph({frame,opacity}:{frame:number;opacity:number}){
 const x=175,y=828,w=1480,h=147;
 const pts=Array.from({length:61},(_,i)=>({f:i*359/60,x:x+i*w/60})).filter(p=>p.f<=frame);
 const line=(key:'demand'|'served')=>pts.map((p,i)=>(i?'L':'M')+p.x+' '+(y+h-metrics(p.f)[key]*h/140)).join(' ');
 const now=metrics(frame),cap=y+h-100*h/140;
 return <g opacity={opacity}>
  <path d="M128 731H1792" stroke="#7798a5" strokeOpacity=".25"/>
  <Label x={175} y={785} size={30} weight={750}>Gateway traffic</Label>
  <Label x={1655} y={785} anchor="end" size={23} color={palette.muted}>Illustrative load · 12 s</Label>
  {[0,50,100].map(v=><g key={v}><path d={'M'+x+' '+(y+h-v*h/140)+'H'+(x+w)} stroke="#7f9ba6" opacity={v===100?.43:.11} strokeDasharray={v===100?'8 8':undefined}/><Label x={x-18} y={y+h-v*h/140+6} size={18} anchor="end" color={palette.muted}>{v}</Label></g>)}
  {pts.map((p,i)=><rect key={i} x={p.x} y={y+h-metrics(p.f).served*h/140} width="12" height={metrics(p.f).served*h/140} fill="#62a6d0" opacity=".28" rx="2"/>)}
  <path d={line('demand')} stroke={palette.amber} strokeWidth="3" fill="none" strokeLinejoin="round"/>
  <path d={line('served')} stroke={palette.green} strokeWidth="3" fill="none" strokeLinejoin="round"/>
  <Label x={x+w+18} y={cap+6} size={18} color={palette.muted}>capacity</Label>
  <circle cx="1470" cy="808" r="4" fill={palette.amber}/><Label x={1483} y={815} size={18} color={palette.muted}>demand</Label>
  <circle cx="1570" cy="808" r="4" fill={palette.green}/><Label x={1583} y={815} size={18} color={palette.muted}>served</Label>
  <Label x={175} y={1010} size={20} color={palette.muted}>0 s</Label><Label x={1655} y={1010} size={20} anchor="end" color={palette.muted}>12 s</Label>
  <Label x={915} y={1010} size={21} color={now.overload>.25?palette.amber:palette.green} anchor="middle">{now.overload>.25?'Demand exceeds available capacity':'Traffic within capacity'}</Label>
 </g>;
}
export function OutlookBenchmark(){
 const cf=useCurrentFrame(),cfg=useVideoConfig(),frame=cf*FPS/cfg.fps,s=state(frame);
 // Camera-like shared world transform, preserving projected hardware and routes together.
 const scale=1+.055*s.focus,tx=-54*s.focus,ty=-20*s.focus;
 return <AbsoluteFill style={{overflow:'hidden',fontFamily:font,color:palette.white}}>
 <ATPremiumTypographyGate/><Environment/>
 <svg width={WIDTH} height={HEIGHT} style={{position:'absolute',inset:0}}>
  <Label x={128} y={99} size={22} color={palette.cyan} weight={700}>ARCHITECTURAL THINKING  /  VISUAL ENGINE V2</Label>
  <Label x={128} y={169} size={57} weight={780}>When a gateway fleet runs out of headroom</Label>
  <Label x={130} y={217} size={26} color={palette.muted}>Outlook workload · isolated synthetic benchmark</Label>
  <Label x={1788} y={99} anchor="end" size={22} color={palette.muted}>01 / SYSTEM BEHAVIOR</Label>
 </svg>
 <AbsoluteFill style={{transform:'translate('+tx+'px,'+ty+'px) scale('+scale+')',transformOrigin:'50% 43%'}}>
  <svg width={WIDTH} height={HEIGHT} style={{position:'absolute',inset:0}}>
   <defs><radialGradient id="ground"><stop stopColor="#010609" stopOpacity=".55"/><stop offset="1" stopColor="#010609" stopOpacity="0"/></radialGradient></defs>
   {nodes.map(n=><ellipse key={n.id} cx={n.x} cy={n.y+103} rx="130" ry="33" fill="url(#ground)"/>)}
   <path d="M300 430H396" stroke="#799ca8" opacity=".55" strokeWidth="2.5"/>
   {routeData.map((p,i)=>{const bad=p.id==='in-B'||p.id==='out-B';const point=cubic(p.a,p.b,p.c,p.d,packetPhase(frame,i));return <g key={p.id}>
    <path d={pathD(p)} fill="none" stroke={bad&&s.overload>.2?palette.red:'#6b909e'} strokeWidth="2.1" opacity={bad?.7:.47}/>
    <circle cx={point.x} cy={point.y} r="3.8" fill={bad&&s.overload>.2?palette.amber:palette.cyan} opacity={bad?1-.6*s.overload:.9}/>
   </g>})}
   <g transform="translate(220 430)">
    {[[-45,-34],[0,-51],[45,-34]].map(([x,y],i)=><g key={i} transform={'translate('+x+' '+y+')'}><circle r="13" fill="#739eaf"/><path d="M-23 27Q-22 8 0 8Q22 8 23 27Z" fill="#739eaf"/></g>)}
    <Label x={0} y={85} size={26} anchor="middle">Outlook clients</Label>
   </g>
   <circle cx="453" cy="430" r="53" fill="#14262e" stroke="#b4ccd2" strokeWidth="1.8"/>
   <path d="M426 430H450L476 410M450 430L476 450M466 410H476V420M466 450H476V440" stroke="#d7e8ea" strokeWidth="3.5" strokeLinecap="round" strokeLinejoin="round" fill="none"/>
   <Label x={453} y={519} anchor="middle" size={25}>Traffic router</Label>
   <Label x={1090} y={304} anchor="middle" size={29} weight={750}>Gateway fleet</Label>
   <g transform="translate(1718 430)">
    <path d="M-56 -37L0 -62L56 -37V37L0 62L-56 37Z" fill="#183d50" stroke="#78b7d4" strokeWidth="2"/>
    <path d="M-28 -18H28V18H-28Z M-28 -18L0 3L28 -18" stroke="#b1ddec" strokeWidth="3" fill="none" strokeLinejoin="round"/>
    <Label x={0} y={103} anchor="middle" size={25}>Mail service</Label>
   </g>
  </svg>
  <ThreeCanvas width={WIDTH} height={HEIGHT} orthographic camera={{position:[0,0,20],zoom:100,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <ambientLight intensity={.68}/><hemisphereLight args={['#d8edf4','#253440',1.25]}/>
   <directionalLight position={[-5,7,9]} color="#e5f1f8" intensity={3.5}/>
   <directionalLight position={[6,4,-4]} color="#75c5e1" intensity={2.2}/>
   {nodes.map((n,i)=><ServerRack key={n.id} position={[(n.x-960)/100,(540-n.y)/100,0]} status={s.statuses[i]} stress={s.stress[i]} frame={frame} index={i}/>)}
  </ThreeCanvas>
  <svg width={WIDTH} height={HEIGHT} style={{position:'absolute',inset:0}}>
   {nodes.map((n,i)=><g key={n.id}>
    <Label x={n.x} y={592} anchor="middle" size={23} color={palette.white}>Gateway {n.id}</Label>
    <Label x={n.x} y={623} anchor="middle" size={20} color={s.statuses[i]==='degraded'?palette.red:s.statuses[i]==='recovering'?palette.amber:palette.green}>{s.statuses[i]==='degraded'?'Overloaded':s.statuses[i]==='recovering'?'Recovering':'Available'}</Label>
   </g>)}
  </svg>
 </AbsoluteFill>
 <svg width={WIDTH} height={HEIGHT} style={{position:'absolute',inset:0}}><Graph frame={frame} opacity={s.chart}/></svg>
 </AbsoluteFill>;
}
