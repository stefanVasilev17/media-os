import React,{Suspense,useMemo,useLayoutEffect} from 'react';
import {ThreeCanvas} from '@remotion/three';
import {useThree,useLoader} from '@react-three/fiber';
import {ExtrudeGeometry,Shape,OrthographicCamera,Vector3,Matrix4,Euler,Quaternion,Vector2,CubicBezierCurve3,CatmullRomCurve3,TextureLoader,SRGBColorSpace,Texture} from 'three';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {physicalLayout,v6Traffic,v6TrafficSegments,v6NearField,v7Diagram,V7_RSA_X,V7_REQUEST,V7_RESPONSE,V7_RACK_POINTS,V7_RACK_ROUTE,V7_TERMINAL_PORTS,v7PacketState,ease,type V4Vec,type V4Pose,type premiumMotion} from './premiumMotion';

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
  {handoff>.003&&<><Port position={[1.43,.10,.25]} color={V7_REQUEST} active={handoff} rotation={[0,Math.PI/2,0]}/><Port position={[1.43,-.42,.25]} color={V7_RESPONSE} active={handoff} rotation={[0,Math.PI/2,0]}/></>}
 </Part>;
}
// Adapt EP004 colored packet head/halo and EP005 3D rail. No white core or tone mapping.
type Traffic=ReturnType<typeof v6Traffic>;
type Field=ReturnType<typeof v6NearField>;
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
// Screen-aligned logical nodes, not a fictional RSA device. The two key tokens have shallow real 3D backing.
function DiagramBacking({alpha,spec}:{alpha:number;spec:CameraSpec}){
 const camera=useMemo(()=>{const c=new OrthographicCamera();configureCamera(c,spec);return c;},[spec.x,spec.y,spec.zoom]);
 const geometry=useMemo(()=>roundedGeometry(216/spec.zoom,178/spec.zoom,.09,.13),[spec.zoom]);
 if(alpha<.003)return null;
 const z=new Vector3(0,0,0).project(camera).z;
 return <group>{[0,3].map(i=>{
  const x=V7_RSA_X[i],p=new Vector3(x/960-1,0,z).unproject(camera);
  return <mesh key={i} position={p} quaternion={camera.quaternion} geometry={geometry}><meshStandardMaterial color="#314B5C" metalness={.43} roughness={.58} transparent={alpha<.999} opacity={alpha} depthWrite={alpha>=.999}/></mesh>;
 })}</group>;
}
function RSADiagram({alpha,frame,cues}:{alpha:number;frame:number;cues:readonly number[]}){
 const d=v7Diagram(frame,cues),xs=V7_RSA_X;
 const titles=['Public key','Factorization','Derive exponent','Private key'];
 const subtitles=['Known parameters','Recover prime factors','Calculate secret exponent','Recoverable if broken'];
 const color=(i:number)=>i===3&&d.recovered>.98?V7_RESPONSE:i===0||i===d.active?V7_REQUEST:'#8CA3B7';
 const line=(i:number)=>i===2?V7_RESPONSE:V7_REQUEST;
 const connector=(i:number)=>{
  const x1=xs[i]+137,x2=xs[i+1]-137,y=540,p=[d.split,d.derive,d.recovered][i];
  return <g key={i}>
   <path d={'M'+x1+' '+y+' H'+(x2-13)} stroke={line(i)} strokeWidth="3" opacity={.34+.56*p} fill="none" strokeLinecap="round"/>
   <path d={'M'+(x2-13)+' '+(y-10)+' L'+x2+' '+y+' L'+(x2-13)+' '+(y+10)} stroke={line(i)} strokeWidth="3" fill="none" strokeLinejoin="round" opacity={.42+.5*p}/>
   {p>0&&p<1&&<circle cx={x1+(x2-x1-13)*p} cy={y} r="7" fill={line(i)}/>}
  </g>;
 };
 const token=(x:number,y:number,value:string,stroke:string,opacity=1)=> <g opacity={opacity}><rect x={x-43} y={y-37} width="86" height="74" rx="14" fill="#162D3E" stroke={stroke} strokeWidth="2"/><text x={x} y={y+14} textAnchor="middle" fill={stroke} fontSize="42" fontWeight="730">{value}</text></g>;
 return <g opacity={alpha} fontFamily={AT_FONT}>
  {xs.map((x,i)=><g key={i}>
   <text x={x} y="344" textAnchor="middle" fill={color(i)} fontSize="27" fontWeight="720" letterSpacing="2">{String(i+1).padStart(2,'0')}</text>
   <text x={x} y="393" textAnchor="middle" fill={WHITE} fontSize="42" fontWeight="780" letterSpacing="-1.1">{titles[i]}</text>
   <path d={'M'+(x-36)+' 414 H'+(x+36)} stroke={color(i)} strokeWidth="4" strokeLinecap="round" opacity={.65}/>
   <text x={x} y="704" textAnchor="middle" fill={color(i)} fontSize="31" fontWeight="660">{subtitles[i]}</text>
  </g>)}
  {[0,1,2].map(connector)}
  <g transform={'translate('+xs[0]+' 540)'}>
   
   <rect x="-106" y="-89" width="212" height="178" rx="16" fill="#122738" fillOpacity=".87" stroke="#42677D" strokeWidth="2"/>
   <path d="M-83 -63 H83" stroke={V7_REQUEST} opacity=".7" strokeWidth="3"/>
   {token(-48,0,'n',V7_REQUEST)}{token(48,0,'e',V7_REQUEST)}
   <text y="67" textAnchor="middle" fill="#AFC6D6" fontSize="26">Public data</text>
  </g>
  <g transform={'translate('+xs[1]+' 540)'}>
   <g opacity={1-d.split}>{token(0,0,'n',V7_REQUEST)}</g>
   <g opacity={d.split}>
    <path d="M0 -88 V-65 M0 -65 H-66 V-42 M0 -65 H66 V-42" fill="none" stroke={V7_REQUEST} strokeWidth="3" strokeLinecap="round" strokeLinejoin="round"/>
    {token(-66*d.split,12,'p',V7_REQUEST)}{token(66*d.split,12,'q',V7_REQUEST)}
    <text y="93" textAnchor="middle" fill={WHITE} fontSize="33" fontWeight="670">n = p × q</text>
   </g>
   <text y="93" textAnchor="middle" fill="#AFC6D6" fontSize="29" opacity={1-d.split}>If factoring is feasible</text>
  </g>
  <g transform={'translate('+xs[2]+' 540)'}>
   <rect x="-126" y="-80" width="252" height="160" rx="19" fill="#122738" stroke={d.derive>.01?V7_REQUEST:'#365165'} strokeWidth="2"/>
   <g opacity={.36+.64*d.derive}>
    <text y="-30" textAnchor="middle" fill="#AFC6D6" fontSize="30">p, q and e</text>
    <path d="M0 -12 V12 M-9 4 L0 13 9 4" stroke={V7_REQUEST} fill="none" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round"/>
    <text y="58" textAnchor="middle" fill={V7_REQUEST} fontSize="43" fontWeight="760">{d.derive>.98?'d':'?'}</text>
   </g>
   <text y="126" textAnchor="middle" fill="#B5C9D8" fontSize="27" opacity={d.derive}>d = e⁻¹ mod φ(n)</text>
  </g>
  <g transform={'translate('+xs[3]+' 540)'}>
   <rect x="-108" y="-89" width="216" height="178" rx="16" fill="#10232F" fillOpacity=".87" stroke={d.recovered>.98?V7_RESPONSE:'#385265'} strokeWidth="2"/>
   <g opacity={1-d.recovered}>
    <rect x="-30" y="-5" width="60" height="48" rx="9" stroke="#829AAB" strokeWidth="4" fill="none"/>
    <path d="M-19 -5 V-23 A19 19 0 0 1 19 -23 V-5" fill="none" stroke="#829AAB" strokeWidth="4"/>
    <text y="72" fontSize="27" textAnchor="middle" fill="#B5C9D8">Unknown</text>
   </g>
   <g opacity={d.recovered}>
    <circle cx="-28" cy="-13" r="22" stroke={V7_RESPONSE} strokeWidth="10" fill="none"/>
    <path d="M-7 -13 H63 V14 M38 -13 V8" stroke={V7_RESPONSE} strokeWidth="10" strokeLinecap="round" strokeLinejoin="round" fill="none"/>
    <text y="72" fontSize="31" textAnchor="middle" fontWeight="740" fill={V7_RESPONSE}>Recovered</text>
   </g>
  </g>
  <text x="960" y="813" textAnchor="middle" fontSize="36" fontWeight="620" fill={d.recovered>.98?V7_RESPONSE:WHITE}>
   {frame<cues[3]?'The public key is known. The private key is not.':d.split<1?'Assume the modulus can be factored.':d.derive<1?'Use the factors to calculate the secret exponent.':d.recovered<.98?'The secret exponent unlocks private-key recovery.':'In this assumed break, the private key can be recovered.'}
  </text>
 </g>;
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
export function PaymentHardware3D({frame,state,cues,duration}:{frame:number;state:Motion;cues:readonly number[];duration:number}){
 const layout=physicalLayout(frame,state),{cup,card,terminal,rsa,rack}=layout;
 const cardMatrix=poseMatrix(card),termMatrix=poseMatrix(terminal),rackMatrix=poseMatrix(rack);
 const local=(m:Matrix4,p:V4Vec):V4Vec=>new Vector3(...p).applyMatrix4(m).toArray();
 const traffic=v6Traffic(frame,cues,duration),field=v6NearField(frame,cues,layout.reader);
 const requestFrom=local(termMatrix,V7_TERMINAL_PORTS.request),requestTo=local(rackMatrix,V7_RACK_POINTS.intake);
 const responseFrom=local(rackMatrix,V7_RACK_POINTS.outlet),responseTo=local(termMatrix,V7_TERMINAL_PORTS.response);
 const nearFrom=local(cardMatrix,[1.25,.16,.11]),nearTo=local(termMatrix,[-.76,-1.49,.56]);
 return <>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[4.9,3.55,22],zoom:114,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <ATCameraRigV4 spec={layout.camera}/>
   <ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
   <Ground pose={cup} r={1.18} bottom={-.10}/><Ground pose={terminal} r={1.58} bottom={-2.50}/><Ground pose={rack} r={2.8} bottom={-1.98}/>
   <Cup pose={cup} frame={frame}/><Suspense fallback={null}><Card pose={card} reader={layout.reader}/><Terminal pose={terminal} reader={layout.reader} tap={state.tap} verdict={state.visualVerdict} frame={frame} handoff={layout.handoff}/></Suspense>
   <NearField from={nearFrom} to={nearTo} field={field}/>
   <DiagramBacking alpha={rsa.alpha} spec={layout.camera}/>
   <Infrastructure pose={rack} traffic={traffic}/>
   <Transport from={requestFrom} to={requestTo} progress={traffic.request} alpha={layout.handoff*traffic.visibility} color={V7_REQUEST} bend={.10}/>
   <Transport from={responseFrom} to={responseTo} progress={v6TrafficSegments(traffic)[8]} alpha={layout.handoff*traffic.visibility} color={V7_RESPONSE} bend={-.12}/>
  </ThreeCanvas>
  <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0,fontFamily:AT_FONT,pointerEvents:'none'}}>
   {rsa.alpha>.003&&<RSADiagram alpha={rsa.alpha} frame={frame} cues={cues}/>}
   <g opacity={rack.alpha}><text x={1395} y={867} textAnchor="middle" fill={WHITE} fontSize={35} fontWeight={730}>Payment infrastructure</text></g>
  </svg>
 </>;
}
