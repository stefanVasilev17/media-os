import React,{useEffect,useMemo} from 'react';
import {CanvasTexture,SRGBColorSpace,Vector3,CurvePath,LineCurve3,QuadraticBezierCurve3,TubeGeometry,Shape,ExtrudeGeometry} from 'three';
export type Point=[number,number,number];
export type Tone='quiet'|'active'|'success'|'failure'|'waiting';
const tones={quiet:'#63849B',active:'#68E5FF',success:'#6FECD4',failure:'#F08083',waiting:'#F5BE78'};
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
export const PREMIUM_ARCHITECTURE_ASSETS_V2=Object.freeze({
 card:'PremiumPaymentCardV2',panel:'PremiumServicePanelV2',connector:'PremiumDataConnectorV2',packet:'PremiumDataPacketV2'
});
export const CARD_SIZE:[number,number]=[3.84,6.08];
function Housing({size,position,color,metalness=.2,roughness=.45,radius=.13,emissive,level=0}:{size:Point;position:Point;color:string;metalness?:number;roughness?:number;radius?:number;emissive?:string;level?:number}){
 const [w,h,d]=size;
 const g=useMemo(()=>{
  // The face radius is independent of thickness: a true rounded card silhouette.
  const bevel=Math.min(.025,d*.16),a=w/2-bevel,b=h/2-bevel,r=Math.min(radius,a*.8,b*.8);
  const shape=new Shape();shape.moveTo(-a+r,-b);shape.lineTo(a-r,-b);shape.quadraticCurveTo(a,-b,a,-b+r);shape.lineTo(a,b-r);shape.quadraticCurveTo(a,b,a-r,b);shape.lineTo(-a+r,b);shape.quadraticCurveTo(-a,b,-a,b-r);shape.lineTo(-a,-b+r);shape.quadraticCurveTo(-a,-b,-a+r,-b);shape.closePath();
  const depth=d-2*bevel,geometry=new ExtrudeGeometry(shape,{depth,bevelEnabled:true,bevelSegments:3,bevelSize:bevel,bevelThickness:bevel,steps:1,curveSegments:12});
  geometry.translate(0,0,-depth/2);return geometry;
 },[w,h,d,radius]);
 useEffect(()=>()=>g.dispose(),[g]);
 return <mesh geometry={g} position={position}><meshPhysicalMaterial color={color} metalness={metalness} roughness={roughness} clearcoat={.36} clearcoatRoughness={.34} emissive={emissive??'#000000'} emissiveIntensity={level}/></mesh>;
}
function outline(w:number,h:number,r:number,z:number){
 const a=w/2,b=h/2,k=Math.min(r,a,b);
 return roundedPath([[-a+k,b,z],[a-k,b,z],[a,b,z],[a,-b,z],[-a,-b,z],[-a,b,z],[-a+k,b,z]],k,true);
}
function roundedPath(points:Point[],radius=.15,closed=false){
 const v=points.map(p=>new Vector3(...p)),path=new CurvePath<Vector3>();
 // A local rounded corner joins only adjacent segments; no spline overshoot.
 let prev=v[0];
 for(let i=1;i<v.length-1;i++){
  const p=v[i],a=v[i-1],b=v[i+1],d=Math.min(radius,p.distanceTo(a)/2,p.distanceTo(b)/2);
  if(d<1e-6)continue;
  const entry=p.clone().lerp(a,d/p.distanceTo(a)),exit=p.clone().lerp(b,d/p.distanceTo(b));
  if(prev.distanceTo(entry)>1e-6)path.add(new LineCurve3(prev,entry));
  path.add(new QuadraticBezierCurve3(entry,p,exit));prev=exit;
 }
 const end=v[v.length-1];if(prev.distanceTo(end)>1e-6)path.add(new LineCurve3(prev,end));
 if(closed&&end.distanceTo(v[0])>1e-6)path.add(new LineCurve3(end,v[0]));
 return path;
}
function Rail({path,color,radius=.014,opacity=1,glow=false}:{path:CurvePath<Vector3>;color:string;radius?:number;opacity?:number;glow?:boolean}){
 const g=useMemo(()=>new TubeGeometry(path,Math.max(24,Math.min(96,Math.ceil(path.getLength()*12))),radius,6,false),[path,radius]);
 useEffect(()=>()=>g.dispose(),[g]);
 return <mesh geometry={g}><meshBasicMaterial color={color} transparent={opacity<1||glow} opacity={opacity} depthWrite={!glow} toneMapped={false}/></mesh>;
}
function Rim({width,height,z,color,glow=false}:{width:number;height:number;z:number;color:string;glow?:boolean}){
 const path=useMemo(()=>outline(width,height,.17,z),[width,height,z]);
 return <><Rail path={path} color={color} radius={.009}/>{glow&&<Rail path={path} color={color} radius={.036} opacity={.09} glow/>}</>;
}
// Only text is rasterized procedurally onto a native plane. No imported artwork,
// SVG, external texture, or pre-rendered card/panel image is used.
function SurfaceText({text,position,width,height,color='#F5FCFF',weight=700,align='left',size=36}:{text:string;position:Point;width:number;height:number;color?:string;weight?:number;align?:'left'|'center';size?:number}){
 const texture=useMemo(()=>{
  const canvas=document.createElement('canvas');canvas.width=1024;canvas.height=Math.max(64,Math.ceil(1024*height/width));
  const ctx=canvas.getContext('2d');if(!ctx)throw Error('PREMIUM_TEXT_CANVAS');
  let px=size*canvas.width/(width*100);
  ctx.font=weight+' '+px+'px Arial, sans-serif';
  const measured=ctx.measureText(text).width;if(measured>canvas.width-16){px*= (canvas.width-16)/measured;ctx.font=weight+' '+px+'px Arial, sans-serif';}
  ctx.textAlign=align;ctx.textBaseline='middle';ctx.fillStyle=color;
  ctx.fillText(text,align==='center'?canvas.width/2:8,canvas.height/2);
  const t=new CanvasTexture(canvas);t.colorSpace=SRGBColorSpace;t.needsUpdate=true;return t;
 },[text,width,height,color,weight,align,size]);
 useEffect(()=>()=>texture.dispose(),[texture]);
 return <mesh position={position}><planeGeometry args={[width,height]}/><meshBasicMaterial map={texture} transparent depthWrite={false} toneMapped={false}/></mesh>;
}
function Arc({radius,position,color}:{radius:number;position:Point;color:string}){
 return <mesh position={position} rotation={[0,0,-.55]}><torusGeometry args={[radius,.018,8,32,1.1]}/><meshBasicMaterial color={color} toneMapped={false}/></mesh>;
}
function Stroke({a,b,color,width=.02}:{a:Point;b:Point;color:string;width?:number}){
 const path=useMemo(()=>roundedPath([a,b]),[...a,...b]);
 return <Rail path={path} color={color} radius={width}/>;
}
export function PremiumPaymentCardV2({position=[0,0,0],scale=1,signing=false,frame=0,compact=false}:{position?:Point;scale?:number;signing?:boolean;frame?:number;compact?:boolean}){
 const [w,h]=CARD_SIZE;const pulse=signing?.35+.25*Math.sin(frame*.10)**2:0;
 return <group position={position} scale={scale}>
  <Housing size={[w,h,.22]} position={[0,0,0]} color="#647F95" metalness={.78} roughness={.28} radius={.25}/>
  <Housing size={[w-.075,h-.075,.15]} position={[0,0,.115]} color="#07182C" metalness={.46} roughness={.35} radius={.22}/>
  <Housing size={[w-.18,h-.18,.055]} position={[0,0,.21]} color="#102C48" metalness={.27} roughness={.39} radius={.18} emissive="#0C2440" level={.24}/>
  <Rim width={w-.13} height={h-.13} z={.247} color="#7796AF"/>
  <Rim width={w-.25} height={h-.25} z={.253} color="#284D6B"/>
  <group position={[-.92,.98,.28]}>
   <Housing size={[1.06,.87,.10]} position={[0,0,0]} color="#654A26" metalness={.8} roughness={.3}/>
   <Housing size={[1.00,.81,.065]} position={[0,0,.065]} color="#D9B877" metalness={.74} roughness={.27} emissive="#A96D24" level={pulse}/>
   <Rim width={.91} height={.72} z={.105} color="#EBD09B" glow={signing}/>
   {[-.24,.24].map(x=><Stroke key={x} a={[x,-.34,.12]} b={[x,.34,.12]} color="#765A31" width={.009}/>)}
   {[-.13,.13].flatMap(y=>[-1,1].map(side=><Stroke key={y+':'+side} a={[side*.48,y,.12]} b={[side*.24,y,.12]} color="#765A31" width={.009}/>))}
   <Housing size={[.38,.29,.025]} position={[0,0,.11]} color="#D8B675" metalness={.8} roughness={.32}/>
  </group>
  {[.15,.26,.37].map(radius=><Arc key={radius} radius={radius} position={[1.02,1.02,.29]} color="#C9E2F3"/>)}
  <mesh position={[.96,1.02,.30]}><sphereGeometry args={[.023,12,8]}/><meshBasicMaterial color="#C9E2F3"/></mesh>
  {!compact&&<>
   <SurfaceText text="SECURE PAYMENT" position={[0,2.38,.28]} width={3.23} height={.48} size={29} color="#E6F3FF" weight={800}/>
   <SurfaceText text="CHIP AUTHENTICATION" position={[0,1.93,.28]} width={3.23} height={.27} size={19} color="#A1BCD1" weight={600}/>
   <SurfaceText text="••••   4821" position={[0,-.08,.28]} width={3.16} height={.46} size={34} color="#E4EFF7"/>
   <Housing size={[3.16,1.70,.10]} position={[0,-1.62,.28]} color="#071423" metalness={.12} roughness={.53} emissive="#0A1D30" level={.26}/>
   <group position={[0,-1.62,.35]}><Rim width={3.09} height={1.63} z={0} color={signing?'#F5BE78':'#997B4B'} glow={signing}/></group>
   <SurfaceText text="PRIVATE KEY" position={[0,-1.23,.37]} width={2.75} height={.39} size={31} align="center" color="#F1CD90" weight={800}/>
   <SurfaceText text="Protected inside chip" position={[0,-1.75,.37]} width={2.78} height={.36} size={23} align="center" color="#B5C8D7" weight={600}/>
   <SurfaceText text="NEVER EXPORTED" position={[0,-2.16,.37]} width={2.65} height={.23} size={17} align="center" color="#F1CD90"/>
  </>}
 </group>;
}
export function PremiumServicePanelV2({position,width,height=3.10,title,detail,status,tone,accent,kind}:{position:Point;width:number;height?:number;title:string;detail:string;status:string;tone:Tone;accent:string;kind:0|1|2}){
 const color=tone==='active'?accent:tones[tone],active=tone!=='quiet';
 return <group position={position}>
  <Housing size={[width,height,.23]} position={[0,0,0]} color="#1F4660" metalness={.52} roughness={.38}/>
  <Housing size={[width-.06,height-.06,.13]} position={[0,0,.13]} color="#091C30" metalness={.16} roughness={.45} emissive="#102943" level={.24}/>
  <Rim width={width-.045} height={height-.045} z={.22} color={active?color:'#579FB9'} glow={active}/>
  <SurfaceText text={title} position={[0,height/2-.44,.25]} width={width-.36} height={.48} size={32} color="#F5FCFF" weight={800}/>
  <mesh position={[-width/2+.24,.40,.25]}><sphereGeometry args={[.045,16,12]}/><meshBasicMaterial color={color} toneMapped={false}/></mesh>
  <SurfaceText text={status} position={[.09,.40,.26]} width={width-.51} height={.34} size={24} color={color} weight={800}/>
  <Stroke a={[-width/2+.19,.02,.25]} b={[width/2-.19,.02,.25]} color="#31556F" width={.008}/>
  <Housing size={[width-.33,.75,.07]} position={[0,-.88,.21]} color="#0D2840" metalness={.12} roughness={.56}/>
  <SurfaceText text={detail} position={[0,-.88,.27]} width={width-.51} height={.43} size={26} align="center" color="#D6E8F4" weight={600}/>
  {kind===2&&tone==='success'&&<group position={[width/2-.42,.40,.3]}><Stroke a={[-.12,0,0]} b={[-.04,-.09,0]} color={color}/><Stroke a={[-.04,-.09,0]} b={[.14,.11,0]} color={color}/></group>}
  {kind===2&&tone==='failure'&&<group position={[width/2-.42,.40,.3]}><Stroke a={[-.1,-.1,0]} b={[.1,.1,0]} color={color}/><Stroke a={[-.1,.1,0]} b={[.1,-.1,0]} color={color}/></group>}
 </group>;
}
export function PremiumDataPacketV2({position,color,size=.045}:{position:Vector3;color:string;size?:number}){
 return <group position={position}>
  <mesh><sphereGeometry args={[size,12,10]}/><meshBasicMaterial color="#D5FFFF" toneMapped={false}/></mesh>
  <mesh><sphereGeometry args={[size*2.35,12,10]}/><meshBasicMaterial color={color} transparent opacity={.16} depthWrite={false} toneMapped={false}/></mesh>
 </group>;
}
export function PremiumDataConnectorV2({points,color,active,progress,style='packets'}:{points:Point[];color:string;active:boolean;progress:number;style?:'packets'|'pulse'}){
 const key=points.flat().join(','),path=useMemo(()=>roundedPath(points,.20),[key]);
 const t=clamp(progress);
 return <><Rail path={path} color={color} radius={.012} opacity={active?.95:.28}/>
  {active&&<><Rail path={path} color={color} radius={.048} opacity={.12} glow/>
   {(style==='packets'?[0,.12,.24]:[0]).map(offset=>t>=offset&&<PremiumDataPacketV2 key={offset} position={path.getPointAt(clamp(t-offset))} color={color} size={offset===0?.049:.036}/>)}</>}
  {[points[0],points[points.length-1]].map((p,i)=><mesh key={i} position={p}><sphereGeometry args={[.035,12,8]}/><meshBasicMaterial color={color} transparent opacity={active?1:.4} toneMapped={false}/></mesh>)}
 </>;
}
