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
import {shot07State,validateShot07,PREVIEW,manifestCardStart,manifestEnd,CHUNK_TITLE,CHUNK_BODY,MANIFEST_TITLE,MANIFEST_BODY} from './Shot07State';
import type {Shot07Props} from './Shot07State';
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
type State=ReturnType<typeof shot07State>;
function StorageCutaway({s}:{s:State}){
 const highlight=s.check>0&&s.check<1?197:-1;
 const cells=Array.from({length:200},(_,i)=>{const t=i>=198?s.transfers[i-198]:null;const stage=t?.stage??'verified';const color=stage==='verified'?AUTHORIZED:stage==='checking'?CONTROL:stage==='fetching'?REQUEST:'#526478';const selected=i===highlight;return <div key={i} style={{height:32,boxSizing:'border-box',border:'1px solid '+(selected?CONTROL:color+'90'),borderRadius:4,background:stage==='verified'?'linear-gradient(145deg,#305f51,#1b3d39)':stage==='checking'?'linear-gradient(145deg,#70552f,#2e3540)':stage==='fetching'?'linear-gradient(145deg,#275b70,#183544)':'#101d2a',boxShadow:stage==='verified'?'inset 0 2px 0 #91d4ab33,0 2px 1px #050c16':selected?'0 0 8px '+CONTROL:'none',display:'flex',alignItems:'center',justifyContent:'center',color,fontSize:15,fontWeight:700}}>{stage==='verified'?'✓':stage==='checking'?'…':stage==='fetching'?'↓':'–'}</div>;});
 return <div style={{position:'absolute',left:936,top:282,width:880,opacity:s.cutaway,boxSizing:'border-box',padding:'19px 24px',border:'1px solid #3b5365',borderRadius:12,background:'linear-gradient(135deg,#182936,#0d1826)',boxShadow:'0 24px 60px #060e1aa0'}}>
 <div style={{display:'flex',justifyContent:'space-between',alignItems:'center',marginBottom:15}}><div><div style={{fontSize:24,color:'#a6bbc9'}}>Console storage</div><div style={{fontSize:35,marginTop:4,fontWeight:600}}>200 chunks <span style={{fontSize:24,color:'#9bb8c9'}}>· 1 GB each</span></div></div><div style={{textAlign:'right',opacity:s.retainedShown?1:0}}><div style={{fontSize:44,fontWeight:650,color:AUTHORIZED,fontVariantNumeric:'tabular-nums'}}>{s.verified} / 200</div><div style={{fontSize:23,color:'#a9bfce'}}>Verified</div></div></div>
 <div style={{display:'grid',gridTemplateColumns:'repeat(20,minmax(0,1fr))',gap:5,padding:12,background:'#0a1622',border:'1px solid #304554',borderRadius:8}}>{cells}</div>
 <div style={{display:'flex',justifyContent:'space-between',alignItems:'center',marginTop:16,fontSize:23}}><span style={{color:'#a9bfce'}}>001 — 200</span><span style={{color:CONTROL}}>{s.check>0&&s.check<1?'Checking chunk 198 against trusted manifest':s.resume?(s.allVerified?'All pieces verified':s.remaining+' GB remaining'):s.retainedShown?'198 GB retained':'Two missing slots'}</span></div>
 </div>;
}
function ManifestStrip({s}:{s:State}){
 const status=s.check>0&&s.check<1?'Checking digest':s.retainedShown?'Trusted expected digest':'Expected identity';
 return <div style={{position:'absolute',left:936,top:105,width:880,opacity:s.showManifest,display:'flex',alignItems:'center',gap:15,boxSizing:'border-box',padding:'15px 20px',border:'1px solid #6c5735',borderLeft:'4px solid '+CONTROL,borderRadius:8,background:'linear-gradient(125deg,#2c3037,#14212d)'}}>
 <svg width="48" height="60" viewBox="0 0 48 60"><path d="M5 2H30L43 15V57H5Z" fill="#192d3b" stroke={CONTROL} strokeWidth="2"/><path d="M30 2V15H43M12 25H35M12 33H35M12 41H28" fill="none" stroke={CONTROL} strokeWidth="2"/></svg>
 <div style={{flex:1}}><div style={{fontSize:26,fontWeight:600,color:CONTROL}}>Trusted manifest</div><div style={{display:'flex',gap:18,fontSize:23,marginTop:8,color:WHITE}}><span>ID: 198</span><span>Release: v1</span><span>Expected digest</span></div></div>
 <div style={{fontSize:22,color:CONTROL,textAlign:'right',maxWidth:170}}>{status}</div></div>;
}
function Tradeoff({s}:{s:State}){
 const blocks=(n:number,color:string)=>Array.from({length:n},(_,i)=><div key={i} style={{flex:1,height:58,border:'1px solid '+color,background:'linear-gradient(145deg,#315268,#192b3a)',borderRadius:5,boxShadow:'inset 0 3px 0 #ffffff0f'}}/>);
 return <div style={{position:'absolute',left:936,top:245,width:880,opacity:s.trade*(1-s.trace),boxSizing:'border-box',padding:28,border:'1px solid #3b5365',borderRadius:12,background:'linear-gradient(135deg,#182936,#0d1826)',boxShadow:'0 24px 60px #060e1aa0'}}>
 <div style={{fontSize:25,color:'#a6bbc9'}}>Same download volume</div>
 <div style={{marginTop:24,fontSize:32}}>Larger pieces</div><div style={{display:'flex',gap:7,margin:'13px 0'}}>{blocks(4,REQUEST)}</div><div style={{display:'flex',justifyContent:'space-between',fontSize:23,color:'#b9cad5'}}><span>Larger retry</span><span>Fewer requests / metadata</span></div>
 <div style={{marginTop:35,fontSize:32}}>Smaller pieces</div><div style={{display:'flex',gap:5,margin:'13px 0'}}>{blocks(16,AUTHORIZED)}</div><div style={{display:'flex',justifyContent:'space-between',fontSize:23}}><span style={{color:AUTHORIZED}}>Smaller retry</span><span style={{color:CONTROL}}>More requests / metadata</span></div>
 </div>;
}
function ManifestObject({at,show}:{at:V3;show:number}){return <group position={at} scale={Math.max(.001,show)}><MachinedHousing size={[1.45,1.9,.18]} position={[0,0,0]} color="#455665"/><MachinedHousing size={[1.29,1.74,.07]} position={[0,0,.13]} color="#172934"/>{[.48,.21,-.06,-.33].map((y,i)=><mesh key={i} position={[-.08,y,.19]}><boxGeometry args={[.83-i*.05,.065,.03]}/><meshBasicMaterial color={CONTROL}/></mesh>)}<mesh position={[.42,-.57,.20]}><ringGeometry args={[.13,.19,32]}/><meshBasicMaterial color={AUTHORIZED}/></mesh></group>;}
function ChunkFlow({from,to,t,color=REQUEST}:{from:V3;to:V3;t:number;color?:string}){if(t<=0||t>=1)return null;const p=mix(from,to,t);return <FileToken position={[p[0],p[1]+.35,p[2]]} scale={.74} color={color}/>;}
export const Shot07GeneratedScene:React.FC<Shot07Props>=p=>{
 const frame=useCurrentFrame(),config=useVideoConfig();if(config.width!==1920||config.height!==1080||config.fps!==30||config.durationInFrames!==p.durationInFrames)throw Error('SHOT07_FORMAT');validateShot07(p,p.previewOnly===false);
 const s=shot07State(frame,p),pose=s.pose,a=s.prior.aPos,b=s.prior.bPos,c=s.prior.cPos,port=clientPort(a),cPort=clientPort(c),bPort=clientPort(b);
 const serviceIn:V3=[SERVICE[0]-1.9,SERVICE[1],SERVICE[2]],serviceOut:V3=[SERVICE[0]+1.9,SERVICE[1],SERVICE[2]],manifestAt:V3=[a[0]-3.8,.95,a[2]+1.4];
 const focus=s.focus,opening=1-focus,secondary=lerp(1,.001,focus)*(1-s.trace),world=1-s.cutaway*.77-s.trade*(1-s.trace)*.65;
 const chunkTerm=atGlossaryCardOpacity(frame,p.termStartFrame,manifestCardStart(p)),manifestTerm=atGlossaryCardOpacity(frame,manifestCardStart(p),manifestEnd(p));
 const linkColor=s.outage?BLOCKED:s.resume?REQUEST:AUTHORIZED;
 const pathAlpha=lerp(.68,.85,focus)*(1-s.cutaway*.38);
 const traceEnd:V3=ORIGIN_PORT;
 const hudOpacity=clamp((focus-.08)/.25)*(1-s.trace);
 return <ATBackground><AbsoluteFill style={{fontFamily:AT_FONT,color:WHITE,fontWeight:600,letterSpacing:'-.025em'}}>
 <AbsoluteFill style={{background:'radial-gradient(ellipse at 38% 62%,#12283a80 0%,transparent 65%)'}}/>
 <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[6,5,22],zoom:pose.zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
 <Camera pose={pose}/><ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
 <Suspense fallback={null}><ATConsoleV2 position={a} progress={s.progress} storage={s.grid*(1-s.trace)} scale={lerp(.53,.73,focus)}/>{secondary>.005&&<><ATConsoleV2 position={b} progress={0} storage={0} scale={.30*secondary}/><ATConsoleV2 position={c} progress={.88} storage={0} scale={.53*secondary}/></>}</Suspense>
 <group position={[CACHE[0]-4.8,CACHE[1]-1.06,CACHE[2]-1.2]}><ATEdgeCacheV1 reveal={1} hit={true} miss={false} demand={false} prewarm={true} prewarmT={1}/></group>
 <ControlService scale={1} query={1}/><Gate show={1} allowed denied thirdAllowed/>
 <Link from={port} to={serviceIn} opacity={.20*world} color={CONTROL}/><Link from={serviceOut} to={port} opacity={.14*world} color={GREEN}/>
 {opening>.005&&<><Link from={bPort} to={serviceIn} opacity={.08*opening} color={BLOCKED}/><Link from={cPort} to={serviceIn} opacity={.20*opening} color={CONTROL}/><Rail from={bPort} to={gateIn(1)} opacity={.16*opening} color={RED}/><Rail from={cPort} to={gateIn(2)} opacity={.7*opening} color={REQUEST}/><Rail from={gateIn(1)} to={deniedPort} opacity={.17*opening} color={RED}/><Stop at={deniedPort} show={.55*opening}/></>}
 <Proof at={[gateIn(0)[0]-.36,.68,gateIn(0)[2]]} scale={.6}/><Proof at={[gateIn(2)[0]-.36,.68,gateIn(2)[2]]} scale={.6}/>
 <IdentitySlot at={keySlot(0)} show={1} accent={AUTHORIZED} active/><IdentitySlot at={keySlot(2)} show={1} accent={VIOLET} active/>
 <Rail from={port} to={gateIn(0)} opacity={pathAlpha} color={linkColor}/>
 <Rail from={gateOut(0)} to={keyIn(0)} opacity={.50*world} color={REQUEST}/><Rail from={keyOut(0)} to={cachePort} opacity={.35*world} color={REQUEST}/>
 {opening>.005&&<><Rail from={gateOut(2)} to={keyIn(2)} opacity={.5*opening} color={REQUEST}/><Rail from={keyOut(2)} to={cachePort} opacity={.35*opening} color={REQUEST}/></>}
 {s.outage&&<><Rail from={port} to={mix(port,gateIn(0),.24)} opacity={.88} color={BLOCKED}/><Stop at={mix(port,gateIn(0),.24)} show={1}/></>}
 {s.showManifest>.005&&<><ManifestObject at={manifestAt} show={s.showManifest}/><Link from={[a[0]-1.8,.6,a[2]+.8]} to={manifestAt} opacity={.45*s.showManifest} color={CONTROL}/></>}
 {s.transfers.map(t=><group key={t.id}>
 {s.resume&&t.t>0&&t.t<.67&&<><KeyFlow from={port} to={gateIn(0)} t={clamp(t.request*2)} color={REQUEST}/><KeyFlow from={gateOut(0)} to={cachePort} t={clamp(t.request*2-1)} color={REQUEST}/><ChunkFlow from={cachePort} to={gateOut(0)} t={clamp(t.response*2)} color={REQUEST}/><ChunkFlow from={gateIn(0)} to={port} t={clamp(t.response*2-1)} color={REQUEST}/></>}
 {t.stage==='checking'&&<ChunkFlow from={port} to={[a[0]-1.2,.6,a[2]+1.5]} t={t.verification} color={CONTROL}/>}
 </group>)}
 {s.trace>.005&&<><ATOriginStorageV1 reveal={s.trace}/><Rail from={cachePort} to={traceEnd} opacity={s.trace*.85} color={REQUEST}/><KeyFlow from={cachePort} to={traceEnd} t={s.traceTravel} color={REQUEST}/>{s.traceTravel>=1&&<KeyToken at={[traceEnd[0],.48,traceEnd[2]]} color={REQUEST}/>}</>}
 </ThreeCanvas>
 <div style={{position:'absolute',left:112,top:65,fontSize:26,color:'#a8bdcd',opacity:1-s.trace*.4}}>REFERENCE ARCHITECTURE · Not Rockstar’s private configuration</div>
 {opening>.005&&<><Label at={[a[0],4.75*.53,a[2]]} pose={pose} lift={58} opacity={opening*.76}><DeviceName name="Player A" state="PlayStation" color={AUTHORIZED} opacity={1}/></Label><Label at={[c[0],4.75*.53,c[2]]} pose={pose} lift={58} opacity={opening}><DeviceName name="Player C" state="Xbox" color={AUTHORIZED} opacity={1}/></Label><Label at={[CACHE[0],2.7,CACHE[2]]} pose={pose} lift={96} opacity={opening}><DeviceName name="File A" state="Cached" color={AUTHORIZED} opacity={1}/></Label></>}
 {hudOpacity>.005&&<div style={{position:'absolute',left:112,top:113,opacity:hudOpacity,width:760}}>
 <div style={{fontSize:23,color:'#a9bfce'}}>200 GB example download</div><div style={{display:'flex',alignItems:'baseline',gap:18,marginTop:3}}><span style={{fontSize:68,fontWeight:650,fontVariantNumeric:'tabular-nums'}}>{s.displayPercent}%</span><span style={{fontSize:27,fontWeight:550,color:s.outage?BLOCKED:s.allVerified?AUTHORIZED:REQUEST}}>{s.outage?'Connection lost':s.allVerified?'Download verified':s.resume?'Connection restored':'Downloading'}</span></div>
 </div>}
 {s.ghost>.005&&<div style={{position:'absolute',right:88,top:120,width:390,height:126,boxSizing:'border-box',padding:'15px 20px',opacity:s.ghost,border:'1px solid #704b50',borderLeft:'3px solid '+BLOCKED,borderRadius:9,background:'linear-gradient(120deg,#26232d,#121d2a)',boxShadow:'0 10px 24px #060e1a50'}}><div style={{display:'flex',justifyContent:'space-between',alignItems:'center',gap:12}}><div><div style={{fontSize:18,color:'#a6bbc9',letterSpacing:'.06em',fontWeight:500}}>FULL RESTART?</div><div style={{fontSize:27,color:BLOCKED,marginTop:4}}>Start again?</div></div><div style={{fontSize:43,color:'#dbe3eb',fontVariantNumeric:'tabular-nums'}}>0%</div></div><div style={{height:6,background:'#41505e',marginTop:14,borderRadius:3}}/></div>}
 {s.cutaway>.005&&<StorageCutaway s={s}/>}
 {s.showManifest>.005&&<ManifestStrip s={s}/>}
 {s.trade>.005&&s.trace<.999&&<Tradeoff s={s}/>}
 {s.trace>.005&&<FlowLegend opacity={s.trace}/>}
 {chunkTerm>0&&<Term title={CHUNK_TITLE} body={CHUNK_BODY} opacity={chunkTerm}/>}
 {manifestTerm>0&&<Term title={MANIFEST_TITLE} body={MANIFEST_BODY} opacity={manifestTerm}/>}
 {s.trace>.005&&<Label at={[10.7,3.2,1.2]} pose={pose} lift={76} opacity={s.trace}><DeviceName name="Origin" state="Last miss" color={REQUEST} opacity={1}/></Label>}
 {s.trace>.005&&<div style={{position:'absolute',right:88,top:134,opacity:s.trace,width:680,textAlign:'right',boxSizing:'border-box',padding:'0 0 0 20px'}}><div style={{fontSize:24,color:REQUEST}}>Last miss · replay</div><div style={{fontSize:46,fontWeight:650,marginTop:8}}>Right chunk. Right version.</div><div style={{display:'inline-flex',alignItems:'center',gap:9,fontSize:24,color:AUTHORIZED,marginTop:10}}><span style={{width:8,height:8,borderRadius:'50%',background:AUTHORIZED}}/>200 / 200 verified</div></div>}
 {frame===0&&p.previousLastFrameDataUri&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080}}/>}
 </AbsoluteFill></ATBackground>;
};
export const Ep005Shot07PreviewProps=PREVIEW;
