import React from 'react';
import {Vector3,Quaternion} from 'three';
import {routeSegments,resolvePortRoute} from '../../components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import {EP006_PALETTE as P} from './Shot01Palette';
import {ATPremiumHousingV1,ATPremiumPortV1} from '../../components/architectural-thinking/ATPremiumVisualsV1';
import type {V3,PortNode} from '../../components/architectural-thinking/ATPremiumBehaviorV1.mjs';
import {NODES,WORLD_PORTS,ROUTES,CONTROL_BOUNDARY,shot01State,shot01FieldTransits,shot01View,shot01SignalSamples} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';
import type {Shot01Cues} from '../../components/architectural-thinking/EP006LivingWorldModel.mjs';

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
function PurchaseIntent({node,budgetVisible}:{node:PortNode;budgetVisible:boolean}){
 return <group position={node.position}>
  <ContactShadow width={3.23} depth={1.42} y={-1.42}/>
  <H size={[2.95,2.43,.46]} position={[0,-.06,-.10]} color="#24465A" metalness={.65}/>
  <H size={[2.86,2.34,.16]} position={[0,0,.22]} color="#709BB5" metalness={.68}/>
  <H size={[2.72,2.19,.09]} position={[0,0,.34]} color="#102D43" metalness={.27}/>
  <H size={[1.96,1.52,.17]} position={[0,0,.44]} color="#1F5974" metalness={.6}/>
  <H size={[1.79,1.35,.08]} position={[0,0,.56]} color="#112B43"/>
  {Array.from({length:6},(_,i)=><group key={i} position={[-.54+(i%3)*.54,.34-Math.floor(i/3)*.68,.64]}>
   <H size={[.38,.46,.075]} position={[0,0,0]} color={i===5&&budgetVisible?'#6555A9':'#316D83'}/>
   <mesh position={[0,0,.06]}><boxGeometry args={[.17,.23,.015]}/><meshBasicMaterial color={i===5&&budgetVisible?P.authority:P.information} transparent opacity={i===5&&budgetVisible?.95:.64}/></mesh>
  </group>)}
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
  <H size={[3.94,3.10,1.18]} position={[0,-.06,-.05]} color="#333956" metalness={.67} roughness={.45}/>
  <H size={[3.73,2.90,.17]} position={[0,0,.57]} color="#8892BD" metalness={.67}/>
  <H size={[3.49,2.66,.10]} position={[0,0,.69]} color="#151B3D" metalness={.22}/>
  {[-1,1].map(x=><group key={x}>{[-1,1].map(y=><Stud key={y} position={[x*1.78,y*1.37,.76]}/>)}</group>)}
  <H size={[1.29,1.55,.20]} position={[0,.10,.80]} color="#626DA4" metalness={.67}/>
  <H size={[1.08,1.32,.16]} position={[0,.10,.95]} color="#242C56" metalness={.43}/>
  {Array.from({length:7},(_,i)=><group key={i}><Solid size={[.067,.17,.045]} position={[-.48+i*.16,.94,.88]} color="#93a6b0" lit={false}/><Solid size={[.067,.17,.045]} position={[-.48+i*.16,-.74,.88]} color="#93a6b0" lit={false}/></group>)}
  <mesh position={[0,.10,1.06]}><boxGeometry args={[.68,.78,.08]}/><meshStandardMaterial color="#424E89" metalness={.65} roughness={.34}/></mesh>
  {Array.from({length:9},(_,i)=><Solid key={i} size={[.16,.19,.02]} position={[-.20+(i%3)*.20,.10+(Math.floor(i/3)-1)*.23,1.112]} color={processing&&(Math.floor(phase/8)+i)%5<3?P.information:'#415b69'}/>)}
  {[-1,1].map(side=><group key={side} position={[side*1.31,.1,.79]}>
   <H size={[.72,1.81,.20]} position={[0,0,0]} color="#323C64"/>
   {[.54,0,-.54].map((y,i)=><group key={i} position={[0,y,.145]}>
    <H size={[.56,.36,.11]} position={[0,0,0]} color="#1C294A"/>
    <Solid size={[.30,.047,.02]} position={[-.025,.055,.075]} color={processing&&Math.floor(phase/16)%3===i?P.information:'#53616D'}/>
    <Solid size={[.16,.039,.02]} position={[.12,-.07,.075]} color="#70818b"/>
   </group>)}
  </group>)}
  <SignalPath points={INGEST} frame={phase} color={color} opacity={.83} signals={processing?[{id:'ingest',startFrame:0,endFrame:31,scale:.88}]:[]}/>
  <SignalPath points={WORK} frame={phase} color={processing?P.authority:P.quiet} opacity={.77} signals={processing?[{id:'working-state',startFrame:40,endFrame:95,scale:.88}]:[]}/>
  {Array.from({length:11},(_,i)=><Solid key={i} size={[.14,.055,.025]} position={[-1.12+i*.224,-1.27,.80]} color={processing&&(i+Math.floor(age/8))%7<3?P.information:'#354b59'}/>)}
  {node.ports.map(port=><ATPremiumPortV1 key={port.id} position={port.position} color={port.id==='input'&&processing?P.information:P.quiet}/>)}
 </group>;
}
function Boundary(){
 const node=CONTROL_BOUNDARY;
 return <group position={node.position}>
  <H size={[.92,2.45,.75]} position={[0,0,0]} color="#554956"/>
  <H size={[.71,2.24,.15]} position={[0,0,.41]} color="#302535"/>
  {[-.65,0,.65].map(y=><H key={y} size={[.47,.43,.13]} position={[0,y,.52]} color="#4B4052"/>)}
  <Solid size={[.07,1.62,.02]} position={[.22,0,.63]} color="#647583"/>
  <ATPremiumPortV1 position={node.ports[0].position} color={P.quiet}/>
 </group>;
}
export function EP006LivingWorld({frame,cues,durationInFrames}:{frame:number;cues:Shot01Cues;durationInFrames:number}){
 const s=shot01State(frame,cues,durationInFrames),v=shot01View(frame,cues,durationInFrames);
 const [phone,intent,agent]=NODES;
 const input=WORLD_PORTS.find(p=>p.id==='intent.input')!;
 return <>
  {v.bodyIds.includes('phone')&&<PhoneDock node={phone} active={s.phoneState!=='CLOSED'}/>}
  {v.bodyIds.includes('intent')&&<PurchaseIntent node={intent} budgetVisible={s.budgetVisible}/>}
  {v.phase==='REQUEST'&&s.intentVisible&&<ATPremiumPortV1 position={input.position} color={P.information}/>}
  {s.intentVisible&&(v.phase==='REQUEST'||v.phase==='TRANSFER'||v.phase==='HANDOFF')&&<PortSignal route={ROUTES.extraction} frame={frame} color={s.extractionVisible?P.information:P.quiet} opacity={s.extractionVisible?1:.38} signals={shot01FieldTransits(cues).map(x=>({...x,scale:1.1}))}/>}
  {v.bodyIds.includes('agent')&&<ATAIAgentCore node={agent} processing={s.agentProcessing} frame={frame} cues={cues}/>}
  {s.submissionVisible&&v.bodyIds.includes('intent')&&<PortSignal route={ROUTES.submission} frame={frame} color={P.authority} opacity={s.agentProcessing?.53:1} signals={[{id:'purchase-intent',startFrame:cues.confirm,endFrame:cues.close,scale:1.35}]}/>}
  {v.bodyIds.includes('boundary')&&<><Boundary/><PortSignal route={ROUTES.potential} frame={frame} color={P.waiting} opacity={.36}/></>}
 </>;
}
