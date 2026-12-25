import React,{useEffect,useMemo} from 'react';
import {CanvasTexture,SRGBColorSpace,Color,Vector2,Vector3,CurvePath,LineCurve3,QuadraticBezierCurve3,TubeGeometry,Shape,ExtrudeGeometry} from 'three';
export type Point=[number,number,number];
export type Tone='quiet'|'active'|'success'|'failure'|'waiting';
const tones={quiet:'#6F9CBD',active:'#00DFFF',success:'#35F5B5',failure:'#FF647C',waiting:'#FFD28A'};
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
// Equal perceived HDR intensity for cyan, mint and coral, bounded for readability.
const hdr=(hex:string,power:number)=>{const c=new Color(hex);const l=.2126*c.r+.7152*c.g+.0722*c.b;return c.multiplyScalar(power>1?Math.min(5,power*.65/Math.max(.22,l)):power);};
export const PREMIUM_ARCHITECTURE_ASSETS_V4=Object.freeze({
 card:'PremiumPaymentCardV4',panel:'SpatialGlassContainerV1',connector:'NeonDataConnectorV4',packet:'NeonDataPacketV4'
});
export const CARD_SIZE_V4:[number,number]=[4.68,5.64];
// Analytic local-space shading on real extruded geometry. No imported artwork.
type SurfaceFinish={high:string;low:string;sheen?:number};
const NAVY:SurfaceFinish={high:'#467CA6',low:'#0D2548',sheen:.45};
const PANEL:SurfaceFinish={high:'#3C648E',low:'#102039',sheen:.33};
const GOLD:SurfaceFinish={high:'#F5DA9B',low:'#A48144',sheen:.19};
function Housing({size,position,color,metalness=.2,roughness=.45,radius=.18,emissive,level=0,finish}:{size:Point;position:Point;color:string;metalness?:number;roughness?:number;radius?:number;emissive?:string;level?:number;finish?:SurfaceFinish}){
 const [w,h,d]=size;
 const g=useMemo(()=>{
  const bevel=Math.min(.065,d*.24),a=w/2-bevel,b=h/2-bevel,r=Math.min(radius,a*.8,b*.8);
  const shape=new Shape();shape.moveTo(-a+r,-b);shape.lineTo(a-r,-b);shape.quadraticCurveTo(a,-b,a,-b+r);shape.lineTo(a,b-r);shape.quadraticCurveTo(a,b,a-r,b);shape.lineTo(-a+r,b);shape.quadraticCurveTo(-a,b,-a,b-r);shape.lineTo(-a,-b+r);shape.quadraticCurveTo(-a,-b,-a+r,-b);shape.closePath();
  const depth=d-2*bevel,geometry=new ExtrudeGeometry(shape,{depth,bevelEnabled:true,bevelSegments:5,bevelSize:bevel,bevelThickness:bevel,steps:1,curveSegments:24});
  geometry.translate(0,0,-depth/2);return geometry;
 },[w,h,d,radius]);
 useEffect(()=>()=>g.dispose(),[g]);
 return <mesh geometry={g} position={position}><meshPhysicalMaterial color={color} metalness={metalness} roughness={roughness} clearcoat={.82} clearcoatRoughness={.18} emissive={emissive??'#000000'} emissiveIntensity={level}
 customProgramCacheKey={()=>finish?'mediaos-v181-analytic-finish-v1':'mediaos-v181-solid'}
 onBeforeCompile={shader=>{
  if(!finish)return;
  shader.uniforms.atHigh={value:new Color(finish.high)};shader.uniforms.atLow={value:new Color(finish.low)};
  shader.uniforms.atHalf={value:new Vector2(w/2,h/2)};shader.uniforms.atSheen={value:finish.sheen??0};
  shader.vertexShader='varying vec3 atLocal;\n'+shader.vertexShader.replace('#include <begin_vertex>','#include <begin_vertex>\natLocal = position;');
  shader.fragmentShader='varying vec3 atLocal; uniform vec3 atHigh; uniform vec3 atLow; uniform vec2 atHalf; uniform float atSheen;\n'+shader.fragmentShader.replace('#include <color_fragment>',`#include <color_fragment>
    vec2 uvp=atLocal.xy/atHalf;
    float diagonal=clamp(0.52+0.29*uvp.y-0.31*uvp.x,0.0,1.0);
    float stripe=uvp.x+0.55+0.34*uvp.y;
    float lowerBand=uvp.y+0.86;
    float broad=exp(-3.3*stripe*stripe)*smoothstep(-1.0,0.8,uvp.y);
    float lower=exp(-7.0*lowerBand*lowerBand)*0.10;
    float tone=clamp(diagonal*0.68+broad*atSheen+lower,0.0,1.0);
    diffuseColor.rgb=mix(atLow,atHigh,tone);
  `).replace('#include <emissivemap_fragment>',`#include <emissivemap_fragment>
    float fresnel=pow(1.0-clamp(abs(normal.z),0.0,1.0),2.6);
    totalEmissiveRadiance+=atHigh*fresnel*0.46;
  `);
 }}/></mesh>;
}
function outline(w:number,h:number,r:number,z:number){
 const a=w/2,b=h/2,k=Math.min(r,a,b);
 const v=(x:number,y:number)=>new Vector3(x,y,z),path=new CurvePath<Vector3>();
 const line=(x:number,y:number,u:number,t:number)=>path.add(new LineCurve3(v(x,y),v(u,t)));
 const corner=(x:number,y:number,u:number,t:number,m:number,n:number)=>path.add(new QuadraticBezierCurve3(v(x,y),v(u,t),v(m,n)));
 line(-a+k,b,a-k,b);corner(a-k,b,a,b,a,b-k);
 line(a,b-k,a,-b+k);corner(a,-b+k,a,-b,a-k,-b);
 line(a-k,-b,-a+k,-b);corner(-a+k,-b,-a,-b,-a,-b+k);
 line(-a,-b+k,-a,b-k);corner(-a,b-k,-a,b,-a+k,b);
 return path;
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
function Rail({path,color,radius=.014,opacity=1,glow=false,power=1}:{path:CurvePath<Vector3>;color:string;radius?:number;opacity?:number;glow?:boolean;power?:number}){
 const g=useMemo(()=>new TubeGeometry(path,Math.max(32,Math.min(240,Math.ceil(path.getLength()*18))),radius,8,false),[path,radius]);
 useEffect(()=>()=>g.dispose(),[g]);
 return <mesh geometry={g}><meshBasicMaterial color={hdr(color,power)} transparent={opacity<1||glow} opacity={opacity} depthWrite={!glow} toneMapped={false}/></mesh>;
}
function Rim({width,height,z,color,glow=false,corner=.20,thickness=.011}:{width:number;height:number;z:number;color:string;glow?:boolean;corner?:number;thickness?:number}){
 const path=useMemo(()=>outline(width,height,corner,z),[width,height,corner,z]);
 return <Rail path={path} color={color} radius={thickness} power={glow?1.85:.82}/>;
}
// Only text is rasterized procedurally onto a native plane. No imported artwork,
// SVG, external texture, or pre-rendered card/panel image is used.
function SurfaceText({text,position,width,height,color='#F5FCFF',weight=700,align='left',size=36}:{text:string;position:Point;width:number;height:number;color?:string;weight?:number;align?:'left'|'center';size?:number}){
 const texture=useMemo(()=>{
  const canvas=document.createElement('canvas');canvas.width=1024;canvas.height=Math.max(64,Math.ceil(1024*height/width));
  const ctx=canvas.getContext('2d');if(!ctx)throw Error('PREMIUM_TEXT_CANVAS');
  let px=size*canvas.width/(width*100);
  ctx.font=weight+' '+px+'px "Manrope Variable", Arial, sans-serif';
  const measured=ctx.measureText(text).width;if(measured>canvas.width-16){px*= (canvas.width-16)/measured;ctx.font=weight+' '+px+'px "Manrope Variable", Arial, sans-serif';}
  ctx.textAlign=align;ctx.textBaseline='middle';ctx.fillStyle=color;
  ctx.fillText(text,align==='center'?canvas.width/2:8,canvas.height/2);
  const t=new CanvasTexture(canvas);t.colorSpace=SRGBColorSpace;t.needsUpdate=true;return t;
 },[text,width,height,color,weight,align,size]);
 useEffect(()=>()=>texture.dispose(),[texture]);
 return <mesh position={position}><planeGeometry args={[width,height]}/><meshBasicMaterial map={texture} transparent depthWrite={false} toneMapped={false}/></mesh>;
}
function Arc({radius,position,color}:{radius:number;position:Point;color:string}){
 return <mesh position={position} rotation={[0,0,-.60]}><torusGeometry args={[radius,.021,10,40,1.2]}/><meshBasicMaterial color={color} toneMapped={false}/></mesh>;
}
function Stroke({a,b,color,width=.02}:{a:Point;b:Point;color:string;width?:number}){
 const path=useMemo(()=>roundedPath([a,b]),[...a,...b]);
 return <Rail path={path} color={color} radius={width}/>;
}
export function PremiumPaymentCardV4({position=[0,0,0],scale=1,signing=false,frame=0,compact=false}:{position?:Point;scale?:number;signing?:boolean;frame?:number;compact?:boolean}){
 const [w,h]=CARD_SIZE_V4;const pulse=signing?.24+.22*Math.sin(frame*.10)**2:0;
 return <group position={position} scale={scale}>
  <Housing size={[w,h,.24]} position={[0,0,0]} color="#728DA3" metalness={.72} roughness={.22} radius={.39} finish={{high:'#8CA9BF',low:'#344B61',sheen:.18}}/>
  <Housing size={[w-.10,h-.10,.15]} position={[0,0,.14]} color="#122A41" metalness={.35} roughness={.25} radius={.34} finish={NAVY} emissive="#10253B" level={.07}/>
  <Rim width={w-.12} height={h-.12} z={.222} corner={.35} color="#92D8F8" thickness={.012}/>
  <Stroke a={[-1.70,2.733,.225]} b={[-.70,2.733,.225]} color="#AEEBFF" width={.012}/>
  <group position={[-1.28,1.01,.26]}>
   <Housing size={[1.20,.96,.10]} position={[0,0,0]} color="#876533" metalness={.43} roughness={.36} radius={.20}/>
   <Housing size={[1.14,.90,.065]} position={[0,0,.062]} color="#E5C58A" metalness={.65} roughness={.22} radius={.17} finish={GOLD} emissive="#BD8E40" level={pulse}/>
   <Rim width={1.08} height={.84} z={.102} corner={.15} color="#FFD28A" thickness={.009} glow/>
   {[-.22,.22].map(x=><Stroke key={x} a={[x,-.39,.11]} b={[x,.39,.11]} color="#957441" width={.008}/>)}
   {[-.145,.145].flatMap(y=>[-1,1].map(side=><Stroke key={y+":"+side} a={[side*.53,y,.11]} b={[side*.22,y,.11]} color="#957441" width={.008}/>))}
   <Housing size={[.43,.43,.028]} position={[0,0,.115]} color="#E8C680" radius={.07} metalness={.5} roughness={.27} finish={GOLD}/>
  </group>
  {[.18,.32,.46].map(radius=><Arc key={radius} radius={radius} position={[1.16,1.02,.25]} color="#C9E2F3"/>)}
  {!compact&&<>
   <SurfaceText text="SECURE PAYMENT" position={[0,2.20,.25]} width={3.86} height={.45} size={29} color="#DDEBF5" weight={720}/>
   <SurfaceText text="CHIP AUTHENTICATION" position={[0,1.82,.25]} width={3.86} height={.25} size={18} color="#A9C6DE" weight={600}/>
   <SurfaceText text="• • • •   4 8 2 1" position={[0,-.04,.25]} width={3.80} height={.48} size={32} color="#C9DDEB" weight={500}/>
   <Housing size={[3.80,1.38,.10]} position={[0,-1.62,.24]} color="#081A2B" metalness={.12} roughness={.53} radius={.16} finish={{high:'#112C40',low:'#081726'}}/>
   <group position={[0,-1.62,.301]}><Rim width={3.73} height={1.31} z={0} corner={.14} color={signing?'#FFD28A':'#C7A878'} glow={signing} thickness={.009}/></group>
   <SurfaceText text="PRIVATE KEY" position={[0,-1.39,.32]} width={3.44} height={.39} size={30} align="center" color="#EAC88D" weight={800}/>
   <SurfaceText text="Protected inside chip" position={[0,-1.91,.32]} width={3.43} height={.33} size={23} align="center" color="#B5C8D7" weight={500}/>
  </>}
 </group>;
}
// Functional icons: geometry only, not imported artwork.
function StageGlyph({kind,color}:{kind:0|1|2;color:string}){
 const points:Point[]=kind===0?[[-.19,-.12,0],[-.13,.14,0],[.15,.14,0],[.15,-.15,0],[-.19,-.12,0]]:kind===1?[[0,.20,0],[.19,.12,0],[.17,-.08,0],[0,-.20,0],[-.17,-.08,0],[-.19,.12,0],[0,.20,0]]:[[-.19,0,0],[0,.19,0],[.19,0,0],[0,-.19,0],[-.19,0,0]];
 const route=useMemo(()=>roundedPath(points,.045),[kind]);
 return <><Rail path={route} color={color} radius={.019} power={1.6}/>
 {kind===0?<><Stroke a={[-.08,.04,.025]} b={[.07,.04,.025]} color={color}/><Stroke a={[-.08,-.05,.025]} b={[.035,-.05,.025]} color={color}/></>:kind===1?<><Stroke a={[-.08,.04,.025]} b={[.08,.04,.025]} color={color}/><Stroke a={[-.05,-.045,.025]} b={[.05,-.045,.025]} color={color}/></>:<mesh><sphereGeometry args={[.054,12,10]}/><meshBasicMaterial color={new Color(color).multiplyScalar(1.8)} toneMapped={false}/></mesh>}
 </>;
}
export function SpatialGlassContainerV1({position,width,height=3.10,title,detail,status,tone,accent,kind}:{position:Point;width:number;height?:number;title:string;detail:string;status:string;tone:Tone;accent:string;kind:0|1|2}){
 const color=tone==='active'?accent:tones[tone],active=tone!=='quiet';
 return <group position={position}>
  <Housing size={[width,height,.26]} position={[0,0,-.015]} color="#537EA5" metalness={.62} roughness={.24} radius={.32} finish={{high:"#6899C1",low:"#263D65",sheen:.22}}/>
  <Housing size={[width-.075,height-.075,.13]} position={[0,0,.13]} color="#0D263B" metalness={.27} roughness={.28} radius={.28} finish={PANEL} emissive="#102943" level={.08}/>
  <Rim width={width-.06} height={height-.06} z={.22} corner={.28} color={active?color:'#4E829C'} glow={active} thickness={.012}/>
  <group position={[-width/2+.39,height/2-.47,.29]}><StageGlyph kind={kind} color={color}/></group>
  <SurfaceText text={title} position={[.24,height/2-.47,.27]} width={width-.93} height={.48} size={31} color="#F5FCFF" weight={720}/>
  <mesh position={[-width/2+.24,.40,.25]}><sphereGeometry args={[.045,16,12]}/><meshBasicMaterial color={color} toneMapped={false}/></mesh>
  <SurfaceText text={status} position={[.09,.40,.26]} width={width-.51} height={.34} size={23} color={color} weight={720}/>
  <Stroke a={[-width/2+.19,.02,.25]} b={[width/2-.19,.02,.25]} color="#31556F" width={.008}/>
  <Housing size={[width-.48,.84,.075]} position={[0,-.82,.22]} color="#153654" metalness={.19} roughness={.31} radius={.13} finish={{high:"#3B6085",low:"#152C4B",sheen:.20}}/>
  <group position={[0,-.82,.266]}><Rim width={width-.51} height={.81} z={0} color="#466A80" corner={.10} thickness={.007}/></group>
  <SurfaceText text={detail} position={[0,-.82,.28]} width={width-.67} height={.43} size={26} align="center" color="#C7D9E7" weight={500}/>
  {kind===2&&tone==='success'&&<group position={[width/2-.42,.40,.3]}><Stroke a={[-.12,0,0]} b={[-.04,-.09,0]} color={color}/><Stroke a={[-.04,-.09,0]} b={[.14,.11,0]} color={color}/></group>}
  {kind===2&&tone==='failure'&&<group position={[width/2-.42,.40,.3]}><Stroke a={[-.1,-.1,0]} b={[.1,.1,0]} color={color}/><Stroke a={[-.1,.1,0]} b={[.1,-.1,0]} color={color}/></group>}
 </group>;
}
export function NeonDataPacketV4({position,color,size=.062}:{position:Vector3;color:string;size?:number}){
 return <group position={position}>
  <mesh rotation={[.35,.35,.15]}><boxGeometry args={[size*2.15,size*2.15,size*2.15]}/><meshBasicMaterial color={hdr(color,3.8)} toneMapped={false}/></mesh>
  <mesh rotation={[.35,.35,.15]}><boxGeometry args={[size*2.65,size*2.65,size*2.65]}/><meshBasicMaterial color="#D9F8FF" transparent opacity={.65} wireframe depthWrite={false} toneMapped={false}/></mesh>
 </group>;
}
export function NeonDataConnectorV4({points,color,active,progress,style='packets',completed=false,arrow=false}:{points:Point[];color:string;active:boolean;progress:number;style?:'packets'|'pulse';completed?:boolean;arrow?:boolean}){
 const key=points.flat().join(','),path=useMemo(()=>roundedPath(points,.20),[key]);
 const t=clamp(progress),lit=active||completed;
 const tip=path.getPointAt(.95),dir=path.getTangentAt(.95),normal=new Vector3(-dir.y,dir.x,0);
 const left=tip.clone().addScaledVector(dir,-.11).addScaledVector(normal,.075),right=tip.clone().addScaledVector(dir,-.11).addScaledVector(normal,-.075);
 const point=(v:Vector3):Point=>[v.x,v.y,v.z];
 return <><Rail path={path} color={color} radius={lit?.022:.012} opacity={lit?1:.45} power={lit?2.8:.7}/>
  {active&&(style==='packets'?[0,.16,.32]:[0]).map(offset=>t>=offset&&<NeonDataPacketV4 key={offset} position={path.getPointAt(clamp(t-offset))} color={color} size={offset===0?.066:.044}/>)}
  {arrow&&lit&&<><Stroke a={point(left)} b={point(tip)} color={color} width={.013}/><Stroke a={point(right)} b={point(tip)} color={color} width={.013}/></>}
  {[points[0],points[points.length-1]].map((p,i)=><mesh key={i} position={p}><sphereGeometry args={[lit?.047:.033,12,8]}/><meshBasicMaterial color={color} transparent opacity={lit?1:.55} toneMapped={false}/></mesh>)}
 </>;
}
