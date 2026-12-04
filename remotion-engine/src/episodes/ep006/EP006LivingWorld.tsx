import React from 'react';
import {ATPremiumHousingV1,ATPremiumPortV1,ATPortRouteV1,ATTrafficPathV3,AT_PREMIUM_PALETTE_V1} from '../../components/architectural-thinking/ATPremiumVisualsV1';
import type {V3,PortNode} from '../../components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import {NODES,WORLD_PORTS,ROUTES,CONTROL_BOUNDARY,shot01State,shot01FieldTransits,shot01AgentCloseup} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';
import type {Shot01Cues,Shot01State} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';

const P=AT_PREMIUM_PALETTE_V1;
const H=ATPremiumHousingV1;
function Solid({size,position,color,lit=true}:{size:V3;position:V3;color:string;lit?:boolean}){
 return <mesh position={position}><boxGeometry args={size}/>{lit?<meshBasicMaterial color={color}/>:<meshStandardMaterial color={color} metalness={.7} roughness={.36}/>}</mesh>;
}
function Stud({position}:{position:V3}){
 return <group position={position}><mesh rotation={[Math.PI/2,0,0]}><cylinderGeometry args={[.067,.067,.028,12]}/><meshStandardMaterial color="#81919b" metalness={.85} roughness={.35}/></mesh><Solid size={[.078,.014,.006]} position={[0,0,.018]} color="#17232f"/></group>;
}
function Plinth({width,y,depth=.98,color='#273845'}:{width:number;y:number;depth?:number;color?:string}){
 return <group position={[0,y,0]}><H size={[width,.19,depth]} position={[0,0,0]} color={color}/><H size={[width-.16,.055,depth-.14]} position={[0,.13,0]} color="#536b79"/><Solid size={[width*.65,.024,.016]} position={[0,-.015,depth/2+.03]} color="#5e8897"/></group>;
}
export function ATPremiumPhone({node,state,budgetVisible,frame,cues}:{node:PortNode;state:Shot01State['phoneState'];budgetVisible:boolean;frame:number;cues:Shot01Cues}){
 const closed=state==='CLOSED',pulse=state==='CONFIRMED'&&frame-cues.confirm<20;
 return <group position={node.position}>
  <Plinth width={2.62} y={-2.25} depth={1.15}/>
  <H size={[2.22,4.29,.40]} position={[0,0,0]} color="#8797a0" metalness={.85} roughness={.24}/>
  <H size={[2.13,4.20,.12]} position={[0,0,.19]} color="#17222b" metalness={.72}/>
  <H size={[2.01,4.05,.08]} position={[0,0,.265]} color="#080f18" metalness={.18}/>
  <Solid size={[1.89,3.91,.013]} position={[0,0,.32]} color={closed?'#09131e':'#101e2b'}/>
  <H size={[.55,.115,.025]} position={[0,1.84,.343]} color="#020509"/>
  <mesh position={[.16,1.84,.36]}><circleGeometry args={[.042,20]}/><meshBasicMaterial color="#37546a"/></mesh>
  <Solid size={[.55,.028,.018]} position={[0,-1.83,.345]} color={closed?P.quiet:'#9db6c3'}/>
  {[-1,1].map(side=><group key={side}>{[.95,.58].map((y,i)=><H key={i} size={[.06,i===0?.31:.21,.19]} position={[side*1.13,y,-.02]} color="#9babb4" metalness={.85}/>)}</group>)}
  <Solid size={[.38,.025,.02]} position={[0,-2.16,.16]} color="#0a1119"/>
  {!closed&&<><H size={[1.74,2.66,.025]} position={[0,.08,.335]} color="#172d3d" metalness={.1}/><Solid size={[1.55,.023,.02]} position={[0,.99,.36]} color="#3f697b"/>
   {budgetVisible&&<Solid size={[.024,.68,.02]} position={[-.82,-.21,.36]} color={P.information}/>}
  </>}
  {pulse&&<mesh position={[0,-1.30,.42]}><ringGeometry args={[.10+(frame-cues.confirm)*.013,.115+(frame-cues.confirm)*.013,40]}/><meshBasicMaterial color={P.authority} transparent opacity={1-(frame-cues.confirm)/20}/></mesh>}
  {node.ports.map(port=><ATPremiumPortV1 key={port.id} position={port.position} color={closed?P.quiet:P.information}/>)}
 </group>;
}
function PurchaseIntent({node,budgetVisible,frame,cues}:{node:PortNode;budgetVisible:boolean;frame:number;cues:Shot01Cues}){
 return <group position={node.position}>
  <H size={[2.95,2.43,.46]} position={[0,-.06,-.10]} color="#344653" metalness={.8}/>
  <H size={[2.86,2.34,.16]} position={[0,0,.22]} color="#71838e" metalness={.76}/>
  <H size={[2.72,2.19,.09]} position={[0,0,.34]} color="#102331" metalness={.18}/>
  <Solid size={[2.58,.035,.02]} position={[0,1.03,.41]} color={P.information}/>
  {[-1,1].map(x=><group key={x}>{[-1,1].map(y=><Stud key={y} position={[x*1.37,y*1.13,.42]}/>)}</group>)}
  {[[-1.28,.6],[-1.28,.08],[-1.28,-.45]].map(([x,y],i)=><Solid key={i} size={[.045,.24,.03]} position={[x,y,.42]} color={frame>=[cues.intent,cues.departure,cues.budget][i]?P.information:P.quiet}/>)}
  <Solid size={[2.25,.04,.03]} position={[0,-1.23,.33]} color={budgetVisible?P.information:P.quiet}/>
  {node.ports.map(port=><ATPremiumPortV1 key={port.id} position={port.position} color={P.information}/>)}
 </group>;
}
const CORE_RAIL:V3[]=[[-2.03,-.35,.67],[-1.05,-.35,.83],[-1.05,.57,.83],[-.65,.57,.83]];
const WORK_RAIL:V3[]=[[.66,.57,.83],[1.13,.57,.83],[1.13,-.65,.83],[.67,-.65,.83],[-.67,-.65,.83]];
export function ATAIAgentCore({node,processing,frame,cues}:{node:PortNode;processing:boolean;frame:number;cues:Shot01Cues}){
 const age=Math.max(0,frame-cues.close),phase=processing?age%96:0;
 const color=processing?P.information:P.quiet;
 return <group position={node.position}>
  <Plinth width={3.86} y={-1.83} depth={1.55}/>
  <H size={[3.94,3.10,1.18]} position={[0,-.06,-.05]} color="#3b4b58" metalness={.82} roughness={.33}/>
  <H size={[3.73,2.90,.17]} position={[0,0,.57]} color="#71828e" metalness={.76}/>
  <H size={[3.49,2.66,.10]} position={[0,0,.69]} color="#0c1a28" metalness={.22}/>
  {[-1,1].map(x=><group key={x}>{[-1,1].map(y=><Stud key={y} position={[x*1.78,y*1.37,.76]}/>)}</group>)}
  {Array.from({length:10},(_,i)=><Solid key={i} size={[.21,.055,.34]} position={[-1.39+i*.31,1.27,.87]} color="#526875" lit={false}/>)}
  <H size={[1.42,1.46,.17]} position={[0,.06,.80]} color="#2a4352" metalness={.75}/>
  <H size={[1.26,1.30,.13]} position={[0,.06,.91]} color="#142839" metalness={.5}/>
  {Array.from({length:8},(_,i)=><group key={i}><Solid size={[.062,.17,.04]} position={[-.57+i*.16,.82,.86]} color="#8d9da2" lit={false}/><Solid size={[.062,.17,.04]} position={[-.57+i*.16,-.70,.86]} color="#8d9da2" lit={false}/></group>)}
  <mesh position={[0,.06,1.015]}><torusGeometry args={[.41,.054,12,48]}/><meshStandardMaterial color="#647c88" metalness={.7} roughness={.28}/></mesh>
  <mesh position={[0,.06,1.047]} rotation={[0,0,processing?-age*.048:0]}><torusGeometry args={[.37,.029,8,40,Math.PI*1.35]}/><meshBasicMaterial color={color}/></mesh>
  <mesh position={[0,.06,1.06]} rotation={[Math.PI/2,0,0]}><cylinderGeometry args={[.24,.24,.065,6]}/><meshStandardMaterial color={processing?'#527c8c':'#40515e'} metalness={.56} roughness={.32}/></mesh>
  {[-1,1].map(side=><group key={side}>{[.68,-.08,-.87].map((y,i)=><group key={i} position={[side*1.39,y,.82]}>
   <H size={[.47,.40,.19]} position={[0,0,0]} color="#2d4050"/>
   <Solid size={[.26,.057,.02]} position={[0,.065,.115]} color={processing&&Math.floor(phase/16)%3===i?P.information:'#526473'}/>
   <Solid size={[.26,.035,.02]} position={[0,-.06,.115]} color="#5e7583"/>
  </group>)}</group>)}
  <ATTrafficPathV3 points={CORE_RAIL} frame={phase} color={color} opacity={.75} transits={processing?[{id:'internal-in',kind:'request',startFrame:0,endFrame:26,scale:.7}]:[]}/>
  <ATTrafficPathV3 points={WORK_RAIL} frame={phase} color={color} opacity={.65} transits={processing?[{id:'internal-work',kind:'request',startFrame:27,endFrame:95,scale:.7}]:[]}/>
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
 const s=shot01State(frame,cues,durationInFrames);
 const [phone,intent,agent]=NODES;
 const closeup=shot01AgentCloseup(frame,cues);
 return <>
  {!closeup&&<ATPremiumPhone node={phone} state={s.phoneState} budgetVisible={s.budgetVisible} frame={frame} cues={cues}/>}
  {s.intentVisible&&<PurchaseIntent node={intent} budgetVisible={s.budgetVisible} frame={frame} cues={cues}/>}
  {s.intentVisible&&!closeup&&<ATPortRouteV1 ports={WORLD_PORTS} route={ROUTES.extraction} frame={frame} color={s.extractionVisible?P.information:P.quiet} opacity={s.extractionVisible?.95:.48} transits={shot01FieldTransits(cues)}/>}
  {s.agentVisible&&<ATAIAgentCore node={agent} processing={s.agentProcessing} frame={frame} cues={cues}/>}
  {s.submissionVisible&&<ATPortRouteV1 ports={WORLD_PORTS} route={ROUTES.submission} frame={frame} color={P.information} opacity={s.agentProcessing?.58:1} transits={[{id:'purchase-intent',kind:'document',startFrame:cues.confirm,endFrame:cues.close,scale:1.04}]}/>}
  {s.boundaryVisible&&<><Boundary/><ATPortRouteV1 ports={WORLD_PORTS} route={ROUTES.potential} frame={frame} color={P.quiet} opacity={.68}/></>}
 </>;
}
