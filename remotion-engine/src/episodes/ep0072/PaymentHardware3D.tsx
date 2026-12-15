import React,{Suspense,useMemo,useLayoutEffect} from 'react';
import {ThreeCanvas} from '@remotion/three';
import {useThree,useLoader} from '@react-three/fiber';
import {ExtrudeGeometry,Shape,OrthographicCamera,Vector3,Matrix4,Euler,Quaternion,Vector2,CubicBezierCurve3,TextureLoader,SRGBColorSpace,Texture} from 'three';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {physicalLayout,v6Traffic,v6TrafficSegments,v6Recovery,v6NearField,ease,type V4Vec,type V4Pose,type premiumMotion} from './premiumMotion';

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
const textureUri=(body:string,w:number,h:number)=>'data:image/svg+xml;charset=utf-8,'+encodeURIComponent('<svg xmlns="http://www.w3.org/2000/svg" width="'+w+'" height="'+h+'" viewBox="0 0 '+w+' '+h+'">'+body+'</svg>');
function displayArt(mode:'ready'|'processing'|'approved'){
 const color=mode==='approved'?'#85D4A7':'#81D6E8';
 const label=mode==='approved'?'Approved':mode==='processing'?'Processing':'Ready to tap';
 const sub=mode==='approved'?'Payment confirmed':mode==='processing'?'Authorizing payment':'Hold card near reader';
 const icon=mode==='approved'?'<path d="M253 529l50 50 99-112" fill="none" stroke="'+color+'" stroke-width="24" stroke-linecap="round" stroke-linejoin="round"/>':mode==='processing'?'<path d="M248 543h145 M320 470v145" stroke="'+color+'" stroke-width="12" stroke-linecap="round"/>':'<path d="M276 483q51 60 0 120m35-145q80 85 0 170m37-195q109 110 0 220" fill="none" stroke="'+color+'" stroke-width="13" stroke-linecap="round"/>';
 return textureUri('<defs><linearGradient id="bg" x1="0" y1="0" x2="0" y2="1"><stop stop-color="#142d3c"/><stop offset="1" stop-color="#07111b"/></linearGradient><radialGradient id="halo"><stop stop-color="'+color+'" stop-opacity=".12"/><stop offset="1" stop-color="'+color+'" stop-opacity="0"/></radialGradient></defs><rect width="640" height="920" fill="url(#bg)"/><path d="M0 0H640V150L0 375Z" fill="#c6e7ff" opacity=".025"/><rect x="30" y="34" width="580" height="852" rx="26" fill="none" stroke="#68899c" stroke-opacity=".23" stroke-width="2"/><g font-family="Arial, sans-serif" fill="#e4ebf2" text-anchor="middle"><text x="320" y="111" font-size="32" fill="#9eb8c9" letter-spacing="3">COFFEE</text><text x="320" y="250" font-size="116" font-weight="700">$4.50</text><path d="M70 310H570" stroke="#355367" stroke-width="2"/><circle cx="320" cy="543" r="205" fill="url(#halo)"/><circle cx="320" cy="543" r="115" fill="#0c1a26" stroke="'+color+'" stroke-opacity=".68" stroke-width="4"/><circle cx="320" cy="543" r="132" fill="none" stroke="'+color+'" stroke-opacity=".19" stroke-width="3"/>'+icon+'<text x="320" y="758" font-size="53" font-weight="700" fill="'+color+'">'+label+'</text><text x="320" y="814" font-size="29" fill="#adc4d2">'+sub+'</text></g>',640,920);
}
const DISPLAY_ART=[displayArt('ready'),displayArt('processing'),displayArt('approved')];
const CARD_ART=textureUri('<defs><linearGradient id="b" x1="0" y1="0" x2="1" y2="1"><stop stop-color="#3c596c"/><stop offset=".37" stop-color="#203644"/><stop offset="1" stop-color="#0e1e2b"/></linearGradient><linearGradient id="g"><stop stop-color="#86b9cc" stop-opacity=".18"/><stop offset="1" stop-color="#86b9cc" stop-opacity="0"/></linearGradient></defs><rect width="1000" height="622" fill="url(#b)"/><path d="M385 0H1000V622H655L385 0Z" fill="#9ac9d9" opacity=".045"/><g fill="none" stroke="url(#g)" stroke-width="2">'+Array.from({length:16},(_,i)=>'<path d="M'+(390+i*27)+' 0Q'+(600+i*19)+' 265 '+(800+i*15)+' 622"/>').join('')+'</g><g font-family="Arial, sans-serif" fill="#dbe7f0"><text x="58" y="84" font-size="28" font-weight="600" letter-spacing="3">VISA</text><text x="58" y="525" font-size="36" letter-spacing="7">•••• 8241</text><text x="935" y="548" text-anchor="end" font-size="96" font-weight="800" font-style="italic">VISA</text></g><path d="M50 586H950" stroke="#90b4c5" stroke-opacity=".35" stroke-width="2"/>',1000,622);
const CARD_ARTS=[CARD_ART];
function useFaceTextures(uris:string[]){
 const textures=useLoader(TextureLoader,uris);
 useLayoutEffect(()=>{textures.forEach(t=>{t.colorSpace=SRGBColorSpace;t.anisotropy=4;t.needsUpdate=true;});},[textures]);
 return textures;
}
function TexturedFace({size,position,map}:{size:[number,number];position:V4Vec;map:Texture}){
 return <mesh position={position}><planeGeometry args={size}/><meshBasicMaterial map={map} toneMapped={false}/></mesh>;
}
function Card({pose,reader}:{pose:V4Pose;reader:number}){
 const [face]=useFaceTextures(CARD_ARTS),a=pose.alpha;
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
 const a=pose.alpha,active=reader*(1-verdict),maps=useFaceTextures(DISPLAY_ART),mode=verdict>.5?2:tap>.40?1:0;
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
  {handoff>.003&&<><Port position={[1.43,.10,.25]} active={handoff} rotation={[0,Math.PI/2,0]}/><Port position={[1.43,-.42,.25]} color={GREEN} active={handoff} rotation={[0,Math.PI/2,0]}/></>}
 </Part>;
}
// EP004 luminous packet heads and EP005 real 3D traffic geometry, adapted to a single causal exchange.
type Traffic=ReturnType<typeof v6Traffic>;
type Recovery=ReturnType<typeof v6Recovery>;
type Field=ReturnType<typeof v6NearField>;
function Transport({from,to,progress,alpha,color=CYAN,bend=0}:{from:V4Vec;to:V4Vec;progress:number;alpha:number;color?:string;bend?:number}){
 const curve=useMemo(()=>{
  const a=new Vector3(...from),b=new Vector3(...to),d=b.clone().sub(a);
  return new CubicBezierCurve3(a,a.clone().addScaledVector(d,.32).add(new Vector3(0,bend,0)),a.clone().addScaledVector(d,.68).add(new Vector3(0,bend,0)),b);
 },[...from,...to,bend]);
 if(alpha<.003||curve.getLength()<.001)return null;
 const live=progress>0&&progress<1;
 return <group>
  <mesh><tubeGeometry args={[curve,28,.044,8,false]}/><meshBasicMaterial color={color} transparent opacity={alpha*.07} depthWrite={false}/></mesh>
  <mesh><tubeGeometry args={[curve,28,.012,8,false]}/><meshBasicMaterial color={color} transparent opacity={alpha*.44} depthWrite={false}/></mesh>
  {live&&Array.from({length:1},(_,i)=>{
   const p=progress;if(p<=0||p>=1)return null;
   const head=curve.getPointAt(p),fade=Math.min(1,p*16,(1-p)*16)*alpha;
   return <group key={i}>
    {Array.from({length:9},(_,j)=>{
     const q=p-j*.012;if(q<=0)return null;const v=curve.getPointAt(q);
     return <mesh key={j} position={v}><sphereGeometry args={[.044*(1-j/12),8,8]}/><meshBasicMaterial color={color} transparent opacity={fade*.68*(1-j/9)**2} depthWrite={false}/></mesh>;
    })}
    <mesh position={head}><sphereGeometry args={[.105,12,12]}/><meshBasicMaterial color={color} transparent opacity={fade*.15} depthWrite={false}/></mesh>
    <mesh position={head}><sphereGeometry args={[.055,12,12]}/><meshBasicMaterial color={color} transparent opacity={fade} depthWrite={false}/></mesh>
    <mesh position={head}><sphereGeometry args={[.025,8,8]}/><meshBasicMaterial color="#E4F6FF" transparent opacity={fade} depthWrite={false}/></mesh>
   </group>;
  })}
 </group>;
}
function Port({position,color=CYAN,active=0,rotation=[0,0,0]}:{position:V4Vec;color?:string;active?:number;rotation?:V4Vec}){
 return <group position={position} rotation={rotation}>
  <MachinedHousing size={[.27,.20,.10]} position={[0,0,0]} color="#0b1823" alpha={1}/>
  <MachinedHousing size={[.17,.105,.038]} position={[0,0,.065]} color="#345568" alpha={1}/>
  <Solid size={[.12,.035,.025]} position={[0,0,.095]} color={color} alpha={.25+.75*active} lit/>
 </group>;
}
function NearField({from,to,field}:{from:V4Vec;to:V4Vec;field:Field}){
 if(field.alpha<.003)return null;
 const a=new Vector3(...from),b=new Vector3(...to),d=a.clone().sub(b);
 if(d.length()<.05)return null;
 const q=new Quaternion().setFromUnitVectors(new Vector3(0,0,1),d.clone().normalize());
 // Expanding short-range field rings, not a physical wire; reader initiates, card answers.
 return <group>
  {[0,1,2].map(i=>{
   const t=field.phase*1.32-i*.16;if(t<=0||t>=1)return null;
   return <mesh key={i} position={b.clone().addScaledVector(d,t*.88)} quaternion={q}><torusGeometry args={[.14+.26*t,.012,8,40]}/><meshBasicMaterial color={CYAN} transparent opacity={field.alpha*Math.sin(Math.PI*t)*.78} depthWrite={false}/></mesh>;
  })}
  {[0,1].map(i=>{
   const t=(field.phase-.44)*2.1-i*.20;if(t<=0||t>=1)return null;
   return <mesh key={i} position={a.clone().addScaledVector(d,-t*.86)} quaternion={q}><torusGeometry args={[.13+.20*t,.014,8,40]}/><meshBasicMaterial color={GREEN} transparent opacity={field.alpha*Math.sin(Math.PI*t)*.86} depthWrite={false}/></mesh>;
  })}
 </group>;
}
function CryptoEngine({pose,frame,recovery}:{pose:V4Pose;frame:number;recovery:Recovery}){
 const a=pose.alpha,{input,split,derive,output}=recovery;
 return <Part pose={pose}>
  {/* A single open processing core, separate input/output tokens, no common rectangular board. */}
  <group position={[0,0,-.18]}>
   <mesh rotation={[Math.PI/2,0,Math.PI/8]} position={[0,0,-.18]}><cylinderGeometry args={[1.70,1.82,.46,8]}/><Surface color={GRAPHITE} alpha={a}/></mesh>
   <mesh rotation={[Math.PI/2,0,Math.PI/8]} position={[0,0,.02]}><cylinderGeometry args={[1.62,1.62,.42,8]}/><Surface color="#455e70" alpha={a}/></mesh>
   <mesh position={[0,0,.29]}><torusGeometry args={[1.45,.115,12,64]}/><Surface color="#8197a7" alpha={a} metalness={.75}/></mesh>
   <mesh position={[0,0,.40]}><torusGeometry args={[1.22,.045,10,64]}/><Surface color={CYAN} alpha={a*(.22+.78*input)} lit/></mesh>
   <mesh position={[0,0,.20]} rotation={[Math.PI/2,0,0]}><cylinderGeometry args={[1.15,1.15,.12,48]}/><Surface color="#101c27" alpha={a}/></mesh>
   {Array.from({length:12},(_,i)=>{
    const theta=i*Math.PI/6,active=ease(input*12-i);
    return <group key={i} position={[1.37*Math.cos(theta),1.37*Math.sin(theta),.44]} rotation={[0,0,theta]}>
     <Solid size={[.24,.095,.07]} position={[0,0,0]} color="#253c4c" alpha={a}/>
     <Solid size={[.12,.043,.018]} position={[0,0,.05]} color={derive>.6?GREEN:CYAN} alpha={a*(.16+.84*active)} lit/>
    </group>;
   })}
   <group position={[0,0,.68]}>
    {/* Modulus separates into two factor tokens; exponent derivation is a distinct later stage. */}
    <MachinedHousing size={[.76,1.04,.24]} position={[-.43*split,0,0]} color="#476b7e" alpha={a} metalness={.64}/>
    <MachinedHousing size={[.76,1.04,.24]} position={[.43*split,0,.31*(1-split)]} color="#5f8792" alpha={a} metalness={.64}/>
    <Solid size={[.036,.76,.018]} position={[0,0,.48]} color={CYAN} alpha={a*(1-split)*(.65+.35*Math.sin(frame*.08)**2)} lit/>
    {[-1,1].map(sign=><Solid key={sign} size={[.44,.045,.02]} position={[sign*.43*split,-.33,.16]} color={GREEN} alpha={a*split} lit/>)}
   </group>
   {derive>.003&&<mesh position={[0,0,.91]} rotation={[0,0,frame*.015]}><torusGeometry args={[1.05,.023,8,48,Math.PI*1.5]}/><meshBasicMaterial color={GREEN} transparent opacity={a*derive*.85} depthWrite={false}/></mesh>}
  </group>
  <group position={[-4.15,0,.30]}>
   <MachinedHousing size={[1.62,1.20,.20]} position={[0,0,0]} color="#425d70" alpha={a}/>
   <MachinedHousing size={[1.45,1.03,.055]} position={[0,0,.14]} color="#152c3e" alpha={a}/>
   {[0,1,2,3].map(i=><Solid key={i} size={[.95-i*.11,.045,.022]} position={[-.06-i*.04,.29-i*.18,.19]} color={CYAN} alpha={a*(1-.14*i)} lit/>)}
   <Port position={[.82,0,.10]} active={input} rotation={[0,Math.PI/2,0]}/>
  </group>
  <Transport from={[-3.28,0,.40]} to={[-1.60,0,.40]} progress={input} alpha={a*.85}/>
  <Transport from={[1.60,0,.40]} to={[3.28,0,.40]} progress={output} alpha={a*derive} color={GREEN}/>
  <group position={[4.15,0,.30]}>
   <MachinedHousing size={[1.68,1.24,.27]} position={[0,0,0]} color="#293b49" alpha={a}/>
   <MachinedHousing size={[1.48,1.04,.055]} position={[0,0,.18]} color="#0c1a26" alpha={a}/>
   <Port position={[-.87,0,.10]} color={GREEN} active={output} rotation={[0,-Math.PI/2,0]}/>
   {output>.003&&<group scale={.65+.35*output}>
    <mesh position={[-.30,.04,.28]}><torusGeometry args={[.23,.055,12,40]}/><Surface color={GREEN} alpha={a*output} lit/></mesh>
    <Solid size={[.64,.11,.08]} position={[.19,.04,.28]} color={GREEN} alpha={a*output} lit/>
    <Solid size={[.11,.22,.08]} position={[.40,-.07,.28]} color={GREEN} alpha={a*output} lit/>
    <Solid size={[.10,.17,.08]} position={[.17,-.045,.28]} color={GREEN} alpha={a*output} lit/>
   </group>}
  </group>
 </Part>;
}
function CryptoDisplay({pose,camera,recovery}:{pose:V4Pose;camera:OrthographicCamera;recovery:Recovery}){
 const {input,split,derive,output}=recovery;
 const m=poseMatrix(pose);
 const label=(point:V4Vec,title:string,detail:string,color:string,opacity=1)=>{
  const [x,y]=project(camera,m,point);
  return <g opacity={pose.alpha*opacity} textAnchor="middle"><text x={x} y={y} fontSize={32} fontWeight={760} fill={color}>{title}</text><text x={x} y={y+40} fontSize={29} fontWeight={550} fill={WHITE}>{detail}</text></g>;
 };
 const stage=output>.90?'Private exponent recovered':derive>.02?'Derive private exponent':split>.02?'Recover prime factors':input>.02?'Read public parameters':'Assume RSA can be broken';
 const detail=output>.90?'Private key becomes available':derive>.02?'d = e⁻¹ mod φ(n)':split>.02?'n = p × q':'n, e are public';
 return <>
  {label([-4.15,-1.30,.35],'PUBLIC KEY','n, e',CYAN)}
  {split>.65&&output<.95&&<Face pose={pose} camera={camera} z={.98}><Txt x={-.43} y={.10} size={.39} color={WHITE}>p</Txt><Txt x={.43} y={.10} size={.39} color={WHITE}>q</Txt></Face>}
  {label([4.15,-1.30,.35],'PRIVATE KEY',output>.90?'Recovered':'Unknown',output>.90?GREEN:MUTED)}
  {label([0,-2.14,.20],stage,detail,derive>.02?GREEN:CYAN)}
 </>;
}
function Infrastructure({pose,traffic}:{pose:V4Pose;traffic:Traffic}){
 const a=pose.alpha,{ingress,compute,egress,response}=traffic;
 const segments=v6TrafficSegments(traffic),stages=[segments[2],segments[4],segments[6]];
 return <Part pose={pose}>
  <MachinedHousing size={[5.88,1.94,.16]} position={[0,-1.86,-.18]} rotation={[-Math.PI/2,0,0]} color={BEVEL} alpha={a}/>
  {[-2.54,2.54].map(x=><MachinedHousing key={x} size={[.24,3.30,1.55]} position={[x,-.04,-.20]} color="#455b69" alpha={a}/>)}
  <MachinedHousing size={[5.52,.18,1.64]} position={[0,1.68,-.16]} color="#667683" alpha={a}/>
  {stages.map((progress,i)=>{
   const y=1.02-i*1.09,r=ease((a-i*.14)/.65),active=progress>0&&progress<1?1:progress===1?.40:.10;
   return <group key={i} position={[0,y,0]} scale={[.88+.12*r,.9+.1*r,1]}>
    <MachinedHousing size={[4.77,.91,1.18]} position={[0,0,-.16]} color={GRAPHITE} alpha={a}/>
    <MachinedHousing size={[4.65,.78,.12]} position={[0,0,.47]} color={BEVEL} alpha={a}/>
    <MachinedHousing size={[4.49,.63,.06]} position={[0,0,.56]} color="#101c27" alpha={a} metalness={.25}/>
    {Array.from({length:7},(_,j)=><Solid key={j} size={[.075,.39,.044]} position={[-2.0+j*.14,0,.62]} color="#466172" alpha={a}/>)}
    {Array.from({length:3},(_,j)=><group key={j} position={[-.66+j*.62,0,.64]}>
     <MachinedHousing size={[.48,.39,.09]} position={[0,0,0]} color="#334b5e" alpha={a}/>
     <Solid size={[.28,.035,.025]} position={[0,-.12,.068]} color={i===2?GREEN:CYAN} alpha={a*(.15+.85*active*ease(progress*4-j*.8))} lit/>
    </group>)}
    <Port position={[1.97,0,.71]} active={active} color={i===2?GREEN:CYAN}/>
    <Transport from={[-1.02,-.25,.76]} to={[1.85,-.25,.76]} progress={progress} alpha={a*(.2+.65*active)} color={i===2?GREEN:CYAN}/>
   </group>;
  })}
  <Port position={[-2.68,1.02,.76]} active={ingress} rotation={[0,-Math.PI/2,0]}/>
  <Port position={[-2.68,-1.16,.76]} color={GREEN} active={response} rotation={[0,-Math.PI/2,0]}/>
  <Transport from={[-2.68,1.02,.85]} to={[-1.02,.77,.76]} progress={ingress} alpha={a*.7}/>
  <Transport from={[1.85,.77,.76]} to={[-1.02,-.32,.76]} progress={segments[3]} alpha={a*.65} bend={-.26}/>
  <Transport from={[1.85,-.32,.76]} to={[-1.02,-1.41,.76]} progress={segments[5]} alpha={a*.65} color={GREEN} bend={-.26}/>
  <Transport from={[1.85,-1.41,.76]} to={[-2.68,-1.16,.85]} progress={segments[7]} alpha={a*.65} color={GREEN} bend={-.15}/>
 </Part>;
}
export function PaymentHardware3D({frame,state,cues,duration}:{frame:number;state:Motion;cues:readonly number[];duration:number}){
 const layout=physicalLayout(frame,state),{cup,card,terminal,rsa,rack}=layout;
 const camera=cameraFor(layout.camera);
 const cardMatrix=poseMatrix(card),termMatrix=poseMatrix(terminal),rackMatrix=poseMatrix(rack);
 const local=(m:Matrix4,p:V4Vec):V4Vec=>new Vector3(...p).applyMatrix4(m).toArray();
 const traffic=v6Traffic(frame,cues,duration),recovery=v6Recovery(frame,cues),field=v6NearField(frame,cues,layout.reader);
 const requestFrom=local(termMatrix,[1.53,.10,.25]),requestTo=local(rackMatrix,[-2.78,1.02,.76]);
 const responseFrom=local(rackMatrix,[-2.78,-1.16,.76]),responseTo=local(termMatrix,[1.53,-.42,.25]);
 const nearFrom=local(cardMatrix,[1.25,.16,.11]),nearTo=local(termMatrix,[-.76,-1.49,.56]);
 return <>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[4.9,3.55,22],zoom:114,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <ATCameraRigV4 spec={layout.camera}/>
   <ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
   <Ground pose={cup} r={1.18} bottom={-.10}/><Ground pose={terminal} r={1.58} bottom={-2.50}/><Ground pose={rsa} r={2.25} bottom={-1.80}/><Ground pose={rack} r={2.8} bottom={-1.98}/>
   <Cup pose={cup} frame={frame}/><Suspense fallback={null}><Card pose={card} reader={layout.reader}/><Terminal pose={terminal} reader={layout.reader} tap={state.tap} verdict={state.verdict} frame={frame} handoff={layout.handoff}/></Suspense>
   <NearField from={nearFrom} to={nearTo} field={field}/>
   <CryptoEngine pose={rsa} frame={frame} recovery={recovery}/>
   <Infrastructure pose={rack} traffic={traffic}/>
   <Transport from={requestFrom} to={requestTo} progress={traffic.request} alpha={layout.handoff*traffic.visibility} bend={.10}/>
   <Transport from={responseFrom} to={responseTo} progress={v6TrafficSegments(traffic)[8]} alpha={layout.handoff*traffic.visibility*.85} color={GREEN} bend={-.12}/>
  </ThreeCanvas>
  <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0,fontFamily:AT_FONT,pointerEvents:'none'}}>
   {rsa.alpha>.003&&<CryptoDisplay pose={rsa} camera={camera} recovery={recovery}/>}
   <g opacity={rack.alpha}><text x={1395} y={867} textAnchor="middle" fill={WHITE} fontSize={35} fontWeight={730}>Payment infrastructure</text></g>
  </svg>
 </>;
}
