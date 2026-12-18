import React,{useLayoutEffect,useEffect,useMemo,useRef} from 'react';
import {AdditiveBlending,ExtrudeGeometry,Shape,InstancedMesh,Object3D,DoubleSide} from 'three';
import {ASSETS,STATUS_COLORS,type AssetId,type Status} from './assetRegistry';
import {useSurfaceTexture} from './StudioLighting';
type V=[number,number,number];
const colors={metal:'#9aa9b1',dark:'#394750',black:'#121b22',bay:'#29363e',edge:'#c2cdd0',port:'#060c12'};
function rounded(w:number,h:number,d:number,r:number){
 const s=new Shape(),x=-w/2,y=-h/2;
 s.moveTo(x+r,y);s.lineTo(x+w-r,y);s.quadraticCurveTo(x+w,y,x+w,y+r);s.lineTo(x+w,y+h-r);
 s.quadraticCurveTo(x+w,y+h,x+w-r,y+h);s.lineTo(x+r,y+h);s.quadraticCurveTo(x,y+h,x,y+h-r);
 s.lineTo(x,y+r);s.quadraticCurveTo(x,y,x+r,y);
 const b=Math.min(.025,d*.16,r*.35);
 const g=new ExtrudeGeometry(s,{depth:d,bevelEnabled:true,bevelSize:b,bevelThickness:b,bevelSegments:2,steps:1,curveSegments:5});
 g.translate(0,0,-d/2);return g
}
function Panel({size,p=[0,0,0],color=colors.metal,metal=.72,rough=.39,brushed=false}:{size:V;p?:V;color?:string;metal?:number;rough?:number;brushed?:boolean}){
 const [w,h,d]=size,g=useMemo(()=>rounded(w,h,d,Math.min(.075,w*.22,h*.22)),[w,h,d]);
 const texture=useSurfaceTexture('metal');useEffect(()=>()=>{g.dispose();texture.dispose()},[g,texture]);
 return <mesh position={p} geometry={g}><meshStandardMaterial color={color} metalness={metal} roughness={rough} roughnessMap={brushed?texture:undefined} envMapIntensity={1.3}/></mesh>
}
function Box({size,p,color=colors.dark,metal=.25,rough=.55}:{size:V;p:V;color?:string;metal?:number;rough?:number}){
 return <mesh position={p}><boxGeometry args={size}/><meshStandardMaterial color={color} metalness={metal} roughness={rough}/></mesh>
}
function ArrayParts({points,size,color,metal=.3}:{points:V[];size:V;color:string;metal?:number}){
 const mesh=useRef<InstancedMesh>(null);
 useLayoutEffect(()=>{const o=new Object3D();points.forEach((p,i)=>{o.position.set(...p);o.updateMatrix();mesh.current?.setMatrixAt(i,o.matrix)});if(mesh.current)mesh.current.instanceMatrix.needsUpdate=true},[points]);
 return <instancedMesh ref={mesh} args={[undefined,undefined,points.length]} frustumCulled={false}><boxGeometry args={size}/><meshStandardMaterial color={color} metalness={metal} roughness={.5}/></instancedMesh>
}
function LED({p,color,level=1}:{p:V;color:string;level?:number}){
 const t=useSurfaceTexture('glow');useEffect(()=>()=>t.dispose(),[t]);
 return <group position={p}><mesh><sphereGeometry args={[.023,10,8]}/><meshStandardMaterial color={color} emissive={color} emissiveIntensity={level*1.35} roughness={.25}/></mesh>
 <sprite scale={[.17,.17,1]}><spriteMaterial map={t} color={color} transparent opacity={level*.28} depthWrite={false} blending={AdditiveBlending}/></sprite></group>
}
function Screw({p}:{p:V}){
 return <group position={p}><mesh rotation={[Math.PI/2,0,0]}><cylinderGeometry args={[.032,.032,.016,12]}/><meshStandardMaterial color="#b4c1c7" metalness={.88} roughness={.34}/></mesh><Box size={[.039,.006,.003]} p={[0,0,.010]} color="#253139"/></group>
}
function Housing({w,h,d}:{w:number;h:number;d:number}){
 return <>
 <Panel size={[w,h,d]} color="#707f88" rough={.33} brushed/>
 <Panel size={[w-.13,h-.13,.075]} p={[0,0,d/2+.028]} color="#28363f" metal={.5} rough={.46}/>
 <Box size={[w-.22,.026,d-.08]} p={[0,h/2+.012,0]} color="#a1b0b8" metal={.88} rough={.31}/>
 <Box size={[w-.24,.024,.035]} p={[0,-h/2+.075,d/2+.09]} color="#89979c" metal={.75}/>
 {[-1,1].map(s=><group key={s}><Panel size={[.13,h-.03,.12]} p={[s*(w/2-.055),0,d/2+.04]} color="#8798a0" brushed/>
 {[-1,1].map(v=><Screw key={v} p={[s*(w/2-.058),v*(h/2-.18),d/2+.12]}/>)}</group>)}
 <ArrayParts points={Array.from({length:18},(_,i)=>[-w*.36+i*w*.72/17,h/2+.021,-d*.20] as V)} size={[.035,.007,d*.30]} color="#23313a"/>
 </>
}
function Server({status,frame}:{status:Status;frame:number}){
 const c=STATUS_COLORS[status];
 return <><Housing w={2.9} h={1.55} d={1.1}/>
 {[.46,0,-.46].map((y,row)=><group key={row} position={[0,y,.62]}>
  <Panel size={[2.53,.39,.065]} color="#111b22" metal={.18} rough={.58}/>
  {Array.from({length:6},(_,i)=><group key={i} position={[-1.02+i*.37,0,.05]}>
   <Panel size={[.32,.30,.065]} color="#4d5b62" metal={.65} rough={.42}/>
   <Box p={[0,0,.046]} size={[.25,.21,.023]} color="#202b31"/>
   <Box p={[.098,0,.063]} size={[.045,.23,.026]} color="#8f9ea5" metal={.8}/>
   <ArrayParts points={Array.from({length:4},(_,j)=>[-.06,-.071+j*.047,.065] as V)} size={[.085,.019,.008]} color="#070e13"/>
  </group>)}
  <Panel size={[.22,.29,.05]} p={[1.12,0,.05]} color="#121c23" metal={.25}/>
  <LED p={[1.12,.065,.09]} color={c} level={status==='offline'?.1:1}/>
  <LED p={[1.12,-.055,.09]} color="#8bc7ed" level={.7+.2*Math.sin(frame*.08+row)}/>
 </group>)}</>
}
function Network({router,status,frame}:{router:boolean;status:Status;frame:number}){
 const w=router?2.5:2.9,d=router?1.05:.95,c=STATUS_COLORS[status],z=d/2+.11;
 return <><Housing w={w} h={1.35} d={d}/>
 <Panel size={[w-.35,.77,.055]} p={[0,.045,z-.05]} color="#141e26" metal={.25}/>
 {Array.from({length:router?6:8},(_,i)=>{const x=-(router?.78:1.06)+i*(router?.30:.285);return <group key={i} position={[x,.04,z]}>
  <Panel size={[.245,.36,.065]} color="#798b95" metal={.78}/>
  <Box size={[.193,.25,.034]} p={[0,-.015,.043]} color={colors.port}/>
  <ArrayParts points={Array.from({length:5},(_,j)=>[-.065+j*.032,.075,.065] as V)} size={[.009,.067,.006]} color="#bc9b61" metal={.85}/>
  <LED p={[0,-.25,.055]} color={c} level={status==='offline'?.1:.68+.22*Math.sin(frame*.12+i)}/>
 </group>})}
 <Panel size={[w-.38,.16,.045]} p={[0,.46,z]} color="#647780" metal={.7} rough={.42}/>
 <ArrayParts points={Array.from({length:router?16:21},(_,i)=>[-w*.36+i*w*.72/(router?15:20),.46,z+.035] as V)} size={[.035,.065,.012]} color="#16242c"/>
 <LED p={[w/2-.27,-.48,z+.03]} color={c}/>
 </>
}
function Client({status}:{status:Status}){
 return <group position={[0,-.12,0]}>
 <group position={[0,-.73,.45]} rotation={[-Math.PI/2,0,0]}>
  <Panel size={[2.65,1.52,.11]} color="#a2afb6" metal={.82} rough={.31} brushed/>
  <Panel size={[2.38,.73,.027]} p={[0,.16,.075]} color="#263139" metal={.25}/>
  <ArrayParts points={Array.from({length:50},(_,i)=>[-1.04+(i%10)*.23,-.09+Math.floor(i/10)*.125,.10] as V)} size={[.182,.09,.036]} color="#111a20"/>
  <Panel size={[.84,.34,.018]} p={[0,-.43,.078]} color="#8597a0" metal={.65}/>
 </group>
 <group position={[0,.13,-.25]} rotation={[-.10,0,0]}>
  <Panel size={[2.62,1.61,.12]} color="#74828d" metal={.8} rough={.32}/>
  <Panel size={[2.47,1.45,.045]} p={[0,0,.09]} color="#111c24" metal={.2} rough={.23}/>
  <Panel size={[2.32,1.29,.018]} p={[0,0,.12]} color="#17374b" metal={.1} rough={.26}/>
  <Box size={[2.31,.19,.008]} p={[0,.54,.145]} color="#476b84"/>
  <Box size={[.51,1.03,.008]} p={[-.9,-.08,.145]} color="#23465c"/>
  {[.31,.08,-.15,-.38].map(y=><group key={y}><Box p={[.24,y,.155]} size={[1.45,.16,.013]} color="#638196"/><Box p={[-.33,y,.17]} size={[.24,.033,.006]} color="#c2d5df"/></group>)}
  <LED p={[0,.75,.10]} color={STATUS_COLORS[status]} level={.8}/>
 </group></group>
}
function Service({status}:{status:Status}){
 // A logical service is represented by a crafted glyph, not a fictitious physical server.
 return <group>
 <Panel size={[2.2,2.0,.48]} color="#365f79" metal={.48} rough={.35}/>
 <Panel size={[1.96,1.76,.075]} p={[0,0,.28]} color="#1a3549" metal={.2} rough={.34}/>
 <Panel size={[1.48,1.0,.12]} p={[0,.02,.38]} color="#8ebbd2" metal={.62} rough={.30}/>
 <mesh position={[0,.16,.46]} rotation={[0,0,Math.PI]}><shapeGeometry args={[new Shape().moveTo(-.70,-.34).lineTo(0,.15).lineTo(.70,-.34).lineTo(-.70,-.34)]}/><meshStandardMaterial color="#dcecf4" metalness={.42} roughness={.35} side={DoubleSide}/></mesh>
 <LED p={[.79,-.67,.35]} color={STATUS_COLORS[status]}/>
 </group>
}
export function PremiumAsset({id,position=[0,0,0],rotation=[.15,-.24,0],status='healthy',frame=0,scale=1}:{id:AssetId;position?:V;rotation?:V;status?:Status;frame?:number;scale?:number}){
 const k=ASSETS[id].kind;const shadow=useSurfaceTexture('shadow');useEffect(()=>()=>shadow.dispose(),[shadow]);
 return <group position={position} scale={scale}>
  <mesh position={[0,-ASSETS[id].height/2-.12,-.7]}><planeGeometry args={[ASSETS[id].width*1.25,.54]}/><meshBasicMaterial map={shadow} transparent depthWrite={false} opacity={.75}/></mesh>
  <group rotation={rotation}>
   {k==='server'?<Server status={status} frame={frame}/>:k==='gateway'||k==='router'?<Network router={k==='router'} status={status} frame={frame}/>:k==='client'?<Client status={status}/>:<Service status={status}/>}
  </group>
 </group>
}
