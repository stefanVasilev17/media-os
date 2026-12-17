import React,{useMemo,useEffect} from 'react';
import {CanvasTexture,AdditiveBlending,ExtrudeGeometry,Shape,SRGBColorSpace} from 'three';
import type {ServerStatus} from './benchmarkState';
type Vec=[number,number,number];
const steel='#4d5e68',face='#202d34',black='#0c151c';
function bevel(w:number,h:number,d:number,r:number){
 const s=new Shape(),x=-w/2,y=-h/2;
 s.moveTo(x+r,y);s.lineTo(x+w-r,y);s.quadraticCurveTo(x+w,y,x+w,y+r);s.lineTo(x+w,y+h-r);
 s.quadraticCurveTo(x+w,y+h,x+w-r,y+h);s.lineTo(x+r,y+h);s.quadraticCurveTo(x,y+h,x,y+h-r);
 s.lineTo(x,y+r);s.quadraticCurveTo(x,y,x+r,y);
 const g=new ExtrudeGeometry(s,{depth:d,bevelEnabled:true,bevelSize:.025,bevelThickness:.025,bevelSegments:2,steps:1,curveSegments:5});
 g.translate(0,0,-d/2);return g;
}
function Housing({size,position,color=steel}:{size:Vec;position:Vec;color?:string}){
 const [w,h,d]=size;
 const g=useMemo(()=>bevel(w,h,d,.06),[w,h,d]);useEffect(()=>()=>g.dispose(),[g]);
 return <mesh position={position} geometry={g}><meshStandardMaterial color={color} metalness={.5} roughness={.43}/></mesh>;
}
function Solid({size,position,color,metalness=.22}:{size:Vec;position:Vec;color:string;metalness?:number}){
 return <mesh position={position}><boxGeometry args={size}/><meshStandardMaterial color={color} metalness={metalness} roughness={.54}/></mesh>;
}
function Led({position,color,intensity}:{position:Vec;color:string;intensity:number}){
 const texture=useMemo(()=>{
  const c=document.createElement('canvas');c.width=c.height=64;const ctx=c.getContext('2d')!;
  const g=ctx.createRadialGradient(32,32,1,32,32,32);g.addColorStop(0,'rgba(255,255,255,.9)');g.addColorStop(.22,'rgba(255,255,255,.35)');g.addColorStop(1,'rgba(255,255,255,0)');
  ctx.fillStyle=g;ctx.fillRect(0,0,64,64);const t=new CanvasTexture(c);t.colorSpace=SRGBColorSpace;return t;
 },[]);useEffect(()=>()=>texture.dispose(),[texture]);
 return <group position={position}><mesh><sphereGeometry args={[.035,10,8]}/><meshStandardMaterial color={color} emissive={color} emissiveIntensity={intensity} roughness={.3}/></mesh>
 <sprite scale={[.29,.29,1]}><spriteMaterial map={texture} color={color} transparent opacity={.38} depthWrite={false} blending={AdditiveBlending}/></sprite></group>;
}
/** Reusable procedural PBR hardware; no remote asset or Blender runtime. */
export function ServerRack({position,status,stress,frame,index}:{position:Vec;status:ServerStatus;stress:number;frame:number;index:number}){
 const color=status==='degraded'?'#ff775c':status==='recovering'?'#f8c46b':'#69dfad';
 return <group position={position} rotation={[.055,-.15,0]}>
  <Housing size={[2.12,1.66,.57]} position={[0,0,0]}/>
  <Housing size={[1.96,1.48,.055]} position={[0,0,.32]} color={face}/>
  <Solid size={[1.82,.045,.04]} position={[0,.66,.38]} color="#8197a3" metalness={.65}/>
  {[0,1,2].map(i=>{const y=.43-i*.43;return <group key={i} position={[0,y,.38]}>
   <Housing size={[1.77,.34,.06]} position={[0,0,0]} color="#29383f"/>
   <Solid size={[1.58,.23,.025]} position={[0,0,.045]} color={black}/>
   {Array.from({length:7},(_,j)=><Solid key={j} size={[.106,.108,.028]} position={[-.70+j*.15,0,.07]} color="#465b65"/>)}
   <Solid size={[.20,.12,.028]} position={[.48,0,.075]} color="#8c9fa7"/>
   <Led position={[.72,0,.105]} color={color} intensity={1.2+stress*.9}/>
  </group>})}
  {[-.96,.96].map(x=><group key={x}>
   <Solid size={[.075,1.34,.075]} position={[x,0,.39]} color="#6e838d" metalness={.65}/>
   {[-.57,.57].map(y=><mesh key={y} position={[x,y,.45]} rotation={[Math.PI/2,0,0]}><cylinderGeometry args={[.025,.025,.02,8]}/><meshStandardMaterial color="#a1b0b7" metalness={.7} roughness={.4}/></mesh>)}
  </group>)}
  <Led position={[-.78,-.66,.445]} color="#88c9ff" intensity={1.1+.25*Math.sin((frame+index*11)/13)}/>
 </group>;
}
