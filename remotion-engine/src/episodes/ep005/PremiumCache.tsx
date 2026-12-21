import React,{useMemo} from 'react';
import {Shape} from 'three';
import {MachinedHousing} from './PremiumConsole';
import {pointAlong} from './Shot03State';
import type {V3} from './Shot03State';
const CYAN='#81D6E8',GREEN='#85D4A7',VIOLET='#BAA2F3',AMBER='#EDB65C';
export function FileToken({position,color=CYAN,scale=1}:{position:V3;color?:string;scale?:number}){
 const {file,fold}=useMemo(()=>{const file=new Shape();file.moveTo(-.26,-.33);file.lineTo(.26,-.33);file.lineTo(.26,.16);file.lineTo(.09,.33);file.lineTo(-.26,.33);file.closePath();const fold=new Shape();fold.moveTo(.09,.33);fold.lineTo(.09,.16);fold.lineTo(.26,.16);fold.closePath();return{file,fold};},[]);
 return <group position={position} scale={scale}><mesh><extrudeGeometry args={[file,{depth:.1,bevelEnabled:true,bevelSize:.018,bevelThickness:.018,bevelSegments:2,steps:1}]}/><meshStandardMaterial color={color} metalness={.44} roughness={.42}/></mesh><mesh position={[0,0,.13]}><shapeGeometry args={[fold]}/><meshBasicMaterial color="#E4EBF2"/></mesh>{[0,-.12].map(y=><mesh key={y} position={[-.015,y,.13]}><boxGeometry args={[.28,.025,.018]}/><meshBasicMaterial color="#102331"/></mesh>)}</group>;
}
function Led({position,color}:{position:V3;color:string}){return <mesh position={position}><boxGeometry args={[.16,.045,.045]}/><meshBasicMaterial color={color}/></mesh>;}
export function ATOriginStorageV1({reveal}:{reveal:number}){
 return <group position={[10.7,1.45,1.2]} scale={Math.max(.001,reveal)}>
 <MachinedHousing size={[2.8,2.9,1.95]} position={[0,0,0]} color="#354450"/>
 <MachinedHousing size={[2.58,2.65,.18]} position={[0,0,1.04]} color="#111D2A" metalness={.25}/>
 {[.85,0,-.85].map((y,i)=><group key={i} position={[0,y,1.18]}><MachinedHousing size={[2.22,.66,.28]} position={[0,0,0]} color="#283440"/><FileToken position={[-.7,0,.2]} color={i===0?VIOLET:GREEN} scale={.65}/><Led position={[.82,0,.19]} color={GREEN}/><mesh position={[.19,0,.16]}><boxGeometry args={[.75,.05,.025]}/><meshBasicMaterial color="#53616D"/></mesh></group>)}
 </group>;
}
export function ATEdgeCacheV1({reveal,hit,miss,prewarm,prewarmT,demand}:{reveal:number;hit:boolean;miss:boolean;prewarm:boolean;prewarmT:number;demand:boolean}){
 return <group position={[4.8,1.06,1.2]} scale={Math.max(.001,reveal)}>
 <MachinedHousing size={[2.7,2.12,1.92]} position={[0,0,0]} color="#354450"/>
 <MachinedHousing size={[2.52,1.9,.18]} position={[0,0,1.03]} color="#101c27" metalness={.25}/>
 {[-.62,.62].map((x,i)=><group key={i} position={[x,.12,1.18]}>
 <MachinedHousing size={[1.04,1.26,.16]} position={[0,0,0]} color={i===0?(miss||demand?'#675233':'#283440'):(hit?'#366453':'#283440')} metalness={.45}/>
 <MachinedHousing size={[.91,1.10,.08]} position={[0,0,.09]} color="#111D2A" metalness={.22}/>
 {i===1&&<FileToken position={[0,0,.18]} color={GREEN} scale={1.18}/>}
 {i===0&&prewarm&&prewarmT>=1&&<FileToken position={[0,0,.18]} color={VIOLET} scale={1.18}/>}
 <Led position={[0,-.75,.11]} color={i===0?(miss||demand?AMBER:prewarm&&prewarmT>=1?VIOLET:'#53616D'):GREEN}/>
 </group>)}
 <Led position={[-1.02,-.9,1.13]} color={CYAN}/><Led position={[1.02,-.9,1.13]} color={miss||demand?AMBER:'#53616D'}/>
 </group>;
}
export function Rail({from,to,color=CYAN,opacity=1}:{from:V3;to:V3;color?:string;opacity?:number}){
 const dx=to[0]-from[0],dz=to[2]-from[2];
 return <mesh position={pointAlong(from,to,.5)} rotation={[0,-Math.atan2(dz,dx),0]}><boxGeometry args={[Math.hypot(dx,dz),.035,.04]}/><meshBasicMaterial color={color} transparent opacity={opacity}/></mesh>;
}
export function Packet({from,to,t,color=CYAN}:{from:V3;to:V3;t:number;color?:string}){
 const at=pointAlong(from,to,t);return <FileToken position={[at[0],at[1]+.24,at[2]]} color={color} scale={.67}/>;
}
