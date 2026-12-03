import React from 'react';
import {AbsoluteFill,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {OrthographicCamera,Vector3,Box3} from 'three';
import {ATBackground,AT_FONT} from '../../components/architectural-thinking/ATVisualPrimitives';
import {ATPremiumCameraV1,ATProjectBoundsV1,AT_PREMIUM_PALETTE_V1} from '../../components/architectural-thinking/ATPremiumVisualsV1';
import {checkProjectedBounds,checkLabelClearance} from '../../components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import type {V3,Bounds} from '../../components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import {NODES,CONTROL_BOUNDARY,shot01State,shot01CameraPose,validateShot01Clock} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';
import type {Shot01Cues} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';
import {EP006LivingWorld} from './EP006LivingWorld';

export const EP006_SHOT01_COMPOSITION='EP006-SHOT01-HUMAN-ACTION-V1-VISUAL';
export const EP006_SOURCE_SHA='cf58a18e7ea3ae68505052be5a87491a994e5644e22f26460db359c70a3f83a6';
type Props={durationInFrames:number;cueFrames:Shot01Cues;previewOnly:boolean;directorCpuApproved?:boolean;voiceTakeId?:string;expectedSourceCommit?:string;sourceSha256?:string;episodeKey?:string;shotKey?:string};
const P=AT_PREMIUM_PALETTE_V1;
const TEXT='#E4EBF2';
const WIDTH=1920,HEIGHT=1080;
function screenCamera(pose:ReturnType<typeof shot01CameraPose>){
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
 return {id:b.id+'-label',ownerId:b.id,left:x-w/2,right:x+w/2,top:b.top-44,bottom:b.top-8};
}
function Label({bounds,children,color=TEXT}:{bounds:Bounds;children:React.ReactNode;color?:string}){
 return <div style={{position:'absolute',left:bounds.left,top:bounds.top,width:bounds.right-bounds.left,height:36,textAlign:'center',fontSize:26,fontWeight:700,color,letterSpacing:'.02em',lineHeight:'36px',whiteSpace:'nowrap'}}>{children}</div>;
}
const booking='If you find a suitable flight, book it.';
const fraction=(v:number)=>Math.max(0,Math.min(1,v));
const typing=(s:string,p:number)=>s.slice(0,Math.floor(s.length*fraction(p)));
export const Shot01GeneratedScene:React.FC<Props>=props=>{
 const f=useCurrentFrame(),config=useVideoConfig(),c=props.cueFrames;
 if(config.width!==WIDTH||config.height!==HEIGHT||config.fps!==30||config.durationInFrames!==props.durationInFrames)throw Error('EP006_SHOT01_DIMENSION_OR_DURATION_MISMATCH');
 if(!Number.isSafeInteger(props.durationInFrames)||props.durationInFrames<600||props.durationInFrames>9000)throw Error('EP006_DURATION_BOUND');
 validateShot01Clock(c,props.durationInFrames);
 if(props.previewOnly!==false||props.directorCpuApproved!==true||props.sourceSha256!==EP006_SOURCE_SHA||props.episodeKey!=='EP006'||props.shotKey!=='SHOT01'||!/^[a-f0-9]{40}$/.test(props.expectedSourceCommit??'')||!/^[a-f0-9-]{36}$/.test(props.voiceTakeId??''))throw Error('EP006_EXACT_PRODUCTION_INPUT_REQUIRED');
 const s=shot01State(f,c,props.durationInFrames),pose=shot01CameraPose(f,c,props.durationInFrames),camera=screenCamera(pose);
 const [phone,intent,agent]=NODES;
 const phoneBody=body(camera,'phone',phone.position,[2.52,4.52,.62]);
 const intentBody=body(camera,'intent',intent.position,[2.25,1.85,.56]);
 const agentBody=body(camera,'agent',agent.position,[4.02,3.12,.94]);
 const boundaryBody=body(camera,'boundary',CONTROL_BOUNDARY.position,[.95,1.72,.66]);
 const bodies=[phoneBody,...s.intentVisible?[intentBody]:[],...s.agentVisible?[agentBody]:[],...s.boundaryVisible?[boundaryBody]:[]];
 const phoneLabel=labelBounds(phoneBody,210),intentLabel=labelBounds(intentBody,250),agentLabel=labelBounds(agentBody,200);
 const boundaryLabel:Bounds={id:'boundary-label',ownerId:'boundary',left:(boundaryBody.left+boundaryBody.right)/2-105,right:(boundaryBody.left+boundaryBody.right)/2+105,top:boundaryBody.bottom+8,bottom:boundaryBody.bottom+44};
 const labels=[...(s.phoneState==='CLOSED'?[phoneLabel]:[]),...s.intentVisible?[intentLabel]:[],...s.agentVisible?[agentLabel]:[],...s.boundaryVisible?[boundaryLabel]:[]];
 const comparison:Bounds={id:'comparison',left:440,right:1480,top:865,bottom:1030};
 const comparisonVisible=s.higherOfferVisible;
 if(!checkProjectedBounds([...bodies,...labels,...comparisonVisible?[comparison]:[]],WIDTH,HEIGHT,24).fits||!checkLabelClearance([...labels,...comparisonVisible?[comparison]:[]],bodies).clear)throw Error('EP006_PROJECTED_VISUAL_BOUNDS_OR_LABEL_CLEARANCE');
 const promptText=typing('Find me a flight from New York',(f-c.intent)/Math.max(1,c.destination-c.intent))+(f>=c.destination?typing(' to London',(f-c.destination)/Math.max(1,c.departure-c.destination)):'')+(f>=c.departure?typing(' next Friday.',(f-c.departure)/Math.max(1,Math.min(24,c.budget-c.departure))):'');
 const bookText=typing(booking,(f-c.booking)/Math.max(1,c.confirm-c.booking));
 const phoneClosed=s.phoneState==='CLOSED';
 return <ATBackground><AbsoluteFill style={{fontFamily:AT_FONT,color:TEXT}}>
  <AbsoluteFill style={{background:'radial-gradient(ellipse at 48% 54%,#16334765 0%,transparent 68%)'}}/>
  <ThreeCanvas width={WIDTH} height={HEIGHT} orthographic camera={{position:pose.position,zoom:pose.zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <ATPremiumCameraV1 {...pose}/>
   <ambientLight intensity={.68}/><hemisphereLight args={['#acc9dc','#13202c',.85]}/><directionalLight position={[-7,10,9]} color="#e6f4ff" intensity={3.1}/><directionalLight position={[8,6,-6]} color="#92d7ef" intensity={1.6}/><pointLight position={[-7,3,7]} color="#f0c4a0" intensity={8} distance={20}/>
   <EP006LivingWorld frame={f} cues={c} durationInFrames={props.durationInFrames}/>
  </ThreeCanvas>
  <div style={{...face(camera,[phone.position[0],phone.position[1],.28],1.83,3.83,400,838),padding:'52px 25px 24px',boxSizing:'border-box',fontWeight:600}}>
   {phoneClosed?<div style={{height:'100%',display:'flex',flexDirection:'column',alignItems:'center',justifyContent:'center',gap:22,color:'#7790a3'}}><svg width={68} height={76} viewBox="0 0 68 76"><path d="M17 33V21a17 17 0 0 1 34 0v12" fill="none" stroke="#7790a3" strokeWidth="5"/><rect x="7" y="33" width="54" height="38" rx="8" fill="#192b3a" stroke="#7790a3" strokeWidth="4"/><circle cx="34" cy="50" r="4" fill="#7790a3"/></svg><span style={{fontSize:36}}>Locked</span></div>:<>
    <div style={{fontSize:35,letterSpacing:'-.02em',color:TEXT,borderBottom:'2px solid #34516a',paddingBottom:22}}>AI assistant</div>
    <div style={{marginTop:24,fontSize:34,lineHeight:1.25,minHeight:170,color:'#dbe9f5'}}>{f>=c.intent?promptText:<span style={{color:'#a9bfce'}}>How can I help?</span>}</div>
    <div style={{minHeight:108,fontSize:33,lineHeight:1.2,color:P.information,opacity:s.budgetVisible?1:0}}><strong style={{fontSize:50}}>$500</strong><div style={{fontSize:34}}>Maximum{f>=c.fees?' · all fees':''}</div></div>
    <div style={{minHeight:110,fontSize:34,lineHeight:1.24,color:'#c8dce8'}}>{bookText}</div>
    {f>=c.intent&&<div style={{height:66,borderRadius:12,border:'2px solid '+(s.phoneState==='CONFIRMED'?P.authority:'#538ca0'),background:s.phoneState==='CONFIRMED'?'#392d56':'#1c5367',color:TEXT,display:'flex',alignItems:'center',justifyContent:'center',fontSize:33,fontWeight:750}}>{s.phoneState==='CONFIRMED'?'Authorized':'Authorize'}</div>}
   </>}
  </div>
  {s.intentVisible&&<div style={{...face(camera,[intent.position[0],intent.position[1],intent.position[2]+.20],1.64,1.47,300,268),boxSizing:'border-box',padding:'13px 15px',fontSize:29,lineHeight:1.08,fontWeight:650}}>
   <div style={{color:P.information,fontSize:32,marginBottom:9,minHeight:69}}>New York{f>=c.destination&&<div>→ London</div>}</div><div style={{color:'#c7dce9',minHeight:32,opacity:f>=c.departure?1:0}}>Next Friday</div><div style={{color:'#c7dce9',minHeight:32,opacity:f>=c.departure?1:0}}>1 ticket</div>
   {s.budgetVisible&&<div style={{marginTop:7,color:P.information,fontSize:37}}>$500 max<div style={{fontSize:29,color:'#a8bdcd',opacity:f>=c.fees?1:0}}>Including all fees</div></div>}
  </div>}
  {phoneClosed&&<Label bounds={phoneLabel}>Phone</Label>}
  {s.intentVisible&&<Label bounds={intentLabel} color={P.information}>Purchase Intent</Label>}
  {s.agentVisible&&<Label bounds={agentLabel}>AI Agent</Label>}
  {s.boundaryVisible&&<Label bounds={boundaryLabel} color="#AABBC7">Control boundary</Label>}
  {comparisonVisible&&<div style={{position:'absolute',left:comparison.left,top:comparison.top,width:1040,height:165,display:'flex',gap:22,alignItems:'stretch',boxSizing:'border-box'}}>
    <div style={{flex:1,border:'1px solid #41647a',borderLeft:'5px solid '+P.information,borderRadius:14,background:'#112334',padding:'15px 26px',boxSizing:'border-box'}}><div style={{fontSize:25,color:'#afc8d9'}}>AUTHORIZED LIMIT · ALL FEES</div><div style={{fontSize:74,lineHeight:1.05,color:P.information,fontWeight:750}}>$500</div></div>
    <div style={{flex:1,border:'1px solid #79674b',borderLeft:'5px solid '+P.waiting,borderRadius:14,background:'#211f21',padding:'15px 26px',boxSizing:'border-box'}}><div style={{fontSize:25,color:'#e6c691'}}>HYPOTHETICAL OFFER</div><div style={{fontSize:74,lineHeight:1.05,color:P.waiting,fontWeight:750}}>$600</div></div>
  </div>}
 </AbsoluteFill></ATBackground>;
};
