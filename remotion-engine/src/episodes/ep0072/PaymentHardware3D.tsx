import React,{Suspense,useMemo,useLayoutEffect} from 'react';
import {ThreeCanvas} from '@remotion/three';
import {useThree,useLoader} from '@react-three/fiber';
import {ExtrudeGeometry,Shape,OrthographicCamera,Vector3,Matrix4,Euler,Quaternion,Vector2,TextureLoader,SRGBColorSpace,Texture} from 'three';
import {AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {physicalLayout,recoveryStages,ease,type V4Vec,type V4Pose,type premiumMotion} from './premiumMotion';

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
 return textureUri('<defs><linearGradient id="bg" x1="0" y1="0" x2="0" y2="1"><stop stop-color="#142d3c"/><stop offset="1" stop-color="#07111b"/></linearGradient><radialGradient id="halo"><stop stop-color="'+color+'" stop-opacity=".12"/><stop offset="1" stop-color="'+color+'" stop-opacity="0"/></radialGradient></defs><rect width="640" height="920" rx="38" fill="url(#bg)"/><path d="M0 0H640V150L0 375Z" fill="#c6e7ff" opacity=".025"/><rect x="30" y="34" width="580" height="852" rx="26" fill="none" stroke="#68899c" stroke-opacity=".23" stroke-width="2"/><g font-family="Arial, sans-serif" fill="#e4ebf2" text-anchor="middle"><text x="320" y="111" font-size="32" fill="#9eb8c9" letter-spacing="3">COFFEE</text><text x="320" y="250" font-size="116" font-weight="700">$4.50</text><path d="M70 310H570" stroke="#355367" stroke-width="2"/><circle cx="320" cy="543" r="205" fill="url(#halo)"/><circle cx="320" cy="543" r="115" fill="#0c1a26" stroke="'+color+'" stroke-opacity=".68" stroke-width="4"/><circle cx="320" cy="543" r="132" fill="none" stroke="'+color+'" stroke-opacity=".19" stroke-width="3"/>'+icon+'<text x="320" y="758" font-size="53" font-weight="700" fill="'+color+'">'+label+'</text><text x="320" y="814" font-size="29" fill="#adc4d2">'+sub+'</text></g>',640,920);
}
const DISPLAY_ART=[displayArt('ready'),displayArt('processing'),displayArt('approved')];
const CARD_ART=textureUri('<defs><linearGradient id="b" x1="0" y1="0" x2="1" y2="1"><stop stop-color="#3c596c"/><stop offset=".37" stop-color="#203644"/><stop offset="1" stop-color="#0e1e2b"/></linearGradient><linearGradient id="g"><stop stop-color="#86b9cc" stop-opacity=".18"/><stop offset="1" stop-color="#86b9cc" stop-opacity="0"/></linearGradient></defs><rect width="1000" height="622" rx="36" fill="url(#b)"/><path d="M385 0H1000V622H655L385 0Z" fill="#9ac9d9" opacity=".045"/><g fill="none" stroke="url(#g)" stroke-width="2">'+Array.from({length:16},(_,i)=>'<path d="M'+(390+i*27)+' 0Q'+(600+i*19)+' 265 '+(800+i*15)+' 622"/>').join('')+'</g><g font-family="Arial, sans-serif" fill="#dbe7f0"><text x="58" y="104" font-size="34" font-weight="600" letter-spacing="4">CONTACTLESS</text><text x="58" y="525" font-size="36" letter-spacing="7">•••• 8241</text><text x="935" y="548" text-anchor="end" font-size="96" font-weight="800" font-style="italic">VISA</text></g><path d="M50 586H950" stroke="#90b4c5" stroke-opacity=".35" stroke-width="2"/>',1000,622);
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
 const link=Math.max(active,handoff*.75),phase=(frame*.017)%1;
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
  <Solid size={[.046,.23,.068]} position={[1.419,-.93+phase*1.14,.19]} color={CYAN} alpha={a*handoff*Math.sin(Math.PI*phase)} lit/>
  <Solid size={[.045,.23,.068]} position={[1.419,.28-phase*1.14,.19]} color={GREEN} alpha={a*handoff*Math.sin(Math.PI*phase)} lit/>
 </Part>;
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
  <MachinedHousing size={[11.56,3.56,.50]} position={[0,-.18,-.34]} color={GRAPHITE} alpha={a}/>
  <MachinedHousing size={[11.42,3.42,.16]} position={[0,-.18,.01]} color={BEVEL} alpha={a}/>
  <MachinedHousing size={[11.21,3.22,.10]} position={[0,-.18,.16]} color="#142635" alpha={a} metalness={.23}/>
  {[-3.97,0,3.97].map((x,i)=><group key={i} position={[x,-.06,.28]}>
   <MachinedHousing size={[2.24,2.12,.16]} position={[0,0,0]} color="#263c4b" alpha={a}/>
   {Array.from({length:7},(_,j)=><React.Fragment key={j}><Solid size={[.10,.15,.13]} position={[-.84+j*.28,-1.12,-.005]} color="#738996" alpha={a}/><Solid size={[.10,.15,.13]} position={[-.84+j*.28,1.12,-.005]} color="#738996" alpha={a}/></React.Fragment>)}
  </group>)}
  <group position={[-3.97,-.06,.42]}>
   <MachinedHousing size={[1.76,1.52,.19]} position={[0,0,0]} color="#152a3a" alpha={a} metalness={.45}/>
   {Array.from({length:8},(_,i)=><Solid key={i} size={[.13,.91,.032]} position={[-.60+i*.17,0,.132]} color={CYAN} alpha={a*(.25+.72*Math.sin(frame*.12-i*.68)**2)} lit/>)}
  </group>
  <group position={[0,-.06,.42]}>
   <MachinedHousing size={[1.82,1.56,.17]} position={[0,0,0]} color="#101c27" alpha={a}/>
   <MachinedHousing size={[.70,.96,.19]} position={[-.40*split,0,.17]} color="#4b6674" alpha={a}/>
   <MachinedHousing size={[.70,.96,.19]} position={[.40*split,0,.39-.22*split]} color="#587582" alpha={a}/>
   <Solid size={[.035,.85,.025]} position={[0,0,.52]} color={CYAN} alpha={a*(1-split)*(.35+.65*Math.sin(frame*.12)**2)} lit/>
   <Solid size={[.37,.038,.03]} position={[-.40*split,-.34,.51]} color={CYAN} alpha={a*split} lit/>
   <Solid size={[.37,.038,.03]} position={[.40*split,-.34,.51]} color={CYAN} alpha={a*split} lit/>
  </group>
  <group position={[3.97,-.06,.42]}>
   <MachinedHousing size={[1.78,1.52,.18]} position={[0,0,0]} color="#142735" alpha={a}/>
   <MachinedHousing size={[1.18,1.07,.23]} position={[0,0,.18]} color="#405463" alpha={a}/>
   {Array.from({length:5},(_,i)=><Solid key={i} size={[.15,.66,.03]} position={[-.36+i*.18,0,.326]} color={output>.8?CORAL:'#597381'} alpha={a*(.45+.55*derive*Math.sin(frame*.11+i*.5)**2)} lit/>)}
  </group>
  <Rail3D from={[-2.83,-.06,.50]} to={[-1.15,-.06,.50]} frame={frame} alpha={a*(.30+.7*split)}/>
  <Rail3D from={[1.15,-.06,.50]} to={[2.83,-.06,.50]} frame={frame} alpha={a*derive} color={CORAL}/>
  {[-2.00,2.00].map((x,i)=><Solid key={x} size={[.09,.38,.07]} position={[x,.78,.26]} color={i===0?CYAN:CORAL} alpha={a*(i===0?1:derive)} lit/>)}
 </Part>;
}
function CryptoDisplay({pose,camera,keys}:{pose:V4Pose;camera:OrthographicCamera;keys:number}){
 const {split,derive,output}=recoveryStages(keys);
 return <Face pose={pose} camera={camera} z={.78}>
  <Txt x={-3.97} y={-1.42} size={.30} color={CYAN} weight={760}>PUBLIC KEY</Txt>
  <Txt x={0} y={-1.42} size={.30} color={CYAN} weight={760}>FACTOR MODULUS</Txt>
  <Txt x={3.97} y={-1.42} size={.30} color={output>.8?CORAL:MUTED} weight={760}>PRIVATE KEY</Txt>
  <Txt x={-3.97} y={1.43} size={.36}>n, e</Txt>
  <g opacity={1-split}><Txt y={1.43} size={.34}>Find p and q</Txt></g>
  <g opacity={split}><Txt y={1.43} size={.39}>n = p × q</Txt><Txt y={1.78} size={.25} color={MUTED}>φ(n) = (p − 1)(q − 1)</Txt></g>
  <g opacity={1-derive}><Txt x={3.97} y={1.43} size={.33} color={MUTED}>Unknown</Txt></g>
  <g opacity={derive}><Txt x={3.97} y={1.43} size={.39} color={CORAL}>d = e⁻¹ mod φ(n)</Txt></g>
  <Txt y={-2.14} size={.27} color={AMBER}>ILLUSTRATIVE RSA RECOVERY · ASSUMED BREAK</Txt>
 </Face>;
}
function Infrastructure({pose,frame}:{pose:V4Pose;frame:number}){
 const a=pose.alpha;
 return <Part pose={pose}>
  <MachinedHousing size={[5.88,1.94,.16]} position={[0,-1.86,-.18]} rotation={[-Math.PI/2,0,0]} color={BEVEL} alpha={a}/>
  {[-2.54,2.54].map(x=><MachinedHousing key={x} size={[.24,3.30,1.55]} position={[x,-.04,-.20]} color="#455b69" alpha={a}/>)}
  <MachinedHousing size={[5.52,.18,1.64]} position={[0,1.68,-.16]} color="#667683" alpha={a}/>
  {Array.from({length:3},(_,i)=>{const r=ease((a-i*.14)/.65),y=1.02-i*1.09-.12*(1-r),op=a*r;return <group key={i} position={[0,y,0]} scale={[.88+.12*r,.9+.1*r,1]}>
   <MachinedHousing size={[4.77,.91,1.18]} position={[0,0,-.16]} color={GRAPHITE} alpha={op}/>
   <MachinedHousing size={[4.65,.78,.12]} position={[0,0,.47]} color={BEVEL} alpha={op}/>
   <MachinedHousing size={[4.49,.63,.06]} position={[0,0,.56]} color="#101c27" alpha={op} metalness={.25}/>
   {Array.from({length:8},(_,j)=><Solid key={j} size={[.07,.43,.045]} position={[-2.03+j*.14,0,.62]} color="#456071" alpha={op}/>)}
   {Array.from({length:3},(_,j)=><group key={j} position={[-.69+j*.62,0,.64]}>
    <MachinedHousing size={[.49,.40,.09]} position={[0,0,0]} color="#334b5e" alpha={op} metalness={.55}/>
    <Solid size={[.27,.035,.025]} position={[0,-.12,.068]} color={CYAN} alpha={op*(.22+.78*Math.sin(frame*.12-j*.7-i*.8)**2)} lit/>
   </group>)}
   <MachinedHousing size={[1.11,.45,.065]} position={[1.57,0,.65]} color="#1c3243" alpha={op}/>
   {Array.from({length:5},(_,j)=><Solid key={j} size={[.13,.14,.035]} position={[1.17+j*.19,0,.707]} color={i===2?GREEN:CYAN} alpha={op*(.20+.80*Math.sin(frame*.16-j*.85-i*.65)**2)} lit/>)}
   <Rail3D from={[-1.0,-.22,.72]} to={[2.08,-.22,.72]} frame={frame+i*13} alpha={op*.78} color={i===2?GREEN:CYAN} reverse={i===2}/>
  </group>;})}
  <Rail3D from={[-2.72,-1.18,.80]} to={[-2.72,1.16,.80]} frame={frame} alpha={a*.86}/>
  <Rail3D from={[2.72,1.16,.80]} to={[2.72,-1.18,.80]} frame={frame} alpha={a*.78} color={GREEN}/>
  {[1.02,-.07,-1.16].map(y=><React.Fragment key={y}><Rail3D from={[-2.72,y,.80]} to={[-2.23,y,.73]} frame={frame} alpha={a*.7}/><Rail3D from={[2.23,y,.73]} to={[2.72,y,.80]} frame={frame} alpha={a*.7} color={GREEN}/></React.Fragment>)}
 </Part>;
}
export function PaymentHardware3D({frame,state}:{frame:number;state:Motion}){
 const layout=physicalLayout(frame,state),{cup,card,terminal,rsa,rack}=layout;
 const camera=cameraFor(layout.camera);
 const cardMatrix=poseMatrix(card),termMatrix=poseMatrix(terminal),rackMatrix=poseMatrix(rack);
 const local=(m:Matrix4,p:V4Vec):V4Vec=>new Vector3(...p).applyMatrix4(m).toArray();
 const requestFrom=local(termMatrix,[1.43,-.22,.25]),requestTo=local(rackMatrix,[-2.72,.12,.80]);
 const nearFrom=local(cardMatrix,[1.72,0,.10]),nearTo=local(termMatrix,[-1.34,-1.52,.55]);
 return <>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[4.9,3.55,22],zoom:114,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <ATCameraRigV4 spec={layout.camera}/>
   <ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
   <Ground pose={cup} r={1.18} bottom={-.10}/><Ground pose={terminal} r={1.58} bottom={-2.50}/><Ground pose={rsa} r={5.7} bottom={-2.02}/><Ground pose={rack} r={2.8} bottom={-1.98}/>
   <Cup pose={cup} frame={frame}/><Suspense fallback={null}><Card pose={card} reader={layout.reader}/><Terminal pose={terminal} reader={layout.reader} tap={state.tap} verdict={state.verdict} frame={frame} handoff={layout.handoff}/></Suspense>
   <Rail3D from={nearFrom} to={nearTo} frame={frame} alpha={layout.flow*.88}/>
   <CryptoEngine pose={rsa} frame={frame} keys={state.keys}/>
   <Infrastructure pose={rack} frame={frame}/>
   <Rail3D from={requestFrom} to={requestTo} frame={frame} alpha={layout.handoff}/>
   <Rail3D from={[requestFrom[0],requestFrom[1]-.18,requestFrom[2]]} to={[requestTo[0],requestTo[1]-.18,requestTo[2]]} frame={frame} alpha={layout.handoff*.8} color={GREEN} reverse/>
  </ThreeCanvas>
  <svg width="1920" height="1080" viewBox="0 0 1920 1080" style={{position:'absolute',inset:0,fontFamily:AT_FONT,pointerEvents:'none'}}>
   <CryptoDisplay pose={rsa} camera={camera} keys={state.keys}/>
   <Face pose={rack} camera={camera} z={.85}><Txt y={2.24} size={.34} weight={730}>Payment infrastructure</Txt></Face>
  </svg>
 </>;
}
