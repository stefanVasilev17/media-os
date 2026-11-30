import React,{Suspense,useLayoutEffect} from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {useThree} from '@react-three/fiber';
import {OrthographicCamera,Vector3} from 'three';
import {ATBackground,AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {atGlossaryCardOpacity} from '../../components/architectural-thinking/ATReadableTermCardPolicy.mjs';
import {ATConsoleV2,MachinedHousing} from './PremiumConsole';
import {ATOriginStorageV1,ATEdgeCacheV1,Rail,Packet,FileToken} from './PremiumCache';
import {shot04State,validateShot04,PREVIEW,span,lerp,clamp,regions,edgeSlots,edgeCenter,edgePort,regionPort,viewer,selectedEdgeIndex,shield,shieldIn,shieldOut,CLIENT_PORT,EDGE_IN,EDGE_OUT,ORIGIN_PORT,pointAlong,COLLAPSE_TITLE,COLLAPSE_BODY,SHIELD_TITLE,SHIELD_BODY} from './Shot04State';
import type {Shot04Props} from './Shot04State';
import type {V3} from './Shot03State';
const CYAN='#81D6E8',GREEN='#85D4A7',AMBER='#EDB65C',VIOLET='#BAA2F3',RED='#E57978',WHITE='#E4EBF2',ORANGE='#F28C38';
type Pose={lookX:number;zoom:number;wide:number;handoff:number};
function configure(cam:OrthographicCamera,p:Pose){const high=p.wide*(1-p.handoff);cam.position.set(p.lookX+lerp(4.9,1.8,high),lerp(5.1,28,high),lerp(22,20,high));cam.zoom=p.zoom;cam.lookAt(p.lookX,1.65,0);cam.updateProjectionMatrix();cam.updateMatrixWorld();}
function Camera({pose}:{pose:Pose}){const {camera}=useThree();useLayoutEffect(()=>configure(camera as OrthographicCamera,pose),[camera,pose.lookX,pose.zoom,pose.wide,pose.handoff]);return null;}
function Label({at,pose,children,opacity=1,color=WHITE,size=29}:{at:V3;pose:Pose;children:React.ReactNode;opacity?:number;color?:string;size?:number}){const cam=new OrthographicCamera(-960,960,540,-540,.1,100);configure(cam,pose);const v=new Vector3(...at).project(cam);return <div style={{position:'absolute',left:960*(1+v.x),top:540*(1-v.y),transform:'translate(-50%,-50%)',opacity,color,fontSize:size,fontWeight:700,whiteSpace:'nowrap',textShadow:'0 2px 6px #07101b'}}>{children}</div>;}
function Term({title,body,opacity}:{title:string;body:string;opacity:number}){return <div style={{position:'absolute',left:'50%',bottom:38,transform:'translateX(-50%)',opacity,maxWidth:1720,width:'max-content',display:'flex',alignItems:'center',gap:28,border:'2px solid '+ORANGE,borderRadius:14,background:'#111c29',padding:'12px 26px'}}><div style={{flexShrink:0}}><div style={{fontSize:21,color:ORANGE,letterSpacing:2}}>TERM</div><div style={{fontSize:34,color:'#ffb76a'}}>{title}</div></div><div style={{fontSize:30}}>{body}</div></div>;}
function Led({at,color}:{at:V3;color:string}){return <mesh position={at}><boxGeometry args={[.13,.052,.045]}/><meshBasicMaterial color={color}/></mesh>;}
function Rack({at,scale=1,filled=false,regional=false}:{at:V3;scale?:number;filled?:boolean;regional?:boolean}){return <group position={at} scale={scale}><MachinedHousing size={[1.18,regional?1.38:.72,.65]} position={[0,0,0]} color="#354450"/><MachinedHousing size={[1.04,regional?1.18:.57,.08]} position={[0,0,.37]} color="#101c27"/>{(regional?[.34,0,-.34]:[0]).map(y=><group key={y} position={[0,y,.44]}><MachinedHousing size={[.83,.24,.08]} position={[0,0,0]} color="#273744"/><Led at={[.31,0,.06]} color={filled?GREEN:AMBER}/><mesh position={[-.13,0,.06]}><boxGeometry args={[.38,.035,.025]}/><meshBasicMaterial color="#758594"/></mesh></group>)}{filled&&<FileToken position={[-.16,regional?.64:.3,.51]} color={GREEN} scale={.42}/>}</group>;}
function Shield({filled,scale}:{filled:boolean;scale:number}){return <group position={[shield[0],.9,shield[2]]} scale={scale}><MachinedHousing size={[1.9,1.8,1.55]} position={[0,0,0]} color="#4d5967"/><MachinedHousing size={[1.7,1.55,.14]} position={[0,0,.82]} color="#132332"/><mesh position={[0,.05,.92]} rotation={[0,0,Math.PI/4]}><boxGeometry args={[.73,.73,.11]}/><meshStandardMaterial color={filled?GREEN:VIOLET} metalness={.5} roughness={.32}/></mesh><Led at={[-.62,-.54,.93]} color={CYAN}/><Led at={[.62,-.54,.93]} color={filled?GREEN:AMBER}/></group>;}
function Coordinator({failed,show}:{failed:boolean;show:number}){return <group position={[2.05,.55,1.7]} scale={Math.max(.001,show)}><MachinedHousing size={[1.28,1.06,1.02]} position={[0,0,0]} color="#485767"/><MachinedHousing size={[1.11,.88,.12]} position={[0,0,.56]} color="#102331"/><FileToken position={[0,.11,.68]} color={failed?RED:CYAN} scale={.73}/>{[-.36,.36].map(x=><Led key={x} at={[x,-.32,.68]} color={failed?RED:AMBER}/>)}</group>;}
function LivePacket({from,to,t,color=CYAN}:{from:V3;to:V3;t:number;color?:string}){return t>0&&t<1?<Packet from={from} to={to} t={t} color={color}/>:null;}
export const Shot04GeneratedScene:React.FC<Shot04Props>=p=>{
 const frame=useCurrentFrame(),config=useVideoConfig();if(config.width!==1920||config.height!==1080||config.fps!==30||config.durationInFrames!==p.durationInFrames)throw Error('SHOT04_FORMAT');validateShot04(p,p.previewOnly===false);
 const s=shot04State(frame,p),c=p.cueFrames,pose={lookX:s.lookX,zoom:s.zoom,wide:s.wide,handoff:s.handoff};
 const a=atGlossaryCardOpacity(frame,p.termStartFrame,c.SHOT04_B06),b=atGlossaryCardOpacity(frame,p.shieldStartFrame,c.SHOT04_B09);
 const local=1-s.wide,mainEdge=edgeCenter(selectedEdgeIndex),edgeMove=pointAlong([4.8,1.06,1.2],mainEdge,s.wide),consoleMove=pointAlong([-2.35,0,1.1],[-12.6,0,2.4],s.wide);
 const leader=pointAlong(EDGE_OUT,ORIGIN_PORT,s.failed?.86:s.replay?Math.min(.86,.12+.74*span(frame,c.SHOT04_B03,c.SHOT04_B05)):s.priorPacket);
 const headline=s.naive?'WITHOUT COLLAPSING':s.failed?'IF THE SHARED FETCH FAILS':s.replay?'WITH REQUEST COLLAPSING':s.global?'':'10,000 VIEWER REQUESTS';
 const selectedA:V3=[-12.6,0,2.4],selectedB:V3=[-12.6,0,-1.7];
 const scope=s.global?'REFERENCE MODEL · Matching cache keys · Overlapping requests':s.naive?'COUNTERFACTUAL · 3 SAMPLE REQUESTS · Not actual CloudFront behavior':s.replay||s.failed?'REFERENCE MODEL · 3 MATCHING REQUESTS':'REFERENCE ARCHITECTURE · Not Rockstar’s private configuration';
 return <ATBackground><AbsoluteFill style={{fontFamily:AT_FONT,color:WHITE,fontWeight:600,letterSpacing:'-.025em'}}>
 <AbsoluteFill style={{background:'radial-gradient(ellipse at 38% 62%,#12283a80 0%,transparent 65%)'}}/>
 <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[6,5,22],zoom:s.zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
 <Camera pose={pose}/><ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
 <Suspense fallback={null}><ATConsoleV2 progress={Math.min(.99,s.prior.progress+.02*s.response)} storage={0} position={consoleMove} scale={lerp(1,.52,s.wide)}/>{s.handoff>.005&&<ATConsoleV2 position={selectedB} progress={.92} storage={0} scale={.52*s.handoff}/>}</Suspense>
 <ATOriginStorageV1 reveal={1}/>
 <group position={[edgeMove[0]-4.8*lerp(1,.24,s.wide),edgeMove[1]-1.06*lerp(1,.24,s.wide),edgeMove[2]-1.2*lerp(1,.24,s.wide)]} scale={lerp(1,.24,s.wide)}><ATEdgeCacheV1 reveal={1} hit={s.edgeFill} miss={false} demand={!s.edgeFill} prewarm={s.edgeFill} prewarmT={s.edgeFill?1:0}/></group>
 {local>.005&&<group><Rail from={CLIENT_PORT} to={EDGE_IN} opacity={.55*local}/><Rail from={EDGE_OUT} to={ORIGIN_PORT} opacity={.9*local} color={s.failed?RED:CYAN}/>
 {frame<c.SHOT04_B02&&<><Packet from={EDGE_OUT} to={ORIGIN_PORT} t={s.priorPacket}/>{Array.from({length:s.prior.waiting},(_,i)=><FileToken key={i} position={i===s.prior.waiting-1?pointAlong([-.25,.31,1.7],[3.05-i*.56,.31,1.7],lerp(s.prior.arrival,1,s.localBlend)):[3.05-i*.56,.31,1.7]} scale={.64*lerp(1,i<3?1:0,s.localBlend)} color={VIOLET}/>)}</>}
 {s.naive&&s.naiveProgress.map((t,i)=>{const start:V3=[6.15,.055,1.7],end:V3=[9.4,.055,1.7];return <group key={i}><LivePacket from={start} to={end} t={t} color={AMBER}/>{t>=1&&<FileToken position={[9.18,.34+i*.31,1.7]} scale={.48} color={AMBER}/>}</group>;})}
 {(s.replay||s.failed)&&<><Coordinator failed={s.failed} show={riseLocal(frame,c.SHOT04_B03)}/><FileToken position={[leader[0],.31,leader[2]]} color={s.failed?RED:CYAN} scale={.67}/>{[-.35,.35].map((z,i)=>s.followerProgress[i]>0?<FileToken key={i} position={pointAlong([-.25,.31,1.7],[1.03,.31,1.7+z],s.followerProgress[i])} color={s.failed?AMBER:VIOLET} scale={.57}/>:null)}{s.failed&&<><mesh position={[2.05,.08,1.7]} rotation={[-Math.PI/2,0,0]}><ringGeometry args={[.7,.76,48,1,0,Math.PI*2*span(frame,c.SHOT04_B05,c.SHOT04_B06)]}/><meshBasicMaterial color={AMBER}/></mesh></>}</>}
 </group>}
 {s.wide>.005&&<group>
 {regions.map((r,i)=><group key={i}><Rack at={[r[0],.76,r[2]]} scale={s.wide*1.25} regional filled={s.regionFill}/><Rail from={regionPort(i,1)} to={shieldIn} opacity={.5*s.wide*s.shieldReveal} color={s.regionFill?GREEN:CYAN}/>{s.global&&!s.shieldFill&&<LivePacket from={regionPort(i,1)} to={shieldIn} t={s.regional[i]}/>}
 <Rail from={viewer(i)} to={[-8.3,.055,r[2]]} opacity={.38*s.wide} color={s.edgeFill?GREEN:CYAN}/>{s.handoff<.99&&i!==2&&<Suspense fallback={null}><ATConsoleV2 position={[-12.6,0,r[2]]} progress={.82+.14*s.response} storage={0} scale={.27*s.wide*(1-s.handoff)}/></Suspense>}
 {s.response>.23&&s.response<.46&&<LivePacket from={shieldIn} to={regionPort(i,1)} t={span(s.response,.23,.46)} color={GREEN}/>}
 </group>)}
 {edgeSlots.map((e,i)=>{const g=Math.floor(i/10),join:V3=[-8.3,.055,regions[g][2]];return <group key={i}>{i!==selectedEdgeIndex&&<Rack at={edgeCenter(i)} scale={.58*s.wide} filled={s.edgeFill}/>}<Rail from={edgePort(i,1)} to={regionPort(g,-1)} opacity={.32*s.wide} color={s.regionFill?GREEN:CYAN}/><Rail from={join} to={edgePort(i,-1)} opacity={.23*s.wide} color={s.edgeFill?GREEN:CYAN}/>{s.response===0&&<LivePacket from={edgePort(i,1)} to={regionPort(g,-1)} t={s.edges[i]} color={CYAN}/>}
 {s.response>.46&&s.response<.72&&<LivePacket from={regionPort(g,-1)} to={edgePort(i,1)} t={span(s.response,.46,.72)} color={GREEN}/>}
 {s.response>.72&&s.response<.82+g*.035&&<LivePacket from={edgePort(i,-1)} to={join} t={span(s.response,.72,.82+g*.035)} color={GREEN}/>}</group>;})}
 {regions.map((r,i)=><LivePacket key={i} from={[-8.3,.055,r[2]]} to={viewer(i)} t={span(s.response,.82+i*.035,.89+i*.035)} color={GREEN}/>)}
 {s.shieldReveal>.005&&<Shield filled={s.shieldFill} scale={s.shieldReveal}/>}<Rail from={shieldOut} to={ORIGIN_PORT} opacity={.9*s.wide*s.shieldReveal} color={s.shieldFill?GREEN:CYAN}/>
 {frame>=c.SHOT04_B07&&frame<c.SHOT04_B08&&<LivePacket from={shieldOut} to={ORIGIN_PORT} t={s.originT}/>}
 {s.response>0&&s.response<.23&&<LivePacket from={ORIGIN_PORT} to={shieldOut} t={span(s.response,0,.23)} color={GREEN}/>}
 {s.handoff>.01&&<><Rail from={[selectedA[0]+1.8,.055,selectedA[2]]} to={edgePort(selectedEdgeIndex,-1)} opacity={s.handoff*.55} color={GREEN}/><Rail from={[selectedB[0]+1.8,.055,selectedB[2]]} to={edgePort(selectedEdgeIndex,-1)} opacity={s.handoff*.55} color={GREEN}/></>}
 </group>}
 </ThreeCanvas>
 <div style={{position:'absolute',left:112,top:65,fontSize:27,color:'#a8bdcd'}}>{scope}</div>
 {local>.01&&<><Label at={[10.7,3.55,1.2]} pose={pose} opacity={local}>ORIGIN</Label><Label at={[4.8,2.85,1.2]} pose={pose} opacity={local}>EDGE CACHE</Label><Label at={[4.18,-.42,2.35]} pose={pose} opacity={local} color={AMBER} size={27}>FILE A</Label><Label at={[4.18,-.91,2.35]} pose={pose} opacity={local} color={AMBER} size={23}>EMPTY</Label><Label at={[5.42,-.42,2.35]} pose={pose} opacity={local} color={GREEN} size={27}>FILE B</Label></>}
 {frame<c.SHOT04_B02&&s.localBlend<1&&<div style={{position:'absolute',left:'50%',top:150,transform:'translateX(-50%)',fontSize:57,color:AMBER,opacity:1-s.localBlend,fontWeight:750,whiteSpace:'nowrap'}}>CACHE MISS · FILE A</div>}
 {local>.01&&headline&&<div style={{position:'absolute',left:'50%',top:150,transform:'translateX(-50%)',fontSize:52,whiteSpace:'nowrap',color:s.failed?RED:s.naive?AMBER:CYAN,opacity:local*s.localBlend}}>{headline}</div>}
 {frame<c.SHOT04_B02&&<div style={{position:'absolute',left:112,top:235,fontSize:34,color:AMBER}}>REQUESTS WAITING</div>}
 {s.naive&&<div style={{position:'absolute',right:112,top:250,fontSize:38,color:AMBER}}>{s.originCount} / 3 ORIGIN FETCHES</div>}
 {s.replay&&<><Label at={[2.05,1.8,1.7]} pose={pose} size={25} opacity={local}>IN-FLIGHT · FILE A</Label><div style={{position:'absolute',left:112,top:238,fontSize:34,color:VIOLET}}>1 FETCH IN PROGRESS · {s.waitingFollowers} WAITING</div></>}
 {s.failed&&<div style={{position:'absolute',left:112,top:238,fontSize:34,color:AMBER}}>CONTROLLED RETRY · BACKOFF</div>}
 {s.wide>.01&&<div style={{position:'absolute',left:112,right:112,top:135,display:'flex',justifyContent:'space-between',alignItems:'flex-start',opacity:s.wide*(1-s.handoff),fontSize:29,color:'#b9ccdc'}}>
 {[[s.response>0?s.served.toLocaleString('en-US'):'10,000',s.response>0?'VIEWER RESPONSES':'VIEWER REQUESTS'],[String(s.edgeCount),'EDGE FETCHES'],[String(s.regionalCount),'REGIONAL FETCHES'],[String(s.originCount),'ORIGIN FETCH']].map(([n,label])=><div key={label} style={{textAlign:'center'}}><div style={{fontSize:58,color:s.response>0?GREEN:WHITE,fontVariantNumeric:'tabular-nums'}}>{n}</div><div>{label}</div></div>)}</div>}
 {s.wide>.85&&<><Label at={[-5.4,1.7,-9.3]} pose={pose} opacity={1-s.handoff} size={28}>EDGE LOCATIONS</Label><Label at={[1.8,2.0,-7.2]} pose={pose} opacity={1-s.handoff} size={28}>REGIONAL CACHES</Label><Label at={[shield[0],2.35,shield[2]]} pose={pose} opacity={(1-s.handoff)*s.shieldReveal} size={28}>ORIGIN SHIELD</Label><Label at={[10.7,3.55,1.2]} pose={pose} opacity={1-s.handoff}>ORIGIN</Label></>}
 {frame>=c.SHOT04_B07&&frame<c.SHOT04_B08&&<div style={{position:'absolute',top:257,left:'50%',transform:'translateX(-50%)',fontSize:29,color:CYAN}}>AS FEW AS 1 · CACHEABLE FILE · NO RETRIES</div>}
 {s.handoff>.15&&<><Label at={[-12.6,2.65,2.4]} pose={pose} opacity={s.handoff} size={27}>PLAYER A</Label><Label at={[-12.6,2.65,-1.7]} pose={pose} opacity={s.handoff} size={27}>PLAYER B</Label><Label at={[-5.0,1.6,edgeMove[2]]} pose={pose} opacity={s.handoff} color={GREEN}>FILE A · CACHED</Label></>}
 {a>0&&<Term title={COLLAPSE_TITLE} body={COLLAPSE_BODY} opacity={a}/>}
 {b>0&&<Term title={SHIELD_TITLE} body={SHIELD_BODY} opacity={b}/>}
 {frame===0&&p.previousLastFrameDataUri&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080}}/>}
 </AbsoluteFill></ATBackground>;
};
function riseLocal(f:number,start:number){return clamp((f-start)/18);}
export const Ep005Shot04PreviewProps=PREVIEW;
