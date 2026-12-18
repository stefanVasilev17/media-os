import React,{useMemo,useLayoutEffect} from 'react';
import {useThree} from '@react-three/fiber';
import {Box3,ExtrudeGeometry,Shape,OrthographicCamera,Quaternion,Vector3} from 'three';
import {routeSegments,sampleTransit,sampleRoute,sampleVerification,operationLookup,projectEvents,resolvePortRoute,sampleStateTimeline} from './ATPremiumBehaviorV1.mjs';
import type {V3,Rule,OperationRecord,AuditEvent,Bounds,WorldPort,PortRoute,StateTransition,StateEvent} from './ATPremiumBehaviorV1.mjs';

export const AT_PREMIUM_PALETTE_V1={graphite:'#354450',bevel:'#667683',dark:'#101c27',information:'#81D6E8',authority:'#BAA2F3',payment:'#85D4A7',waiting:'#EDB65C',failed:'#E57978',quiet:'#53616D'} as const;
const P=AT_PREMIUM_PALETTE_V1;
const GRAPHITE=P.graphite;

function roundedGeometry(w:number,h:number,d:number,r:number){
 const s=new Shape(),x=-w/2,y=-h/2;
 s.moveTo(x+r,y);s.lineTo(x+w-r,y);s.quadraticCurveTo(x+w,y,x+w,y+r);s.lineTo(x+w,y+h-r);s.quadraticCurveTo(x+w,y+h,x+w-r,y+h);s.lineTo(x+r,y+h);s.quadraticCurveTo(x,y+h,x,y+h-r);s.lineTo(x,y+r);s.quadraticCurveTo(x,y,x+r,y);
 const g=new ExtrudeGeometry(s,{depth:d,bevelEnabled:true,bevelSegments:2,steps:1,bevelSize:Math.min(r*.45,.055),bevelThickness:Math.min(d*.16,.045),curveSegments:6});
 g.translate(0,0,-d/2);return g;
}
export function ATPremiumHousingV1({size,position,color=GRAPHITE,metalness=.67,roughness=.45,rotation=[0,0,0]}:{size:V3;position:V3;color?:string;metalness?:number;roughness?:number;rotation?:V3}){
 const [w,h,d]=size;const geometry=useMemo(()=>roundedGeometry(w,h,d,Math.min(w,h)*.07),[w,h,d]);
 return <mesh position={position} rotation={rotation} geometry={geometry}><meshStandardMaterial color={color} metalness={metalness} roughness={roughness}/></mesh>;
}

export function ATPremiumCameraV1({position,target,zoom}:{position:V3;target:V3;zoom:number}){
 const {camera}=useThree();
 const [px,py,pz]=position,[tx,ty,tz]=target;
 useLayoutEffect(()=>{
  if(!(camera instanceof OrthographicCamera)||!Number.isFinite(zoom)||zoom<=0||!position.every(Number.isFinite)||!target.every(Number.isFinite)||position.every((v,i)=>v===target[i]))throw Error('INVALID_PREMIUM_CAMERA');
  camera.position.set(px,py,pz);camera.zoom=zoom;camera.lookAt(tx,ty,tz);camera.updateProjectionMatrix();camera.updateMatrixWorld();
 },[camera,px,py,pz,tx,ty,tz,zoom]);
 return null;
}
export function ATProjectBoundsV1(box:Box3,camera:OrthographicCamera,width:number,height:number,id:string):Bounds{
 if(box.isEmpty()||!Number.isFinite(width)||!Number.isFinite(height)||width<=0||height<=0)throw Error('INVALID_PROJECTION');
 const vertices:Vector3[]=[];
 for(const x of [box.min.x,box.max.x])for(const y of [box.min.y,box.max.y])for(const z of [box.min.z,box.max.z])vertices.push(new Vector3(x,y,z).project(camera));
 if(vertices.some(v=>!Number.isFinite(v.x)||!Number.isFinite(v.y)||!Number.isFinite(v.z)||v.z < -1||v.z > 1))throw Error('PROJECTED_OBJECT_OUTSIDE_DEPTH_RANGE');
 const xs=vertices.map(v=>(v.x+1)*width/2),ys=vertices.map(v=>(1-v.y)*height/2);
 return {id,left:Math.min(...xs),right:Math.max(...xs),top:Math.min(...ys),bottom:Math.max(...ys)};
}
function Light({position,color,size=[.12,.08,.05]}:{position:V3;color:string;size?:V3}){
 return <mesh position={position}><boxGeometry args={size}/><meshBasicMaterial color={color}/></mesh>;
}
export function ATPremiumPortV1({position,color=P.quiet}:{position:V3;color?:string}){
 return <group position={position}><ATPremiumHousingV1 size={[.27,.22,.21]} position={[0,0,0]} color={P.bevel}/><Light position={[0,0,.13]} color={color}/></group>;
}
export function ATPremiumNodeV1({position,size,ports=[],children}:{position:V3;size:V3;ports?:{id:string;position:V3;color?:string}[];children?:React.ReactNode}){
 if(size.some(n=>!Number.isFinite(n)||n<=.4)||!position.every(Number.isFinite))throw Error('INVALID_PREMIUM_NODE');
 if(new Set(ports.map(p=>p.id)).size!==ports.length||ports.some(p=>!p.id.trim()||!p.position.every(Number.isFinite)))throw Error('INVALID_NODE_PORTS');
 const [w,h,d]=size;
 return <group position={position}>
  <ATPremiumHousingV1 size={size} position={[0,0,0]}/>
  <ATPremiumHousingV1 size={[w-.2,h-.2,.09]} position={[0,0,d/2+.03]} color={P.dark} metalness={.25}/>
  {ports.map(port=><ATPremiumPortV1 key={port.id} position={port.position} color={port.color}/>)}
  <group position={[0,0,d/2+.13]}>{children}</group>
 </group>;
}
export type TokenKind='request'|'document'|'authority'|'credential'|'response';
const tokenColor:Record<TokenKind,string>={request:P.information,document:P.information,authority:P.authority,credential:P.payment,response:P.payment};
export function ATDataTokenV2({position,kind='request',scale=1,color}:{position:V3;kind?:TokenKind;scale?:number;color?:string}){
 const c=color??tokenColor[kind];
 const page=useMemo(()=>{const s=new Shape();s.moveTo(-.25,-.32);s.lineTo(.25,-.32);s.lineTo(.25,.14);s.lineTo(.08,.32);s.lineTo(-.25,.32);s.closePath();return s;},[]);
 return <group position={position} scale={scale}>
  {kind==='request'||kind==='response'?<ATPremiumHousingV1 size={kind==='request'?[.22,.13,.12]:[.30,.16,.13]} position={[0,0,0]} color={c} metalness={.3}/>:kind==='credential'?<>
   <ATPremiumHousingV1 size={[.54,.31,.14]} position={[0,0,0]} color={c}/>
   <mesh position={[.14,0,.11]}><torusGeometry args={[.067,.025,8,18]}/><meshBasicMaterial color={P.dark}/></mesh>
   <Light position={[-.09,0,.11]} size={[.19,.035,.02]} color={P.dark}/>
  </>:<>
   <mesh><extrudeGeometry args={[page,{depth:.07,bevelEnabled:true,bevelSize:.014,bevelThickness:.014,bevelSegments:2,steps:1}]}/><meshStandardMaterial color={c} metalness={.44} roughness={.42}/></mesh>
   <Light position={[-.03,.04,.10]} size={[.29,.035,.018]} color={P.dark}/>
   <Light position={[-.03,-.08,.10]} size={[.25,.035,.018]} color={P.dark}/>
   {kind==='authority'&&<mesh position={[.12,-.20,.12]}><torusGeometry args={[.09,.025,8,20]}/><meshBasicMaterial color={P.dark}/></mesh>}
  </>}
 </group>;
}
export type Transit={id:string;startFrame:number;endFrame:number;kind?:TokenKind;color?:string;scale?:number};
export function ATTrafficPathV3({points,frame,transits=[],color=P.information,opacity=1}:{points:V3[];frame:number;transits?:Transit[];color?:string;opacity?:number}){
 const segments=routeSegments(points);
 if(!Number.isFinite(opacity)||opacity<0||opacity>1)throw Error('INVALID_PATH_OPACITY');
 if(new Set(transits.map(t=>t.id)).size!==transits.length)throw Error('DUPLICATE_TRANSIT_ID');
 if(opacity===0)return null;
 return <group>
  {segments.map((s,i)=>{const a=new Vector3(...s.from),b=new Vector3(...s.to),axis=b.clone().sub(a).normalize(),q=new Quaternion().setFromUnitVectors(new Vector3(1,0,0),axis);return <mesh key={i} position={a.clone().add(b).multiplyScalar(.5)} quaternion={q}><boxGeometry args={[s.length,.035,.04]}/><meshBasicMaterial color={color} transparent opacity={opacity}/></mesh>;})}
  {transits.map(t=>{const sample=sampleTransit(points,frame,t.startFrame,t.endFrame);return sample&&<ATDataTokenV2 key={t.id} position={sample.position} kind={t.kind} color={t.color??color} scale={t.scale}/>;})}
 </group>;
}
export function ATVerificationPipelineV1({position,rules,inputs,progress}:{position:V3;rules:Rule[];inputs:Record<string,unknown>;progress:number}){
 const s=sampleVerification(rules,inputs,progress);
 const width=Math.max(2.8,rules.length*.65+.65),left=-width/2+.36,right=width/2-.36;
 const checks=s.checks.map((c,i)=>({x:left+(i+.5)*(right-left)/rules.length,color:c.state==='PASS'?P.payment:c.state==='FAIL'?P.failed:c.state==='ACTIVE'?P.authority:P.quiet,id:c.id}));
 const output=s.outcome==='ALLOWED'?P.payment:s.outcome==='REJECTED'?P.failed:P.quiet;
 const center:V3[]=[[left,-.34,.27],[right,-.34,.27]];
 const requestPath:V3[]=[[-width/2,.27,.27],[left,.27,.27],center[0]];
 const authorityPath:V3[]=[[-width/2,-.27,.27],[left,-.27,.27],center[0]];
 const allowedPath:V3[]=[center[1],[right,.27,.27],[width/2,.27,.27]];
 const rejectedPath:V3[]=[center[1],[right,-.27,.27],[width/2,-.27,.27]];
 return <ATPremiumNodeV1 position={position} size={[width,1.35,.8]} ports={[{id:'request',position:[-width/2,.27,.8],color:P.information},{id:'authority',position:[-width/2,-.27,.8],color:P.authority},{id:'allowed',position:[width/2,.27,.8],color:s.outcome==='ALLOWED'?P.payment:P.quiet},{id:'rejected',position:[width/2,-.27,.8],color:s.outcome==='REJECTED'?P.failed:P.quiet}]}>
  <ATTrafficPathV3 points={requestPath} frame={0} color={P.information}/>
  <ATTrafficPathV3 points={authorityPath} frame={0} color={P.authority}/>
  <ATTrafficPathV3 points={center} frame={0} color={P.authority}/>
  <ATTrafficPathV3 points={allowedPath} frame={0} color={s.outcome==='ALLOWED'?P.payment:P.quiet}/>
  <ATTrafficPathV3 points={rejectedPath} frame={0} color={s.outcome==='REJECTED'?P.failed:P.quiet}/>
  {checks.map(c=><group key={c.id} position={[c.x,.11,.12]}><ATPremiumHousingV1 size={[.42,.51,.20]} position={[0,0,0]} color={P.dark}/><Light position={[0,0,.13]} size={[.27,.12,.04]} color={c.color}/><Light position={[0,-.17,.13]} size={[.10,.06,.04]} color={c.color}/></group>)}
  {progress>0&&progress<1&&<ATDataTokenV2 position={sampleRoute(center,progress).position} kind="request" color={P.authority} scale={.65}/>}
  <Light position={[0,-.51,.13]} size={[width-.6,.06,.025]} color={output}/>
 </ATPremiumNodeV1>;
}
export function ATRecordStoreV1({position,records,request,now}:{position:V3;records:OperationRecord[];request:{key:string;fingerprint:string};now:number}){
 const result=operationLookup(records,request,now),height=Math.max(1.4,records.length*.42+.5);
 const activeColor=result.decision==='REUSE'?P.payment:result.decision==='CONFLICT'?P.failed:result.decision==='NEW'?P.information:P.waiting;
 return <ATPremiumNodeV1 position={position} size={[2.8,height,.95]}>
  {records.map((r,i)=><group key={r.key} position={[0,height/2-.42-i*.42,0]}><ATPremiumHousingV1 size={[2.35,.30,.15]} position={[0,0,0]} color={r.key===request.key?activeColor:P.graphite}/><ATDataTokenV2 position={[-.87,0,.16]} kind="document" scale={.3} color={r.key===request.key?activeColor:P.quiet}/><Light position={[.90,0,.12]} color={r.key===request.key?activeColor:P.quiet}/></group>)}
 </ATPremiumNodeV1>;
}
export function ATAuditEventStreamV1({position,events,frame,correlationId,maxVisible=12}:{position:V3;events:AuditEvent[];frame:number;correlationId?:string;maxVisible?:number}){
 if(!Number.isSafeInteger(maxVisible)||maxVisible<1||maxVisible>40)throw Error('INVALID_EVENT_WINDOW');
 const visible=projectEvents(events,frame,correlationId).slice(-maxVisible),width=Math.max(2,maxVisible*.43+.35);
 return <ATPremiumNodeV1 position={position} size={[width,.75,.55]}>
  {visible.map((e,i)=><ATDataTokenV2 key={e.id} position={[-width/2+.38+i*.43,0,.08]} kind="document" scale={.55} color={P.authority}/>)}
 </ATPremiumNodeV1>;
}

export function ATPortRouteV1({ports,route,frame,transits=[],color,opacity=1}:{ports:WorldPort[];route:PortRoute;frame:number;transits?:Transit[];color?:string;opacity?:number}){
 return <ATTrafficPathV3 points={resolvePortRoute(ports,route)} frame={frame} transits={transits} color={color} opacity={opacity}/>;
}
export function ATStateTrackV1({position,states,initial,transitions,events,frame,tones={}}:{position:V3;states:string[];initial:string;transitions:StateTransition[];events:StateEvent[];frame:number;tones?:Record<string,string>}){
 if(!states.length||new Set(states).size!==states.length||!states.includes(initial)||transitions.some(t=>!states.includes(t.from)||!states.includes(t.to)))throw Error('INVALID_TRACK_STATES');
 const s=sampleStateTimeline(initial,transitions,events,frame),width=Math.max(2,states.length*.56+.5);
 const current=states.indexOf(s.state);if(current<0)throw Error('UNMAPPED_STATE');
 return <ATPremiumNodeV1 position={position} size={[width,.75,.55]}>
  {states.map((id,i)=><group key={id} position={[(i-(states.length-1)/2)*.56,0,.03]}><ATPremiumHousingV1 size={[.43,.43,.13]} position={[0,0,0]} color={i===current?(tones[id]??P.information):P.graphite}/><Light position={[0,0,.10]} size={[.19,.08,.025]} color={i===current?(tones[id]??P.information):P.quiet}/></group>)}
 </ATPremiumNodeV1>;
}
