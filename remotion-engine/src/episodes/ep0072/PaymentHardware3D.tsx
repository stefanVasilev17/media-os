import React,{useMemo,useLayoutEffect} from 'react';
import {ThreeCanvas} from '@remotion/three';
import {useThree} from '@react-three/fiber';
import {ExtrudeGeometry,Shape,OrthographicCamera,Vector3,Matrix4,Euler,Quaternion,Vector2} from 'three';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {physicalLayout,recoveryStages,TOY_RSA,ease,type V4Vec,type V4Pose,type premiumMotion} from './premiumMotion';

// Episode-local adaptation of EP005 PremiumConsole MachinedHousing and camera rig.
// Cross-episode imports are forbidden by the existing factory validator.
const GRAPHITE='#354450',BEVEL='#667683',DARK='#101c27',CYAN='#81D6E8',GREEN='#85D4A7',WHITE='#E4EBF2',AMBER='#F28C38',CORAL='#F3A09A';
const MUTED='#a8bdcd';
type Layout=ReturnType<typeof physicalLayout>;
type CameraSpec=Layout['camera'];
type Motion=ReturnType<typeof premiumMotion>;
function roundedGeometry(w:number,h:number,d:number,r:number){
 const s=new Shape(),x=-w/2,y=-h/2;
 s.moveTo(x+r,y);s.lineTo(x+w-r,y);s.quadraticCurveTo(x+w,y,x+w,y+r);s.lineTo(x+w,y+h-r);s.quadraticCurveTo(x+w,y+h,x+w-r,y+h);s.lineTo(x+r,y+h);s.quadraticCurveTo(x,y+h,x,y+h-r);s.lineTo(x,y+r);s.quadraticCurveTo(x,y,x+r,y);
 const g=new ExtrudeGeometry(s,{depth:d,bevelEnabled:true,bevelSegments:2,steps:1,bevelSize:Math.min(r*.45,.055),bevelThickness:Math.min(d*.16,.045),curveSegments:6});
 g.translate(0,0,-d/2);return g;
}
type MaterialProps={color?:string;alpha:number;metalness?:number;roughness?:number;lit?:boolean};
function Surface({color=GRAPHITE,alpha,metalness=.67,roughness=.45,lit=false}:MaterialProps){
 return lit?<meshBasicMaterial color={color} transparent={alpha<.999} opacity={alpha} depthWrite={alpha>=.999} toneMapped={false}/>:<meshStandardMaterial color={color} metalness={metalness} roughness={roughness} transparent={alpha<.999} opacity={alpha} depthWrite={alpha>=.999}/>;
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
function cameraFor(spec:CameraSpec){const c=new OrthographicCamera();configureCamera(c,spec);return c;}
function poseMatrix(p:V4Pose){return new Matrix4().compose(new Vector3(...p.position),new Quaternion().setFromEuler(new Euler(...p.rotation)),new Vector3(p.scale,p.scale,p.scale));}
function project(c:OrthographicCamera,m:Matrix4,point:V4Vec){const v=new Vector3(...point).applyMatrix4(m).project(c);return [(v.x+1)*960,(1-v.y)*540] as const;}
// Project text from the same local face and camera as its physical geometry, not an approximate screen position.
function Face({camera,pose,z,children}:{camera:OrthographicCamera;pose:V4Pose;z:number;children:React.ReactNode}){
 if(pose.alpha<.003)return null;
 const m=poseMatrix(pose),o=project(camera,m,[0,0,z]),x=project(camera,m,[1,0,z]),y=project(camera,m,[0,-1,z]);
 return <g opacity={pose.alpha} transform={'matrix('+[x[0]-o[0],x[1]-o[1],y[0]-o[0],y[1]-o[1],o[0],o[1]].join(' ')+')'}>{children}</g>;
}
function Txt({x=0,y,size=.29,color=WHITE,children,weight=650,anchor='middle',opacity=1}:{x?:number;y:number;size?:number;color?:string;children:React.ReactNode;weight?:number;anchor?:'middle'|'start'|'end';opacity?:number}){
 return <text x={x} y={y} fontSize={size} fontWeight={weight} textAnchor={anchor} fill={color} opacity={opacity}>{children}</text>;
}
function Ground({pose,r=1.8,bottom=0}:{pose:V4Pose;r?:number;bottom?:number}){
 if(pose.alpha<.003)return null;
 return <mesh position={[pose.position[0],pose.position[1]+bottom*pose.scale-.035,pose.position[2]]} rotation={[-Math.PI/2,0,0]} scale={[r*pose.scale,r*.62*pose.scale,1]}><circleGeometry args={[1,64]}/><meshBasicMaterial color="#050b13" transparent opacity={.75*pose.alpha} depthWrite={false}/></mesh>;
}
function Cup({pose,frame}:{pose:V4Pose;frame:number}){
 const a=pose.alpha;
 const profile=useMemo(()=>[[0,0],[.47,0],[.64,.08],[.79,.25],[.87,1.22],[.84,1.29],[.76,1.29],[.73,1.19],[.67,.24],[.43,.13],[0,.13]].map(([x,y])=>new Vector2(x,y)),[]);
 return <Part pose={pose}>
  <mesh position={[0,-.045,0]}><cylinderGeometry args={[1.15,1.08,.09,64]}/><Surface color="#b4c5cc" alpha={a} metalness={.05} roughness={.36}/></mesh>
  <mesh><latheGeometry args={[profile,64]}/><Surface color="#c3d2d7" alpha={a} metalness={.05} roughness={.28}/></mesh>
  <mesh position={[0,1.17,0]}><cylinderGeometry args={[.72,.72,.025,64]}/><Surface color="#523427" alpha={a} metalness={0} roughness={.28}/></mesh>
  <mesh position={[0,1.19,0]} rotation={[-Math.PI/2,0,0]}><torusGeometry args={[.66,.018,8,64]}/><Surface color="#bc9571" alpha={a*.7} metalness={0} roughness={.6}/></mesh>
  <mesh position={[.91,.73,0]} scale={[.82,1,1]}><torusGeometry args={[.43,.115,16,48]}/><Surface color="#c3d2d7" alpha={a} metalness={.04} roughness={.28}/></mesh>
  {[0,1,2].map(i=>{const t=(frame*.012+i*.33)%1;return <mesh key={i} position={[(i-1)*.26+.1*Math.sin(t*5+i),1.3+t*.9,.02]} scale={[.052+t*.05,.25,.052]}><sphereGeometry args={[1,10,10]}/><meshBasicMaterial color="#c6dce2" transparent opacity={.12*Math.sin(Math.PI*t)*a} depthWrite={false}/></mesh>;})}
 </Part>;
}
function Card({pose,reader}:{pose:V4Pose;reader:number}){
 const a=pose.alpha;
 return <Part pose={pose}>
  <MachinedHousing size={[3.50,2.18,.075]} position={[0,0,0]} color="#405a76" alpha={a} metalness={.58} roughness={.35}/>
  <MachinedHousing size={[3.40,2.08,.025]} position={[0,0,.052]} color="#203953" alpha={a} metalness={.35} roughness={.42}/>
  <MachinedHousing size={[.55,.46,.035]} position={[-1.03,.12,.105]} color="#bda37b" alpha={a} metalness={.74} roughness={.35}/>
  {[0,1,2].map(i=><Solid key={i} size={[.43,.013,.008]} position={[-1.03,.02+i*.105,.132]} color="#6e604a" alpha={a}/>)}
  <Solid size={[.015,.40,.008]} position={[-1.03,.12,.132]} color="#6e604a" alpha={a}/>
  {[0,1,2].map(i=><mesh key={i} position={[-.48,.13,.09]} rotation={[0,0,-Math.PI/2]}><torusGeometry args={[.09+i*.07,.012,8,24,Math.PI*.82]}/><Surface color={CYAN} alpha={a*(.48+.52*reader)} lit/></mesh>)}
  <Solid size={[2.8,.025,.012]} position={[0,-.92,.082]} color="#5f829e" alpha={a*.6} lit/>
 </Part>;
}
function Terminal({pose,reader,tap,verdict,frame}:{pose:V4Pose;reader:number;tap:number;verdict:number;frame:number}){
 const a=pose.alpha,active=reader*(1-verdict);
 return <Part pose={pose}>
  <MachinedHousing size={[2.44,.24,1.33]} position={[0,-2.16,-.28]} color={BEVEL} alpha={a}/>
  <MachinedHousing size={[1.45,.42,.76]} position={[0,-1.98,-.31]} color={GRAPHITE} alpha={a}/>
  <MachinedHousing size={[2.73,4.23,.54]} position={[0,0,0]} color={GRAPHITE} alpha={a}/>
  <MachinedHousing size={[2.66,4.15,.18]} position={[0,0,.27]} color={BEVEL} alpha={a} roughness={.38}/>
  <MachinedHousing size={[2.55,4.04,.10]} position={[0,0,.38]} color="#0b141f" alpha={a} metalness={.25}/>
  <MachinedHousing size={[2.33,2.86,.035]} position={[0,.42,.455]} color={verdict>.5?'#102b28':'#111c30'} alpha={a} metalness={.08} roughness={.26}/>
  <Solid size={[2.12,.025,.015]} position={[0,-.98,.49]} color="#345469" alpha={a} lit/>
  <MachinedHousing size={[2.12,.76,.055]} position={[0,-1.52,.47]} color="#203645" alpha={a} metalness={.45}/>
  <MachinedHousing size={[1.94,.60,.028]} position={[0,-1.52,.52]} color="#122335" alpha={a} metalness={.16}/>
  {[0,1,2].map(i=><mesh key={i} position={[-.12,-1.52,.555]} rotation={[0,0,-Math.PI/2]}><torusGeometry args={[.10+i*.095,.018,8,24,Math.PI*.85]}/><Surface color={active>.02?CYAN:'#567483'} alpha={a*(.4+.6*active*Math.sin(frame*.10+i*.6)**2)} lit/></mesh>)}
  <Solid size={[1.48,.037,.018]} position={[0,-1.87,.55]} color={verdict>.5?GREEN:CYAN} alpha={a*(.24+.76*Math.max(active,verdict))} lit/>
  {[0,1,2].map(i=><Solid key={i} size={[.10,.044,.038]} position={[-.21+i*.21,1.91,.45]} color={active>.02?CYAN:'#486779'} alpha={a*(.6+.4*Math.sin(frame*.1+i)**2)} lit/>)}
  <Solid size={[.048,.62,.18]} position={[1.39,.8,0]} color="#8095a6" alpha={a}/>
 </Part>;
}
function TerminalDisplay({pose,camera,tap,verdict,frame}:{pose:V4Pose;camera:OrthographicCamera;tap:number;verdict:number;frame:number}){
 return <Face camera={camera} pose={pose} z={.50}>
  <Txt y={-1.42} size={.22} color={MUTED}>COFFEE</Txt><Txt y={-.72} size={.61} weight={800}>$4.50</Txt>
  <path d="M-.94 -.48 H.94" stroke="#3b5567" strokeWidth=".012"/>
  <g opacity={1-tap}><Txt y={.40} size={.29}>Tap to pay</Txt></g>
  <g opacity={tap*(1-verdict)}><circle cy=".09" r=".29" fill="none" stroke="#314d60" strokeWidth=".037"/><circle cy=".09" r=".29" fill="none" stroke={CYAN} strokeWidth=".037" strokeDasharray=".64 1.18" strokeLinecap="round" transform={'rotate('+(frame*8)+' 0 .09)'}/><Txt y={.68} size={.26}>Processing</Txt></g>
  <g opacity={verdict}><circle cy=".03" r=".32" fill="#183c35" stroke={GREEN} strokeWidth=".025"/><path d="M-.14 .03 l.10 .12 .23 -.25" fill="none" stroke={GREEN} strokeWidth=".055" strokeLinecap="round" strokeLinejoin="round"/><Txt y={.69} color={GREEN} size={.30} weight={780}>APPROVED</Txt></g>
 </Face>;
}
function Rail3D({from,to,frame,alpha,color=CYAN,reverse=false}:{from:V4Vec;to:V4Vec;frame:number;alpha:number;color?:string;reverse?:boolean}){
 if(alpha<.003)return null;
 const start=new Vector3(...from),delta=new Vector3(...to).sub(start),len=delta.length();
 if(len<.001)return null;
 const direction=delta.clone().normalize(),rotation=new Quaternion().setFromUnitVectors(new Vector3(0,1,0),direction);
 const center=start.clone().addScaledVector(delta,.5);
 return <group>
  <mesh position={center} quaternion={rotation}><cylinderGeometry args={[.018,.018,len,8]}/><Surface color={color} alpha={alpha*.4} lit/></mesh>
  {Array.from({length:5},(_,i)=>{const t=(frame*.018+i*.2)%1,p=reverse?1-t:t;return <mesh key={i} position={start.clone().addScaledVector(delta,p)} quaternion={rotation}><cylinderGeometry args={[.042,.042,.19,8]}/><Surface color={color} alpha={alpha*Math.min(1,t*8,(1-t)*8)} lit/></mesh>;})}
 </group>;
}
function CryptoEngine({pose,frame,keys}:{pose:V4Pose;frame:number;keys:number}){
 const a=pose.alpha,{split,derive,output}=recoveryStages(keys);
 return <Part pose={pose}>
  <MachinedHousing size={[11.64,3.98,.54]} position={[0,0,-.28]} color={GRAPHITE} alpha={a}/>
  <MachinedHousing size={[11.48,3.82,.18]} position={[0,0,.04]} color={BEVEL} alpha={a}/>
  <MachinedHousing size={[11.28,3.62,.12]} position={[0,0,.17]} color="#101c27" alpha={a} metalness={.24}/>
  <Solid size={[10.85,.035,.045]} position={[0,1.14,.28]} color="#5a798d" alpha={a*.6} lit/>
  {[-3.72,0,3.72].map((x,i)=><group key={i} position={[x,-.12,.29]}>
   <MachinedHousing size={[3.28,2.20,.30]} position={[0,0,0]} color="#354450" alpha={a}/>
   <MachinedHousing size={[3.14,2.06,.10]} position={[0,0,.20]} color="#1a2c3b" alpha={a} metalness={.25}/>
   <Solid size={[2.95,1.76,.02]} position={[0,.06,.265]} color="#111c30" alpha={a} lit/>
   <Solid size={[2.68,.04,.025]} position={[0,-.90,.285]} color="#344d5e" alpha={a} lit/>
   <Solid size={[Math.max(.001,2.68*(i===0?1:i===1?split:derive)),.04,.03]} position={[-1.34+1.34*(i===0?1:i===1?split:derive),-.90,.30]} color={i===2?CORAL:CYAN} alpha={a} lit/>
   {Array.from({length:8},(_,j)=><Solid key={j} size={[.09,.12,.10]} position={[-1.23+j*.35,-1.14,-.01]} color="#718697" alpha={a}/>)}
  </group>)}
  <Rail3D from={[-2.08,-.12,.58]} to={[-1.64,-.12,.58]} frame={frame} alpha={a*(.25+.75*split)} />
  <Rail3D from={[1.64,-.12,.58]} to={[2.08,-.12,.58]} frame={frame} alpha={a*derive} color={CORAL}/>
  {Array.from({length:9},(_,i)=><Solid key={i} size={[.17,.34,.06]} position={[-1.04+i*.26,-.12,.58]} color={CYAN} alpha={a*(1-split)*(.22+.7*Math.sin(frame*.13+i*.7)**2)} lit/>)}
  <Solid size={[8.4,.035,.025]} position={[0,-1.53,.28]} color={CORAL} alpha={a*output} lit/>
 </Part>;
}
function CryptoDisplay({pose,camera,keys}:{pose:V4Pose;camera:OrthographicCamera;keys:number}){
 const {split,derive,output}=recoveryStages(keys);
 return <>
  <Face pose={pose} camera={camera} z={.29}>
   <Txt x={-5.22} y={-1.44} size={.29} anchor="start" weight={760}>RSA ENGINE</Txt>
   <Txt x={5.22} y={-1.44} size={.23} anchor="end" color={AMBER}>HYPOTHETICAL · TOY EXAMPLE</Txt>
   <Txt y={1.74} color={CORAL} size={.26} weight={750} opacity={output}>PRIVATE KEY RECOVERED IN THIS ASSUMED BREAK</Txt>
  </Face>
  <Face pose={pose} camera={camera} z={.585}>
   <g transform="translate(-3.72 .12)"><Txt y={-.60} size={.27} color={CYAN}>PUBLIC KEY</Txt><Txt y={.00} size={.49} weight={760}>n = {TOY_RSA.n}</Txt><Txt y={.48} size={.32} color={MUTED}>e = {TOY_RSA.e}</Txt></g>
   <g transform="translate(0 .12)">
    <g opacity={1-split}><Txt y={-.60} size={.26} color={CYAN}>FACTOR SEARCH</Txt><Txt y={.54} size={.27} color={MUTED}>n = p × q</Txt></g>
    <g opacity={split}><Txt y={-.60} size={.26} color={CYAN}>FACTORS FOUND</Txt><Txt y={.00} size={.48} weight={760}>{TOY_RSA.p} × {TOY_RSA.q}</Txt><Txt y={.48} size={.29} color={MUTED}>φ(n) = {TOY_RSA.phi}</Txt></g>
   </g>
   <g transform="translate(3.72 .12)">
    <g opacity={1-derive}><Txt y={-.60} size={.25} color={MUTED}>PRIVATE EXPONENT</Txt><Txt y={.00} size={.48} color={MUTED}>••••</Txt><Txt y={.48} size={.25} color={MUTED}>Not yet recovered</Txt></g>
    <g opacity={derive}><Txt y={-.60} size={.25} color={CORAL}>MODULAR INVERSE</Txt><Txt y={.00} size={.48} weight={760}>d = {TOY_RSA.d}</Txt><Txt y={.48} size={.25} color={CORAL}>{TOY_RSA.e}d ≡ 1 (mod {TOY_RSA.phi})</Txt></g>
   </g>
  </Face>
 </>;
}
function Infrastructure({pose,frame}:{pose:V4Pose;frame:number}){
 const a=pose.alpha;
 return <Part pose={pose}>
  <MachinedHousing size={[5.32,.19,1.72]} position={[0,-1.77,-.15]} color={BEVEL} alpha={a}/>
  {Array.from({length:3},(_,i)=>{const r=ease((a-i*.18)/.64),y=1.04-i*1.10-.15*(1-r),op=a*r;return <group key={i} position={[0,y,0]}>
   <MachinedHousing size={[5.05,.90,1.20]} position={[0,0,-.10]} color={GRAPHITE} alpha={op}/>
   <MachinedHousing size={[4.92,.79,.13]} position={[0,0,.53]} color={BEVEL} alpha={op}/>
   <MachinedHousing size={[4.76,.65,.07]} position={[0,0,.63]} color="#101c27" alpha={op} metalness={.25}/>
   {Array.from({length:6},(_,j)=><group key={j} position={[-2.04+j*.36,0,.70]}>
    <MachinedHousing size={[.29,.43,.09]} position={[0,0,0]} color="#334b5e" alpha={op} metalness={.5}/>
    <Solid size={[.12,.032,.018]} position={[0,-.13,.062]} color={CYAN} alpha={op*(.22+.78*Math.sin(frame*.13-j*.7-i*.8)**2)} lit/>
   </group>)}
   <Solid size={[2.02,.04,.025]} position={[1.03,0,.70]} color="#2e4c60" alpha={op} lit/>
   {Array.from({length:4},(_,j)=>{const t=(frame*.018+j*.25+i*.12)%1;return <Solid key={j} size={[.16,.065,.045]} position={[.04+t*1.94,0,.735]} color={i===2?GREEN:CYAN} alpha={op*Math.min(1,t*8,(1-t)*8)} lit/>;})}
   <Solid size={[.065,.065,.04]} position={[2.17,0,.74]} color={GREEN} alpha={op} lit/>
  </group>;})}
 </Part>;
}
export function PaymentHardware3D({frame,state}:{frame:number;state:Motion}){
 const layout=physicalLayout(frame,state),{cup,card,terminal,rsa,rack}=layout;
 const camera=cameraFor(layout.camera);
 const cardMatrix=poseMatrix(card),termMatrix=poseMatrix(terminal),rackMatrix=poseMatrix(rack);
 const local=(m:Matrix4,p:V4Vec):V4Vec=>new Vector3(...p).applyMatrix4(m).toArray();
 const requestFrom=local(termMatrix,[1.40,-.22,.25]),requestTo=local(rackMatrix,[-2.55,.12,.40]);
 const nearFrom=local(cardMatrix,[1.72,0,.10]),nearTo=local(termMatrix,[-1.34,-1.52,.55]);
 return <>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[4.9,3.55,22],zoom:114,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <ATCameraRigV4 spec={layout.camera}/>
   <ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
   <Ground pose={cup} r={1.18} bottom={-.10}/><Ground pose={terminal} r={1.75} bottom={-2.31}/><Ground pose={rsa} r={5.7} bottom={-2.05}/><Ground pose={rack} r={2.8} bottom={-1.89}/>
   <Cup pose={cup} frame={frame}/><Card pose={card} reader={layout.reader}/><Terminal pose={terminal} reader={layout.reader} tap={state.tap} verdict={state.verdict} frame={frame}/>
   <Rail3D from={nearFrom} to={nearTo} frame={frame} alpha={layout.flow*.88}/>
   <CryptoEngine pose={rsa} frame={frame} keys={state.keys}/>
   <Infrastructure pose={rack} frame={frame}/>
   <Rail3D from={requestFrom} to={requestTo} frame={frame} alpha={layout.handoff}/>
   <Rail3D from={[requestFrom[0],requestFrom[1]-.18,requestFrom[2]]} to={[requestTo[0],requestTo[1]-.18,requestTo[2]]} frame={frame} alpha={layout.handoff*.8} color={GREEN} reverse/>
  </ThreeCanvas>
  <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0,fontFamily:AT_FONT,pointerEvents:'none'}}>
   <Face pose={card} camera={camera} z={.14}><Txt x={-1.44} y={-.70} size={.23} anchor="start" color="#dbe7f0">NOVA</Txt><Txt x={-1.44} y={.72} size={.24} anchor="start">•••• 8241</Txt><text x="1.46" y=".74" textAnchor="end" fontSize=".48" fontWeight="800" fontStyle="italic" fill={WHITE}>VISA</text></Face>
   <TerminalDisplay pose={terminal} camera={camera} tap={state.tap} verdict={state.verdict} frame={frame}/>
   <CryptoDisplay pose={rsa} camera={camera} keys={state.keys}/>
   <Face pose={rack} camera={camera} z={.35}><Txt y={2.20} size={.33} weight={730}>Payment infrastructure</Txt></Face>
  </svg>
 </>;
}
