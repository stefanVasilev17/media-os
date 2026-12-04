import React from 'react';
import {AbsoluteFill,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {OrthographicCamera,Vector3,Box3} from 'three';
import {ATBackground,AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {ATPremiumCameraV1,ATProjectBoundsV1,AT_PREMIUM_PALETTE_V1} from '../../components/architectural-thinking/ATPremiumVisualsV1';
import {checkProjectedBounds,checkLabelClearance} from '../../components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import type {V3,Bounds} from '../../components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import {NODES,WORLD_PORTS,CONTROL_BOUNDARY,SHOT01_BODIES,shot01State,shot01View,validateShot01Clock} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';
import type {Shot01Cues,Shot01View} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';
import {EP006LivingWorld} from './EP006LivingWorld';

export const EP006_SHOT01_COMPOSITION='EP006-SHOT01-HUMAN-ACTION-V1-VISUAL';
export const EP006_SOURCE_SHA='cf58a18e7ea3ae68505052be5a87491a994e5644e22f26460db359c70a3f83a6';
type Props={durationInFrames:number;cueFrames:Shot01Cues;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;expectedSourceCommit?:string;sourceSha256?:string;episodeKey?:string;shotKey?:string};
const P=AT_PREMIUM_PALETTE_V1,WHITE='#E4EBF2',MUTED='#A8BDCD',WIDTH=1920,HEIGHT=1080;
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
const rise=(f:number,start:number,len=18)=>{const a=clamp((f-start)/Math.max(1,len));return a*a*(3-2*a);};
const cap:React.CSSProperties={fontSize:29,lineHeight:1.22,color:MUTED,fontWeight:500,letterSpacing:0};
function screenCamera(pose:Shot01View['camera']){
 const camera=new OrthographicCamera(-WIDTH/2,WIDTH/2,HEIGHT/2,-HEIGHT/2,.1,100);
 camera.position.set(...pose.position);camera.zoom=pose.zoom;camera.lookAt(...pose.target);camera.updateProjectionMatrix();camera.updateMatrixWorld();return camera;
}
function project(camera:OrthographicCamera,p:V3){const q=new Vector3(...p).project(camera);return [(q.x+1)*WIDTH/2,(1-q.y)*HEIGHT/2] as const;}
function face(camera:OrthographicCamera,center:V3,w:number,h:number,pw:number,ph:number):React.CSSProperties{
 const [x,y,z]=center;
 const a=project(camera,[x-w/2,y+h/2,z]),b=project(camera,[x+w/2,y+h/2,z]),c=project(camera,[x-w/2,y-h/2,z]);
 const transform='matrix('+[(b[0]-a[0])/pw,(b[1]-a[1])/pw,(c[0]-a[0])/ph,(c[1]-a[1])/ph,a[0],a[1]].join(',')+')';
 return {position:'absolute',left:0,top:0,width:pw,height:ph,transform,transformOrigin:'0 0',overflow:'hidden',pointerEvents:'none'};
}
function body(camera:OrthographicCamera,id:string,position:V3,size:V3):Bounds{
 const min=new Vector3(...position).sub(new Vector3(...size).multiplyScalar(.5));
 const max=new Vector3(...position).add(new Vector3(...size).multiplyScalar(.5));
 return ATProjectBoundsV1(new Box3(min,max),camera,WIDTH,HEIGHT,id);
}
function labelBounds(b:Bounds,w:number):Bounds{
 const x=(b.left+b.right)/2;
 return {id:b.id+'-label',ownerId:b.id,left:x-w/2,right:x+w/2,top:b.bottom+8,bottom:b.bottom+48};
}
function Label({bounds,children,color=WHITE}:{bounds:Bounds;children:React.ReactNode;color?:string}){
 return <div style={{position:'absolute',left:bounds.left,top:bounds.top,width:bounds.right-bounds.left,height:40,textAlign:'center',fontSize:31,fontWeight:650,color,lineHeight:'40px',whiteSpace:'nowrap',textShadow:'0 2px 6px #07101b'}}>{children}</div>;
}
function PlaneMark({size=72}:{size?:number}){
 return <svg width={size} height={size} viewBox="0 0 64 64" aria-hidden="true"><path d="M56 13c-2-2-5-1-8 1L35 25 12 19 7 24l20 12-9 10-9-1-4 4 14 7 6-14 3-4 12 19 5-5-6-23 13-12c3-3 5-6 4-4z" fill={P.information}/></svg>;
}
function PhoneDisplay({camera,f,c,phase}:{camera:OrthographicCamera;f:number;c:Shot01Cues;phase:Shot01View['phase']}){
 const phone=NODES[0],closed=f>=c.close,approved=f>=c.confirm;
 return <div style={{...face(camera,[phone.position[0],phone.position[1],.385],1.89,3.91,400,828),boxSizing:'border-box',background:'linear-gradient(160deg,#132739,#091421)',padding:'44px 25px 24px',fontWeight:600}}>
 <div style={{position:'absolute',top:10,left:150,width:100,height:21,borderRadius:14,background:'#040911'}}/><div style={{position:'absolute',bottom:9,left:143,width:114,height:6,borderRadius:4,background:'#738a9a',opacity:.8}}/>
 {closed?<div style={{position:'absolute',inset:0,display:'flex',flexDirection:'column',alignItems:'center',justifyContent:'center',gap:22,color:'#7891a4'}}><svg width={96} height={100} viewBox="0 0 68 76"><path d="M17 33V21a17 17 0 0 1 34 0v12" fill="none" stroke="#7891a4" strokeWidth="5"/><rect x="7" y="33" width="54" height="38" rx="8" fill="#192b3a" stroke="#7891a4" strokeWidth="4"/><circle cx="34" cy="50" r="4" fill="#7891a4"/></svg><div style={{fontSize:49}}>Locked</div></div>:phase!=='REQUEST'?<div style={{position:'absolute',left:24,right:24,top:100,bottom:120,display:'flex',flexDirection:'column',alignItems:'center',justifyContent:'center',gap:26}}><svg width={96} height={96} viewBox="0 0 64 64"><circle cx="32" cy="32" r="26" stroke={P.authority} strokeWidth="3" fill="#29223b"/><path d="M19 32l9 9 18-21" stroke={P.authority} strokeWidth="5" fill="none" strokeLinecap="round" strokeLinejoin="round"/></svg><div style={{fontSize:42,color:WHITE}}>Authorized</div><div style={{fontSize:82,lineHeight:1,color:P.information,fontWeight:750}}>$500</div><div style={{fontSize:35,color:MUTED}}>Maximum</div></div>:<>
 <div style={{height:62,display:'flex',alignItems:'center',justifyContent:'space-between',fontSize:34,color:WHITE,borderBottom:'2px solid #355165'}}><span>AI assistant</span><svg width={36} height={36} viewBox="0 0 36 36"><path d="M18 1L23 13L35 18L23 23L18 35L13 23L1 18L13 13Z" fill={P.information}/></svg></div>
 <div style={{position:'absolute',left:25,right:25,top:136,bottom:156,border:'1px solid #375468',background:'linear-gradient(150deg,#1b3446,#132332)',borderRadius:24,padding:'20px 20px',boxSizing:'border-box'}}>
 <div style={{display:'flex',justifyContent:'center',marginBottom:15}}><PlaneMark size={92}/></div>
 <div style={{fontSize:40,letterSpacing:'-.025em',lineHeight:1.08,textAlign:'center',color:WHITE}}>{f>=c.intent?'Find a flight'.slice(0,Math.max(1,Math.ceil(13*clamp((f-c.intent+1)/18)))):'How can I help?'}</div>
 <div style={{position:'absolute',left:20,right:20,top:180,bottom:20,display:'flex',flexDirection:'column',gap:12}}>
 <div style={{fontSize:42,lineHeight:1.10,color:P.information,opacity:f>=c.intent?1:0}}>New York{f>=c.destination&&<span> →<br/>London</span>}</div>
 <div style={{fontSize:34,color:MUTED,opacity:f>=c.departure?1:0}}>Next Friday</div>
 <div style={{borderTop:'2px solid #3c5262',paddingTop:12,opacity:f>=c.budget?1:0}}><div style={{fontSize:66,lineHeight:1,color:P.information,fontWeight:750}}>$500</div><div style={{fontSize:30,color:MUTED}}>Maximum{f>=c.fees?' · all fees':''}</div></div>
 </div>
 </div>
 <div style={{position:'absolute',left:25,right:25,bottom:72,height:66,display:'flex',alignItems:'center',justifyContent:'center',borderRadius:16,background:approved?'#42375c':'#25596b',border:'2px solid '+(approved?P.authority:'#578b9c'),fontSize:34,fontWeight:750,opacity:f>=c.booking?1:.28,transform:approved?'scale('+(1-.04*Math.max(0,1-(f-c.confirm)/10))+')':'none'}}>{approved?'Authorized':'Authorize'}</div>
 <div style={{position:'absolute',left:25,right:25,bottom:25,textAlign:'center',fontSize:27,color:MUTED,opacity:f>=c.booking?1:0}}>Book if suitable</div>
 </>}
 </div>;
}
function IntentReadout({frame,c,bounds}:{frame:number;c:Shot01Cues;bounds:Bounds}){
 const active=frame>=c.intent;
 const rows=[
  {at:c.intent,key:'FLIGHT ROUTE',main:frame>=c.destination?'New York → London':'New York',detail:frame>=c.destination?'One flight':'Departure city',color:P.information},
  {at:c.departure,key:'DEPARTURE',main:'Next Friday',detail:'1 ticket',color:P.information},
  {at:c.budget,key:'BUDGET',main:'$500 maximum',detail:frame>=c.fees?'Including all fees':'Spending limit',color:P.information}
 ];
 return <div style={{position:'absolute',left:bounds.left,top:bounds.top,width:bounds.right-bounds.left,height:bounds.bottom-bounds.top,boxSizing:'border-box',fontWeight:600,opacity:rise(frame,c.open,18)}}>
 <div style={{...cap,color:P.information,letterSpacing:2}}>{active?'PURCHASE INTENT':'AI ASSISTANT'}</div>
 <div style={{fontSize:55,lineHeight:1.07,fontWeight:700,letterSpacing:'-.03em',marginTop:18}}>{active?'One instruction.':'One simple instruction.'}</div>
 <div style={{...cap,marginTop:19}}>{active?'A request with explicit constraints.':'From a request to a real action.'}</div>
 {active&&<div style={{position:'relative',marginTop:36,borderLeft:'3px solid #547f92',paddingLeft:30,display:'flex',flexDirection:'column',gap:20}}>
 {rows.map(row=>{const a=rise(frame,row.at,16);return <div key={row.key} style={{opacity:a,transform:'translateY('+((1-a)*10)+'px)',position:'relative',height:142,boxSizing:'border-box',padding:'15px 24px',border:'1px solid #34516a',background:'linear-gradient(110deg,#182637,#101b28)',borderRadius:13}}>
 <div style={{position:'absolute',left:-43,top:25,width:21,height:21,borderRadius:12,background:row.color,border:'3px solid #101b28'}}/>
 <div style={{fontSize:24,color:row.color,letterSpacing:1.2}}>{row.key}</div><div style={{fontSize:42,lineHeight:1.10,marginTop:5,fontWeight:700}}>{row.main}</div><div style={{...cap,fontSize:27,marginTop:6}}>{row.detail}</div>
 </div>;})}</div>}
 {frame>=c.booking&&<div style={{...cap,marginTop:24,color:WHITE,opacity:rise(frame,c.booking,14)}}>Book it only if the flight is suitable.</div>}
 </div>;
}
function RiskReadout({frame,c,bounds}:{frame:number;c:Shot01Cues;bounds:Bounds}){
 const following=frame>=c.followMoney;
 return <div style={{position:'absolute',left:bounds.left,top:bounds.top,width:bounds.right-bounds.left,height:bounds.bottom-bounds.top,fontWeight:650,boxSizing:'border-box'}}>
 <div style={{...cap,color:following?P.information:P.waiting,letterSpacing:2}}>{following?'THE NEXT STEP':'THE FINANCIAL BOUNDARY'}</div>
 <div style={{fontSize:54,lineHeight:1.08,fontWeight:750,marginTop:22,letterSpacing:'-.03em'}}>{following?'Follow the money.':frame>=c.limitQuestion?'What controls the spend?':'A better flight?'}</div>
 {!following&&<><div style={{marginTop:38,border:'1px solid #3d6579',borderLeft:'4px solid '+P.information,background:'linear-gradient(110deg,#182c3a,#101c2a)',borderRadius:13,padding:'18px 27px',boxSizing:'border-box'}}>
 <div style={{...cap,color:P.information,letterSpacing:1,fontSize:26}}>AUTHORIZED LIMIT</div><div style={{fontSize:112,color:P.information,lineHeight:1.02,fontWeight:750}}>$500</div><div style={{...cap,marginTop:5}}>Including all fees</div></div>
 {frame>=c.higherPrice&&<div style={{marginTop:22,border:'1px solid #756247',borderLeft:'4px solid '+P.waiting,background:'linear-gradient(110deg,#2c2823,#181e26)',borderRadius:13,padding:'18px 27px',boxSizing:'border-box',opacity:rise(frame,c.higherPrice,18)}}>
 <div style={{...cap,color:P.waiting,letterSpacing:1,fontSize:26}}>HYPOTHETICAL OFFER</div><div style={{fontSize:112,color:P.waiting,lineHeight:1.02,fontWeight:750}}>$600</div><div style={{...cap,marginTop:5}}>Not an authorized payment</div></div>}</>}
 {following&&<div style={{...cap,fontSize:35,marginTop:35}}>The result depends on the system beyond the agent.</div>}
 </div>;
}
export const Shot01GeneratedScene:React.FC<Props>=props=>{
 const f=useCurrentFrame(),config=useVideoConfig(),c=props.cueFrames;
 if(config.width!==WIDTH||config.height!==HEIGHT||config.fps!==30||config.durationInFrames!==props.durationInFrames)throw Error('EP006_SHOT01_DIMENSION_OR_DURATION_MISMATCH');
 if(!Number.isSafeInteger(props.durationInFrames)||props.durationInFrames<600||props.durationInFrames>9000)throw Error('EP006_DURATION_BOUND');
 validateShot01Clock(c,props.durationInFrames);
 if(props.previewOnly!==false||props.directorCpuApproved!==true||props.sourceSha256!==EP006_SOURCE_SHA||props.episodeKey!=='EP006'||props.shotKey!=='SHOT01'||!/^[a-f0-9]{40}$/.test(props.expectedSourceCommit??'')||!/^[a-f0-9-]{36}$/.test(props.voiceTakeId??''))throw Error('EP006_EXACT_PRODUCTION_INPUT_REQUIRED');
 const s=shot01State(f,c,props.durationInFrames),v=shot01View(f,c,props.durationInFrames),camera=screenCamera(v.camera);
 const nodes=[...NODES,CONTROL_BOUNDARY];
 const bodies=v.bodyIds.map(id=>{const node=nodes.find(n=>n.id===id)!;return body(camera,id,node.position,SHOT01_BODIES[id]);});
 const names:Record<string,string>={phone:f>=c.close?'Phone · locked':'Phone',intent:'Purchase intent',agent:'AI agent',boundary:'Control boundary'};
 const labels=v.phase==='REQUEST'?[]:bodies.map(b=>labelBounds(b,b.id==='boundary'?260:b.id==='intent'?300:b.id==='phone'?260:240));
 const overlay=[...(v.panel?[v.panel]:[]),...(v.heading?[v.heading]:[]),...(v.caption?[v.caption]:[])];
 if(!checkProjectedBounds([...bodies,...labels,...overlay],WIDTH,HEIGHT,24).fits||!checkLabelClearance([...labels,...overlay],bodies).clear)throw Error('EP006_V3_PROJECTED_BOUNDS_OR_LABEL_CLEARANCE');
 const dock=WORLD_PORTS.find(p=>p.id==='intent.input')!;
 const [px,py]=project(camera,dock.position);
 return <ATBackground><AbsoluteFill style={{fontFamily:AT_FONT,color:WHITE,fontWeight:600,letterSpacing:'-.025em'}}>
 <AbsoluteFill style={{background:'radial-gradient(ellipse at 38% 62%,#12283a80 0%,transparent 65%)'}}/>
 <ThreeCanvas width={WIDTH} height={HEIGHT} orthographic camera={{position:v.camera.position,zoom:v.camera.zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
 <ATPremiumCameraV1 {...v.camera}/>
 <ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={9} distance={20}/>
 <EP006LivingWorld frame={f} cues={c} durationInFrames={props.durationInFrames}/>
 </ThreeCanvas>
 {v.bodyIds.includes('phone')&&<PhoneDisplay camera={camera} f={f} c={c} phase={v.phase}/>}
 {v.phase==='REQUEST'&&v.panel&&<>
 {s.intentVisible&&<svg width={1920} height={1080} viewBox="0 0 1920 1080" style={{position:'absolute',inset:0,pointerEvents:'none'}}><path d={'M '+px+' '+py+' H '+v.panel.left} fill="none" stroke={P.information} strokeWidth={2.5} opacity={.55}/></svg>}
 <IntentReadout frame={f} c={c} bounds={v.panel}/>
 </>}
 {v.bodyIds.includes('intent')&&<div style={{...face(camera,[NODES[1].position[0]+.68,NODES[1].position[1],NODES[1].position[2]+.45],1.30,1.82,270,378),boxSizing:'border-box',padding:'37px 9px 10px',fontWeight:700}}>
 <div style={{fontSize:45,lineHeight:1.10,color:WHITE}}>NYC →<br/>London</div><div style={{fontSize:36,marginTop:18,color:MUTED}}>Next Friday</div><div style={{fontSize:72,color:P.information,marginTop:27,lineHeight:1}}>$500</div><div style={{fontSize:36,color:MUTED,marginTop:6}}>All fees</div>
 </div>}
 {labels.map(b=><Label key={b.id} bounds={b} color={b.ownerId==='agent'&&s.agentProcessing?P.information:b.ownerId==='boundary'?MUTED:WHITE}>{names[b.ownerId!]}</Label>)}
 {v.heading&&<div style={{position:'absolute',left:v.heading.left,top:v.heading.top,width:v.heading.right-v.heading.left,height:90,display:'flex',alignItems:'center',gap:28}}><div style={{width:7,height:56,background:P.information,borderRadius:3}}/><div style={{fontSize:53,fontWeight:700,letterSpacing:'-.025em'}}>{v.phase==='PROCESS'?'The agent keeps working.':v.phase==='HANDOFF'?'Follow the money.':'From instruction to action.'}</div><div style={{marginLeft:'auto',fontSize:29,letterSpacing:1.2,color:v.phase==='PROCESS'?P.information:MUTED}}>{v.phase==='PROCESS'?'REQUEST IN PROGRESS':''}</div></div>}
 {v.caption&&<div style={{position:'absolute',left:v.caption.left,top:v.caption.top,width:v.caption.right-v.caption.left,height:70,textAlign:'center',fontSize:34,lineHeight:'60px',color:MUTED,fontWeight:550}}>{v.phase==='HANDOFF'?'The spending limit remains unchanged.':f<c.close?'The confirmed instruction is handed to the agent.':'The app is closed. The request continues.'}</div>}
 {v.phase==='RISK'&&v.panel&&<RiskReadout frame={f} c={c} bounds={v.panel}/>}
 </AbsoluteFill></ATBackground>;
};
