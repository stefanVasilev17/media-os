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
import {mix,C,SERVICE,CACHE,GATE,gateIn,gateOut,cachePort,clientPort,deniedPort} from './Shot05State';
import {shot06State,validateShot06,PREVIEW,INDEX,keySlot,keyIn,keyOut,CACHE_KEY_TITLE,CACHE_KEY_BODY} from './Shot06State';
import type {Shot06Props} from './Shot06State';
import type {V3} from './Shot03State';
const CYAN='#81D6E8',GREEN='#85D4A7',AMBER='#EDB65C',VIOLET='#BAA2F3',RED='#E57978',WHITE='#E4EBF2',ORANGE='#F28C38';
const REQUEST='#91CFE3',CONTROL=AMBER,AUTHORIZED=GREEN,BLOCKED=RED;
const FLOW_LEGEND=[['Key lookup',REQUEST],['Permission',CONTROL],['Reuse',AUTHORIZED],['Collision',BLOCKED]] as const;
type Pose={lookX:number;zoom:number;wide:number;handoff:number;offsetY?:number};
function configure(cam:OrthographicCamera,p:Pose){const high=p.wide*(1-p.handoff);cam.position.set(p.lookX+lerp(4.9,1.8,high),lerp(5.1,28,high)+(p.offsetY??0),lerp(22,20,high));cam.zoom=p.zoom;cam.lookAt(p.lookX,1.65+(p.offsetY??0),0);cam.updateProjectionMatrix();cam.updateMatrixWorld();}
function Camera({pose}:{pose:Pose}){const {camera}=useThree();useLayoutEffect(()=>configure(camera as OrthographicCamera,pose),[camera,pose.lookX,pose.zoom,pose.wide,pose.handoff,pose.offsetY]);return null;}
function Label({at,pose,children,opacity=1,color=WHITE,size=29,lift=0}:{at:V3;pose:Pose;children:React.ReactNode;opacity?:number;color?:string;size?:number;lift?:number}){const cam=new OrthographicCamera(-960,960,540,-540,.1,100);configure(cam,pose);const v=new Vector3(...at).project(cam);return <div style={{position:'absolute',left:960*(1+v.x),top:540*(1-v.y)-lift,transform:'translate(-50%,-50%)',opacity,color,fontSize:size,fontWeight:700,whiteSpace:'nowrap',textShadow:'0 2px 6px #07101b'}}>{children}</div>;}
function ModuleTag({at,pose,children,accent=WHITE,opacity=1,dx=0,dy=0,width=220}:{at:V3;pose:Pose;children:React.ReactNode;accent?:string;opacity?:number;dx?:number;dy?:number;width?:number}){
 const cam=new OrthographicCamera(-960,960,540,-540,.1,100);configure(cam,pose);const v=new Vector3(...at).project(cam);
 return <div style={{position:'absolute',left:960*(1+v.x)+dx,top:540*(1-v.y)+dy,transform:'translateY(-50%)',opacity,width,height:44,boxSizing:'border-box',display:'flex',alignItems:'center',gap:12,padding:'0 13px',border:'1px solid #354858',borderLeft:'3px solid '+accent,borderRadius:6,background:'linear-gradient(100deg,#152532f5,#0d1926f0)',fontSize:23,fontWeight:550,letterSpacing:'.005em',color:WHITE,whiteSpace:'nowrap',boxShadow:'0 5px 16px #050c1640'}}>{children}</div>;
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
function IdentitySlot({at,show,accent=CYAN,active=false}:{at:V3;show:number;accent?:string;active?:boolean}){
 return <group position={at} scale={Math.max(.001,show)}>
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
function KeyFields({s}:{s:ReturnType<typeof shot06State>}){
 const opacity=s.keyReveal*(1-s.handoff);if(opacity<=.005)return null;
 const field=(title:string,value:string,color:string)=><div key={title} style={{flex:1,minWidth:0,border:'1px solid #344858',borderTop:'3px solid '+color,background:'linear-gradient(145deg,#172b35,#101b28)',borderRadius:7,padding:'12px 13px',boxSizing:'border-box'}}><div style={{fontSize:21,fontWeight:500,color:'#aabecb'}}>{title}</div><div style={{marginTop:7,fontSize:26,fontWeight:550,color,whiteSpace:'nowrap'}}>{value}</div></div>;
 return <div style={{position:'absolute',left:1170,top:126,width:662,opacity}}>
  <div style={{display:'flex',justifyContent:'space-between',alignItems:'center',marginBottom:10,fontSize:24,color:WHITE,fontWeight:550}}><span>Cache key</span><span style={{fontSize:21,color:CONTROL}}>Proof stays separate</span></div>
  <div style={{display:'flex',gap:9}}>{s.fields<.01?field('Content identity','File A',REQUEST):<>
  {field('Build','v1',REQUEST)}{field('Platform',s.collisionMode?'Omitted':s.correctMode?'PS / Xbox':'PS',s.collisionMode?BLOCKED:REQUEST)}{field('Chunk','A',REQUEST)}
  {s.splitMode&&field('Player ID','Unique',CONTROL)}</>}</div>
 </div>;
}
function Insight({s}:{s:ReturnType<typeof shot06State>}){
 if(!s.showMetric)return null;const opacity=1-s.handoff;
 const accent=s.collisionMode?BLOCKED:s.splitMode?CONTROL:AUTHORIZED;
 return <div style={{position:'absolute',left:112,top:117,width:660,opacity,color:WHITE}}>
  {s.mode==='shared'?<><div style={{fontSize:23,color:'#a9bfce'}}>Authorized players</div><div style={{display:'flex',alignItems:'baseline',gap:23,marginTop:3}}><span style={{fontSize:64,fontWeight:650,fontVariantNumeric:'tabular-nums'}}>10,000</span><span style={{fontSize:42,color:'#678493'}}>→</span><span style={{fontSize:64,fontWeight:650,color:AUTHORIZED}}>1</span></div><div style={{fontSize:26,color:AUTHORIZED}}>Shared cache identity</div></>:s.mode==='fragmented'?<><div style={{fontSize:23,color:'#a9bfce'}}>Same content · unnecessary player ID</div><div style={{display:'flex',alignItems:'baseline',gap:24,marginTop:3}}><span style={{fontSize:57,fontWeight:650,color:AUTHORIZED}}>1</span><span style={{fontSize:40,color:'#678493'}}>→</span><span style={{fontSize:64,fontWeight:650,color:CONTROL,fontVariantNumeric:'tabular-nums'}}>{s.potentialKeys===10000?'10,000':'…'}</span></div><div style={{fontSize:26,color:CONTROL}}>Potential cache keys</div></>:s.mode==='collision'?<><div style={{fontSize:23,color:'#a9bfce'}}>PlayStation / Xbox · different bytes</div><div style={{fontSize:49,fontWeight:650,color:BLOCKED,marginTop:8}}>Wrong content risk</div><div style={{fontSize:25,color:'#b9cad5'}}>Missing platform dimension</div></>:<><div style={{fontSize:23,color:'#a9bfce'}}>Different content · distinct identities</div><div style={{fontSize:49,fontWeight:650,color:accent,marginTop:8}}>Keep real differences</div><div style={{fontSize:25,color:'#b9cad5'}}>Share identical content safely</div></>}
 </div>;
}
export const Shot06GeneratedScene:React.FC<Shot06Props>=p=>{
 const frame=useCurrentFrame(),config=useVideoConfig();if(config.width!==1920||config.height!==1080||config.fps!==30||config.durationInFrames!==p.durationInFrames)throw Error('SHOT06_FORMAT');validateShot06(p,p.previewOnly===false);
 const s=shot06State(frame,p),pose=s.pose,local=s.focus,opening=1-local;
 const aPort=clientPort(s.aPos),bPort=clientPort(s.bPos),cPort=clientPort(s.cPos),gateRead=lerp(.45,.38,local);
 const serviceIn:V3=[SERVICE[0]-1.9,SERVICE[1],SERVICE[2]],serviceOut:V3=[SERVICE[0]+1.9,SERVICE[1],SERVICE[2]];
 const term=atGlossaryCardOpacity(frame,p.termStartFrame,s.termEnd),indexReveal=s.fields,extra=Math.max(s.split,s.correct),block=s.collision;
 const scale=lerp(.49,.53,local),nameY=4.75*scale;
 const active=Math.max(s.shared,s.fields*.65)*(1-s.handoff*.55);
 const legendOpacity=s.fields*(1-s.handoff)*(1-s.collision*.12);
 const paths=[{from:aPort,gate:0},{from:cPort,gate:2},{from:aPort,gate:0}];
 return <ATBackground><AbsoluteFill style={{fontFamily:AT_FONT,color:WHITE,fontWeight:600,letterSpacing:'-.025em'}}>
 <AbsoluteFill style={{background:'radial-gradient(ellipse at 38% 62%,#12283a80 0%,transparent 65%)'}}/>
 <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[6,5,22],zoom:pose.zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
 <Camera pose={pose}/><ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
 <Suspense fallback={null}><ATConsoleV2 position={s.aPos} progress={.88} storage={0} scale={scale}/><ATConsoleV2 position={s.bPos} progress={0} storage={0} scale={lerp(.49,.30,local)}/><ATConsoleV2 position={s.cPos} progress={.88} storage={0} scale={scale}/></Suspense>
 <group position={[CACHE[0]-4.8,CACHE[1]-1.06,CACHE[2]-1.2]}><ATEdgeCacheV1 reveal={1} hit={true} miss={false} demand={false} prewarm={true} prewarmT={1}/></group>
 {/* Permission remains physically present and independent from the content key. */}
 <ControlService scale={1} query={1}/><Gate show={1} allowed denied thirdAllowed/>
 <Link from={aPort} to={serviceIn} opacity={lerp(.64*.45,.20,local)} color={CONTROL}/><Link from={bPort} to={serviceIn} opacity={lerp(.52*.45,.08,local)} color={BLOCKED}/><Link from={cPort} to={serviceIn} opacity={lerp(.52*.45,.20,local)} color={CONTROL}/><Link from={serviceOut} to={aPort} opacity={lerp(.5*.45,.14,local)} color={GREEN}/>
 <Rail from={aPort} to={gateIn(0)} opacity={.68} color={lerp(0,1,local)>.5?REQUEST:GREEN}/><Rail from={cPort} to={gateIn(2)} opacity={.7} color={local>.5?REQUEST:AUTHORIZED}/><Rail from={bPort} to={gateIn(1)} opacity={lerp(.68,.16,local)} color={RED}/>
 <Proof at={[gateIn(0)[0]-.36,.68,gateIn(0)[2]]} scale={.6}/><Proof at={[gateIn(2)[0]-.36,.68,gateIn(2)[2]]} scale={.6}/>
 <Rail from={gateIn(1)} to={deniedPort} opacity={lerp(.8,.17,local)} color={RED}/><Stop at={deniedPort} show={lerp(1,.55,local)}/>
 {indexReveal<.999&&<><Rail from={gateOut(0)} to={cachePort} opacity={.65*(1-indexReveal)} color={GREEN}/><Rail from={gateOut(2)} to={cachePort} opacity={.64*(1-indexReveal)} color={GREEN}/></>}
 {indexReveal>.005&&<>
  <IdentitySlot at={keySlot(1)} show={indexReveal} accent={s.collisionMode?BLOCKED:s.splitMode?CONTROL:AUTHORIZED} active={!s.collisionMode}/>
  {extra>.005&&<><IdentitySlot at={keySlot(0)} show={extra*indexReveal} accent={s.splitMode?CONTROL:AUTHORIZED} active={!s.splitMode}/><IdentitySlot at={keySlot(2)} show={extra*indexReveal} accent={s.splitMode?CONTROL:VIOLET} active={!s.splitMode}/></>}
  {paths.map((path,i)=>{const slot=s.splitMode?i:s.correctMode?(i===1?2:0):1;const t=s.samples[i],lookup=clamp((t-.27)/.32),sent=clamp((t-.59)/.19),returned=clamp((t-.78)/.22);return <group key={i}>
    <Rail from={gateOut(path.gate)} to={keyIn(slot)} opacity={active*.75} color={s.collisionMode?BLOCKED:REQUEST}/>
    <KeyFlow from={path.from} to={gateIn(path.gate)} t={clamp(t/.27)} color={REQUEST}/>
    <KeyFlow from={gateOut(path.gate)} to={keyIn(slot)} t={lookup} color={s.collisionMode?BLOCKED:REQUEST}/>
    {s.allowSharedDelivery&&<><Rail from={keyOut(1)} to={cachePort} opacity={active*.82} color={AUTHORIZED}/><KeyFlow from={keyOut(1)} to={cachePort} t={sent} color={REQUEST}/><Flow from={cachePort} to={keyOut(1)} t={returned} color={AUTHORIZED}/></>}
    {s.correctMode&&<Rail from={keyOut(slot)} to={cachePort} opacity={active*.35} color={REQUEST}/>}
  </group>})}
  {block>.005&&<Stop at={keyOut(1)} show={block}/>}
 </>}
 </ThreeCanvas>
 <div style={{position:'absolute',left:112,top:65,fontSize:26,color:'#a8bdcd',opacity:1-s.handoff}}>REFERENCE ARCHITECTURE · Not Rockstar’s private configuration</div>
 <Label at={[s.aPos[0],nameY,s.aPos[2]]} pose={pose} lift={58} opacity={1-s.handoff*.24}><DeviceName name="Player A" state="Received" color={AUTHORIZED} opacity={1}/></Label>
 <Label at={[s.bPos[0],4.75*lerp(.49,.30,local),s.bPos[2]]} pose={pose} lift={58} opacity={opening}><DeviceName name="Player B" state="No access" color={BLOCKED} opacity={1}/></Label>
 <Label at={[s.cPos[0],nameY,s.cPos[2]]} pose={pose} lift={58} opacity={1-s.handoff}><DeviceName name="Player C" state="Received" color={AUTHORIZED} opacity={1}/></Label>
 <Label at={[CACHE[0],2.7,CACHE[2]]} pose={pose} lift={96} opacity={1-s.handoff}><DeviceName name="File A" state="Cached" color={AUTHORIZED} opacity={1}/></Label>
 <ModuleTag at={[SERVICE[0]+2.1,SERVICE[1],SERVICE[2]+.3]} pose={pose} dx={20} dy={35} width={244} accent={CONTROL} opacity={gateRead*(1-s.handoff)}>Entitlement check</ModuleTag>
 <ModuleTag at={[GATE[0]+1.18,1.36,GATE[2]-3.05]} pose={pose} dx={16} dy={-16} width={228} accent={CYAN} opacity={opening*.45}>Edge authorization</ModuleTag>
 <ModuleTag at={[deniedPort[0],.55,deniedPort[2]]} pose={pose} dx={42} dy={12} width={184} accent={BLOCKED} opacity={opening}>Access denied</ModuleTag>
 {opening>.005&&<div style={{position:'absolute',left:1210,top:145,width:600,opacity:opening,display:'flex',gap:16,justifyContent:'center',fontSize:27}}>
 <div style={{flex:1,border:'1px solid #304b49',borderTop:'3px solid '+AUTHORIZED,background:'linear-gradient(145deg,#172b35,#101b28)',borderRadius:7,padding:'14px 18px'}}><div style={{fontSize:22,fontWeight:500,letterSpacing:'.035em',color:GREEN}}>Permission</div><div style={{fontSize:30,fontWeight:550,marginTop:8}}>Signed proof</div></div>
 <div style={{flex:1,border:'1px solid #304858',borderTop:'3px solid '+REQUEST,background:'linear-gradient(145deg,#172b35,#101b28)',borderRadius:7,padding:'14px 18px'}}><div style={{fontSize:22,fontWeight:500,letterSpacing:'.035em',color:CYAN}}>Content identity</div><div style={{fontSize:30,fontWeight:550,marginTop:8}}>FILE A</div></div>
 </div>}
 <KeyFields s={s}/><Insight s={s}/>
 {legendOpacity>.005&&<FlowLegend opacity={legendOpacity}/>}
 {term>0&&<Term title={CACHE_KEY_TITLE} body={CACHE_KEY_BODY} opacity={term}/>}
 {frame===0&&p.previousLastFrameDataUri&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080}}/>}
 </AbsoluteFill></ATBackground>;
};
export const Ep005Shot06PreviewProps=PREVIEW;
