import React from 'react';
import {ATPremiumHousingV1,ATPremiumPortV1,ATPortRouteV1,AT_PREMIUM_PALETTE_V1} from '../../components/architectural-thinking/ATPremiumVisualsV1';
import type {V3,PortNode} from '../../components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import {NODES,WORLD_PORTS,ROUTES,CONTROL_BOUNDARY,shot01State} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';
import type {Shot01Cues,Shot01State} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';

const P=AT_PREMIUM_PALETTE_V1;
function Solid({size,position,color}:{size:V3;position:V3;color:string}){
 return <mesh position={position}><boxGeometry args={size}/><meshBasicMaterial color={color}/></mesh>;
}
function Ports({node,color}:{node:PortNode;color:string}){
 return <>{node.ports.map(port=><ATPremiumPortV1 key={port.id} position={port.position} color={color}/>)}</>;
}
export function ATPremiumPhone({node,state,budgetVisible}:{node:PortNode;state:Shot01State['phoneState'];budgetVisible:boolean}){
 const closed=state==='CLOSED';
 return <group position={node.position}>
  <ATPremiumHousingV1 size={[2.14,4.24,.24]} position={[0,0,0]} color={P.bevel} metalness={.82} roughness={.3}/>
  <ATPremiumHousingV1 size={[1.98,4.06,.08]} position={[0,0,.135]} color="#080f18" metalness={.16}/>
  <Solid size={[1.83,3.83,.012]} position={[0,0,.185]} color={closed?'#080f18':'#112334'}/>
  <ATPremiumHousingV1 size={[.55,.13,.025]} position={[0,1.79,.205]} color="#03070b"/>
  <Solid size={[.55,.035,.02]} position={[0,-1.8,.205]} color={closed?P.quiet:P.bevel}/>
  <ATPremiumHousingV1 size={[.06,.52,.11]} position={[-1.09,.85,0]} color={P.bevel}/>
  <ATPremiumHousingV1 size={[.06,.36,.11]} position={[1.09,.7,0]} color={P.bevel}/>
  {!closed&&<>
   <ATPremiumHousingV1 size={[1.62,1.85,.06]} position={[0,.42,.21]} color="#182e40" metalness={.12}/>
   {budgetVisible&&<Solid size={[.035,1.4,.015]} position={[-.79,.42,.26]} color={P.information}/>}
   <ATPremiumHousingV1 size={[1.56,.36,.06]} position={[0,-1.05,.22]} color={state==='CONFIRMED'?P.authority:'#1c5367'} metalness={.22}/>
  </>}
  <Ports node={node} color={closed?P.quiet:P.information}/>
 </group>;
}
export function ATAIAgentCore({node,processing,frame}:{node:PortNode;processing:boolean;frame:number}){
 const angle=processing?frame*.025:0;
 return <group position={node.position}>
  <ATPremiumHousingV1 size={[3.46,2.88,.5]} position={[0,0,0]} color={P.graphite}/>
  <ATPremiumHousingV1 size={[3.21,2.62,.12]} position={[0,0,.28]} color={P.dark}/>
  <mesh position={[0,.1,.4]}><torusGeometry args={[.82,.12,12,48]}/><meshStandardMaterial color={P.bevel} metalness={.7} roughness={.4}/></mesh>
  <mesh position={[0,.1,.47]} rotation={[0,0,angle]}><torusGeometry args={[.67,.035,8,48,Math.PI*1.35]}/><meshBasicMaterial color={processing?P.information:P.quiet}/></mesh>
  <mesh position={[0,.1,.48]}><cylinderGeometry args={[.32,.32,.16,6]}/><meshStandardMaterial color={processing?'#527c8c':P.graphite} metalness={.6} roughness={.42}/></mesh>
  {[-1,1].map(side=><group key={side}>
   <Solid size={[.53,.036,.035]} position={[side*1.24,.1,.42]} color={processing?P.information:P.quiet}/>
   {Array.from({length:3},(_,i)=><ATPremiumHousingV1 key={i} size={[.35,.17,.12]} position={[side*1.25,-.6+i*.35,.43]} color={processing&&(Math.floor(frame/12)%3===i)?P.information:P.graphite}/>)}
  </group>)}
  {node.ports.map(port=><ATPremiumPortV1 key={port.id} position={port.position} color={port.id==='input'&&processing?P.information:P.quiet}/>)}
 </group>;
}
function PurchaseIntent({node,budgetVisible}:{node:PortNode;budgetVisible:boolean}){
 return <group position={node.position}>
  <ATPremiumHousingV1 size={[1.78,1.62,.22]} position={[0,0,0]} color={P.graphite}/>
  <ATPremiumHousingV1 size={[1.64,1.47,.05]} position={[0,0,.13]} color={P.dark}/>
  <Solid size={[1.6,.035,.015]} position={[0,.71,.18]} color={budgetVisible?P.information:P.bevel}/>
  <Ports node={node} color={P.information}/>
 </group>;
}
export function EP006LivingWorld({frame,cues,durationInFrames}:{frame:number;cues:Shot01Cues;durationInFrames:number}){
 const s=shot01State(frame,cues,durationInFrames);
 const [phone,intent,agent]=NODES;
 return <>
  <ATPremiumPhone node={phone} state={s.phoneState} budgetVisible={s.budgetVisible}/>
  {s.intentVisible&&<PurchaseIntent node={intent} budgetVisible={s.budgetVisible}/>}
  {s.intentVisible&&<ATPortRouteV1 ports={WORLD_PORTS} route={ROUTES.extraction} frame={frame} color={s.extractionVisible?P.information:P.quiet} opacity={s.extractionVisible?1:.42} transits={[{id:'intent-extraction',kind:'document',startFrame:cues.intent,endFrame:cues.confirm,scale:.55}]}/>}
  {s.agentVisible&&<ATAIAgentCore node={agent} processing={s.agentProcessing} frame={frame}/>}
  {s.submissionVisible&&<ATPortRouteV1 ports={WORLD_PORTS} route={ROUTES.submission} frame={frame} transits={[{id:'purchase-intent',kind:'document',startFrame:cues.confirm,endFrame:cues.close,scale:.55}]}/>}
  {s.boundaryVisible&&<>
   <group position={CONTROL_BOUNDARY.position}><ATPremiumHousingV1 size={[.58,1.5,.36]} position={[0,0,0]} color={P.graphite}/><ATPremiumHousingV1 size={[.26,1.23,.07]} position={[0,0,.22]} color={P.quiet}/><Ports node={{...CONTROL_BOUNDARY,position:[0,0,0]}} color={P.quiet}/></group>
   <ATPortRouteV1 ports={WORLD_PORTS} route={ROUTES.potential} frame={frame} color={P.quiet} opacity={.55}/>
  </>}
 </>;
}
