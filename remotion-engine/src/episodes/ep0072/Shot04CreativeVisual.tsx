import React from 'react';
import {AbsoluteFill} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {AssetV4,StudioLighting} from '../../components/architectural-thinking/ATPremiumPaymentAssetsV4';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import type {shot04State} from './shot04Timing';
import {lesson,routes} from './shot04Architecture';

type State=ReturnType<typeof shot04State>;
type Vec=[number,number,number];
const ice='#86EAF2', gold='#FFD078', green='#67DF9A';
const zoom=112;
const world=(x:number,y:number,z=0):Vec=>[(x-960)/zoom,(540-y)/zoom,z];
const cardX=400, terminalX=1515;
const clamp=(n:number)=>Math.max(0,Math.min(1,n));

function Label({x,y,width,children,size=30,color='#F2F6FA',weight=720}:{x:number;y:number;width:number;children:React.ReactNode;size?:number;color?:string;weight?:number}){
 return <div style={{position:'absolute',left:x,top:y,width,textAlign:'center',fontSize:size,lineHeight:1.2,fontWeight:weight,color,textShadow:'0 3px 12px #04090F'}}>{children}</div>;
}

function ProofRoute({direction,y,progress,label,frame}:{direction:'left'|'right';y:number;progress:number;label:string;frame:number}){
 const sign=direction==='right'?1:-1, tint=sign===1?ice:gold;
 const p=clamp(progress), span=5.8, x=sign*(-span/2+span*p);
 return <group position={world(960,y,.9)}>
  {Array.from({length:18},(_,i)=><mesh key={i} position={[-span/2+i*span/18,0,0]}>
   <boxGeometry args={[.21,.025,.025]}/><meshStandardMaterial color={tint} emissive={tint} emissiveIntensity={.10} transparent opacity={.32}/>
  </mesh>)}
  <mesh position={[sign*span/2,0,0]} rotation={[0,0,-sign*Math.PI/2]}><coneGeometry args={[.10,.28,24]}/><meshStandardMaterial color={tint} emissive={tint} emissiveIntensity={.30}/></mesh>
  {p>0&&<group position={[x,0,.12]} rotation={[0,frame*.025,0]}>
   {sign===-1?<mesh><octahedronGeometry args={[.23,0]}/><meshStandardMaterial color={gold} emissive={gold} emissiveIntensity={.40} metalness={.55} roughness={.26}/></mesh>:
    <mesh><boxGeometry args={[.56,.30,.15]}/><meshStandardMaterial color={ice} emissive={ice} emissiveIntensity={.34} metalness={.45} roughness={.27}/></mesh>}
   <mesh><torusGeometry args={[.34,.018,12,48]}/><meshStandardMaterial color={tint} emissive={tint} emissiveIntensity={.38}/></mesh>
  </group>}
 </group>;
}

function Verified({frame}:{frame:number}){
 return <group position={world(1515,674,.9)} scale={1+.035*Math.sin(frame*.075)}>
  <mesh><torusGeometry args={[.27,.045,16,48]}/><meshStandardMaterial color={green} emissive={green} emissiveIntensity={.35}/></mesh>
  <mesh position={[-.065,-.035,.04]} rotation={[0,0,-Math.PI/4]}><boxGeometry args={[.15,.048,.045]}/><meshStandardMaterial color={green} emissive={green} emissiveIntensity={.25}/></mesh>
  <mesh position={[.065,.035,.04]} rotation={[0,0,Math.PI/4]}><boxGeometry args={[.27,.048,.045]}/><meshStandardMaterial color={green} emissive={green} emissiveIntensity={.25}/></mesh>
 </group>;
}

export function Shot04CreativeVisual({frame,s}:{frame:number;s:State}){
 const detail=lesson(s.phase), paths=routes(s.phase,s.clock);
 const opacity=s.phase===0?1:clamp(s.blend*2);
 const sway=.025*Math.sin(frame*.035);
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 50% 40%,#20334A 0%,#101C30 48%,#070B16 100%)',overflow:'hidden',fontFamily:'Manrope Variable, sans-serif'}}>
  <ATPremiumTypographyGate/>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[0,0,20],zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <StudioLighting/>
   <AssetV4 id="payment-card@1" position={world(cardX,410)} rotation={[.22,-.28+sway,.035]} scale={1.74} state="quiet" phase={s.clock}/>
   <AssetV4 id="payment-terminal@1" position={world(terminalX,420)} rotation={[.23,-.25-sway,-.025]} scale={1.12} state={s.phase<2?'quiet':s.phase===3||s.phase===6?'success':'active'} phase={s.clock}/>
   {s.key>0&&<AssetV4 id="credential-vault@1" position={world(cardX,675,.6)} rotation={[.18,-.25,0]} scale={.43*s.key} state="quiet" phase={0}/>}
   {paths.map(path=><ProofRoute key={path.direction} {...path} frame={frame}/>)}
   {(s.phase===3||s.phase===6)&&<Verified frame={frame}/>}
  </ThreeCanvas>
  <Label x={120} y={76} width={1680} size={62}>Signing without sharing the secret</Label>
  <Label x={130} y={548} width={540} size={38}>EMV card</Label>
  <Label x={1240} y={548} width={550} size={38}>Payment terminal</Label>
  {s.key>0&&<div data-boundary="secure-chip" style={{opacity:s.key}}><Label x={100} y={752} width={600} size={29} color={gold}>Private key stays inside</Label></div>}
  <div style={{opacity}}>
   {paths.map(path=><Label key={path.direction} x={640} y={path.y-52} width={640} size={31} color={path.direction==='left'?gold:ice}>{path.label}</Label>)}
   <Label x={1200} y={710} width={640} size={27} color={ice}>{detail.verifier}</Label>
   <div style={{position:'absolute',left:700,top:814,width:1120,height:2,background:'linear-gradient(90deg,transparent,#86EAF2,transparent)',opacity:.42}}/>
   <Label x={680} y={841} width={1160} size={46} color={detail.warm?gold:ice}>{detail.title}</Label>
   <Label x={665} y={913} width={1190} size={30} color="#C4D5E4" weight={600}>{detail.description}</Label>
  </div>
 </AbsoluteFill>;
}
