import React,{useEffect,useMemo} from 'react';
import {CylinderGeometry,BoxGeometry,SphereGeometry,TorusGeometry,Shape,ExtrudeGeometry,Vector3,Quaternion} from 'three';
import {RoundedBoxGeometry} from 'three/examples/jsm/geometries/RoundedBoxGeometry.js';
import {MODELS,colors,type ModelId,type AssetState,type Vec,type Part,type Role} from './geometry';
import {ASSET_CATALOG,localPorts} from './catalog';
const S:Record<Exclude<Role,'state'>,{color:string;metal:number;rough:number;emissive?:number}> = {
 metal:{color:'#647985',metal:.58,rough:.48},dark:{color:'#263640',metal:.20,rough:.61},edge:{color:'#9db0ba',metal:.68,rough:.42},
 glass:{color:'#24516a',metal:.23,rough:.47},cyan:{color:'#27dce7',metal:.23,rough:.3,emissive:.32},violet:{color:'#667de8',metal:.3,rough:.34,emissive:.27},
 gold:{color:'#d2aa70',metal:.65,rough:.46},ink:{color:'#111c25',metal:.2,rough:.55}
};
function Mesh({part,state,phase}:{part:Part;state:AssetState;phase:number}){
 const {shape,s,p,r,role,end,motion}=part; const geometry=useMemo(()=>{
   if(shape==='box'){const radius=Math.min(.045,...s.map(v=>v*.22));return Math.min(...s)<.04?new BoxGeometry(...s):new RoundedBoxGeometry(...s,2,radius);}
   if(shape==='cylinder')return new CylinderGeometry(s[0],s[0],s[1],32);
   if(shape==='sphere')return new SphereGeometry(s[0],24,14);
   if(shape==='ring')return new TorusGeometry(s[0],s[1],10,48);
   if(shape==='segment')return new CylinderGeometry(s[0],s[0],new Vector3(...p).distanceTo(new Vector3(...end!)),10);
   const sh=new Shape();sh.moveTo(-.5,.38);sh.lineTo(0,.5);sh.lineTo(.5,.38);sh.lineTo(.43,-.07);sh.quadraticCurveTo(.30,-.34,0,-.5);sh.quadraticCurveTo(-.30,-.34,-.43,-.07);sh.closePath();
   const g=new ExtrudeGeometry(sh,{depth:s[2],bevelEnabled:true,bevelSegments:2,bevelSize:.02,bevelThickness:.02,steps:1});g.scale(s[0],s[1],1);g.translate(0,0,-s[2]/2);return g;
 },[shape,s,p,end]); useEffect(()=>()=>geometry.dispose(),[geometry]);
 const dir=shape==='segment'?new Vector3(...end!).sub(new Vector3(...p)):null;
 const pos:Vec=dir?new Vector3(...p).addScaledVector(dir,.5).toArray() as Vec:[...p];
 if(motion==='slide')pos[shape==='box'&&p[2]>.3?2:0]+=(phase-.5)*.24;
 const mat=role==='state'?{color:colors[state],metal:.26,rough:.31,emissive:state==='quiet'?.04:.45}:S[role];
 const q=dir?new Quaternion().setFromUnitVectors(new Vector3(0,1,0),dir.normalize()):undefined;
 return <mesh position={pos} rotation={r} quaternion={q} geometry={geometry}><meshStandardMaterial color={mat.color} metalness={mat.metal} roughness={mat.rough} emissive={mat.emissive?mat.color:'#000000'} emissiveIntensity={mat.emissive??0} envMapIntensity={.85}/></mesh>;
}
export type AssetV4Props={id:ModelId;position?:Vec;rotation?:Vec;scale?:number;state?:AssetState;phase?:number;selectedRoute?:0|1|2;breakerOpen?:boolean};
/** Independently placeable R3F object; explicit normalized phase comes from cue timing, not wall-clock. */
export function AssetV4({id,position=[0,0,0],rotation=[0,0,0],scale=1,state='quiet',phase=0,selectedRoute=0,breakerOpen=true}:AssetV4Props){
 const parts=useMemo(()=>id==='traffic-router@4'?MODELS[id](selectedRoute):id==='circuit-breaker@1'?MODELS[id](breakerOpen):MODELS[id](),[id,selectedRoute,breakerOpen]);const f=Math.max(0,Math.min(1,phase));
 return <group position={position} rotation={rotation} scale={scale}>{parts.map((p,i)=><Mesh key={i} part={p} state={state} phase={f}/>)}</group>;
}
export {ASSET_CATALOG,localPorts};
