import React from 'react';
import {AbsoluteFill,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {ATPremiumTypographyGate} from '../components/architectural-thinking/ATPremiumTypographyGate';
import {ASSETS,IDS,STATUS_COLORS,W,H,curve,lines,fleet,metrics,state,ramp,type AssetId} from './assetRegistry';
import {StudioLighting} from './StudioLighting';
import {PremiumAsset} from './PremiumAssets';
const font='Manrope Variable',white='#eaf2f4',muted='#a3b8c2',cyan='#83cce8',green='#74dfad',amber='#f1c47c';
function World(){return <AbsoluteFill style={{background:'radial-gradient(ellipse at 59% 43%,#233744 0%,#14242d 37%,#0a141c 70%,#060d13 100%)'}}><svg width={W} height={H}><defs><pattern id="g3" width="136" height="136" patternUnits="userSpaceOnUse"><path d="M136 0H0V136" fill="none" stroke="#7998a8" strokeOpacity=".055"/></pattern></defs><rect width={W} height={H} fill="url(#g3)"/></svg></AbsoluteFill>}
function T({x,y,children,size=26,color=white,weight=650,anchor='start'}:{x:number;y:number;children:React.ReactNode;size?:number;color?:string;weight?:number;anchor?:'start'|'middle'|'end'}){
 return <text x={x} y={y} fontFamily={font} fontSize={size} fill={color} fontWeight={weight} textAnchor={anchor}>{children}</text>
}
const pos=(x:number,y:number):[number,number,number]=>[(x-960)/100,(540-y)/100,0];
const canvasStyle={backgroundColor:'transparent'};
function Graph({frame,alpha}:{frame:number;alpha:number}){
 const x=260,y=356,w=1420,h=380,m=metrics(frame),pts=Array.from({length:121},(_,i)=>({f:i*359/120,x:x+i*w/120})).filter(p=>p.f<=frame);
 const sy=(v:number)=>y+h-v*h/140;
 const line=(key:'demand'|'served')=>pts.map((p,i)=>(i?'L':'M')+p.x+' '+sy(metrics(p.f)[key])).join(' ');
 return <g opacity={alpha}>
 <T x={260} y={257} size={48} weight={780}>Demand vs. available throughput</T>
 <T x={260} y={308} size={24} color={muted}>Illustrative normalized traffic · not incident telemetry</T>
 {[0,50,100].map(v=><g key={v}><path d={'M'+x+' '+sy(v)+'H'+(x+w)} stroke="#849ba6" opacity={v===100?.65:.16} strokeDasharray={v===100?'8 8':undefined}/><T x={x-24} y={sy(v)+8} size={23} color={muted} anchor="end">{v}</T></g>)}
 {pts.map((p,i)=><rect key={i} x={p.x} y={sy(metrics(p.f).served)} width="7" height={h*metrics(p.f).served/140} fill="#65a8cc" opacity=".19"/>)}
 <path d={line('demand')} stroke={amber} strokeWidth="4" fill="none" strokeLinejoin="round"/><path d={line('served')} stroke={green} strokeWidth="4" fill="none" strokeLinejoin="round"/>
 <T x={x+w-8} y={sy(100)-15} size={24} color={muted} anchor="end">capacity</T>
 {[0,3,6,9,12].map(v=><T key={v} x={x+w*v/12} y={790} size={23} anchor="middle" color={muted}>{v}s</T>)}
 <circle cx="270" cy="860" r="6" fill={amber}/><T x={291} y={869} size={27} color={muted}>Demand</T><circle cx="485" cy="860" r="6" fill={green}/><T x={506} y={869} size={27} color={muted}>Served</T>
 <T x={1680} y={869} size={30} anchor="end" color={m.stress>.25?amber:green}>{m.stress>.25?'Capacity pressure':'Recovering headroom'}</T>
 </g>
}
export function OutlookV3(){
 const cfg=useVideoConfig(),frame=useCurrentFrame()*30/cfg.fps,s=state(frame),focus=s.focus;
 return <AbsoluteFill style={{fontFamily:font,overflow:'hidden'}}><ATPremiumTypographyGate/><World/>
 <svg width={W} height={H} style={{position:'absolute',inset:0}}>
  <T x={128} y={105} size={25} color={muted}>ARCHITECTURAL THINKING  /  OUTLOOK</T>
  <T x={128} y={171} size={44} weight={770}>{frame<105?'Traffic reaches the gateway fleet':frame<230?'Gateway capacity comes under pressure':frame<300?'Recovery restores headroom':'Traffic returns to normal'}</T>
  <T x={1790} y={105} size={21} color={muted} anchor="end">SYNTHETIC BENCHMARK</T>
 </svg>
 <AbsoluteFill style={{opacity:s.architecture,transform:'translate('+focus.x+'px,'+focus.y+'px) scale('+focus.scale+')',transformOrigin:'50% 50%'}}>
 <svg width={W} height={H} style={{position:'absolute',inset:0}}>
  {lines.map((p,i)=>{const bad=p.id==='in-B'||p.id==='out-B',q=curve(p,((frame+i*19)%120)/120),c=bad&&s.stress>.2?'#f68c75':'#7a9dac';return <g key={p.id}><path d={'M'+p.a.x+' '+p.a.y+'C'+p.b.x+' '+p.b.y+' '+p.c.x+' '+p.c.y+' '+p.d.x+' '+p.d.y} stroke={c} strokeWidth="2.2" fill="none" opacity={bad?.85:.56}/><circle cx={q.x} cy={q.y} r="4" fill={bad&&s.stress>.2?amber:cyan} opacity={bad?1-.6*s.stress:.9}/></g>})}
 </svg>
 <ThreeCanvas width={W} height={H} orthographic camera={{position:[0,0,20],zoom:100,near:.1,far:100}} style={canvasStyle} gl={{alpha:true,antialias:true}}>
  <StudioLighting/>
  <PremiumAsset id="client-laptop@3" position={pos(220,535)} scale={.83} frame={frame}/>
  <PremiumAsset id="traffic-router@3" position={pos(550,535)} scale={.90} frame={frame}/>
  {fleet.map((n,i)=><PremiumAsset key={n.id} id="network-gateway@3" position={pos(n.x,n.y)} status={i===1?s.status:'healthy'} rotation={[.13,-.20,0]} frame={frame}/>)}
  <PremiumAsset id="mail-service@3" position={pos(1625,535)} scale={.89} frame={frame}/>
 </ThreeCanvas>
 <svg width={W} height={H} style={{position:'absolute',inset:0}}>
  <T x={220} y={680} size={30} anchor="middle">Outlook clients</T><T x={550} y={656} size={30} anchor="middle">Traffic router</T>
  <T x={1030} y={225} size={30} anchor="middle">Gateway fleet</T>
  {fleet.map((n,i)=><g key={n.id}><T x={n.x-8} y={n.y+103} size={22} anchor="end">Gateway {n.id}</T><circle cx={n.x+9} cy={n.y+96} r="4" fill={STATUS_COLORS[i===1?s.status:'healthy']}/><T x={n.x+22} y={n.y+103} size={20} color={STATUS_COLORS[i===1?s.status:'healthy']}>{i===1?s.status==='degraded'?'Overloaded':s.status==='recovering'?'Recovering':'Available':'Available'}</T></g>)}
  <T x={1625} y={670} size={30} anchor="middle">Mail service</T>
  <T x={960} y={980} anchor="middle" size={30} color={s.stress>.25?amber:muted}>{s.stress>.25?'One gateway loses available headroom':'Requests are distributed across the fleet'}</T>
 </svg></AbsoluteFill>
 <svg width={W} height={H} style={{position:'absolute',inset:0}}><Graph frame={frame} alpha={s.chart}/></svg>
 </AbsoluteFill>
}
export function Showcase({assetId}:{assetId:AssetId}){
 const f=useCurrentFrame(),a=ASSETS[assetId],angle=-.58+1.16*ramp(f,0,89);
 return <AbsoluteFill style={{fontFamily:font}}><ATPremiumTypographyGate/><World/>
 <ThreeCanvas width={W} height={H} orthographic camera={{position:[0,0,20],zoom:258,near:.1,far:100}} style={canvasStyle} gl={{alpha:true,antialias:true}}>
  <StudioLighting/><PremiumAsset id={assetId} position={[0,-.10,0]} rotation={[.23,angle,0]} status={f>55?'recovering':'healthy'} frame={f}/>
 </ThreeCanvas>
 <svg width={W} height={H} style={{position:'absolute',inset:0}}>
  <T x={120} y={95} size={25} color={muted}>ASSET LIBRARY  /  V3</T><T x={120} y={166} size={52} weight={780}>{a.title}</T>
  <T x={120} y={985} size={29} color={muted}>{a.detail}</T><T x={1800} y={985} size={22} anchor="end" color={cyan}>{assetId}</T>
 </svg></AbsoluteFill>
}
export const SHOWCASE_IDS=IDS;
