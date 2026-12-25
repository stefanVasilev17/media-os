import React,{useEffect,useMemo} from 'react';
import {CanvasTexture,SRGBColorSpace,Color,Vector2,Vector3,CurvePath,LineCurve3,QuadraticBezierCurve3,TubeGeometry,Shape,ExtrudeGeometry} from 'three';
export type Point=[number,number,number];
export type Tone='quiet'|'active'|'success'|'failure'|'waiting';
const tones={quiet:'#7A9AAF',active:'#76CBDD',success:'#72D6B2',failure:'#E58B9B',waiting:'#D8BA83'};
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
// Soft neon: cap linear channel peaks, retain hue, no abrupt gain discontinuity.
const hdr=(hex:string,power:number)=>{const c=new Color(hex);const peak=Math.max(c.r,c.g,c.b,.001);return c.multiplyScalar(Math.min(Math.max(0,power),2.15/peak));};
export const PREMIUM_ARCHITECTURE_ASSETS_V5=Object.freeze({
 card:'PremiumPaymentCardV5',panel:'SpatialGlassContainerV2',connector:'SoftNeonConnectorV1',packet:'SoftNeonPacketV1'
});
export const CARD_SIZE_V5:[number,number]=[4.68,5.64];
// Analytic local-space shading on real extruded geometry. No imported artwork.
type SurfaceFinish={high:string;low:string;sheen?:number};
const NAVY:SurfaceFinish={high:'#344D66',low:'#101C2F',sheen:.26};
const PANEL:SurfaceFinish={high:'#304357',low:'#142031',sheen:.19};
const GOLD:SurfaceFinish={high:'#EBD4A1',low:'#9C7C4B',sheen:.25};
function Housing({size,position,color,metalness=.2,roughness=.45,radius=.18,emissive,level=0,finish}:{size:Point;position:Point;color:string;metalness?:number;roughness?:number;radius?:number;emissive?:string;level?:number;finish?:SurfaceFinish}){
 const [w,h,d]=size;
 const g=useMemo(()=>{
  const bevel=Math.min(.065,d*.24),a=w/2-bevel,b=h/2-bevel,r=Math.min(radius,a*.8,b*.8);
  const shape=new Shape();shape.moveTo(-a+r,-b);shape.lineTo(a-r,-b);shape.quadraticCurveTo(a,-b,a,-b+r);shape.lineTo(a,b-r);shape.quadraticCurveTo(a,b,a-r,b);shape.lineTo(-a+r,b);shape.quadraticCurveTo(-a,b,-a,b-r);shape.lineTo(-a,-b+r);shape.quadraticCurveTo(-a,-b,-a+r,-b);shape.closePath();
  const depth=d-2*bevel,geometry=new ExtrudeGeometry(shape,{depth,bevelEnabled:true,bevelSegments:5,bevelSize:bevel,bevelThickness:bevel,steps:1,curveSegments:24});
  geometry.translate(0,0,-depth/2);return geometry;
 },[w,h,d,radius]);
 useEffect(()=>()=>g.dispose(),[g]);
 return <mesh geometry={g} position={position}><meshPhysicalMaterial color={color} metalness={metalness} roughness={roughness} clearcoat={.54} clearcoatRoughness={.30} emissive={emissive??'#000000'} emissiveIntensity={level}
 customProgramCacheKey={()=>finish?'mediaos-v182-analytic-finish-v1':'mediaos-v182-solid'}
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
    float tone=smoothstep(0.0,1.0,clamp(diagonal*0.74+broad*atSheen+lower,0.0,1.0));
    // Sub-LSB deterministic dither mitigates quantization without visible grain.
    float dither=fract(52.9829189*fract(dot(gl_FragCoord.xy,vec2(.06711056,.00583715))))-.5;
    diffuseColor.rgb=max(vec3(0.0),mix(atLow,atHigh,tone)+vec3(dither*.00032));
  `).replace('#include <emissivemap_fragment>',`#include <emissivemap_fragment>
    float fresnel=pow(1.0-clamp(abs(normal.z),0.0,1.0),2.6);
    totalEmissiveRadiance+=atHigh*fresnel*0.16;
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
 return <Rail path={path} color={color} radius={thickness} power={glow?1.16:.76}/>;
}
// Only text is rasterized procedurally onto a native plane. No imported artwork,
// SVG, external texture, or pre-rendered card/panel image is used.
function SurfaceText({text,position,width,height,color='#F5FCFF',weight=700,align='left',size=36,italic=false}:{text:string;position:Point;width:number;height:number;color?:string;weight?:number;align?:'left'|'center';size?:number;italic?:boolean}){
 const texture=useMemo(()=>{
  const canvas=document.createElement('canvas');canvas.width=1024;canvas.height=Math.max(64,Math.ceil(1024*height/width));
  const ctx=canvas.getContext('2d');if(!ctx)throw Error('PREMIUM_TEXT_CANVAS');
  let px=size*canvas.width/(width*100);
  ctx.font=(italic?'italic ':'')+weight+' '+px+'px "Manrope Variable", Arial, sans-serif';
  const measured=ctx.measureText(text).width;if(measured>canvas.width-16){px*= (canvas.width-16)/measured;ctx.font=(italic?'italic ':'')+weight+' '+px+'px "Manrope Variable", Arial, sans-serif';}
  ctx.textAlign=align;ctx.textBaseline='middle';ctx.fillStyle=color;
  ctx.fillText(text,align==='center'?canvas.width/2:8,canvas.height/2);
  const t=new CanvasTexture(canvas);t.colorSpace=SRGBColorSpace;t.needsUpdate=true;return t;
 },[text,width,height,color,weight,align,size,italic]);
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
// Illustrative payment card. VISA is a local typographic label, not imported brand art.
export function PremiumPaymentCardV5({position=[0,0,0],scale=1,signing=false,frame=0,compact=false}:{position?:Point;scale?:number;signing?:boolean;frame?:number;compact?:boolean}){
 const [w,h]=CARD_SIZE_V5;const pulse=signing?.06+.07*Math.sin(frame*.10)**2:0;
 return <group position={position} scale={scale}>
  <Housing size={[w,h,.28]} position={[0,0,-.055]} color="#536A7F" metalness={.60} roughness={.30} radius={.39} finish={{high:'#7C91A4',low:'#28384A',sheen:.19}}/>
  <Housing size={[w-.085,h-.085,.18]} position={[0,0,.105]} color="#182A3A" metalness={.43} roughness={.35} radius={.35} finish={{high:'#405466',low:'#152333',sheen:.15}}/>
  <Housing size={[w-.19,h-.19,.075]} position={[0,0,.205]} color="#19293D" metalness={.20} roughness={.40} radius={.31} finish={NAVY} emissive="#17283D" level={.04}/>
  <Rim width={w-.12} height={h-.12} z={.201} corner={.35} color="#758A9B" thickness={.008}/>
  <Rim width={w-.22} height={h-.22} z={.247} corner={.31} color="#43596D" thickness={.005}/>
  <group position={[-1.27,1.00,.265]}>
   <Housing size={[1.33,1.04,.07]} position={[0,0,0]} color="#7C633D" metalness={.48} roughness={.39} radius={.18}/>
   <Housing size={[1.25,.96,.04]} position={[0,0,.048]} color="#AA8C57" metalness={.40} roughness={.34} radius={.14} finish={{high:'#D8BA83',low:'#6A5337',sheen:.15}}/>
   {[-1,1].flatMap(side=>[-.30,0,.30].map(y=><Housing key={side+":"+y} size={[.36,.274,.035]} position={[side*.402,y,.081]} color="#D9B979" radius={.045} metalness={.42} roughness={.32} finish={GOLD} emissive="#A5834E" level={pulse}/>))}
   <Housing size={[.40,.866,.036]} position={[0,0,.081]} color="#D9B979" radius={.075} metalness={.42} roughness={.32} finish={GOLD} emissive="#A5834E" level={pulse}/>
   <Rim width={1.23} height={.94} z={.075} corner={.14} color="#D4B77F" thickness={.006}/>
  </group>
  {[.16,.29,.42].map(radius=><Arc key={radius} radius={radius} position={[1.16,1.03,.275]} color="#C0D4DF"/>)}
  {!compact&&<>
   <SurfaceText text="SECURE PAYMENT" position={[0,2.18,.27]} width={3.86} height={.44} size={29} color="#E3E9F0" weight={720}/>
   <SurfaceText text="CHIP AUTHENTICATION" position={[0,1.79,.27]} width={3.86} height={.25} size={18} color="#AAB9C7" weight={600}/>
   <SurfaceText text="• • • •   4 8 2 1" position={[0,-.04,.27]} width={3.80} height={.46} size={32} color="#D0DBE6" weight={500}/>
   <Housing size={[3.82,1.25,.09]} position={[0,-1.37,.255]} color="#40505D" metalness={.37} roughness={.40} radius={.17} finish={{high:'#52606A',low:'#27333D'}}/>
   <Housing size={[3.70,1.13,.05]} position={[0,-1.37,.313]} color="#101B29" metalness={.12} roughness={.47} radius={.14} finish={{high:'#263545',low:'#111A27',sheen:.10}}/>
   <group position={[0,-1.37,.344]}><Rim width={3.68} height={1.11} z={0} corner={.13} color={signing?'#D8BA83':'#8F8065'} thickness={.007}/></group>
   <SurfaceText text="PRIVATE KEY" position={[0,-1.18,.353]} width={3.40} height={.36} size={29} align="center" color="#DBC18E" weight={800}/>
   <SurfaceText text="Protected inside chip" position={[0,-1.60,.353]} width={3.40} height={.30} size={22} align="center" color="#B5C4D0" weight={500}/>
   <SurfaceText text="VISA" position={[1.31,-2.34,.27]} width={1.22} height={.47} size={43} align="center" color="#EDF2F7" weight={800} italic/>
  </>}
 </group>;
}
// Functional icons: geometry only, not imported artwork.
function StageGlyph({kind,color}:{kind:0|1|2;color:string}){
 const points:Point[]=kind===0?[[-.19,-.12,0],[-.13,.14,0],[.15,.14,0],[.15,-.15,0],[-.19,-.12,0]]:kind===1?[[0,.20,0],[.19,.12,0],[.17,-.08,0],[0,-.20,0],[-.17,-.08,0],[-.19,.12,0],[0,.20,0]]:[[-.19,0,0],[0,.19,0],[.19,0,0],[0,-.19,0],[-.19,0,0]];
 const route=useMemo(()=>roundedPath(points,.045),[kind]);
 return <><Rail path={route} color={color} radius={.019} power={1.08}/>
 {kind===0?<><Stroke a={[-.08,.04,.025]} b={[.07,.04,.025]} color={color}/><Stroke a={[-.08,-.05,.025]} b={[.035,-.05,.025]} color={color}/></>:kind===1?<><Stroke a={[-.08,.04,.025]} b={[.08,.04,.025]} color={color}/><Stroke a={[-.05,-.045,.025]} b={[.05,-.045,.025]} color={color}/></>:<mesh><sphereGeometry args={[.054,12,10]}/><meshBasicMaterial color={hdr(color,1.12)} toneMapped={false}/></mesh>}
 </>;
}
export function SpatialGlassContainerV2({position,width,height=3.10,title,detail,status,tone,accent,kind}:{position:Point;width:number;height?:number;title:string;detail:string;status:string;tone:Tone;accent:string;kind:0|1|2}){
 const color=tone==='active'?accent:tones[tone],active=tone!=='quiet';
 return <group position={position}>
  {/* Four actual nested extrusions: satin outer shell, dark reveal, polished
      inset shoulder and optical face. Distinct geometry, not painted stripes. */}
  <Housing size={[width,height,.28]} position={[0,0,-.035]} color="#566A7C" metalness={.56} roughness={.32} radius={.34} finish={{high:"#71869A",low:"#304151",sheen:.17}}/>
  <Housing size={[width-.095,height-.095,.16]} position={[0,0,.12]} color="#162332" metalness={.28} roughness={.43} radius={.30}/>
  <Housing size={[width-.18,height-.18,.095]} position={[0,0,.205]} color="#354C60" metalness={.38} roughness={.33} radius={.27} finish={{high:"#52677A",low:"#243546",sheen:.15}}/>
  <Housing size={[width-.245,height-.245,.06]} position={[0,0,.265]} color="#1B2B3C" metalness={.16} roughness={.43} radius={.24} finish={PANEL} emissive="#142332" level={.035}/>
  <Rim width={width-.09} height={height-.09} z={.208} corner={.30} color="#687D8F" thickness={.007}/>
  <Rim width={width-.25} height={height-.25} z={.300} corner={.24} color={active?color:'#42586C'} thickness={.006}/>
  <group position={[-width/2+.39,height/2-.47,.33]}><StageGlyph kind={kind} color={color}/></group>
  <SurfaceText text={title} position={[.24,height/2-.47,.33]} width={width-.93} height={.48} size={31} color="#F5FCFF" weight={720}/>
  <mesh position={[-width/2+.24,.40,.323]}><sphereGeometry args={[.045,16,12]}/><meshBasicMaterial color={color} toneMapped={false}/></mesh>
  <SurfaceText text={status} position={[.09,.40,.33]} width={width-.51} height={.34} size={23} color={color} weight={720}/>
  <Stroke a={[-width/2+.19,.02,.32]} b={[width/2-.19,.02,.32]} color="#415569" width={.006}/>
  <Housing size={[width-.52,.80,.065]} position={[0,-.78,.311]} color="#405568" metalness={.32} roughness={.41} radius={.14} finish={{high:"#465C70",low:"#273848"}}/>
  <Housing size={[width-.61,.71,.036]} position={[0,-.78,.357]} color="#162638" metalness={.13} roughness={.44} radius={.115} finish={{high:"#263C50",low:"#152536",sheen:.10}}/>
  <SurfaceText text={detail} position={[0,-.78,.382]} width={width-.77} height={.39} size={26} align="center" color="#D2DDE7" weight={500}/>
  {kind===2&&tone==='success'&&<group position={[width/2-.42,.40,.34]}><Stroke a={[-.12,0,0]} b={[-.04,-.09,0]} color={color}/><Stroke a={[-.04,-.09,0]} b={[.14,.11,0]} color={color}/></group>}
  {kind===2&&tone==='failure'&&<group position={[width/2-.42,.40,.34]}><Stroke a={[-.1,-.1,0]} b={[.1,.1,0]} color={color}/><Stroke a={[-.1,.1,0]} b={[.1,-.1,0]} color={color}/></group>}
 </group>;
}
export function SoftNeonPacketV1({position,color,size=.062}:{position:Vector3;color:string;size?:number}){
 return <group position={position}>
  <mesh rotation={[.35,.35,.15]}><boxGeometry args={[size*2.15,size*2.15,size*2.15]}/><meshBasicMaterial color={hdr(color,2.1)} toneMapped={false}/></mesh>
  <mesh rotation={[.35,.35,.15]}><boxGeometry args={[size*2.65,size*2.65,size*2.65]}/><meshBasicMaterial color="#D9F8FF" transparent opacity={.46} wireframe depthWrite={false} toneMapped={false}/></mesh>
 </group>;
}
export function SoftNeonConnectorV1({points,color,active,progress,style='packets',completed=false,arrow=false}:{points:Point[];color:string;active:boolean;progress:number;style?:'packets'|'pulse';completed?:boolean;arrow?:boolean}){
 const key=points.flat().join(','),path=useMemo(()=>roundedPath(points,.20),[key]);
 const t=clamp(progress),lit=active||completed;
 const tip=path.getPointAt(.95),dir=path.getTangentAt(.95),normal=new Vector3(-dir.y,dir.x,0);
 const left=tip.clone().addScaledVector(dir,-.11).addScaledVector(normal,.075),right=tip.clone().addScaledVector(dir,-.11).addScaledVector(normal,-.075);
 const point=(v:Vector3):Point=>[v.x,v.y,v.z];
 return <><Rail path={path} color={color} radius={lit?.020:.011} opacity={lit?1:.58} power={lit?1.82:.72}/>
  {active&&(style==='packets'?[0,.16,.32]:[0]).map(offset=>t>=offset&&<SoftNeonPacketV1 key={offset} position={path.getPointAt(clamp(t-offset))} color={color} size={offset===0?.066:.044}/>)}
  {arrow&&lit&&<><Stroke a={point(left)} b={point(tip)} color={color} width={.013}/><Stroke a={point(right)} b={point(tip)} color={color} width={.013}/></>}
  {[points[0],points[points.length-1]].map((p,i)=><mesh key={i} position={p}><sphereGeometry args={[lit?.047:.033,12,8]}/><meshBasicMaterial color={color} transparent opacity={lit?1:.55} toneMapped={false}/></mesh>)}
 </>;
}
