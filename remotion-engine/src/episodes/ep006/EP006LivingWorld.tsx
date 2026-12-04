import React from 'react';
import {ATPremiumHousingV1,ATPremiumPortV1,ATPortRouteV1,ATTrafficPathV3,ATDataTokenV2,AT_PREMIUM_PALETTE_V1} from '../../components/architectural-thinking/ATPremiumVisualsV1';
import type {V3,PortNode} from '../../components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import {NODES,WORLD_PORTS,ROUTES,CONTROL_BOUNDARY,shot01State,shot01FieldTransits,shot01View} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';
import type {Shot01Cues,Shot01State} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';

const P=AT_PREMIUM_PALETTE_V1;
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
export function ATPremiumPhone({node,state,budgetVisible,frame,cues}:{node:PortNode;state:Shot01State['phoneState'];budgetVisible:boolean;frame:number;cues:Shot01Cues}){
 const closed=state==='CLOSED',pulse=state==='CONFIRMED'&&frame-cues.confirm<20;
 return <group position={node.position}>
  <ContactShadow width={2.82} depth={1.42} y={-2.39}/><Plinth width={2.62} y={-2.25} depth={1.15}/>
  <H size={[2.22,4.29,.40]} position={[0,0,0]} color="#738c9b" metalness={.72} roughness={.3}/>
  <H size={[2.13,4.20,.12]} position={[0,0,.19]} color="#17222b" metalness={.72}/>
  <H size={[2.01,4.05,.08]} position={[0,0,.265]} color="#080f18" metalness={.18}/>
  <Solid size={[1.89,3.91,.013]} position={[0,0,.32]} color={closed?'#09131e':'#101e2b'}/>
  <H size={[.55,.115,.025]} position={[0,1.84,.343]} color="#020509"/>
  <mesh position={[.16,1.84,.36]}><circleGeometry args={[.042,20]}/><meshBasicMaterial color="#37546a"/></mesh>
  <Solid size={[.55,.028,.018]} position={[0,-1.83,.345]} color={closed?P.quiet:'#9db6c3'}/>
  {[-1,1].map(side=><group key={side}>{[.95,.58].map((y,i)=><H key={i} size={[.06,i===0?.31:.21,.19]} position={[side*1.13,y,-.02]} color="#9babb4" metalness={.85}/>)}</group>)}
  <Solid size={[.38,.025,.02]} position={[0,-2.16,.16]} color="#0a1119"/>
  {!closed&&<><H size={[1.75,2.53,.022]} position={[0,.06,.335]} color="#102536" metalness={.08}/>{budgetVisible&&<Solid size={[.024,.68,.02]} position={[-.83,-.21,.36]} color={P.information}/>}</>}
  {pulse&&<mesh position={[0,-1.30,.42]}><ringGeometry args={[.10+(frame-cues.confirm)*.013,.115+(frame-cues.confirm)*.013,40]}/><meshBasicMaterial color={P.authority} transparent opacity={1-(frame-cues.confirm)/20}/></mesh>}
  {node.ports.map(port=><ATPremiumPortV1 key={port.id} position={port.position} color={closed?P.quiet:P.information}/>)}
 </group>;
}
function PurchaseIntent({node,budgetVisible}:{node:PortNode;budgetVisible:boolean}){
 return <group position={node.position}>
  <ContactShadow width={3.23} depth={1.42} y={-1.42}/>
  <H size={[2.95,2.43,.46]} position={[0,-.06,-.10]} color="#354450" metalness={.67}/>
  <H size={[2.86,2.34,.16]} position={[0,0,.22]} color="#667683" metalness={.67}/>
  <H size={[2.72,2.19,.09]} position={[0,0,.34]} color="#102331" metalness={.18}/>
  <H size={[1.0,1.62,.10]} position={[-.71,.02,.44]} color="#243b4c" metalness={.45}/>
  <ATDataTokenV2 position={[-.71,.10,.53]} kind="document" color={P.information} scale={1.42}/>
  <Solid size={[2.58,.045,.02]} position={[0,1.03,.41]} color={P.information}/>
  <Solid size={[1.08,.044,.025]} position={[.60,-.65,.43]} color={budgetVisible?P.information:P.quiet}/>
  {node.ports.map(port=><ATPremiumPortV1 key={port.id} position={port.position} color={P.information}/>)}
 </group>;
}
const INGEST:V3[]=[[-2.03,-.35,.67],[-1.79,-.35,.85],[-1.79,.57,.85],[-1.39,.57,.85],[-.74,.57,.85],[-.74,.1,.91],[-.59,.1,.96]];
const WORK:V3[]=[[.59,.1,.96],[.74,.1,.91],[.74,-.55,.85],[1.13,-.55,.85],[1.13,.53,.85],[1.39,.53,.85]];
export function ATAIAgentCore({node,processing,frame,cues}:{node:PortNode;processing:boolean;frame:number;cues:Shot01Cues}){
 const age=Math.max(0,frame-cues.close),phase=processing?age%96:0;
 const color=processing?P.information:P.quiet;
 return <group position={node.position}>
  <ContactShadow width={4.35} depth={1.85} y={-2}/>
  <Plinth width={3.86} y={-1.83} depth={1.55}/>
  <H size={[3.94,3.10,1.18]} position={[0,-.06,-.05]} color="#354450" metalness={.67} roughness={.45}/>
  <H size={[3.73,2.90,.17]} position={[0,0,.57]} color="#667683" metalness={.67}/>
  <H size={[3.49,2.66,.10]} position={[0,0,.69]} color="#0b1623" metalness={.22}/>
  {[-1,1].map(x=><group key={x}>{[-1,1].map(y=><Stud key={y} position={[x*1.78,y*1.37,.76]}/>)}</group>)}
  <H size={[1.29,1.55,.20]} position={[0,.10,.80]} color="#536571" metalness={.67}/>
  <H size={[1.08,1.32,.16]} position={[0,.10,.95]} color="#152b3c" metalness={.43}/>
  {Array.from({length:7},(_,i)=><group key={i}><Solid size={[.067,.17,.045]} position={[-.48+i*.16,.94,.88]} color="#93a6b0" lit={false}/><Solid size={[.067,.17,.045]} position={[-.48+i*.16,-.74,.88]} color="#93a6b0" lit={false}/></group>)}
  <mesh position={[0,.10,1.06]}><boxGeometry args={[.68,.78,.08]}/><meshStandardMaterial color="#304b5c" metalness={.65} roughness={.34}/></mesh>
  {Array.from({length:9},(_,i)=><Solid key={i} size={[.16,.19,.02]} position={[-.20+(i%3)*.20,.10+(Math.floor(i/3)-1)*.23,1.112]} color={processing&&(Math.floor(phase/8)+i)%5<3?P.information:'#415b69'}/>)}
  {[-1,1].map(side=><group key={side} position={[side*1.31,.1,.79]}>
   <H size={[.72,1.81,.20]} position={[0,0,0]} color="#2a3c4b"/>
   {[.54,0,-.54].map((y,i)=><group key={i} position={[0,y,.145]}>
    <H size={[.56,.36,.11]} position={[0,0,0]} color="#152735"/>
    <Solid size={[.30,.047,.02]} position={[-.025,.055,.075]} color={processing&&Math.floor(phase/16)%3===i?P.information:'#53616D'}/>
    <Solid size={[.16,.039,.02]} position={[.12,-.07,.075]} color="#70818b"/>
   </group>)}
  </group>)}
  <ATTrafficPathV3 points={INGEST} frame={phase} color={color} opacity={.83} transits={processing?[{id:'ingest',kind:'request',startFrame:0,endFrame:31,scale:.82}]:[]}/>
  <ATTrafficPathV3 points={WORK} frame={phase} color={color} opacity={.77} transits={processing?[{id:'working-state',kind:'request',startFrame:40,endFrame:95,scale:.82}]:[]}/>
  {Array.from({length:11},(_,i)=><Solid key={i} size={[.14,.055,.025]} position={[-1.12+i*.224,-1.27,.80]} color={processing&&(i+Math.floor(age/8))%7<3?P.information:'#354b59'}/>)}
  {node.ports.map(port=><ATPremiumPortV1 key={port.id} position={port.position} color={port.id==='input'&&processing?P.information:P.quiet}/>)}
 </group>;
}
function Boundary(){
 const node=CONTROL_BOUNDARY;
 return <group position={node.position}>
  <H size={[.92,2.45,.75]} position={[0,0,0]} color="#47545e"/>
  <H size={[.71,2.24,.15]} position={[0,0,.41]} color="#182532"/>
  {[-.65,0,.65].map(y=><H key={y} size={[.47,.43,.13]} position={[0,y,.52]} color="#364653"/>)}
  <Solid size={[.07,1.62,.02]} position={[.22,0,.63]} color="#647583"/>
  <ATPremiumPortV1 position={node.ports[0].position} color={P.quiet}/>
 </group>;
}
export function EP006LivingWorld({frame,cues,durationInFrames}:{frame:number;cues:Shot01Cues;durationInFrames:number}){
 const s=shot01State(frame,cues,durationInFrames),v=shot01View(frame,cues,durationInFrames);
 const [phone,intent,agent]=NODES;
 const input=WORLD_PORTS.find(p=>p.id==='intent.input')!;
 return <>
  {v.bodyIds.includes('phone')&&<ATPremiumPhone node={phone} state={s.phoneState} budgetVisible={s.budgetVisible} frame={frame} cues={cues}/>}
  {v.bodyIds.includes('intent')&&<PurchaseIntent node={intent} budgetVisible={s.budgetVisible}/>}
  {v.phase==='REQUEST'&&s.intentVisible&&<ATPremiumPortV1 position={input.position} color={P.information}/>}
  {s.intentVisible&&(v.phase==='REQUEST'||v.phase==='TRANSFER'||v.phase==='HANDOFF')&&<ATPortRouteV1 ports={WORLD_PORTS} route={ROUTES.extraction} frame={frame} color={s.extractionVisible?P.information:P.quiet} opacity={s.extractionVisible?1:.42} transits={shot01FieldTransits(cues)}/>}
  {v.bodyIds.includes('agent')&&<ATAIAgentCore node={agent} processing={s.agentProcessing} frame={frame} cues={cues}/>}
  {s.submissionVisible&&v.bodyIds.includes('intent')&&<ATPortRouteV1 ports={WORLD_PORTS} route={ROUTES.submission} frame={frame} color={P.information} opacity={s.agentProcessing?.58:1} transits={[{id:'purchase-intent',kind:'document',startFrame:cues.confirm,endFrame:cues.close,scale:1.04}]}/>}
  {v.bodyIds.includes('boundary')&&<><Boundary/><ATPortRouteV1 ports={WORLD_PORTS} route={ROUTES.potential} frame={frame} color={P.quiet} opacity={.75}/></>}
 </>;
}
