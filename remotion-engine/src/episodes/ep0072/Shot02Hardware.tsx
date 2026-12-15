import React,{Suspense,useMemo,useLayoutEffect} from 'react';
import {ThreeCanvas} from '@remotion/three';
import {useThree} from '@react-three/fiber';
import {ExtrudeGeometry,Shape,OrthographicCamera,Vector3,Matrix4,Euler,Quaternion,Vector2,CubicBezierCurve3,CatmullRomCurve3,CanvasTexture,SRGBColorSpace,Texture} from 'three';
import {physicalLayout,v6Traffic,v6TrafficSegments,v6NearField,v7Diagram,V7_RSA_X,V7_REQUEST,V7_RESPONSE,V7_RACK_POINTS,V7_RACK_ROUTE,V7_TERMINAL_PORTS,v7PacketState,ease,type V4Vec,type V4Pose,type premiumMotion} from './premiumMotion';

// Episode-local adaptation of EP005 PremiumConsole MachinedHousing and camera rig.
// Cross-episode imports are forbidden by the existing factory validator.
const GRAPHITE='#354450',BEVEL='#667683',DARK='#101c27',CYAN='#81D6E8',GREEN='#85D4A7',WHITE='#E4EBF2',AMBER='#F28C38',CORAL='#F3A09A';

type Layout=ReturnType<typeof physicalLayout>;
type CameraSpec=Layout['camera'];

function roundedGeometry(w:number,h:number,d:number,r:number){
 const s=new Shape(),x=-w/2,y=-h/2;
 s.moveTo(x+r,y);s.lineTo(x+w-r,y);s.quadraticCurveTo(x+w,y,x+w,y+r);s.lineTo(x+w,y+h-r);s.quadraticCurveTo(x+w,y+h,x+w-r,y+h);s.lineTo(x+r,y+h);s.quadraticCurveTo(x,y+h,x,y+h-r);s.lineTo(x,y+r);s.quadraticCurveTo(x,y,x+r,y);
 const g=new ExtrudeGeometry(s,{depth:d,bevelEnabled:true,bevelSegments:2,steps:1,bevelSize:Math.min(r*.45,.055),bevelThickness:Math.min(d*.16,.045),curveSegments:6});
 g.translate(0,0,-d/2);return g;
}
type MaterialProps={color?:string;alpha:number;metalness?:number;roughness?:number;lit?:boolean};
function Surface({color=GRAPHITE,alpha,metalness=.67,roughness=.45,lit=false}:MaterialProps){
 // Structural geometry stays opaque during spatial reveals: no per-part transparent sorting.
 return lit?<meshBasicMaterial color={color} transparent={alpha<.999} opacity={alpha} depthWrite={alpha>=.999} toneMapped={false}/>:<meshStandardMaterial color={color} metalness={metalness} roughness={roughness}/>;
}
function MachinedHousing({size,position,rotation=[0,0,0],...mat}:{size:V4Vec;position:V4Vec;rotation?:V4Vec}&MaterialProps){
 const [w,h,d]=size;
 const geometry=useMemo(()=>roundedGeometry(w,h,d,Math.min(w,h)*.07),[w,h,d]);
 return <mesh position={position} rotation={rotation} geometry={geometry}><Surface {...mat}/></mesh>;
}
function Solid({size,position,rotation=[0,0,0],...mat}:{size:V4Vec;position:V4Vec;rotation?:V4Vec}&MaterialProps){
 return <mesh position={position} rotation={rotation}><boxGeometry args={size}/><Surface {...mat}/></mesh>;
}
function Part({pose,children}:{pose:V4Pose;children:React.ReactNode}){
 if(pose.alpha<.003)return null;
 return <group position={pose.position} rotation={pose.rotation} scale={pose.scale}>{children}</group>;
}
function configureCamera(c:OrthographicCamera,s:CameraSpec){
 c.left=-960;c.right=960;c.top=540;c.bottom=-540;c.near=.1;c.far=100;
 c.position.set(s.x+4.9,s.y+3.45,22);c.zoom=s.zoom;
 c.lookAt(s.x,s.y,0);c.updateProjectionMatrix();c.updateMatrixWorld(true);
}
function ATCameraRigV4({spec}:{spec:CameraSpec}){
 const {camera}=useThree();
 useLayoutEffect(()=>{configureCamera(camera as OrthographicCamera,spec);},[camera,spec.x,spec.y,spec.zoom]);
 return null;
}
function poseMatrix(p:V4Pose){return new Matrix4().compose(new Vector3(...p.position),new Quaternion().setFromEuler(new Euler(...p.rotation)),new Vector3(p.scale,p.scale,p.scale));}
function Ground({pose,r=1.8,bottom=0}:{pose:V4Pose;r?:number;bottom?:number}){
 if(pose.alpha<.003)return null;
 return <mesh position={[pose.position[0],pose.position[1]+bottom*pose.scale-.035,pose.position[2]]} rotation={[-Math.PI/2,0,0]} scale={[r*pose.scale,r*.62*pose.scale,1]}><circleGeometry args={[1,64]}/><meshBasicMaterial color="#050b13" transparent opacity={.75*pose.alpha} depthWrite={false}/></mesh>;
}
function Cup({pose,frame}:{pose:V4Pose;frame:number}){
 const a=pose.alpha;
 const profile=useMemo(()=>[[0,.055],[.47,.055],[.64,.125],[.79,.29],[.87,1.24],[.84,1.31],[.76,1.31],[.73,1.21],[.67,.27],[.43,.18],[0,.18]].map(([x,y])=>new Vector2(x,y)),[]);
 return <Part pose={pose}>
  <mesh position={[0,-.009,0]}><cylinderGeometry args={[1.15,1.08,.09,64]}/><Surface color="#9fb4be" alpha={a} metalness={.05} roughness={.44}/></mesh>
  <mesh><latheGeometry args={[profile,64]}/><Surface color="#c3d2d7" alpha={a} metalness={.04} roughness={.45}/></mesh>
  <mesh position={[0,1.10,0]}><cylinderGeometry args={[.68,.68,.032,64]}/><Surface color="#503428" alpha={a} metalness={0} roughness={.52}/></mesh>
  <mesh position={[.92,.76,0]} scale={[.82,1,1]}><torusGeometry args={[.43,.115,16,48]}/><Surface color="#c3d2d7" alpha={a} metalness={.04} roughness={.45}/></mesh>
  {[0,1,2].map(i=>{const t=(frame*.008+i*.333333)%1;return <mesh key={i} position={[(i-1)*.25+.08*Math.sin(t*5+i),1.45+t*.86,.02+i*.085]} scale={[.045+t*.06,.19+t*.12,.045+t*.06]}><sphereGeometry args={[1,14,14]}/><meshBasicMaterial color="#c6dce2" transparent opacity={.075*Math.sin(Math.PI*t)**2*a} depthWrite={false}/></mesh>;})}
 </Part>;
}
// Self-contained UI artwork is a texture on the actual 3D display or card face, never an HTML overlay.
// No external requests, canvas globals, fonts or runtime side effects are introduced.
// Synchronous, local device-face artwork: the physical meshes never suspend on a texture request.
function faceTexture(w:number,h:number,draw:(ctx:CanvasRenderingContext2D)=>void){
 const canvas=document.createElement('canvas');canvas.width=w;canvas.height=h;
 const ctx=canvas.getContext('2d');if(!ctx)throw Error('SHOT02 device texture context unavailable');
 draw(ctx);const texture=new CanvasTexture(canvas);texture.colorSpace=SRGBColorSpace;texture.anisotropy=4;return texture;
}
function displayTexture(mode:'ready'|'processing'|'approved'){
 return faceTexture(640,920,ctx=>{
  const color=mode==='approved'?'#85D4A7':'#81D6E8';
  const bg=ctx.createLinearGradient(0,0,0,920);bg.addColorStop(0,'#142d3c');bg.addColorStop(1,'#07111b');ctx.fillStyle=bg;ctx.fillRect(0,0,640,920);
  ctx.strokeStyle='#68899c55';ctx.lineWidth=2;ctx.strokeRect(30,34,580,852);
  ctx.textAlign='center';ctx.fillStyle='#9eb8c9';ctx.font='32px Arial';ctx.fillText('COFFEE',320,111);
  ctx.fillStyle='#e4ebf2';ctx.font='bold 116px Arial';ctx.fillText('$4.50',320,250);
  ctx.strokeStyle='#355367';ctx.beginPath();ctx.moveTo(70,310);ctx.lineTo(570,310);ctx.stroke();
  const halo=ctx.createRadialGradient(320,543,0,320,543,205);halo.addColorStop(0,color+'22');halo.addColorStop(1,color+'00');ctx.fillStyle=halo;ctx.fillRect(115,338,410,410);
  ctx.beginPath();ctx.arc(320,543,115,0,Math.PI*2);ctx.fillStyle='#0c1a26';ctx.fill();ctx.strokeStyle=color;ctx.lineWidth=4;ctx.stroke();
  ctx.beginPath();ctx.arc(320,543,132,0,Math.PI*2);ctx.strokeStyle=color+'44';ctx.lineWidth=3;ctx.stroke();
  ctx.beginPath();ctx.strokeStyle=color;ctx.lineWidth=24;ctx.lineCap='round';ctx.lineJoin='round';
  if(mode==='approved'){ctx.moveTo(253,529);ctx.lineTo(303,579);ctx.lineTo(402,467);}
  else if(mode==='processing'){ctx.lineWidth=12;ctx.moveTo(248,543);ctx.lineTo(393,543);ctx.moveTo(320,470);ctx.lineTo(320,615);}
  else{ctx.lineWidth=13;for(let i=0;i<3;i++){ctx.moveTo(276+i*36,483-i*25);ctx.quadraticCurveTo(327+i*65,543,276+i*36,603+i*25);}}ctx.stroke();
  ctx.fillStyle=color;ctx.font='bold 53px Arial';ctx.fillText(mode==='approved'?'Approved':mode==='processing'?'Processing':'Ready to tap',320,758);
  ctx.fillStyle='#adc4d2';ctx.font='29px Arial';ctx.fillText(mode==='approved'?'Payment confirmed':mode==='processing'?'Authorizing payment':'Hold card near reader',320,814);
 });
}
function cardTexture(){
 return faceTexture(1000,622,ctx=>{
  const bg=ctx.createLinearGradient(0,0,1000,622);bg.addColorStop(0,'#3c596c');bg.addColorStop(.37,'#203644');bg.addColorStop(1,'#0e1e2b');ctx.fillStyle=bg;ctx.fillRect(0,0,1000,622);
  ctx.strokeStyle='#86b9cc29';ctx.lineWidth=2;for(let i=0;i<16;i++){ctx.beginPath();ctx.moveTo(390+i*27,0);ctx.quadraticCurveTo(600+i*19,265,800+i*15,622);ctx.stroke();}
  ctx.fillStyle='#dbe7f0';ctx.font='bold 28px Arial';ctx.fillText('VISA',58,84);ctx.font='36px Arial';ctx.fillText('•••• 8241',58,525);
  ctx.textAlign='right';ctx.font='italic bold 96px Arial';ctx.fillText('VISA',935,548);
  ctx.strokeStyle='#90b4c559';ctx.beginPath();ctx.moveTo(50,586);ctx.lineTo(950,586);ctx.stroke();
 });
}
function TexturedFace({size,position,map}:{size:[number,number];position:V4Vec;map:Texture}){
 return <mesh position={position}><planeGeometry args={size}/><meshBasicMaterial map={map} toneMapped={false}/></mesh>;
}
function Card({pose,reader}:{pose:V4Pose;reader:number}){
 const face=useMemo(cardTexture,[]),a=pose.alpha;
 useLayoutEffect(()=>()=>face.dispose(),[face]);
 return <Part pose={pose}>
  <MachinedHousing size={[3.50,2.18,.075]} position={[0,0,0]} color="#728a99" alpha={a} metalness={.76} roughness={.34}/>
  <MachinedHousing size={[3.40,2.08,.025]} position={[0,0,.057]} color="#233a4a" alpha={a} metalness={.45} roughness={.38}/>
  <TexturedFace size={[3.30,1.98]} position={[0,0,.081]} map={face}/>
  <MachinedHousing size={[.67,.54,.035]} position={[-1.02,.16,.126]} color="#b5a078" alpha={a} metalness={.82} roughness={.34}/>
  <MachinedHousing size={[.58,.46,.016]} position={[-1.02,.16,.151]} color="#d3bd90" alpha={a} metalness={.76} roughness={.43}/>
  {[-.12,.12].map(y=><Solid key={y} size={[.52,.012,.006]} position={[-1.02,.16+y,.164]} color="#675b43" alpha={a}/>)}
  <Solid size={[.014,.40,.006]} position={[-1.02,.16,.164]} color="#675b43" alpha={a}/>
  {[0,1,2].map(i=><mesh key={i} position={[-.42,.16,.11]} rotation={[0,0,-Math.PI/2]}><torusGeometry args={[.09+i*.07,.011,8,24,Math.PI*.82]}/><Surface color={CYAN} alpha={a*(.48+.52*reader)} lit/></mesh>)}
 </Part>;
}
function Terminal({pose,reader,tap,verdict,frame,handoff}:{pose:V4Pose;reader:number;tap:number;verdict:number;frame:number;handoff:number}){
 const a=pose.alpha,active=reader*(1-verdict),maps=useMemo(()=>[displayTexture('ready'),displayTexture('processing'),displayTexture('approved')],[]),mode=verdict>.5?2:tap>.40?1:0;
 useLayoutEffect(()=>()=>maps.forEach(m=>m.dispose()),[maps]);
 const link=Math.max(active,handoff*.75);
 return <Part pose={pose}>
  <MachinedHousing size={[2.75,1.62,.16]} position={[0,-2.39,-.24]} rotation={[-Math.PI/2,0,0]} color={BEVEL} alpha={a}/>
  <MachinedHousing size={[1.56,.55,.70]} position={[0,-2.10,-.44]} color={GRAPHITE} alpha={a}/>
  <MachinedHousing size={[2.73,4.14,.55]} position={[0,0,0]} color={GRAPHITE} alpha={a}/>
  <MachinedHousing size={[2.65,4.06,.14]} position={[0,0,.30]} color={BEVEL} alpha={a} roughness={.38}/>
  <MachinedHousing size={[2.54,3.94,.09]} position={[0,0,.40]} color="#0b141f" alpha={a} metalness={.25}/>
  <MachinedHousing size={[2.36,2.93,.035]} position={[0,.42,.49]} color="#162c3b" alpha={a} metalness={.12} roughness={.23}/>
  <TexturedFace size={[2.25,2.81]} position={[0,.42,.525]} map={maps[mode]}/>
  <Solid size={[1.58,.027,.02]} position={[0,1.975,.49]} color={verdict>.5?GREEN:CYAN} alpha={a*(.48+.52*Math.max(link,verdict))} lit/>
  <MachinedHousing size={[2.24,.75,.05]} position={[0,-1.49,.47]} color="#263b49" alpha={a} metalness={.55}/>
  <MachinedHousing size={[2.04,.57,.027]} position={[0,-1.49,.52]} color="#0b1c29" alpha={a} metalness={.15}/>
  {[0,1,2].map(i=><mesh key={i} position={[-.12,-1.49,.56]} rotation={[0,0,-Math.PI/2]}><torusGeometry args={[.10+i*.095,.014,8,24,Math.PI*.85]}/><Surface color={link>.01?CYAN:'#567483'} alpha={a*(.35+.65*link*Math.sin(frame*.10+i*.6)**2)} lit/></mesh>)}
  <Solid size={[1.58,.034,.018]} position={[0,-1.87,.55]} color={verdict>.5?GREEN:CYAN} alpha={a*(.28+.72*Math.max(link,verdict))} lit/>
  <Solid size={[.06,.63,.17]} position={[1.40,.75,0]} color="#8095a6" alpha={a}/>
  <Solid size={[.035,1.36,.06]} position={[1.405,-.35,.17]} color="#254759" alpha={a}/>
  {handoff>.003&&<><Port position={[1.43,.10,.25]} color={V7_REQUEST} active={handoff} rotation={[0,Math.PI/2,0]}/><Port position={[1.43,-.42,.25]} color={V7_RESPONSE} active={handoff} rotation={[0,Math.PI/2,0]}/></>}
 </Part>;
}
// Adapt EP004 colored packet head/halo and EP005 3D rail. No white core or tone mapping.
type Traffic=ReturnType<typeof v6Traffic>;

function Transport({from,to,progress,alpha,color=V7_REQUEST,bend=0,via=[]}:{from:V4Vec;to:V4Vec;progress:number;alpha:number;color?:string;bend?:number;via?:V4Vec[]}){
 const curve=useMemo(()=>{
  const a=new Vector3(...from),b=new Vector3(...to),d=b.clone().sub(a);
  return via.length?new CatmullRomCurve3([a,...via.map(p=>new Vector3(...p)),b],false,'centripetal'):new CubicBezierCurve3(a,a.clone().addScaledVector(d,.32).add(new Vector3(0,bend,0)),a.clone().addScaledVector(d,.68).add(new Vector3(0,bend,0)),b);
 },[...from,...to,bend,...via.flat()]);
 const p=v7PacketState(progress);
 if(alpha<.003||curve.getLength()<.001)return null;
 const head=curve.getPointAt(p.progress),length=curve.getLength();
 return <group>
  <mesh><tubeGeometry args={[curve,36,.064,8,false]}/><meshBasicMaterial color={color} toneMapped={false} transparent opacity={alpha*.13} depthWrite={false}/></mesh>
  <mesh><tubeGeometry args={[curve,36,.022,10,false]}/><meshBasicMaterial color={color} toneMapped={false} transparent opacity={alpha*p.rail} depthWrite={false}/></mesh>
  {p.active&&<group>
   {Array.from({length:16},(_,j)=>{
    const q=p.progress-j*.028/Math.max(.25,length);if(q<0)return null;
    const fade=(1-j/16)**1.5;
    return <mesh key={j} position={curve.getPointAt(q)}><sphereGeometry args={[.054*fade+.012,10,8]}/><meshBasicMaterial color={color} toneMapped={false} transparent opacity={alpha*p.head*fade*.90} depthWrite={false}/></mesh>;
   })}
   <mesh position={head}><sphereGeometry args={[.122,12,12]}/><meshBasicMaterial color={color} toneMapped={false} transparent opacity={alpha*p.head*.25} depthWrite={false}/></mesh>
   <mesh position={head}><sphereGeometry args={[.062,12,12]}/><meshBasicMaterial color={color} toneMapped={false} transparent opacity={alpha*p.head} depthWrite={false}/></mesh>
  </group>}
 </group>;
}
function Port({position,color=CYAN,active=0,rotation=[0,0,0]}:{position:V4Vec;color?:string;active?:number;rotation?:V4Vec}){
 return <group position={position} rotation={rotation}>
  <MachinedHousing size={[.27,.20,.10]} position={[0,0,0]} color="#0b1823" alpha={1}/>
  <MachinedHousing size={[.17,.105,.038]} position={[0,0,.065]} color="#345568" alpha={1}/>
  <Solid size={[.12,.035,.025]} position={[0,0,.095]} color={color} alpha={.25+.75*active} lit/>
 </group>;
}
function Infrastructure({pose,traffic}:{pose:V4Pose;traffic:Traffic}){
 const a=pose.alpha,{ingress,response}=traffic;
 const segments=v6TrafficSegments(traffic),stages=[segments[2],segments[4],segments[6]];
 return <Part pose={pose}>
  <MachinedHousing size={[5.88,1.94,.16]} position={[0,-1.86,-.18]} rotation={[-Math.PI/2,0,0]} color={BEVEL} alpha={a}/>
  {[-2.54,2.54].map(x=><MachinedHousing key={x} size={[.24,3.30,1.55]} position={[x,-.04,-.20]} color="#455b69" alpha={a}/>)}
  <MachinedHousing size={[5.52,.18,1.64]} position={[0,1.68,-.16]} color="#667683" alpha={a}/>
  {stages.map((progress,i)=>{
   const y=1.02-i*1.09,active=progress>0&&progress<1?1:progress===1?.65:.10;
   return <group key={i} position={[0,y,0]}>
    <MachinedHousing size={[4.77,.91,1.18]} position={[0,0,-.16]} color={GRAPHITE} alpha={a}/>
    <MachinedHousing size={[4.65,.78,.12]} position={[0,0,.47]} color={BEVEL} alpha={a}/>
    <MachinedHousing size={[4.49,.63,.06]} position={[0,0,.56]} color="#101c27" alpha={a} metalness={.25}/>
    {Array.from({length:7},(_,j)=><Solid key={j} size={[.075,.39,.044]} position={[-2.0+j*.14,0,.62]} color="#466172" alpha={a}/>)}
    {Array.from({length:3},(_,j)=><group key={j} position={[-.66+j*.62,0,.64]}>
     <MachinedHousing size={[.48,.39,.09]} position={[0,0,0]} color="#334b5e" alpha={a}/>
     <Solid size={[.28,.035,.025]} position={[0,-.12,.068]} color={i===2?GREEN:CYAN} alpha={a*(.15+.85*active*ease(progress*4-j*.8))} lit/>
    </group>)}
    <Port position={[1.97,0,.71]} active={active} color={i===2?GREEN:CYAN}/>
    
   </group>;
  })}
  <Port position={[-2.68,1.02,.76]} color={V7_REQUEST} active={ingress} rotation={[0,-Math.PI/2,0]}/>
  <Port position={[-2.68,-1.16,.76]} color={V7_RESPONSE} active={response} rotation={[0,-Math.PI/2,0]}/>
  <Transport from={V7_RACK_ROUTE[0]} to={V7_RACK_ROUTE[1]} progress={ingress} alpha={a*.86}/>
  <Transport from={V7_RACK_ROUTE[1]} to={V7_RACK_ROUTE[2]} progress={segments[2]} alpha={a*.88}/>
  <Transport from={V7_RACK_ROUTE[3]} to={V7_RACK_ROUTE[4]} progress={segments[4]} alpha={a*.88}/>
  <Transport from={V7_RACK_ROUTE[5]} to={V7_RACK_ROUTE[6]} progress={segments[6]} alpha={a*.88} color={V7_RESPONSE}/>
  <Transport from={V7_RACK_ROUTE[2]} to={V7_RACK_ROUTE[3]} via={[[2.27,.64,.90],[2.27,-.18,.90]]} progress={segments[3]} alpha={a*.80}/>
  <Transport from={V7_RACK_ROUTE[4]} to={V7_RACK_ROUTE[5]} via={[[-2.27,-.46,.90],[-2.27,-1.27,.90]]} progress={segments[5]} alpha={a*.80} color={V7_RESPONSE}/>
  <Transport from={V7_RACK_ROUTE[6]} to={V7_RACK_ROUTE[7]} via={[[2.24,-1.55,.91],[1.84,-1.66,.91],[-2.37,-1.66,.91]]} progress={segments[7]} alpha={a*.80} color={V7_RESPONSE}/>
 </Part>;
}

// Exact V10 geometry copied for SHOT02 only. Original SHOT01 source stays byte-identical.
export {MachinedHousing,Solid,Part,ATCameraRigV4,poseMatrix,Ground,Card,Terminal,Transport,Port,Infrastructure,configureCamera};
