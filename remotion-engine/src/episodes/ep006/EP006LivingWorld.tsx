import React from 'react';
import {Vector3,Quaternion} from 'three';
import {routeSegments,resolvePortRoute} from '../../components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import {EP006_PALETTE as P} from './Shot01Palette';
import {ATPremiumHousingV1,ATPremiumPortV1} from '../../components/architectural-thinking/ATPremiumVisualsV1';
import type {V3,PortNode} from '../../components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import {NODES,WORLD_PORTS,ROUTES,CONTROL_BOUNDARY,shot01State,shot01FieldTransits,shot01View,shot01SignalSamples,shot01DecisionModel} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';
import type {Shot01Cues,Shot01DecisionStage} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';

const H=ATPremiumHousingV1;
function Solid({size,position,color,lit=true}:{size:V3;position:V3;color:string;lit?:boolean}){
 return <mesh position={position}><boxGeometry args={size}/>{lit?<meshBasicMaterial color={color}/>:<meshStandardMaterial color={color} metalness={.7} roughness={.36}/>}</mesh>;
}
function Stud({position}:{position:V3}){
 return <group position={position}><mesh rotation={[Math.PI/2,0,0]}><cylinderGeometry args={[.067,.067,.028,12]}/><meshStandardMaterial color="#81919b" metalness={.85} roughness={.35}/></mesh><Solid size={[.078,.014,.006]} position={[0,0,.018]} color="#17232f"/></group>;
}
function ContactShadow({width,depth,y}:{width:number;depth:number;y:number}){
 return <mesh position={[0,y,0]} rotation={[-Math.PI/2,0,0]} scale={[width/2,depth/2,1]}><circleGeometry args={[1,64]}/><meshBasicMaterial color="#030a13" transparent opacity={.88} depthWrite={false}/></mesh>;
}
function Plinth({width,y,depth=.98,color='#273845'}:{width:number;y:number;depth?:number;color?:string}){
 return <group position={[0,y,0]}><H size={[width,.19,depth]} position={[0,0,0]} color={color}/><H size={[width-.16,.055,depth-.14]} position={[0,.13,0]} color="#536b79"/><Solid size={[width*.65,.024,.016]} position={[0,-.015,depth/2+.03]} color="#5e8897"/></group>;
}
// EP001 iPhone shell is projected in the editorial layer; only the physical dock lives here.
function PhoneDock({node,active}:{node:PortNode;active:boolean}){
 return <group position={node.position}>
  <ContactShadow width={2.82} depth={1.42} y={-2.39}/>
  {node.ports.map(port=><ATPremiumPortV1 key={port.id} position={port.position} color={active?P.information:P.quiet}/>)}
 </group>;
}
type Signal={id:string;startFrame:number;endFrame:number;scale?:number};
function SignalPath({points,frame,signals=[],color=P.information,opacity=1}:{points:V3[];frame:number;signals?:Signal[];color?:string;opacity?:number}){
 const segments=routeSegments(points);
 return <group>
  {segments.map((seg,i)=>{
   const a=new Vector3(...seg.from),b=new Vector3(...seg.to),mid=a.clone().add(b).multiplyScalar(.5),q=new Quaternion().setFromUnitVectors(new Vector3(0,1,0),b.clone().sub(a).normalize());
   return <group key={i} position={mid} quaternion={q}>
    <mesh><cylinderGeometry args={[.044,.044,seg.length,12]}/><meshStandardMaterial color="#263D62" metalness={.5} roughness={.34} transparent depthWrite={false} opacity={Math.min(.76,opacity*.65+.10)}/></mesh>
    <mesh><cylinderGeometry args={[.017,.017,seg.length,10]}/><meshBasicMaterial color={color} transparent depthWrite={false} opacity={opacity*.8}/></mesh>
   </group>;
  })}
  {signals.map(sig=>{
   const dots=shot01SignalSamples(points,frame,sig.startFrame,sig.endFrame),size=sig.scale??1;
   if(!dots.length)return null;
   const head=new Vector3(...dots[0].position),prev=new Vector3(...(dots[1]?.position??dots[0].position));
   const delta=head.clone().sub(prev),q=delta.lengthSq()>1e-8?new Quaternion().setFromUnitVectors(new Vector3(1,0,0),delta.normalize()):new Quaternion();
   return <group key={sig.id}>
    {dots.slice(1).map((dot,i)=><group key={i} position={dot.position}>
     <mesh><sphereGeometry args={[.067*size*dot.scale,16,12]}/><meshBasicMaterial color={color} transparent opacity={dot.opacity} depthWrite={false}/></mesh>
     <mesh><sphereGeometry args={[.125*size*dot.scale,16,12]}/><meshBasicMaterial color={color} transparent opacity={dot.opacity*.16} depthWrite={false}/></mesh>
    </group>)}
    <group position={head} quaternion={q}>
     <mesh scale={[1.65,1,1]}><sphereGeometry args={[.09*size,20,16]}/><meshBasicMaterial color={color} transparent opacity={.55} depthWrite={false}/></mesh>
     <mesh scale={[1.55,1,1]}><sphereGeometry args={[.062*size,16,12]}/><meshBasicMaterial color="#F1FAFF"/></mesh>
     <mesh scale={[1.45,1,1]}><sphereGeometry args={[.16*size,16,12]}/><meshBasicMaterial color={color} transparent opacity={.16} depthWrite={false}/></mesh>
    </group>
   </group>;
  })}
 </group>;
}
function PortSignal({route,frame,signals,color=P.information,opacity=1}:{route:typeof ROUTES.extraction;frame:number;signals?:Signal[];color?:string;opacity?:number}){
 return <SignalPath points={resolvePortRoute(WORLD_PORTS,route)} frame={frame} signals={signals} color={color} opacity={opacity}/>;
}
function PurchaseIntent({node,confirmed}:{node:PortNode;confirmed:boolean}){
 return <group position={node.position}>
  <ContactShadow width={3.23} depth={1.42} y={-1.42}/>
  <H size={[2.95,2.43,.46]} position={[0,-.06,-.10]} color="#24465A" metalness={.65}/>
  <H size={[2.86,2.34,.16]} position={[0,0,.22]} color="#709BB5" metalness={.68}/>
  <H size={[2.72,2.19,.09]} position={[0,0,.34]} color="#102D43" metalness={.27}/>
  <H size={[2.57,2.01,.14]} position={[0,0,.44]} color="#1F5974" metalness={.6}/>
  <H size={[2.43,1.88,.08]} position={[0,0,.54]} color="#0D2338" metalness={.22}/>
  {[-1,1].map(x=><group key={x}>{[-1,1].map(y=><Stud key={y} position={[x*1.35,y*1.04,.43]}/>)}</group>)}
  <Solid size={[.035,1.65,.018]} position={[-1.21,0,.60]} color={confirmed?P.authority:P.information}/>
  {node.ports.map(port=><ATPremiumPortV1 key={port.id} position={port.position} color={port.id==='output'&&confirmed?P.authority:P.information}/>)}
 </group>;
}
const STAGES:Shot01DecisionStage[]=['PLAN','SEARCH','COMPARE','EVALUATE'];
const STAGE_RAIL:V3[]=[[-2.03,-.35,.67],[-1.81,-.35,.78],[-1.81,-1.30,.78],[1.81,-1.30,.78],[1.81,-.35,.78]];
export function ATAIAgentCore({node,processing,frame,cues}:{node:PortNode;processing:boolean;frame:number;cues:Shot01Cues}){
 const model=shot01DecisionModel(frame,cues),active=STAGES.indexOf(model.stage);
 const age=Math.max(0,frame-cues.close),phase=age%48;
 return <group position={node.position}>
  <ContactShadow width={4.35} depth={1.85} y={-2}/>
  <Plinth width={3.86} y={-1.83} depth={1.55}/>
  <H size={[3.94,3.10,1.18]} position={[0,-.06,-.05]} color="#333956" metalness={.67} roughness={.45}/>
  <H size={[3.73,2.90,.17]} position={[0,0,.57]} color="#8892BD" metalness={.67}/>
  <H size={[3.49,2.66,.10]} position={[0,0,.69]} color="#151B3D" metalness={.22}/>
  <H size={[3.20,2.34,.10]} position={[0,.05,.79]} color="#0E203A" metalness={.28}/>
  {[-1,1].map(x=><group key={x}>{[-1,1].map(y=><Stud key={y} position={[x*1.78,y*1.37,.76]}/>)}</group>)}
  {STAGES.map((stage,i)=><group key={stage} position={[-1.08+i*.72,-1.30,.87]}>
   <H size={[.48,.16,.12]} position={[0,0,0]} color={i===active?'#6555A9':i<active?'#24566D':'#293753'}/>
   <Solid size={[.27,.048,.025]} position={[0,0,.08]} color={i===active?P.authority:i<active?P.information:P.quiet}/>
  </group>)}
  <SignalPath points={STAGE_RAIL.slice(0,4)} frame={phase} color={processing?P.authority:P.quiet} opacity={processing?.62:.20} signals={processing&&model.stage!=='EVALUATE'?[{id:'working-context',startFrame:0,endFrame:47,scale:.7}]:[]}/>
  {node.ports.map(port=><ATPremiumPortV1 key={port.id} position={port.position} color={port.id==='input'&&processing?P.information:P.quiet}/>)}
 </group>;
}
function Boundary({frame,cues}:{frame:number;cues:Shot01Cues}){
 const node=CONTROL_BOUNDARY,question=frame>=cues.limitQuestion;
 return <group position={node.position}>
  <H size={[.92,2.45,.75]} position={[0,0,0]} color="#554956"/>
  <H size={[.75,2.24,.15]} position={[0,0,.41]} color="#302535"/>
  {[-.68,.68].map(y=><H key={y} size={[.56,.62,.20]} position={[0,y,.52]} color="#4B4052"/>)}
  <H size={[.61,.39,.22]} position={[0,0,.56]} color="#151B31"/>
  <Solid size={[.50,.09,.04]} position={[0,0,.70]} color={question?P.waiting:P.quiet}/>
  <Solid size={[.045,1.67,.02]} position={[.27,0,.64]} color={question?P.waiting:'#647583'}/>
  <ATPremiumPortV1 position={node.ports[0].position} color={P.quiet}/>
 </group>;
}
export function EP006LivingWorld({frame,cues,durationInFrames}:{frame:number;cues:Shot01Cues;durationInFrames:number}){
 const s=shot01State(frame,cues,durationInFrames),v=shot01View(frame,cues,durationInFrames);
 const [phone,intent,agent]=NODES;
 return <>
  {v.bodyIds.includes('phone')&&<PhoneDock node={phone} active={s.phoneState!=='CLOSED'}/>}
  {v.bodyIds.includes('intent')&&<PurchaseIntent node={intent} confirmed={s.submissionVisible}/>}
  {s.intentVisible&&(v.phase==='TRANSFER'||v.phase==='HANDOFF')&&<PortSignal route={ROUTES.extraction} frame={frame} color={s.extractionVisible?P.information:P.quiet} opacity={s.extractionVisible?1:.38} signals={shot01FieldTransits(cues).map(x=>({...x,scale:1.1}))}/>}
  {v.bodyIds.includes('agent')&&<ATAIAgentCore node={agent} processing={s.agentProcessing} frame={frame} cues={cues}/>}
  {s.submissionVisible&&v.bodyIds.includes('intent')&&<PortSignal route={ROUTES.submission} frame={frame} color={P.authority} opacity={s.agentProcessing?.53:1} signals={[{id:'purchase-intent',startFrame:cues.confirm,endFrame:cues.close,scale:1.35}]}/>}
  {v.bodyIds.includes('boundary')&&<><Boundary frame={frame} cues={cues}/><PortSignal route={ROUTES.potential} frame={frame} color={P.waiting} opacity={.36}/></>}
 </>;
}
