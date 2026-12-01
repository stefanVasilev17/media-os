import React,{Suspense,useLayoutEffect} from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {useThree} from '@react-three/fiber';
import {OrthographicCamera,Vector3,Quaternion} from 'three';
import {ATBackground,AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {atGlossaryCardOpacity} from '../../components/architectural-thinking/ATReadableTermCardPolicy.mjs';
import {ATConsoleV2,MachinedHousing} from './PremiumConsole';
import {ATOriginStorageV1,ATEdgeCacheV1,Rail,Packet,FileToken} from './PremiumCache';
import {regions,edgeSlots,edgeCenter,edgePort,regionPort,viewer,selectedEdgeIndex,shield,shieldIn,shieldOut,lerp,clamp,ORIGIN_PORT} from './Shot04State';
import {shot05State,validateShot05,PREVIEW,mix,A,B,C,SERVICE,CACHE,GATE,gateIn,gateOut,cachePort,clientPort,deniedPort,SIGNED_TITLE,SIGNED_BODY} from './Shot05State';
import type {Shot05Props} from './Shot05State';
import type {V3} from './Shot03State';
const CYAN='#81D6E8',GREEN='#85D4A7',AMBER='#EDB65C',VIOLET='#BAA2F3',RED='#E57978',WHITE='#E4EBF2',ORANGE='#F28C38';
const REQUEST='#91CFE3',CONTROL=AMBER,AUTHORIZED=GREEN,BLOCKED=RED;
const FLOW_LEGEND=[['File A request',REQUEST],['Permission check',CONTROL],['Authorized',AUTHORIZED],['Blocked',BLOCKED]] as const;
type Pose={lookX:number;zoom:number;wide:number;handoff:number};
function configure(cam:OrthographicCamera,p:Pose){const high=p.wide*(1-p.handoff);cam.position.set(p.lookX+lerp(4.9,1.8,high),lerp(5.1,28,high),lerp(22,20,high));cam.zoom=p.zoom;cam.lookAt(p.lookX,1.65,0);cam.updateProjectionMatrix();cam.updateMatrixWorld();}
function Camera({pose}:{pose:Pose}){const {camera}=useThree();useLayoutEffect(()=>configure(camera as OrthographicCamera,pose),[camera,pose.lookX,pose.zoom,pose.wide,pose.handoff]);return null;}
function Label({at,pose,children,opacity=1,color=WHITE,size=29,lift=0}:{at:V3;pose:Pose;children:React.ReactNode;opacity?:number;color?:string;size?:number;lift?:number}){const cam=new OrthographicCamera(-960,960,540,-540,.1,100);configure(cam,pose);const v=new Vector3(...at).project(cam);return <div style={{position:'absolute',left:960*(1+v.x),top:540*(1-v.y)-lift,transform:'translate(-50%,-50%)',opacity,color,fontSize:size,fontWeight:700,whiteSpace:'nowrap',textShadow:'0 2px 6px #07101b'}}>{children}</div>;}
function ModuleTag({at,pose,children,accent=WHITE,opacity=1,dx=0,dy=0,width=220}:{at:V3;pose:Pose;children:React.ReactNode;accent?:string;opacity?:number;dx?:number;dy?:number;width?:number}){
 const cam=new OrthographicCamera(-960,960,540,-540,.1,100);configure(cam,pose);const v=new Vector3(...at).project(cam);
 return <div style={{position:'absolute',left:960*(1+v.x)+dx,top:540*(1-v.y)+dy,transform:'translateY(-50%)',opacity,width,height:44,boxSizing:'border-box',display:'flex',alignItems:'center',gap:12,padding:'0 13px',border:'1px solid #354858',borderLeft:'3px solid '+accent,borderRadius:6,background:'linear-gradient(100deg,#152532f5,#0d1926f0)',fontSize:24,fontWeight:550,letterSpacing:'.005em',color:WHITE,whiteSpace:'nowrap',boxShadow:'0 5px 16px #050c1640'}}>{children}</div>;
}
function FlowLegend({opacity}:{opacity:number}){
 return <div style={{position:'absolute',right:88,top:44,width:832,height:52,boxSizing:'border-box',display:'flex',alignItems:'center',justifyContent:'space-between',gap:12,padding:'0 16px',background:'#0d1926e8',border:'1px solid #263a4b',borderRadius:7,opacity}}>{FLOW_LEGEND.map(([label,color])=><div key={label} style={{display:'flex',alignItems:'center',gap:8,whiteSpace:'nowrap',fontSize:24,fontWeight:500,letterSpacing:'0',color:'#cbd8e2'}}><span style={{width:22,height:4,borderRadius:2,background:color,boxShadow:'0 0 7px '+color+'55'}}/>{label}</div>)}</div>;
}
function DeviceName({name,state,color,opacity}:{name:string;state:string;color:string;opacity:number}){
 return <span style={{display:'inline-flex',alignItems:'center',gap:12,padding:'7px 12px',background:'#0c1826e8',border:'1px solid #304353',borderRadius:7,fontSize:26,fontWeight:550,letterSpacing:0}}>{name}<span style={{display:'inline-flex',alignItems:'center',gap:7,color,opacity,fontSize:23,fontWeight:500}}><span style={{width:7,height:7,borderRadius:'50%',background:color}}/>{state}</span></span>;
}
function Term({title,body,opacity}:{title:string;body:string;opacity:number}){return <div style={{position:'absolute',left:'50%',bottom:38,transform:'translateX(-50%)',opacity,maxWidth:1720,width:'max-content',display:'flex',alignItems:'center',gap:28,border:'2px solid '+ORANGE,borderRadius:14,background:'#111c29',padding:'12px 26px'}}><div style={{flexShrink:0}}><div style={{fontSize:21,color:ORANGE,letterSpacing:2}}>TERM</div><div style={{fontSize:34,color:'#ffb76a'}}>{title}</div></div><div style={{fontSize:30}}>{body}</div></div>;}
function Led({at,color}:{at:V3;color:string}){return <mesh position={at}><boxGeometry args={[.13,.052,.045]}/><meshBasicMaterial color={color}/></mesh>;}
function Rack({at,scale=1,filled=false,regional=false}:{at:V3;scale?:number;filled?:boolean;regional?:boolean}){return <group position={at} scale={scale}><MachinedHousing size={[1.18,regional?1.38:.72,.65]} position={[0,0,0]} color="#354450"/><MachinedHousing size={[1.04,regional?1.18:.57,.08]} position={[0,0,.37]} color="#101c27"/>{(regional?[.34,0,-.34]:[0]).map(y=><group key={y} position={[0,y,.44]}><MachinedHousing size={[.83,.24,.08]} position={[0,0,0]} color="#273744"/><Led at={[.31,0,.06]} color={filled?GREEN:AMBER}/><mesh position={[-.13,0,.06]}><boxGeometry args={[.38,.035,.025]}/><meshBasicMaterial color="#758594"/></mesh></group>)}{filled&&<FileToken position={[-.16,regional?.64:.3,.51]} color={GREEN} scale={.42}/>}</group>;}
function Shield({filled,scale}:{filled:boolean;scale:number}){return <group position={[shield[0],.9,shield[2]]} scale={scale}><MachinedHousing size={[1.9,1.8,1.55]} position={[0,0,0]} color="#4d5967"/><MachinedHousing size={[1.7,1.55,.14]} position={[0,0,.82]} color="#132332"/><mesh position={[0,.05,.92]} rotation={[0,0,Math.PI/4]}><boxGeometry args={[.73,.73,.11]}/><meshStandardMaterial color={filled?GREEN:VIOLET} metalness={.5} roughness={.32}/></mesh><Led at={[-.62,-.54,.93]} color={CYAN}/><Led at={[.62,-.54,.93]} color={filled?GREEN:AMBER}/></group>;}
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
export const Shot05GeneratedScene:React.FC<Shot05Props>=p=>{
 const frame=useCurrentFrame(),config=useVideoConfig();if(config.width!==1920||config.height!==1080||config.fps!==30||config.durationInFrames!==p.durationInFrames)throw Error('SHOT05_FORMAT');validateShot05(p,p.previewOnly===false);
 const s=shot05State(frame,p),c=p.cueFrames,pose=s.camera,oldWorld=1-s.focus;
 const previousEdge=edgeCenter(selectedEdgeIndex),mainEdge=mix(previousEdge,CACHE,s.focus),cacheScale=lerp(.24,1,s.focus);
 const aPort=clientPort(s.aPos),bPort=clientPort(s.bPos),cPort=clientPort(C);
 const serviceIn:V3=[SERVICE[0]-1.9,SERVICE[1],SERVICE[2]],serviceOut:V3=[SERVICE[0]+1.9,SERVICE[1],SERVICE[2]];
 const term=atGlossaryCardOpacity(frame,p.termStartFrame,c.SHOT05_B06);
 const local=s.focus,requestColor=REQUEST,priorProgress=Math.min(.99,s.prior.prior.progress+.02*s.prior.response);
 const gateRead=1-s.identity*.55;
 const aArrival=s.aBytes>=1,cArrival=s.cBytes>=1;
 const nameY=lerp(2.65,4.75*s.deviceScale,s.focus);
 const modern=clamp(s.rights);const inherited=1-modern;
 const legendOpacity=modern*(1-s.identity);
 return <ATBackground><AbsoluteFill style={{fontFamily:AT_FONT,color:WHITE,fontWeight:600,letterSpacing:'-.025em'}}>
 <AbsoluteFill style={{background:'radial-gradient(ellipse at 38% 62%,#12283a80 0%,transparent 65%)'}}/>
 <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[6,5,22],zoom:pose.zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
 <Camera pose={pose}/><ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
 <Suspense fallback={null}><ATConsoleV2 position={s.aPos} progress={lerp(priorProgress,0,s.focus)+.88*s.aBytes} storage={0} scale={s.deviceScale}/><ATConsoleV2 position={s.bPos} progress={lerp(.92,0,s.focus)} storage={0} scale={s.deviceScale}/>{s.third>.005&&<ATConsoleV2 position={C} progress={.88*s.cBytes} storage={0} scale={.49*s.third}/>}</Suspense>
 <group position={[mainEdge[0]-4.8*cacheScale,mainEdge[1]-1.06*cacheScale,mainEdge[2]-1.2*cacheScale]} scale={cacheScale}><ATEdgeCacheV1 reveal={1} hit={true} miss={false} demand={false} prewarm={true} prewarmT={1}/></group>
 {oldWorld>.005&&<group position={[14*s.focus,0,0]}><ATOriginStorageV1 reveal={1}/><Shield filled scale={1}/><Rail from={shieldOut} to={ORIGIN_PORT} opacity={.9*oldWorld} color={GREEN}/>
 {regions.map((r,i)=><group key={i}><Rack at={[r[0],.76,r[2]]} scale={1.25} regional filled/><Rail from={regionPort(i,1)} to={shieldIn} opacity={.5*oldWorld} color={GREEN}/><Rail from={viewer(i)} to={[-8.3,.055,r[2]]} opacity={.38*oldWorld} color={GREEN}/></group>)}
 {edgeSlots.map((e,i)=><group key={i}>{i!==selectedEdgeIndex&&<Rack at={edgeCenter(i)} scale={.58} filled/>}<Rail from={edgePort(i,1)} to={regionPort(Math.floor(i/10),-1)} opacity={.32*oldWorld} color={GREEN}/><Rail from={[-8.3,.055,regions[Math.floor(i/10)][2]]} to={edgePort(i,-1)} opacity={.23*oldWorld} color={GREEN}/></group>)}</group>}
 {oldWorld>.005&&<><Rail from={aPort} to={[-5.39,.055,previousEdge[2]]} opacity={.55*oldWorld} color={GREEN}/><Rail from={bPort} to={[-5.39,.055,previousEdge[2]]} opacity={.55*oldWorld} color={GREEN}/></>}
 {local>.01&&<>
 <Rail from={aPort} to={gateIn(0)} opacity={local*.68} color={s.allowed?GREEN:requestColor}/>
 <Rail from={bPort} to={gateIn(1)} opacity={local*.68} color={s.denied?RED:requestColor}/>
 {s.gate>.01&&<><Gate show={s.gate} allowed={s.allowed} denied={s.denied} thirdAllowed={s.thirdAllowed}/><Rail from={gateOut(0)} to={cachePort} opacity={.65*s.gate} color={s.allowed?GREEN:'#455867'}/></>}
 {s.rights>.02&&frame<c.SHOT05_B05&&<><FileToken position={[aPort[0]+s.rights,.44,aPort[2]]} scale={.82*s.rights} color={requestColor}/><FileToken position={[bPort[0]+s.rights,.44,bPort[2]]} scale={.82*s.rights} color={requestColor}/></>}
 {s.service>.01&&<><ControlService scale={s.service} query={s.query}/><Link from={aPort} to={serviceIn} opacity={.64*s.service*gateRead} color={CONTROL}/><Link from={bPort} to={serviceIn} opacity={.52*s.service*gateRead} color={s.denied?BLOCKED:CONTROL}/><Flow from={aPort} to={serviceIn} t={s.query} color={CONTROL}/><Flow from={bPort} to={serviceIn} t={clamp(s.query*1.1-.1)} color={CONTROL}/><Link from={serviceOut} to={aPort} opacity={.5*s.proof*gateRead} color={GREEN}/><Flow from={serviceOut} to={aPort} t={s.signReturn} proof color={GREEN}/></>}
 {s.signReturn>=1&&frame<c.SHOT05_B05&&<Proof at={[aPort[0]+1.95,.5,aPort[2]]} scale={.9}/>}
 {s.approach>0&&s.approach<1&&<><Flow from={aPort} to={gateIn(0)} t={s.approach} color={REQUEST}/><Flow from={[aPort[0],.5,aPort[2]]} to={[gateIn(0)[0],.5,gateIn(0)[2]]} t={clamp(s.approach-.09)} proof/><Flow from={bPort} to={gateIn(1)} t={s.approach} color={REQUEST}/></>}
 {s.allowed&&<Proof at={[gateIn(0)[0]-.36,.68,gateIn(0)[2]]} scale={.6}/>}
 <Flow from={gateOut(0)} to={cachePort} t={s.lookup} color={REQUEST}/>
 {s.denied&&<><Rail from={gateIn(1)} to={deniedPort} opacity={.8} color={RED}/>{s.reject>0&&s.reject<1&&<Stop at={mix(gateIn(1),deniedPort,s.reject)} show={.75}/>}{s.reject>=1&&<Stop at={deniedPort} show={1}/>}</>}
 {s.aBytes>0&&<><Flow from={cachePort} to={gateOut(0)} t={clamp(s.aBytes*2)} color={GREEN}/><Flow from={gateIn(0)} to={aPort} t={clamp((s.aBytes-.5)*2)} color={GREEN}/></>}
 {s.third>.01&&<><Rail from={cPort} to={gateIn(2)} opacity={s.third*.7} color={s.thirdAllowed?AUTHORIZED:REQUEST}/><Rail from={gateOut(2)} to={cachePort} opacity={s.third*.64} color={s.thirdAllowed?GREEN:'#455867'}/><Link from={cPort} to={serviceIn} opacity={.52*s.third*gateRead} color={CONTROL}/><Flow from={cPort} to={serviceIn} t={s.thirdQuery} color={CONTROL}/><Flow from={serviceOut} to={cPort} t={s.thirdProof} proof/><Flow from={cPort} to={gateIn(2)} t={s.thirdApproach} color={REQUEST}/><Flow from={[cPort[0],.5,cPort[2]]} to={[gateIn(2)[0],.5,gateIn(2)[2]]} t={clamp(s.thirdApproach-.09)} proof/>{s.thirdAllowed&&<Proof at={[gateIn(2)[0]-.36,.68,gateIn(2)[2]]} scale={.6}/>}<Flow from={gateOut(2)} to={cachePort} t={s.thirdLookup} color={REQUEST}/><Flow from={cachePort} to={gateOut(2)} t={clamp(s.cBytes*2)} color={GREEN}/><Flow from={gateIn(2)} to={cPort} t={clamp((s.cBytes-.5)*2)} color={GREEN}/></>}
 </>}
 </ThreeCanvas>
 {local>.85&&<div style={{position:'absolute',left:112,top:65,fontSize:26,color:'#a8bdcd',opacity:local}}>REFERENCE ARCHITECTURE · Not Rockstar’s private configuration</div>}
 {inherited>.005&&<><Label at={[s.aPos[0],nameY,s.aPos[2]]} pose={pose} size={27} lift={48*s.focus} opacity={inherited}>PLAYER A</Label><Label at={[s.bPos[0],nameY,s.bPos[2]]} pose={pose} size={27} lift={48*s.focus} opacity={inherited}>PLAYER B</Label><Label at={[mainEdge[0],lerp(1.6,2.7,s.focus),mainEdge[2]]} pose={pose} color={GREEN} lift={lerp(145,82,s.focus)} opacity={inherited}>FILE A · CACHED</Label></>}
 {modern>.005&&<>
 <Label at={[s.aPos[0],nameY,s.aPos[2]]} pose={pose} lift={58} opacity={modern}><DeviceName name="Player A" state={aArrival?'Received':'Has access'} color={AUTHORIZED} opacity={modern}/></Label>
 <Label at={[s.bPos[0],nameY,s.bPos[2]]} pose={pose} lift={58} opacity={modern}><DeviceName name="Player B" state="No access" color={BLOCKED} opacity={modern}/></Label>
 <Label at={[mainEdge[0],2.7,mainEdge[2]]} pose={pose} lift={96} opacity={modern}><DeviceName name="File A" state="Cached" color={AUTHORIZED} opacity={1}/></Label>
 </>}
 {s.service>.01&&<ModuleTag at={[SERVICE[0]+2.1,SERVICE[1],SERVICE[2]+.3]} pose={pose} dx={20} dy={35} width={244} accent={CONTROL} opacity={s.service*gateRead}>Entitlement check</ModuleTag>}
 {s.gate>.01&&<ModuleTag at={[GATE[0]+1.18,1.36,GATE[2]-3.05]} pose={pose} dx={16} dy={-16} width={208} accent={CYAN} opacity={s.gate*gateRead}>Edge authorization</ModuleTag>}
 {s.denied&&s.reject>.01&&<ModuleTag at={[deniedPort[0],.55,deniedPort[2]]} pose={pose} dx={42} dy={12} width={184} accent={BLOCKED} opacity={clamp(s.reject*2)}>Access denied</ModuleTag>}
 {s.third>.01&&<Label at={[C[0],4.75*.49,C[2]]} pose={pose} lift={58} opacity={s.third}><DeviceName name="Player C" state={cArrival?'Received':'Has access'} color={AUTHORIZED} opacity={s.third}/></Label>}
 {legendOpacity>.005&&<FlowLegend opacity={legendOpacity}/>}
 {term>0&&<Term title={SIGNED_TITLE} body={SIGNED_BODY} opacity={term}/>}
 {s.identity>.005&&<div style={{position:'absolute',left:1210,top:145,width:600,opacity:s.identity,display:'flex',gap:16,justifyContent:'center',fontSize:27}}>
 <div style={{flex:1,border:'1px solid #304b49',borderTop:'3px solid '+AUTHORIZED,background:'linear-gradient(145deg,#172b35,#101b28)',borderRadius:7,padding:'14px 18px'}}><div style={{fontSize:22,fontWeight:500,letterSpacing:'.035em',color:GREEN}}>Permission</div><div style={{fontSize:30,fontWeight:550,marginTop:8}}>Signed proof</div></div>
 <div style={{flex:1,border:'1px solid #304858',borderTop:'3px solid '+REQUEST,background:'linear-gradient(145deg,#172b35,#101b28)',borderRadius:7,padding:'14px 18px'}}><div style={{fontSize:22,fontWeight:500,letterSpacing:'.035em',color:CYAN}}>Content identity</div><div style={{fontSize:30,fontWeight:550,marginTop:8}}>FILE A</div></div>
 </div>}
 {frame===0&&p.previousLastFrameDataUri&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080}}/>}
 </AbsoluteFill></ATBackground>;
};
export const Ep005Shot05PreviewProps=PREVIEW;
