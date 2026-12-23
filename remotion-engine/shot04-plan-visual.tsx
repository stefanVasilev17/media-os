import React from 'react';
import {AbsoluteFill} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {AssetV4,StudioLighting} from './src/components/architectural-thinking/ATPremiumPaymentAssetsV4';
import {ATPremiumTypographyGate} from './src/components/architectural-thinking/ATPremiumTypographyGate';
import {shot04State} from './src/episodes/ep0072/shot04Timing';
import {lesson} from './src/episodes/ep0072/shot04Architecture';
import {validatePlan} from './scene-plan-schema.mjs';
const zoom=100;
const position=(x:number,y:number,z=0):[number,number,number]=>[(x-960)/zoom,(540-y)/zoom,z];
const visible=(o:{start:number;end:number},phase:number)=>o.start<=phase&&phase<=o.end;
export function Shot04PlanVisual({plan,frame,s}:{plan:unknown;frame:number;s:ReturnType<typeof shot04State>}){
 const p=validatePlan(plan);
 const detail=lesson(s.phase);
 const activeLink=(l:typeof p.links[number])=>visible(l,s.phase)&&visible(p.assets[l.from],s.phase)&&visible(p.assets[l.to],s.phase);
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 50% 44%, '+p.background+' 0%, #04090F 100%)',overflow:'hidden',fontFamily:'Manrope Variable, sans-serif'}}>
  <ATPremiumTypographyGate/>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[0,0,20],zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <StudioLighting/>
   {p.assets.map((a,i)=>visible(a,s.phase)&&<AssetV4 key={i} id={a.id} position={position(a.x,a.y)} rotation={a.rotation} scale={a.scale} state={a.state} phase={s.clock}/>)}
   {p.links.map((l,i)=>{if(!activeLink(l))return null;const a=p.assets[l.from],b=p.assets[l.to],dx=(b.x-a.x)/zoom,dy=(a.y-b.y)/zoom;
    const distance=Math.hypot(dx,dy),trim=Math.min(distance*.24,1.3),length=distance-2*trim;
    const angle=Math.atan2(dy,dx)-Math.PI/2,travel=(s.clock+frame%30/30*.04)%1;
    return <group key={i} position={position((a.x+b.x)/2,(a.y+b.y)/2,.7)} rotation={[0,0,angle]}>
     <mesh><cylinderGeometry args={[.024,.024,length,12]}/><meshStandardMaterial color={l.color} metalness={.5} roughness={.4}/></mesh>
     <mesh position={[0,length/2,0]}><coneGeometry args={[.10,.25,20]}/><meshStandardMaterial color={l.color} emissive={l.color} emissiveIntensity={.22}/></mesh>
     <mesh position={[0,-length/2+travel*length,.06]}><sphereGeometry args={[.075,16,12]}/><meshStandardMaterial color={l.color} emissive={l.color} emissiveIntensity={.7}/></mesh>
    </group>})}
  </ThreeCanvas>
  {p.labels.map((l,i)=>visible(l,s.phase)&&<div key={i} style={{position:'absolute',left:l.x,top:l.y,width:l.width,textAlign:'center',fontSize:l.size,lineHeight:1.15,fontWeight:720,color:l.color,overflowWrap:'anywhere',textShadow:'0 3px 10px #060C13'}}>{l.text}</div>)}
  {p.links.map((l,i)=>{if(!activeLink(l))return null;const a=p.assets[l.from],b=p.assets[l.to];return <div key={i} style={{position:'absolute',left:Math.max(20,Math.min(1500,(a.x+b.x)/2-190)),top:Math.max(100,(a.y+b.y)/2-65),width:380,fontSize:25,color:l.color,textAlign:'center',fontWeight:650,textShadow:'0 2px 6px #060C13'}}>{l.label}</div>})}
  <div style={{position:'absolute',left:160,right:160,bottom:56,textAlign:'center',color:'#F2F6FA',opacity:s.phase===0?1:Math.min(1,s.blend*2)}}>
   <div style={{fontWeight:750,fontSize:42,color:detail.warm?'#E4BB79':p.accent}}>{detail.title}</div>
   <div style={{fontSize:29,marginTop:12}}>{detail.description}</div>
  </div>
 </AbsoluteFill>;
}
