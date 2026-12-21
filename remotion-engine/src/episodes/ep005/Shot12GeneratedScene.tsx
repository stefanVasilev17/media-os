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
import {shot08State,REGION_A,REGION_B,REGION_C,ENDPOINT,MRAP_TITLE,MRAP_BODY,REPLICATION_TITLE,REPLICATION_BODY,REGION_LABEL_OFFSETS,REGION_LABEL_WIDTH,REQUEST_ROUTES as ROUTES,REPLICATION_ROUTES as COPY_ROUTES} from './Shot08State';
import {shot09State} from './Shot09State';
import {shot10State} from './Shot10State';
import {shot11State} from './Shot11State';
import {shot12State,validateShot12,PREVIEW} from './Shot12State';
import type {Shot12Props} from './Shot12State';
import type {Shot11Props} from './Shot11State';
import type {Shot10Props} from './Shot10State';
import {BYTE_TITLE,BYTE_BODY} from './Shot10MetricModel';
import type {Shot09Props} from './Shot09State';
import {FAILOVER_TITLE,FAILOVER_BODY} from './Shot09FailoverModel';
import type {V3} from './Shot03State';
const CYAN='#81D6E8',GREEN='#85D4A7',AMBER='#EDB65C',VIOLET='#BAA2F3',RED='#E57978',WHITE='#E4EBF2',ORANGE='#F28C38';
const REQUEST='#91CFE3',CONTROL=AMBER,AUTHORIZED=GREEN,BLOCKED=RED;
const FLOW_LEGEND=[['Request',REQUEST]] as const;
type Pose={lookX:number;zoom:number;wide:number;handoff:number;offsetY?:number};
function configure(cam:OrthographicCamera,p:Pose){const high=p.wide*(1-p.handoff);cam.position.set(p.lookX+lerp(4.9,1.8,high),lerp(5.1,28,high)+(p.offsetY??0),lerp(22,20,high));cam.zoom=p.zoom;cam.lookAt(p.lookX,1.65+(p.offsetY??0),0);cam.updateProjectionMatrix();cam.updateMatrixWorld();}
function Camera({pose,sceneScale,sceneOffsetY}:{pose:Pose;sceneScale:number;sceneOffsetY:number}){const {camera}=useThree();useLayoutEffect(()=>{const cam=camera as OrthographicCamera;configure(cam,pose);cam.zoom=pose.zoom*sceneScale;cam.setViewOffset(1920,1080,0,-sceneOffsetY,1920,1080);cam.updateMatrixWorld();},[camera,pose.lookX,pose.zoom,pose.wide,pose.handoff,pose.offsetY,sceneScale,sceneOffsetY]);return null;}
function Label({at,pose,children,opacity=1,color=WHITE,size=29,lift=0,dx=0}:{at:V3;pose:Pose;children:React.ReactNode;opacity?:number;color?:string;size?:number;lift?:number;dx?:number}){const cam=new OrthographicCamera(-960,960,540,-540,.1,100);configure(cam,pose);const v=new Vector3(...at).project(cam);return <div style={{position:'absolute',left:960*(1+v.x)+dx,top:540*(1-v.y)-lift,transform:'translate(-50%,-50%)',opacity,color,fontSize:size,fontWeight:700,whiteSpace:'nowrap',textShadow:'0 2px 6px #07101b'}}>{children}</div>;}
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
 const [dx,dy]=REGION_LABEL_OFFSETS[index];
 return <Label at={at} pose={s.pose} opacity={s.overview} lift={-dy} dx={dx} size={26}>
  <div style={{width:REGION_LABEL_WIDTH,padding:'7px 12px',lineHeight:'28px',boxSizing:'border-box',border:'1px solid #354858',borderLeft:'3px solid '+color,background:'linear-gradient(110deg,#142532f7,#0d1926f2)',borderRadius:7,boxShadow:'0 4px 12px #050c1640'}}>
   <div style={{fontWeight:650,lineHeight:'28px',marginBottom:s.patch>.005?4:0}}>Region {['A','B','C'][index]}</div>
   {s.patch>.005?<><div style={{fontSize:20,lineHeight:'22px',color:'#8ec7a6',display:'flex',justifyContent:'space-between',gap:12}}><span>v1.0</span><span>Retained</span></div><div style={{fontSize:20,lineHeight:'22px',color,display:'flex',justifyContent:'space-between',gap:12,marginTop:2}}><span>v1.1</span><span>{status}</span></div></>:<div style={{fontSize:20,lineHeight:'22px',color:AUTHORIZED}}>v1.0 · Available</div>}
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

type FailoverState=ReturnType<typeof shot09State>;
function RegionFailureStorage({index,s}:{index:number;s:FailoverState}){
 const at=REGIONS[index],hasFile=s.versionPresent[index],down=index===0&&s.aUnavailable;
 return <group position={[at[0]-REGION_A[0],at[1]-REGION_A[1],at[2]-REGION_A[2]]}>
  {down?<group position={REGION_A}>
   <MachinedHousing size={[2.8,2.9,1.95]} position={[0,0,0]} color="#354450"/>
   <MachinedHousing size={[2.58,2.65,.18]} position={[0,0,1.04]} color="#111D2A" metalness={.25}/>
   {[.85,0,-.85].map((y,i)=><group key={i} position={[0,y,1.18]}><MachinedHousing size={[2.22,.66,.28]} position={[0,0,0]} color="#283440"/><FileToken position={[-.7,0,.2]} color="#53616D" scale={.65}/><Led at={[.82,0,.19]} color={BLOCKED}/><mesh position={[.19,0,.16]}><boxGeometry args={[.75,.05,.025]}/><meshBasicMaterial color="#53616D"/></mesh></group>)}
   </group>:<ATOriginStorageV1 reveal={1}/>}
  {hasFile&&<group position={[REGION_A[0]+.72,REGION_A[1]+.5,REGION_A[2]+1.49]}>
   <FileToken position={[0,0,0]} color={down?'#52616d':AUTHORIZED} scale={.88}/>
   <Led at={[.42,-.33,0]} color={down?BLOCKED:AUTHORIZED}/>
  </group>}
  {down&&<group position={[REGION_A[0],REGION_A[1]+.15,REGION_A[2]+1.66]}><mesh><torusGeometry args={[.53,.07,10,40]}/><meshBasicMaterial color={BLOCKED}/></mesh>{[-1,1].map(angle=><mesh key={angle} rotation={[0,0,angle*Math.PI/4]}><boxGeometry args={[.71,.095,.05]}/><meshBasicMaterial color={BLOCKED}/></mesh>)}</group>}
 </group>;
}
function FailoverRegionStatus({index,s}:{index:number;s:FailoverState}){
 const at=REGIONS[index],down=!s.regionOnline[index],stale=!s.versionPresent[index];
 const color=down?BLOCKED:stale?CONTROL:AUTHORIZED;
 const [dx,dy]=REGION_LABEL_OFFSETS[index];
 return <Label at={at} pose={s.pose} opacity={s.later} lift={-dy} dx={dx} size={26}>
 <div style={{width:REGION_LABEL_WIDTH,padding:'7px 12px',lineHeight:'28px',boxSizing:'border-box',border:'1px solid #354858',borderLeft:'3px solid '+color,background:'linear-gradient(110deg,#142532f7,#0d1926f2)',borderRadius:7,boxShadow:'0 4px 12px #050c1640'}}>
 <div style={{fontWeight:650,lineHeight:'28px',marginBottom:4}}>Region {['A','B','C'][index]}</div>
 <div style={{fontSize:20,lineHeight:'22px',color:down?BLOCKED:AUTHORIZED}}>{down?'Unavailable':'Online'}</div>
 <div style={{fontSize:20,lineHeight:'22px',color,marginTop:2}}>{down?'v1.1 · Unreachable':stale?'v1.0 only':index===2&&s.cVerified?'v1.1 · Ready':'v1.1 · Present'}</div>
 </div></Label>;
}
function FailureLegend({s}:{s:FailoverState}){
 const entries=[['Request',REQUEST],...(s.hitActive||s.cResponding?[['Response',AUTHORIZED]]:[]),...(s.aUnavailable?[['Unavailable',BLOCKED]]:[])];
 return <div style={{position:'absolute',right:88,top:44,display:'flex',gap:20,padding:'10px 15px',background:'#0d1926e8',border:'1px solid #263a4b',borderRadius:7,opacity:s.later}}>
 {entries.map(([label,color])=><span key={label} style={{display:'inline-flex',gap:9,alignItems:'center',color:'#cbd8e2',fontSize:24,fontWeight:500,whiteSpace:'nowrap'}}><span style={{width:25,height:4,background:color,borderRadius:2}}/>{label}</span>)}</div>;
}
function FocusCard({s}:{s:FailoverState}){
 let title='Later patch rollout',line='Illustrative failure scenario',accent=CONTROL;
 if(s.aUnavailable){title='Region A unavailable';line='Origin request cannot complete';accent=BLOCKED;}
 if(s.hitActive){title='Authorized cache hit';line='No origin request required';accent=AUTHORIZED;}
 if(s.missActive){title='Cache miss · v1.1';line='Origin still required';accent=REQUEST;}
 if(s.bActive){title='Region B · Online';line=s.bError?'Required object missing':'Requesting v1.1';accent=s.bError?BLOCKED:CONTROL;}
 if(s.cActive){title='Region C';line=s.cVerified?'Correct version · Spare capacity':'Checking destination';accent=s.cResponding?AUTHORIZED:CONTROL;}
 if(s.routingOnly){title='Routing';line='Online does not mean ready';accent=REQUEST;}
 if(s.compare>.005){title='Correct destination';line='Availability + version + capacity';accent=AUTHORIZED;}
 return <div style={{position:'absolute',left:112,top:122,width:420,opacity:s.later,padding:'15px 20px',boxSizing:'border-box',border:'1px solid #354858',borderLeft:'3px solid '+accent,borderRadius:9,background:'linear-gradient(115deg,#182935,#0e1b28)',boxShadow:'0 8px 22px #050b1540'}}>
 <div style={{fontSize:28,fontWeight:650,color:WHITE}}>{title}</div><div style={{fontSize:23,marginTop:9,color:accent,whiteSpace:'normal'}}>{line}</div></div>;
}
const packetAt=(route:V3[],t:number):V3=>{const a=sampled(route,t);return [a[0],.48,a[2]];};

type Metric=ReturnType<typeof shot10State>;
const PANEL='#101f2ded',BORDER='#344b5c';
function MetricLab({m}:{m:Metric}){
 const left=112,top=520;
 const numberStyle={fontVariantNumeric:'tabular-nums',fontWeight:650,letterSpacing:'-.04em'} as const;
 return <div style={{position:'absolute',left,top,width:1696,height:410,opacity:m.reveal,transform:'translateY('+((1-m.transition)*36)+'px)',fontFamily:AT_FONT,color:WHITE}}>
 <div style={{display:'flex',justifyContent:'space-between',alignItems:'center',height:46,marginBottom:15}}><div style={{fontSize:28,color:'#b9c9d4',letterSpacing:'.045em'}}>Illustrative traffic sample</div><div style={{fontSize:23,color:'#a2b7c8'}}>100 requests · Same workload</div></div>
 <div style={{display:'flex',gap:24}}>
 <div style={{width:642,height:345,boxSizing:'border-box',border:'1px solid '+BORDER,borderRadius:12,background:'linear-gradient(130deg,#142837,#0d1826)',padding:'22px 24px',display:'flex',gap:24}}>
 <div style={{display:'grid',gridTemplateColumns:'repeat(10, 22px)',gridTemplateRows:'repeat(10, 22px)',gap:5,alignContent:'center',width:265,flexShrink:0}}>
 {Array.from({length:100},(_,i)=>{const active=i<m.counted,miss=i===99&&m.miss===1;return <div key={i} style={{width:22,height:22,boxSizing:'border-box',borderRadius:3,background:active?(miss?CONTROL:AUTHORIZED):'#253c4a',border:'1px solid '+(active?(miss?'#ffcd82':'#ace9c4'):'#3c5361'),boxShadow:active?'0 0 6px '+(miss?'#edb65c44':'#85d4a733'):'none'}}/>;})}
 </div>
 <div style={{flex:1,minWidth:0,display:'flex',flexDirection:'column',justifyContent:'center'}}>
 <div style={{fontSize:28,color:'#b4c6d2'}}>Request Hit Ratio</div>
 <div style={{...numberStyle,fontSize:84,color:AUTHORIZED,opacity:m.reveal}}>99%</div>
 <div style={{fontSize:25,color:AUTHORIZED,marginTop:8,opacity:m.counted>0?1:0}}>{m.hits} cache hits</div>
 <div style={{fontSize:25,color:CONTROL,marginTop:8,opacity:m.miss}}>1 cache miss</div>
 <div style={{fontSize:22,color:'#a6bac9',marginTop:18,opacity:m.comparison}}>How many requests?</div>
 </div></div>
 <div style={{width:1030,height:345,boxSizing:'border-box',border:'1px solid '+BORDER,borderRadius:12,background:'linear-gradient(130deg,#142837,#0d1826)',padding:'22px 26px',opacity:m.payload}}>
 <div style={{display:'flex',alignItems:'baseline',justifyContent:'space-between'}}><div style={{fontSize:28,color:'#b4c6d2'}}>Byte Hit Ratio</div><div style={{...numberStyle,fontSize:68,color:AUTHORIZED,opacity:m.byteReveal}}>49.7%</div></div>
 <div style={{display:'flex',gap:12,marginTop:8,height:78}}>
 <div style={{width:470,boxSizing:'border-box',border:'1px solid #456b5b',borderRadius:7,background:'#142f2b',padding:10,opacity:m.smallReveal}}>
 <div style={{display:'grid',gridTemplateColumns:'repeat(33, 1fr)',gap:2,height:26}}>{Array.from({length:99},(_,i)=><span key={i} style={{background:AUTHORIZED,borderRadius:1}}/>)}</div><div style={{fontSize:21,marginTop:5,color:AUTHORIZED}}>99 × 1 MB</div></div>
 <div style={{width:475,boxSizing:'border-box',border:'1px solid #866337',borderRadius:7,background:'#3b3024',padding:10,opacity:m.largeReveal}}><div style={{height:26,borderRadius:3,background:'linear-gradient(90deg,#c99448,#edb65c)',width:'100%'}}/><div style={{fontSize:21,marginTop:5,color:CONTROL}}>1 × 100 MB</div></div>
 </div>
 <div style={{height:49,display:'flex',overflow:'hidden',borderRadius:6,marginTop:18,border:'1px solid #4b606c',opacity:m.totalReveal}}>
 <div style={{width:(99/199*100)+'%',background:'#477f65',display:'flex',alignItems:'center',justifyContent:'center',fontSize:25,color:'#effaf2'}}>99 MB · Cache</div>
 <div style={{width:(100/199*100)+'%',background:'#9d713a',display:'flex',alignItems:'center',justifyContent:'center',fontSize:25,color:'#fff3df'}}>100 MB · Origin</div>
 </div>
 <div style={{display:'flex',justifyContent:'space-between',fontSize:25,marginTop:12,color:'#c4d2dc'}}><span style={{opacity:m.totalReveal}}>199 MB requested</span><span style={{opacity:m.cachedReveal,color:AUTHORIZED}}>99 MB cached</span></div>
 <div style={{fontSize:22,color:'#a6bac9',marginTop:9,opacity:m.comparison}}>How much data?</div>
 </div></div>
 </div>;
}

type Volume=ReturnType<typeof shot11State>;
function VolumeLab({n}:{n:Volume}){
 const row=({title,amount,color}:{title:string;amount:string;color:string})=><div style={{display:'flex',justifyContent:'space-between',alignItems:'baseline',gap:12}}><span style={{fontSize:27,color:'#b9cad5'}}>{title}</span><span style={{fontSize:48,fontWeight:700,color,fontVariantNumeric:'tabular-nums'}}>{amount}</span></div>;
 return <div style={{position:'absolute',left:112,top:520,width:1696,height:410,opacity:n.newLabOpacity,fontFamily:AT_FONT,color:WHITE}}>
 <div style={{position:'absolute',inset:0,opacity:n.trafficOpacity}}>
 <div style={{display:'flex',justifyContent:'space-between',alignItems:'baseline',height:54}}><div style={{fontSize:30,color:'#b9c9d4'}}>Illustrative delivery volume</div><div style={{fontSize:27,color:REQUEST}}>Same user demand</div></div>
 <div style={{position:'absolute',left:0,top:65,width:1696,height:327,boxSizing:'border-box',border:'1px solid '+BORDER,borderRadius:12,background:'linear-gradient(130deg,#142837,#0d1826)',padding:'22px 30px'}}>
 {row({title:'Data delivered to players',amount:'200 PB',color:WHITE})}
 <div style={{display:'flex',height:38,borderRadius:6,overflow:'hidden',background:'#2b4555',marginTop:10}}>
 <div style={{width:95*n.ratioReveal+'%',background:'#477f65'}}/><div style={{width:5*n.upstreamReveal+'%',background:'#c99448'}}/>
 </div>
 <div style={{display:'flex',justifyContent:'space-between',marginTop:15,height:58,opacity:n.ratioReveal}}>
 <div style={{fontSize:30,color:AUTHORIZED}}>190 PB · Served at measured cache</div>
 <div style={{fontSize:30,color:CONTROL,opacity:n.upstreamReveal}}>10 PB · Further upstream</div>
 </div>
 <div style={{display:'flex',alignItems:'center',gap:16,height:58,opacity:n.routeReveal}}>
 <div style={{width:240,fontSize:26,color:WHITE}}>Players</div>
 <div style={{flex:1,height:14,background:AUTHORIZED,borderRadius:5,position:'relative',overflow:'hidden'}}>{[0,1,2,3,4].map(i=><span key={i} style={{position:'absolute',top:3,left:((1-(n.f+i*34)%170/170)*94)+'%',width:18,height:8,background:'#d1f6df',borderRadius:3}}/>)}</div>
 <div style={{width:278,textAlign:'center',border:'1px solid #456b5b',padding:10,borderRadius:8,background:'#142f2b',fontSize:26}}>Measured cache</div>
 <div style={{width:180,height:4,background:CONTROL,borderRadius:2,opacity:n.upstreamReveal,position:'relative'}}><span style={{position:'absolute',left:((1-n.f%96/96)*95)+'%',top:-3,width:14,height:10,borderRadius:2,background:'#ffcf8f'}}/></div>
 <div style={{width:275,textAlign:'center',fontSize:26,color:'#d7e3eb'}}>Upstream</div>
 </div>
 <div style={{marginTop:10,fontSize:23,color:'#a6bac9',opacity:n.extraReveal}}>Other cache layers may serve part of the 10 PB before it reaches origin.</div>
 </div></div>
 <div style={{position:'absolute',inset:0,opacity:n.costOpacity}}>
 <div style={{fontSize:30,color:'#b9c9d4',height:65}}>Cost does not disappear</div>
 <div style={{display:'flex',gap:24}}>
 {([['Delivery','200 PB to players',REQUEST],['Storage','Copies across layers',CONTROL],['Requests','Processing each request',AUTHORIZED]] as const).map(([label,body,color],i)=><div key={label} style={{width:549,height:245,boxSizing:'border-box',padding:'30px 28px',border:'1px solid '+BORDER,borderRadius:12,background:'linear-gradient(130deg,#142837,#0d1826)'}}>
 <svg width="86" height="74" viewBox="0 0 86 74" style={{marginBottom:15}}>{i===0?<g stroke={color} fill="none" strokeWidth="5"><path d="M7 25 H74 M60 13 L74 25 60 37 M79 53 H12 M26 41 L12 53 26 65"/></g>:i===1?<g stroke={color} fill="none" strokeWidth="4">{[4,26,48].map(y=><g key={y}><rect x="7" y={y} width="72" height="18" rx="4"/><circle cx="67" cy={y+9} r="2" fill={color}/></g>)}</g>:<g stroke={color} fill="none" strokeWidth="4">{[9,32,55].map(y=><g key={y}><rect x="5" y={y} width="22" height="12" rx="3"/><path d={'M34 '+(y+6)+' H78'}/></g>)}</g>}</svg>
 <div style={{fontSize:35,fontWeight:650}}>{label}</div><div style={{fontSize:26,color:'#abc0cf',marginTop:9}}>{body}</div>
 </div>)}</div>
 <div style={{fontSize:27,color:CONTROL,marginTop:22,opacity:n.delayReveal}}>Additional layers can add cost and delay on misses.</div>
 </div>
 <div style={{position:'absolute',inset:0,opacity:n.outcomeOpacity}}>
 <div style={{fontSize:30,color:'#b9c9d4',height:65}}>Measure the service, not just the hit ratio</div>
 <div style={{display:'flex',gap:24}}>
 {([['Download completion','Can users finish?',n.completion],['Download time','How long does it take?',n.time],['Origin load','Are origins overloaded?',n.load]] as const).map(([label,body,show],i)=><div key={label} style={{width:549,height:245,boxSizing:'border-box',padding:'28px',border:'1px solid '+BORDER,borderRadius:12,background:'linear-gradient(130deg,#142837,#0d1826)',opacity:show}}>
 <svg width="82" height="78" viewBox="0 0 82 78" style={{marginBottom:10}}>{i===0?<g fill="none" stroke={AUTHORIZED} strokeWidth="5"><rect x="7" y="12" width="68" height="52" rx="6"/><path d="M22 37 L35 50 61 24"/></g>:i===1?<g fill="none" stroke={REQUEST} strokeWidth="5"><circle cx="41" cy="39" r="31"/><path d="M41 19 V39 L58 48"/></g>:<g fill="none" stroke={CONTROL} strokeWidth="4"><rect x="7" y="8" width="68" height="62" rx="5"/><path d="M17 56 H25 V42 H36 V30 H47 V46 H59 V19 H65"/></g>}</svg>
 <div style={{fontSize:35,fontWeight:650}}>{label}</div><div style={{fontSize:26,color:'#abc0cf',marginTop:9}}>{body}</div>
 </div>)}</div>
 <div style={{fontSize:31,marginTop:22,color:AUTHORIZED,opacity:n.final}}>Better service · Sustainable cost</div>
 </div>
 </div>;
}


type Finale=ReturnType<typeof shot12State>;
const RECAP=[['Pre-loading','More time to deliver'],['CDN','Bytes closer to players'],['Shared fetches','One fetch, many requests'],['Access checks','Protected content'],['Versioned pieces','Recover interrupted downloads']] as const;
function FinaleLab({v}:{v:Finale}){
 return <div style={{position:'absolute',left:112,top:720,width:1696,height:284,color:WHITE,fontFamily:AT_FONT}}>
 <div style={{position:'absolute',inset:0,opacity:v.consoleOpacity}}>
 <div style={{display:'flex',gap:24}}>
 <div style={{width:640,boxSizing:'border-box',padding:'24px 28px',border:'1px solid '+BORDER,borderRadius:12,background:'linear-gradient(130deg,#142837,#0d1826)'}}>
 <div style={{fontSize:26,color:'#abc0cf'}}>GTA VI · Download complete</div><div style={{fontSize:65,color:AUTHORIZED,fontWeight:700}}>100%</div><div style={{height:8,borderRadius:4,background:AUTHORIZED,marginTop:12}}/><div style={{fontSize:24,color:REQUEST,marginTop:12,opacity:v.preloadWindow}}>9-day pre-load window</div>
 </div>
 <div style={{flex:1,padding:'24px 28px',border:'1px solid '+BORDER,borderRadius:12,background:'linear-gradient(130deg,#142837,#0d1826)'}}>
 <div style={{fontSize:34,color:CONTROL,opacity:v.permission}}>Downloaded ≠ Ready to play</div>
 <div style={{display:'flex',alignItems:'center',gap:18,marginTop:20}}>
 {([['Verify',v.verify],['Install',v.verify],['Release authorization',v.release]] as const).map(([label,alpha],i)=><React.Fragment key={label}>{i>0&&<span style={{color:'#718a9c',fontSize:30,opacity:alpha}}>→</span>}<div style={{padding:'13px 15px',border:'1px solid #6b583a',borderRadius:7,background:'#30291f',fontSize:25,color:CONTROL,opacity:alpha}}>{label}</div></React.Fragment>)}
 </div><div style={{fontSize:23,marginTop:16,color:'#b7c8d4',opacity:v.release}}>Conditions for launch · Not a confirmed unlock</div>
 </div></div></div>
 <div style={{position:'absolute',inset:0,opacity:v.recapOpacity}}>
 <div style={{fontSize:27,color:'#a6bac9',marginBottom:20}}>One delivery journey</div>
 <div style={{display:'flex',gap:12}}>{RECAP.map(([title,body],i)=><div key={title} style={{width:330,boxSizing:'border-box',padding:'20px 18px',height:167,border:'1px solid '+(v.step===i?REQUEST:BORDER),borderTop:'3px solid '+(i<=v.step?AUTHORIZED:'#32495c'),borderRadius:9,background:'linear-gradient(135deg,#142837,#0d1826)',opacity:i<=v.step?1:.18}}><div style={{fontSize:26,fontWeight:650}}>{title}</div><div style={{fontSize:23,lineHeight:'29px',marginTop:12,color:'#b1c5d3'}}>{body}</div></div>)}</div>
 </div>
 <div style={{position:'absolute',inset:0,opacity:v.applicationOpacity}}>
 <div style={{fontSize:28,color:'#a6bac9',marginBottom:18}}>The same architecture choices</div>
 <div style={{display:'flex',gap:24}}>{(['Software updates','Large AI models','Mass file delivery'] as const).map((label,i)=><div key={label} style={{width:549,boxSizing:'border-box',padding:'22px 26px',height:170,border:'1px solid '+BORDER,borderRadius:10,background:'linear-gradient(135deg,#142837,#0d1826)'}}>
 <svg width="68" height="62" viewBox="0 0 68 62" style={{marginBottom:7}}>{i===0?<g fill="none" stroke={REQUEST} strokeWidth="4"><rect x="7" y="7" width="54" height="45" rx="5"/><path d="M34 15 V39 M23 29 L34 40 45 29"/></g>:i===1?<g stroke={REQUEST} strokeWidth="3" fill="#132a38"><path d="M12 14 L34 31 56 14 M12 48 L34 31 56 48"/>{[[12,14],[56,14],[34,31],[12,48],[56,48]].map(([x,y])=><circle key={x+','+y} cx={x} cy={y} r="7"/>)}</g>:<g stroke={REQUEST} strokeWidth="4" fill="none"><rect x="4" y="20" width="23" height="23" rx="4"/><path d="M27 31 H39 M39 31 V10 H49 M39 31 H49 M39 31 V52 H49"/>{[5,26,47].map(y=><rect key={y} x="49" y={y} width="14" height="10" rx="2"/>)}</g>}</svg><div style={{fontSize:34,fontWeight:650}}>{label}</div></div>)}</div>
 <div style={{fontSize:26,color:CONTROL,marginTop:15,opacity:v.infra}}>More infrastructure is not always the answer.</div>
 </div>
 <div style={{position:'absolute',left:0,right:0,top:35,textAlign:'center',opacity:v.closingOpacity}}><div style={{fontSize:57,fontWeight:700,letterSpacing:'-.035em',color:WHITE}}>Design for less repeated work.</div><div style={{fontSize:28,color:'#a9bfce',marginTop:18}}>Architectural Thinking</div></div>
 </div>;
}

export const Shot12GeneratedScene:React.FC<Shot12Props>=p=>{
 const frame=useCurrentFrame(),config=useVideoConfig();
 if(config.width!==1920||config.height!==1080||config.fps!==30||config.durationInFrames!==p.durationInFrames)throw Error('SHOT12_FORMAT');
 validateShot12(p,p.previewOnly===false);
 const v=shot12State(frame,p),n=v.prior,m=n.prior,s=m.prior,old=s.prior,a=old.prior.prior.aPos,port=clientPort(a);
 const overview=s.pose,home={lookX:a[0]+.8,zoom:105,wide:0,handoff:0,offsetY:.3};
 const near=v.home*(1-v.pullback),pose={lookX:lerp(overview.lookX,home.lookX,near),zoom:lerp(overview.zoom,home.zoom,near),wide:lerp(overview.wide,home.wide,near),handoff:lerp(overview.handoff,home.handoff,near),offsetY:lerp(overview.offsetY??0,home.offsetY,near)};
 const sceneScale=1-.46*m.transition+.19*near+.05*v.pullback,sceneOffsetY=-330*m.transition+100*near+45*v.pullback;
 const insetX=(1-sceneScale)*960,insetY=(1-sceneScale)*540;
 const sceneCrop=`inset(${Math.max(0,insetY+sceneOffsetY)}px ${Math.max(0,insetX*(1-near))}px ${Math.max(0,insetY-sceneOffsetY)}px ${Math.max(0,insetX)}px)`;
 const serviceIn:V3=[SERVICE[0]-1.9,SERVICE[1],SERVICE[2]],serviceOut:V3=[SERVICE[0]+1.9,SERVICE[1],SERVICE[2]];
 const cacheRoute:V3[]=[port,gateIn(0),gateOut(0),keyIn(0),keyOut(0),cachePort];
 const fullRoute=(i:number):V3[]=>[...cacheRoute,...ROUTES[i].slice(1)];
 const cue=p.previousProps.previousProps.previousProps.cueFrames;
 const repeat=(s.f+p.previousProps.previousProps.durationInFrames-1+p.previousProps.durationInFrames-1+frame-cue.SHOT09_E09-84)%160;
 const oldOpacity=1-s.later,oldRequest=s.routeActive&&s.later<.999;
 const routeA=s.missActive?s.aT:0,routeB=s.bActive?s.bT:0,routeC=s.cActive?s.cT:0;
 const term=0;
 return <ATBackground><AbsoluteFill style={{fontFamily:AT_FONT,color:WHITE,fontWeight:600,letterSpacing:'-.025em'}}>
 <AbsoluteFill style={{background:'radial-gradient(ellipse at 38% 62%,#12283a80 0%,transparent 65%)'}}/>
 <AbsoluteFill style={{clipPath:sceneCrop}}>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[6,5,22],zoom:pose.zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
 <Camera pose={pose} sceneScale={sceneScale} sceneOffsetY={sceneOffsetY}/><ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
 <Suspense fallback={null}><ATConsoleV2 position={a} progress={1} storage={0} scale={.73}/></Suspense>
 <group position={[CACHE[0]-4.8,CACHE[1]-1.06,CACHE[2]-1.2]}><ATEdgeCacheV1 reveal={1} hit={true} miss={s.missActive||s.bActive} demand={s.missActive||s.bActive} prewarm={true} prewarmT={1}/></group>
 <ControlService scale={1} query={1}/><Gate show={1} allowed denied thirdAllowed/>
 <Link from={port} to={serviceIn} opacity={.20} color={CONTROL}/><Link from={serviceOut} to={port} opacity={.14} color={GREEN}/>
 <Proof at={[gateIn(0)[0]-.36,.68,gateIn(0)[2]]} scale={.6}/><Proof at={[gateIn(2)[0]-.36,.68,gateIn(2)[2]]} scale={.6}/>
 <IdentitySlot at={keySlot(0)} show={1} accent={AUTHORIZED} active/><IdentitySlot at={keySlot(2)} show={1} accent={VIOLET} active/>
 <Rail from={port} to={gateIn(0)} opacity={.85} color={REQUEST}/><Rail from={gateOut(0)} to={keyIn(0)} opacity={.50} color={REQUEST}/><Rail from={keyOut(0)} to={cachePort} opacity={.35} color={REQUEST}/>
 {REGIONS.map((_,i)=><RegionFailureStorage key={i} index={i} s={s}/>)}<Endpoint show={1}/>
 {ROUTES.map((points,i)=><Route key={i} points={points} alpha={oldOpacity*(s.routeRegion===i&&s.routeActive?.87:.22)+s.later*(i===0&&s.missActive||i===1&&s.bActive||i===2&&s.cActive?.83:.13)} color={REQUEST}/>)}
 {s.aUnavailable&&<Route points={ROUTES[0].slice(-2)} alpha={s.later*.95} color={BLOCKED}/>}
 {s.bError&&<Route points={ROUTES[1].slice(-2)} alpha={.95} color={BLOCKED}/>}
 {s.cResponding&&<Route points={ROUTES[2].slice(-2)} alpha={.86} color={AUTHORIZED}/>}

 {COPY_ROUTES.map((points,i)=><Route key={i} points={points} alpha={.3*oldOpacity} color={CONTROL}/>)}
 {oldRequest&&<KeyToken at={packetAt(ROUTES[s.routeRegion],s.routeT)} scale={.65*oldOpacity} color={REQUEST}/>}
 {s.hitActive&&<Route points={cacheRoute} alpha={.78} color={s.cacheSuccess?AUTHORIZED:REQUEST}/>}
 {s.hitActive&&<KeyToken at={packetAt(cacheRoute,s.cacheSuccess?1-(s.hitCycle-42)/54:s.hitCycle/42)} color={s.cacheSuccess?AUTHORIZED:REQUEST}/>}
 {s.missActive&&<KeyToken at={packetAt(fullRoute(0),Math.min(.99,routeA))} color={routeA>=.99?BLOCKED:REQUEST}/>}
 {s.bActive&&!s.bError&&<KeyToken at={packetAt(fullRoute(1),routeB)} color={REQUEST}/>}
 {s.bError&&<KeyToken at={packetAt(fullRoute(1),1-clamp((s.f-cue.SHOT09_E06)/Math.max(1,cue.SHOT09_E07-cue.SHOT09_E06)))} color={BLOCKED}/>}
 {s.cActive&&!s.cArrived&&<KeyToken at={packetAt(fullRoute(2),routeC)} color={REQUEST}/>}
 {s.cResponding&&s.responseT<1&&<FileToken position={packetAt(fullRoute(2),1-s.responseT)} color={AUTHORIZED} scale={.83}/>}
 {s.cResponding&&repeat>=0&&repeat<70&&m.transition<.999&&<KeyToken at={packetAt(fullRoute(2),repeat/70)} color={REQUEST}/>}
 {s.cResponding&&repeat>=70&&repeat<140&&m.transition<.999&&<FileToken position={packetAt(fullRoute(2),1-(repeat-70)/70)} color={AUTHORIZED} scale={.83}/>}
 {m.transition>.005&&m.counted>0&&(v.home<.5||v.recap>.5)&&[0,1,2].map(i=>{const t=((p.previousProps.durationInFrames-1+frame+i*28)%84)/84;return <KeyToken key={i} at={packetAt(cacheRoute,t<.5?t*2:2-2*t)} color={t<.5?REQUEST:AUTHORIZED} scale={.75}/>;})}
 {m.miss===1&&m.originTravel<1&&<KeyToken at={packetAt(fullRoute(2),m.originTravel)} color={CONTROL}/>}
 {m.largeReveal>0&&m.originPayload<1&&<FileToken position={packetAt(fullRoute(2),1-m.originPayload)} color={CONTROL} scale={1.6}/>}
 {v.step===1&&v.applications<.001&&<Route points={cacheRoute} alpha={.9} color={AUTHORIZED}/>}
 {v.step===2&&v.applications<.001&&<><Route points={ROUTES[2]} alpha={.85} color={REQUEST}/>{[0,1,2].map(k=><KeyToken key={"shared"+k} at={packetAt(cacheRoute,Math.min(1,((frame+k*12)%150)/50))} color={REQUEST} scale={.65}/>)}<FileToken position={packetAt(ROUTES[2],1-(frame%150)/150)} color={AUTHORIZED} scale={.95}/></>}
 {v.step===3&&v.applications<.001&&<Route points={[port,gateIn(0),gateOut(0)]} alpha={.92} color={CONTROL}/>}
 {v.step===4&&v.applications<.001&&<><Route points={[keyOut(0),cachePort]} alpha={.9} color={AUTHORIZED}/><FileToken position={packetAt([keyOut(0),cachePort],1-(frame%100)/100)} color={AUTHORIZED} scale={.9}/></>}
 </ThreeCanvas>
 </AbsoluteFill>
 <AbsoluteFill style={{transformOrigin:'center center',transform:'translateY('+sceneOffsetY+'px) scale('+sceneScale+')'}}>
 <AbsoluteFill style={{opacity:oldOpacity}}><RegionLegend s={old}/>{REGIONS.map((_,i)=><RegionStatus key={i} index={i} s={old}/>)}<ReleaseManifest s={old}/><div style={{position:'absolute',left:112,bottom:112,width:540,display:'flex',flexDirection:'column',gap:15}}><div style={{borderLeft:'3px solid '+REQUEST,padding:'8px 14px',background:'#12212ee8',borderRadius:5,fontSize:29}}>Routing · Where to send</div><div style={{borderLeft:'3px solid '+AUTHORIZED,padding:'8px 14px',background:'#12212ee8',borderRadius:5,fontSize:29}}>Release readiness · Right version</div></div></AbsoluteFill>
 <Label at={[ENDPOINT[0],1.45,ENDPOINT[2]]} pose={pose} lift={61} size={26} opacity={1-near}><DeviceName name="Global endpoint" state="S3 MRAP" color={REQUEST} opacity={1}/></Label>
 <AbsoluteFill style={{opacity:1-m.transition}}><FailureLegend s={s}/><FocusCard s={s}/></AbsoluteFill><AbsoluteFill style={{opacity:1-m.transition}}>{REGIONS.map((_,i)=><FailoverRegionStatus key={i} index={i} s={s}/>)}</AbsoluteFill>
 

 </AbsoluteFill>
 <div style={{position:'absolute',left:112,top:442,width:1696,opacity:m.transition*n.oldLabOpacity,display:'flex',justifyContent:'center',gap:38,fontSize:25,color:'#b9c9d4'}}><span style={{color:AUTHORIZED,opacity:m.counted>0?1:0}}>Cache · {m.hits} hits</span><span style={{color:CONTROL,opacity:m.miss}}>Origin C · 1 miss</span></div>
 <AbsoluteFill style={{opacity:n.oldLabOpacity}}><MetricLab m={m}/></AbsoluteFill>
 <AbsoluteFill style={{opacity:v.oldOpacity}}><VolumeLab n={n}/></AbsoluteFill>
 <FinaleLab v={v}/>
 {term>0&&<Term title={BYTE_TITLE} body={BYTE_BODY} opacity={term}/>}
 {frame===0&&p.previousLastFrameDataUri&&<Img src={p.previousLastFrameDataUri} style={{position:'absolute',inset:0,width:1920,height:1080}}/>}
 </AbsoluteFill></ATBackground>;
};
export const Ep005Shot12PreviewProps=PREVIEW;
