import React,{useMemo,useLayoutEffect} from 'react';
import {useLoader,useThree} from '@react-three/fiber';
import {ExtrudeGeometry,Shape,TextureLoader,SRGBColorSpace,OrthographicCamera} from 'three';
import {staticFile} from 'remotion';

type V3=[number,number,number];
const GRAPHITE='#354450',BEVEL='#667683',DARK='#101c27',CYAN='#81D6E8',GREEN='#85D4A7';
function roundedGeometry(w:number,h:number,d:number,r:number){
 const s=new Shape(),x=-w/2,y=-h/2;
 s.moveTo(x+r,y);s.lineTo(x+w-r,y);s.quadraticCurveTo(x+w,y,x+w,y+r);s.lineTo(x+w,y+h-r);s.quadraticCurveTo(x+w,y+h,x+w-r,y+h);s.lineTo(x+r,y+h);s.quadraticCurveTo(x,y+h,x,y+h-r);s.lineTo(x,y+r);s.quadraticCurveTo(x,y,x+r,y);
 const g=new ExtrudeGeometry(s,{depth:d,bevelEnabled:true,bevelSegments:2,steps:1,bevelSize:Math.min(r*.45,.055),bevelThickness:Math.min(d*.16,.045),curveSegments:6});
 g.translate(0,0,-d/2);return g;
}
export function MachinedHousing({size,position,color=GRAPHITE,metalness=.67,roughness=.45,rotation=[0,0,0]}:{size:V3;position:V3;color?:string;metalness?:number;roughness?:number;rotation?:V3}){
 const [w,h,d]=size;const geometry=useMemo(()=>roundedGeometry(w,h,d,Math.min(w,h)*.07),[w,h,d]);
 return <mesh position={position} rotation={rotation} geometry={geometry}><meshStandardMaterial color={color} metalness={metalness} roughness={roughness}/></mesh>;
}
function Solid({size,position,color,lit=false}:{size:V3;position:V3;color:string;lit?:boolean}){
 return <mesh position={position}><boxGeometry args={size}/>{lit?<meshBasicMaterial color={color}/>:<meshStandardMaterial color={color} metalness={.3} roughness={.66}/>}</mesh>;
}
function OfficialLogo(){
 const texture=useLoader(TextureLoader,staticFile('ep005/gta-vi-logo.png'));
 texture.colorSpace=SRGBColorSpace;
 const aspect=texture.image.width/texture.image.height;
 const width=Math.min(3.55,1.85*aspect),height=width/aspect;
 return <mesh position={[0,2.77,.242]}><planeGeometry args={[width,height]}/><meshBasicMaterial map={texture} transparent toneMapped={false} depthWrite={false}/></mesh>;
}
export function ATConsoleV2({progress,storage,position=[0,0,0],scale=1,hero=true}:{progress:number;storage:number;position?:V3;scale?:number;hero?:boolean}){
 return <group position={position} scale={scale}>
  <mesh position={[0,-.08,.1]} rotation={[-Math.PI/2,0,0]}><circleGeometry args={[3.45,64]}/><meshBasicMaterial color="#07101b" transparent opacity={.75}/></mesh>
  <MachinedHousing size={[6.55,3.8,.29]} position={[0,2.85,0]} color={BEVEL}/>
  <MachinedHousing size={[6.39,3.64,.12]} position={[0,2.85,.13]} color="#0b141f" metalness={.25}/>
  <Solid size={[6.12,3.42,.022]} position={[0,2.86,.203]} color="#111c30" lit/>
  {hero?<OfficialLogo/>:<Solid size={[2.8,.5,.025]} position={[0,2.85,.24]} color="#334b62" lit/>}
  <Solid size={[4.92,.17,.025]} position={[0,1.49,.24]} color="#233a4d" lit/>
  <Solid size={[4.92*progress,.15,.035]} position={[-2.46+2.46*progress,1.49,.265]} color={CYAN} lit/>
  <Solid size={[.4,.15,.025]} position={[2.71,1.49,.265]} color="#e9b65e" lit/>
  <MachinedHousing size={[.52,.93,.35]} position={[0,.59,-.15]} color={GRAPHITE}/>
  <MachinedHousing size={[2.45,.15,1.44]} position={[0,.10,.01]} color={BEVEL}/>
  <group position={[-1.95,.36,2.18]}>
   <MachinedHousing size={[3.55,.62,1.65]} position={[0,0,0]} color={GRAPHITE}/>
   <MachinedHousing size={[3.45,.12,1.54]} position={[0,.33+storage*.22,-storage*1.72]} color="#536571"/>
   <Solid size={[3.12,.035,1.35]} position={[0,.326,.04]} color={DARK}/>
   {Array.from({length:6},(_,i)=><group key={i} position={[-1.27+i*.51,.37,.11]}>
      <MachinedHousing size={[.43,.09,1.04]} position={[0,0,0]} color={storage>.4?'#446d70':'#273542'} metalness={.48}/>
      <Solid size={[.29,.027,.10]} position={[0,.06,.36]} color={storage>.4?GREEN:'#243f4b'} lit/>
   </group>)}
   {Array.from({length:12},(_,i)=><Solid key={i} size={[.052,.32,.022]} position={[-1.48+i*.16,.02,.858]} color="#0a141e"/>)}
   <Solid size={[.35,.13,.028]} position={[1.3,-.08,.86]} color="#09121d"/>
   <Solid size={[.12,.035,.038]} position={[1.48,.13,.86]} color={CYAN} lit/>
  </group>
 </group>;
}
export function ATCameraRigV2({lookX,zoom}:{lookX:number;zoom:number}){
 const {camera}=useThree();
 useLayoutEffect(()=>{const c=camera as OrthographicCamera;c.position.set(lookX+4.9,5.1,22);c.zoom=zoom;c.lookAt(lookX,1.65,0);c.updateProjectionMatrix();c.updateMatrixWorld();},[camera,lookX,zoom]);
 return null;
}
export function ATTrafficPathV2({from,to,frame,opacity,offset=0}:{from:V3;to:V3;frame:number;opacity:number;offset?:number}){
 const dx=to[0]-from[0],dz=to[2]-from[2],len=Math.hypot(dx,dz),angle=Math.atan2(dz,dx);
 if(opacity<.003)return null;
 return <group>
 <mesh position={[(from[0]+to[0])/2,from[1],(from[2]+to[2])/2]} rotation={[0,-angle,0]}><boxGeometry args={[len,.035,.038]}/><meshBasicMaterial color={CYAN} transparent opacity={opacity*.48}/></mesh>
 {Array.from({length:3},(_,i)=>{const t=((frame*.012+offset+i/3)%1+1)%1;return <mesh key={'q'+i} position={[from[0]+dx*t,from[1]+.045,from[2]+dz*t]} rotation={[0,-angle,0]}><boxGeometry args={[.16,.09,.09]}/><meshBasicMaterial color={CYAN} transparent opacity={opacity}/></mesh>;})}
 {Array.from({length:2},(_,i)=>{const t=1-(((frame*.009+offset+i*.5)%1+1)%1);return <mesh key={'c'+i} position={[from[0]+dx*t,from[1]+.10,from[2]+dz*t+.10]} rotation={[0,-angle,0]}><boxGeometry args={[.27,.11,.14]}/><meshBasicMaterial color={GREEN} transparent opacity={opacity}/></mesh>;})}
 </group>;
}
