import React,{Suspense,useLayoutEffect} from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {useThree} from '@react-three/fiber';
import {OrthographicCamera,Vector3,Quaternion} from 'three';
import {ATBackground,AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {atGlossaryCardOpacity} from '../../components/architectural-thinking/ATReadableTermCardPolicy.mjs';
import {ATConsoleV2,MachinedHousing} from './PremiumConsole';
import {ATOriginStorageV1,ATEdgeCacheV1,Rail,FileToken} from './PremiumCache';
import {lerp,clamp,ORIGIN_PORT} from './Shot04State';
import {mix,C,SERVICE,CACHE,GATE,gateIn,gateOut,cachePort,clientPort,deniedPort} from './Shot05State';
import {keySlot,keyIn,keyOut} from './Shot06State';
import {shot08State,validateShot08,PREVIEW,REGION_A,REGION_B,REGION_C,ENDPOINT,MRAP_TITLE,MRAP_BODY,REPLICATION_TITLE,REPLICATION_BODY} from './Shot08State';
import type {Shot08Props} from './Shot08State';
import type {V3} from './Shot03State';
const CYAN='#81D6E8',GREEN='#85D4A7',AMBER='#EDB65C',VIOLET='#BAA2F3',RED='#E57978',WHITE='#E4EBF2',ORANGE='#F28C38';
const REQUEST='#91CFE3',CONTROL=AMBER,AUTHORIZED=GREEN,BLOCKED=RED;
const FLOW_LEGEND=[['Request',REQUEST]] as const;
type Pose={lookX:number;zoom:number;wide:number;handoff:number;offsetY?:number};
function configure(cam:OrthographicCamera,p:Pose){const high=p.wide*(1-p.handoff);cam.position.set(p.lookX+lerp(4.9,1.8,high),lerp(5.1,28,high)+(p.offsetY??0),lerp(22,20,high));cam.zoom=p.zoom;cam.lookAt(p.lookX,1.65+(p.offsetY??0),0);cam.updateProjectionMatrix();cam.updateMatrixWorld();}
function Camera({pose}:{pose:Pose}){const {camera}=useThree();useLayoutEffect(()=>configure(camera as OrthographicCamera,pose),[camera,pose.lookX,pose.zoom,pose.wide,pose.handoff,pose.offsetY]);return null;}
function Label({at,pose,children,opacity=1,color=WHITE,size=29,lift=0}:{at:V3;pose:Pose;children:React.ReactNode;opacity?:number;color?:string;size?:number;lift?:number}){const cam=new OrthographicCamera(-960,960,540,-540,.1,100);configure(cam,pose);const v=new Vector3(...at).project(cam);return <div style={{position:'absolute',left:960*(1+v.x),top:540*(1-v.y)-lift,transform:'translate(-50%,-50%)',opacity,color,fontSize:size,fontWeight:700,whiteSpace:'nowrap',textShadow:'0 2px 6px #07101b'}}>{children}</div>;}
function ModuleTag({at,pose,children,accent=WHITE,opacity=1,dx=0,dy=0,width=220}:{at:V3;pose:Pose;children:React.ReactNode;accent?:string;opacity?:number;dx?:number;dy?:number;width?:number}){
 const cam=new OrthographicCamera(-960,960,540,-540,.1,100);configure(cam,pose);const v=new Vector3(...at).project(cam);
 return <div style={{position:'absolute',left:960*(1+v.x)+dx,top:540*(1-v.y)+dy,transform:'translateY(-50%)',opacity,width,height:44,boxSizing:'border-box',display:'flex',alignItems:'center',gap:12,padding:'0 13px',border:'1px solid #354858',borderLeft:'3px solid '+accent,borderRadius:6,background:'linear-gradient(100deg,#152532f5,#0d1926f0)',fontSize:23,fontWeight:550,letterSpacing:'.005em',color:WHITE,whiteSpace:'nowrap',boxShadow:'0 5px 16px #050c1640'}}>{children}</div>;
}
function FlowLegend({opacity}:{opacity:number}){
 return <div style={{position:'absolute',right:88,top:44,width:180,height:44,boxSizing:'border-box',display:'flex',alignItems:'center',justifyContent:'space-between',gap:12,padding:'0 16px',background:'#0d1926e8',border:'1px solid #263a4b',borderRadius:7,opacity}}>{FLOW_LEGEND.map(([label,color])=><div key={label} style={{display:'flex',alignItems:'center',gap:8,whiteSpace:'nowrap',fontSize:24,fontWeight:500,letterSpacing:'0',color:'#cbd8e2'}}><span style={{width:22,height:4,borderRadius:2,background:color,boxShadow:'0 0 7px '+color+'55'}}/>{label}</div>)}</div>;
}
function DeviceName({name,state,color,opacity}:{name:string;state:string;color:string;opacity:number}){
 return <span style={{display:'inline-flex',alignItems:'center',gap:12,padding:'7px 12px',background:'#0c1826e8',border:'1px solid #304353',borderRadius:7,fontSize:26,fontWeight:550,letterSpacing:0}}>{name}<span style={{display:'inline-flex',alignItems:'center',gap:7,color,opacity,fontSize:23,fontWeight:500}}><span style={{width:7,height:7,borderRadius:'50%',background:color}}/>{state}</span></span>;
}
function Term({title,body,opacity}:{title:string;body:string;opacity:number}){return <div style={{position:'absolute',left:'50%',bottom:38,transform:'translateX(-50%)',opacity,maxWidth:1720,width:'max-content',display:'flex',alignItems:'center',gap:28,border:'2px solid '+ORANGE,borderRadius:14,background:'#111c29',padding:'12px 26px'}}><div style={{flexShrink:0}}><div style={{fontSize:21,color:ORANGE,letterSpacing:2}}>TERM</div><div style={{fontSize:34,color:'#ffb76a'}}>{title}</div></div><div style={{fontSize:30}}>{body}</div></div>;}
function Led({at,color}:{at:V3;color:string}){return <mesh position={at}><boxGeometry args={[.13,.052,.045]}/><meshBasicMaterial color={color}/></mesh>;}
function Link({from,to,color=CYAN,opacity=1}:{from:V3;to:V3;color?:string;opacity?:number}){
 const delta=new Vector3(...to).sub(new Vector3(...from));const center=mix(from,to,.5);
 const q=new Quaternion().setFromUnitVectors(new Vector3(1,0,0),delta.clone().normalize());
 return <mesh position={center} quaternion={q}><boxGeometry args={[delta.length(),.035,.04]}/><meshBasicMaterial color={color} transparent opacity={opacity}/></mesh>;
}
function Proof({at,scale=1,color=GREEN}:{at:V3;scale?:number;color?:string}){return <group position={at} scale={scale}>
 <MachinedHousing size={[.76,.94,.13]} position={[0,0,0]} color="#375268" metalness={.5}/>
 <MachinedHousing size={[.64,.8,.04]} position={[0,0,.085]} color="#102633"/>
 <mesh position={[0,.18,.13]}><torusGeometry args={[.15,.035,8,24,Math.PI]}/><meshBasicMaterial color={color}/></mesh>
 <MachinedHousing size={[.37,.29,.08]} position={[0,-.04,.15]} color={color} metalness={.28}/>
 <mesh position={[0,-.05,.21]}><circleGeometry args={[.038,20]}/><meshBasicMaterial color="#102633"/></mesh>
 <mesh position={[.27,-.28,.19]}><ringGeometry args={[.12,.15,28]}/><meshBasicMaterial color={AMBER}/></mesh>
 <mesh position={[.27,-.25,.20]}><boxGeometry args={[.025,.12,.02]}/><meshBasicMaterial color={AMBER}/></mesh>
 </group>;}
function ControlService({scale,query}:{scale:number;query:number}){return <group position={SERVICE} scale={Math.max(.001,scale)}>
 <MachinedHousing size={[3.8,1.8,1.65]} position={[0,0,0]} color="#475967"/>
 <MachinedHousing size={[3.54,1.53,.14]} position={[0,0,.89]} color="#142330"/>
 <Proof at={[-1.04,.05,.99]} scale={1.18} color={CYAN}/>
 {[-.4,-.08,.24].map((y,i)=><group key={i}><MachinedHousing size={[1.62,.16,.07]} position={[.58,y,.99]} color="#2b4858"/><Led at={[1.48,y,1.06]} color={query>=1?GREEN:CYAN}/></group>)}
 </group>;}
function Gate({show,allowed,denied,thirdAllowed}:{show:number;allowed:boolean;denied:boolean;thirdAllowed:boolean}){return <group position={GATE} scale={Math.max(.001,show)}>
 <MachinedHousing size={[2.05,.28,6.6]} position={[0,-.56,0]} color="#354450"/>
 {[-2.55,0,2.45].map((z,i)=><group key={i} position={[0,0,z]}><MachinedHousing size={[1.78,1.22,1.32]} position={[0,0,0]} color="#435361"/><MachinedHousing size={[1.56,1.02,.08]} position={[0,0,.71]} color="#102331"/><Proof at={[0,.08,.82]} scale={.64} color={i===0&&allowed||i===1&&thirdAllowed?GREEN:i===2&&denied?RED:AMBER}/><Led at={[.62,-.38,.8]} color={i===0&&allowed||i===1&&thirdAllowed?GREEN:i===2&&denied?RED:AMBER}/></group>)}
 </group>;}
function Flow({from,to,t,color=CYAN,proof=false}:{from:V3;to:V3;t:number;color?:string;proof?:boolean}){
 if(t<=0||t>=1)return null;const p=mix(from,to,t);const at:V3=[p[0],p[1]+.28,p[2]];
 return proof?<Proof at={at} color={color} scale={.75}/>:<FileToken position={at} color={color} scale={.66}/>;
}
function Stop({at,show}:{at:V3;show:number}){return <group position={[at[0],.55,at[2]]} scale={Math.max(.001,show)}>
 <mesh><torusGeometry args={[.42,.065,8,32]}/><meshBasicMaterial color={RED}/></mesh>
 {[-1,1].map(r=><mesh key={r} rotation={[0,0,r*Math.PI/4]}><boxGeometry args={[.58,.075,.05]}/><meshBasicMaterial color={RED}/></mesh>)}
 </group>;}
function IdentitySlot({at,show,accent=CYAN,active=false}:{at:V3;show:number;accent?:string;active?:boolean}){
 return <group position={at} scale={[Math.max(.001,show),Math.max(.001,show*.76),Math.max(.001,show*.60)]}>
  <MachinedHousing size={[2.06,1.52,1.85]} position={[0,0,0]} color="#405565"/>
  <MachinedHousing size={[1.89,1.32,.11]} position={[0,0,.98]} color="#102330"/>
  <MachinedHousing size={[1.56,.84,.12]} position={[0,.11,1.06]} color="#1e3341"/>
  <mesh position={[-.42,.12,1.15]}><ringGeometry args={[.13,.19,32]}/><meshBasicMaterial color={accent}/></mesh>
  {[.31,.10,-.11].map((y,i)=><mesh key={i} position={[.28,y,1.16]}><boxGeometry args={[.65-i*.10,.055,.03]}/><meshBasicMaterial color={accent} transparent opacity={active?1:.53}/></mesh>)}
  <mesh position={[0,-.52,1.08]}><boxGeometry args={[1.52,.055,.035]}/><meshBasicMaterial color={accent} transparent opacity={active?1:.25}/></mesh>
  <Led at={[-.75,-.53,1.12]} color={accent}/>
 </group>;
}
function KeyToken({at,color,scale=.65}:{at:V3;color:string;scale?:number}){
 return <group position={at} scale={scale}><MachinedHousing size={[1.02,.52,.16]} position={[0,0,0]} color="#345064"/><MachinedHousing size={[.91,.42,.045]} position={[0,0,.10]} color="#122737"/><mesh position={[-.27,0,.14]}><ringGeometry args={[.07,.10,24]}/><meshBasicMaterial color={color}/></mesh>{[0,1,2].map(i=><mesh key={i} position={[.03+i*.105,0,.15]}><boxGeometry args={[.056,.22,.025]}/><meshBasicMaterial color={color}/></mesh>)}</group>;
}
function KeyFlow({from,to,t,color=REQUEST}:{from:V3;to:V3;t:number;color?:string}){
 if(t<=0||t>=1)return null;const p=mix(from,to,t);return <KeyToken at={[p[0],p[1]+.28,p[2]]} color={color}/>;
}

type State=ReturnType<typeof shot08State>;
const REGIONS=[REGION_A,REGION_B,REGION_C];
const ROUTES:V3[][]=[
 [cachePort,[5.15,.055,-5.7],[6.05,.055,-5.7], [8.35,.055,-5.7],[8.35,.055,1.7],ORIGIN_PORT],
 [cachePort,[5.15,.055,-5.7],[6.05,.055,-5.7], [8.35,.055,-5.7],[15.95,.055,-5.7],[15.95,.055,-4.8]],
 [cachePort,[5.15,.055,-5.7],[6.05,.055,-5.7], [8.35,.055,-5.7],[8.35,.055,5.9],[15.95,.055,5.9]]
];
const COPY_ROUTES:V3[][]=[
 [[12.12,.055,1.2],[20.15,.055,1.2],[20.15,.055,-4.8],[18.82,.055,-4.8]],
 [[12.12,.055,1.2],[20.15,.055,1.2],[20.15,.055,5.9],[18.82,.055,5.9]]
];
function sampled(points:V3[],t:number):V3{
 const lengths=points.slice(1).map((b,i)=>Math.hypot(b[0]-points[i][0],b[2]-points[i][2]));
 let remaining=clamp(t)*lengths.reduce((sum,n)=>sum+n,0);
 for(let i=0;i<lengths.length;i++){if(remaining<=lengths[i]||i===lengths.length-1)return mix(points[i],points[i+1],clamp(remaining/Math.max(.001,lengths[i])));remaining-=lengths[i];}
 return points[points.length-1];
}
function Route({points,alpha,color}:{points:V3[];alpha:number;color:string}){
 return <>{points.slice(1).map((to,i)=><Rail key={i} from={points[i]} to={to} opacity={alpha} color={color}/>)}</>;
}
function Endpoint({show}:{show:number}){
 return <group position={ENDPOINT} scale={Math.max(.001,show)}>
  <MachinedHousing size={[2.28,1.02,1.55]} position={[0,0,0]} color="#3a5463" metalness={.5}/>
  <MachinedHousing size={[2.06,.83,.08]} position={[0,0,.81]} color="#102431"/>
  <mesh position={[-.58,0,.89]}><ringGeometry args={[.21,.26,40]}/><meshBasicMaterial color={REQUEST}/></mesh>
  {[-.095,.095].map(y=><mesh key={y} position={[-.58,y,.9]}><boxGeometry args={[.32,.025,.02]}/><meshBasicMaterial color={REQUEST}/></mesh>)}
  <mesh position={[-.58,0,.9]}><boxGeometry args={[.025,.42,.02]}/><meshBasicMaterial color={REQUEST}/></mesh>
  {[-.12,.12].map(y=><group key={y}><MachinedHousing size={[.76,.08,.04]} position={[.32,y,.9]} color="#536d7c"/><Led at={[.83,y,.93]} color={REQUEST}/></group>)}
 </group>;
}
function RegionStorage({index,show,s}:{index:number;show:number;s:State}){
 const at=REGIONS[index],copied=s.copied[index],ready=s.ready[index];
 return <group position={[at[0]-REGION_A[0],at[1]-REGION_A[1],at[2]-REGION_A[2]]}>
  <ATOriginStorageV1 reveal={show}/>
  {s.patch>.005&&copied&&<group position={[REGION_A[0]+.72,REGION_A[1]+.5,REGION_A[2]+1.49]} scale={Math.max(.001,show)}>
   <FileToken position={[0,0,0]} color={ready?AUTHORIZED:VIOLET} scale={.88}/>
   {ready&&<Led at={[.42,-.33,0]} color={AUTHORIZED}/>}
  </group>}
 </group>;
}
function RegionStatus({index,s}:{index:number;s:State}){
 const at=REGIONS[index],copied=s.copied[index],ready=s.ready[index],checking=copied&&s.checks[index]>0&&!ready;
 const waiting=s.patch>.005&&!copied,copying=index>0&&waiting&&s.copies[index]>0;
 const status=ready?'Ready':checking?'Checking':copied?(index===0?'Uploaded':'Copied'):copying?'Copying':waiting?(index===0?'Uploading':'Not copied'):'Available';
 const color=ready?AUTHORIZED:checking||copying?CONTROL:copied?VIOLET:waiting?'#aabac7':AUTHORIZED;
 return <Label at={[at[0],3.2,at[2]]} pose={s.pose} opacity={s.overview} lift={76} size={26}>
  <div style={{width:224,padding:'8px 13px',boxSizing:'border-box',border:'1px solid #354858',borderLeft:'3px solid '+color,background:'linear-gradient(110deg,#142532f7,#0d1926f2)',borderRadius:7,boxShadow:'0 4px 12px #050c1640'}}>
   <div style={{fontWeight:650,marginBottom:s.patch>.005?6:0}}>Region {['A','B','C'][index]}</div>
   {s.patch>.005?<><div style={{fontSize:20,color:'#8ec7a6',display:'flex',justifyContent:'space-between',gap:12}}><span>v1.0</span><span>Retained</span></div><div style={{fontSize:20,color,display:'flex',justifyContent:'space-between',gap:12,marginTop:4}}><span>v1.1</span><span>{status}</span></div></>:<div style={{fontSize:20,color:AUTHORIZED}}>v1.0 · Available</div>}
  </div>
 </Label>;
}
function RegionLegend({s}:{s:State}){
 const entries=s.replication>.005?[['Request',REQUEST],['Replication',CONTROL]]:[['Request',REQUEST]];
 return <div style={{position:'absolute',right:88,top:44,display:'flex',gap:20,padding:'10px 15px',background:'#0d1926e8',border:'1px solid #263a4b',borderRadius:7,opacity:s.overview*(1-s.oldReplay)}}>
 {entries.map(([label,color])=><span key={label} style={{display:'inline-flex',gap:9,alignItems:'center',color:'#cbd8e2',fontSize:24,fontWeight:500,whiteSpace:'nowrap'}}><span style={{width:25,height:4,background:color,borderRadius:2}}/>{label}</span>)}</div>;
}
function ReleaseManifest({s}:{s:State}){
 const opacity=s.identity;
 return <div style={{position:'absolute',left:112,top:122,opacity,boxSizing:'border-box',width:420,border:'1px solid #354858',borderLeft:'3px solid '+(s.published?AUTHORIZED:CONTROL),borderRadius:9,padding:'15px 20px',background:'linear-gradient(115deg,#182935,#0e1b28)',boxShadow:'0 8px 22px #050b1540'}}>
 <div style={{display:'flex',justifyContent:'space-between',alignItems:'center',gap:12}}><span style={{fontSize:25,color:'#afc0cc'}}>Release manifest</span><span style={{fontSize:38,color:s.published?AUTHORIZED:WHITE,fontWeight:650}}>v{s.manifestVersion}</span></div>
 <div style={{display:'flex',justifyContent:'space-between',fontSize:22,color:s.published?AUTHORIZED:CONTROL,marginTop:9}}><span>{s.published?'Published':s.allReady?'Ready to publish':'New release held'}</span><span>{s.ready.filter(Boolean).length} / 3 ready</span></div>
 <div style={{display:'flex',gap:6,marginTop:14}}>{s.ready.map((v,i)=><span key={i} style={{height:6,flex:1,borderRadius:3,background:v?AUTHORIZED:'#3b4e60'}}/>)}</div>
 </div>;
}
export const Shot08GeneratedScene:React.FC<Shot08Props>=p=>{
 const frame=useCurrentFrame(),config=useVideoConfig();
 if(config.width!==1920||config.height!==1080||config.fps!==30||config.durationInFrames!==p.durationInFrames)throw Error('SHOT08_FORMAT');
 validateShot08(p,p.previewOnly===false);
 const s=shot08State(frame,p),pose=s.pose,a=s.prior.prior.aPos,port=clientPort(a);
 const serviceIn:V3=[SERVICE[0]-1.9,SERVICE[1],SERVICE[2]],serviceOut:V3=[SERVICE[0]+1.9,SERVICE[1],SERVICE[2]];
 const c=p.cueFrames,requestAt=sampled(ROUTES[s.routeRegion],s.routeT),mrapTerm=atGlossaryCardOpacity(frame,c.SHOT08_E02,c.SHOT08_E04),copyTerm=atGlossaryCardOpacity(frame,c.SHOT08_E07,c.SHOT08_E09);
 return <ATBackground><AbsoluteFill style={{fontFamily:AT_FONT,color:WHITE,fontWeight:600,letterSpacing:'-.025em'}}>
 <AbsoluteFill style={{background:'radial-gradient(ellipse at 38% 62%,#12283a80 0%,transparent 65%)'}}/>
 <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[6,5,22],zoom:pose.zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
 <Camera pose={pose}/><ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
 <Suspense fallback={null}><ATConsoleV2 position={a} progress={1} storage={0} scale={.73}/></Suspense>
 <group position={[CACHE[0]-4.8,CACHE[1]-1.06,CACHE[2]-1.2]}><ATEdgeCacheV1 reveal={1} hit={true} miss={false} demand={false} prewarm={true} prewarmT={1}/></group>
 <ControlService scale={1} query={1}/><Gate show={1} allowed denied thirdAllowed/>
 <Link from={port} to={serviceIn} opacity={.20} color={CONTROL}/><Link from={serviceOut} to={port} opacity={.14} color={GREEN}/>
 <Proof at={[gateIn(0)[0]-.36,.68,gateIn(0)[2]]} scale={.6}/><Proof at={[gateIn(2)[0]-.36,.68,gateIn(2)[2]]} scale={.6}/>
 <IdentitySlot at={keySlot(0)} show={1} accent={AUTHORIZED} active/><IdentitySlot at={keySlot(2)} show={1} accent={VIOLET} active/>
 <Rail from={port} to={gateIn(0)} opacity={.85} color={REQUEST}/><Rail from={gateOut(0)} to={keyIn(0)} opacity={.50} color={REQUEST}/><Rail from={keyOut(0)} to={cachePort} opacity={.35} color={REQUEST}/>
 <RegionStorage index={0} show={1} s={s}/>
 {s.reveal>.005&&<><RegionStorage index={1} show={s.reveal} s={s}/><RegionStorage index={2} show={s.reveal} s={s}/><Endpoint show={s.reveal}/></>}
 {s.reveal<.999&&<Rail from={cachePort} to={ORIGIN_PORT} opacity={.85*(1-s.reveal)} color={REQUEST}/>}
 {s.oldReplay>.005&&<KeyToken at={[ORIGIN_PORT[0],.48,ORIGIN_PORT[2]]} color={REQUEST} scale={.65*s.oldReplay}/>}
 {s.reveal>.005&&ROUTES.map((points,i)=><Route key={i} points={points} alpha={s.reveal*(s.routeRegion===i&&s.routeActive?.87:.22)} color={REQUEST}/>)}
 {s.routeActive&&s.reveal>.005&&<KeyToken at={[requestAt[0],.48,requestAt[2]]} color={REQUEST}/>}
 {s.replication>.005&&COPY_ROUTES.map((points,i)=><Route key={i} points={points} alpha={s.replication*(s.copies[i+1]>0&&s.copies[i+1]<1?.9:.30)} color={CONTROL}/>)}
 {COPY_ROUTES.map((points,i)=>{const t=s.copies[i+1];if(t<=0||t>=1)return null;const at=sampled(points,t);return <FileToken key={i} position={[at[0],.52,at[2]]} color={CONTROL} scale={.83}/>;})}
 </ThreeCanvas>
 <div style={{position:'absolute',left:112,top:65,fontSize:26,color:'#a8bdcd',opacity:1-s.oldReplay*.4}}>REFERENCE ARCHITECTURE · Not Rockstar’s private configuration</div>
 {s.oldReplay>.005&&<><FlowLegend opacity={s.oldReplay}/><Label at={[10.7,3.2,1.2]} pose={pose} lift={76} opacity={s.oldReplay}><DeviceName name="Origin" state="Last miss" color={REQUEST} opacity={1}/></Label><div style={{position:'absolute',right:88,top:134,opacity:s.oldReplay,width:680,textAlign:'right',boxSizing:'border-box',padding:'0 0 0 20px'}}><div style={{fontSize:24,color:REQUEST}}>Last miss · replay</div><div style={{fontSize:46,fontWeight:650,marginTop:8}}>Right chunk. Right version.</div><div style={{display:'inline-flex',alignItems:'center',gap:9,fontSize:24,color:AUTHORIZED,marginTop:10}}><span style={{width:8,height:8,borderRadius:'50%',background:AUTHORIZED}}/>200 / 200 verified</div></div></>}
 {s.overview>.005&&<><RegionLegend s={s}/><Label at={[ENDPOINT[0],1.45,ENDPOINT[2]]} pose={pose} lift={61} opacity={s.overview} size={26}><DeviceName name="Global endpoint" state="S3 MRAP" color={REQUEST} opacity={1}/></Label>{REGIONS.map((_,i)=><RegionStatus key={i} index={i} s={s}/>)}</>}
 {s.identity>.005&&<ReleaseManifest s={s}/>}
 {s.separate>.005&&s.identity<.999&&<div style={{position:'absolute',left:112,top:122,opacity:s.separate*(1-s.identity),padding:'12px 18px',borderLeft:'3px solid '+CONTROL,background:'#14222ee8',borderRadius:6,fontSize:29,maxWidth:475}}>One address ≠ one instant copy</div>}
 {s.conclusion>.005&&<div style={{position:'absolute',left:112,bottom:112,width:540,opacity:s.conclusion,display:'flex',flexDirection:'column',gap:15}}><div style={{borderLeft:'3px solid '+REQUEST,padding:'8px 14px',background:'#12212ee8',borderRadius:5,fontSize:29}}>Routing · Where to send</div>{s.readinessContrast>.005&&<div style={{borderLeft:'3px solid '+AUTHORIZED,padding:'8px 14px',background:'#12212ee8',borderRadius:5,fontSize:29,opacity:s.readinessContrast}}>Release readiness · Right version</div>}</div>}
 {mrapTerm>0&&<Term title={MRAP_TITLE} body={MRAP_BODY} opacity={mrapTerm}/>}
 {copyTerm>0&&<Term title={REPLICATION_TITLE} body={REPLICATION_BODY} opacity={copyTerm}/>}
 {frame===0&&p.previousLastFrameDataUri&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080}}/>}
 </AbsoluteFill></ATBackground>;
};
export const Ep005Shot08PreviewProps=PREVIEW;
