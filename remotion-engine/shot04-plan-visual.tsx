import React from 'react';
import {AbsoluteFill} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {AssetV4,StudioLighting} from './src/components/architectural-thinking/ATPremiumPaymentAssetsV4';
import {ATPremiumTypographyGate} from './src/components/architectural-thinking/ATPremiumTypographyGate';
import {shot04State} from './src/episodes/ep0072/shot04Timing';
import {lesson} from './src/episodes/ep0072/shot04Architecture';
import {validatePlan,type ArchitectureScenePlan} from './scene-plan-schema.mjs';
import {ATPremiumHousingV1,ATTrafficPathV3} from './src/components/architectural-thinking/ATPremiumVisualsV1';
import {PremiumArchitectureSceneV3} from './premium-architecture-v2/Shot04ArchitectureV3';
import {PremiumArchitectureSceneV4} from './premium-architecture-v3/Shot04ArchitectureV4';
import {PremiumArchitectureSceneV5} from './premium-architecture-v4/Shot04ArchitectureV5';
import {PremiumArchitectureSceneV6} from './premium-architecture-v5/Shot04ArchitectureV6';
import {ReferenceArchitectureSceneV7} from './premium-reference-v7/Shot04ReferenceArchitecture';
import {SimpleProofSceneV8} from './premium-reference-v8/Shot04SimpleProof';
const zoom=100;
const position=(x:number,y:number,z=0):[number,number,number]=>[(x-960)/zoom,(540-y)/zoom,z];
const visible=(o:{start:number;end:number},phase:number)=>o.start<=phase&&phase<=o.end;
export function Shot04PlanVisual({plan,frame,s}:{plan:unknown;frame:number;s:ReturnType<typeof shot04State>}){
 const p=validatePlan(plan);
 if(p.version===8)return <SimpleProofSceneV8 p={p} frame={frame} s={s}/>;
 if(p.version===7)return <ReferenceArchitectureSceneV7 p={p} frame={frame} s={s}/>;
 if(p.version===6)return <PremiumArchitectureSceneV6 p={p} frame={frame} s={s}/>;
 if(p.version===5)return <PremiumArchitectureSceneV5 p={p} frame={frame} s={s}/>;
 if(p.version===4)return <PremiumArchitectureSceneV4 p={p} frame={frame} s={s}/>;
 if(p.version===3)return <PremiumArchitectureSceneV3 p={p} frame={frame} s={s}/>;
 if(p.version===2)return <ArchitecturePlan p={p} frame={frame} s={s}/>;
 const detail=lesson(s.phase);
 const activeLink=(l:typeof p.links[number])=>visible(l,s.phase)&&visible(p.assets[l.from],s.phase)&&visible(p.assets[l.to],s.phase);
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 50% 44%, '+p.background+' 0%, #04090F 100%)',overflow:'hidden',fontFamily:'Manrope Variable, sans-serif'}}>
  <ATPremiumTypographyGate/>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[0,0,20],zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <StudioLighting/>
   {p.assets.map((a,i)=>visible(a,s.phase)&&<AssetV4 key={i} id={a.id} position={position(a.x,a.y)} rotation={a.rotation} scale={a.scale} state={a.state} phase={s.clock}/>)}
   {p.links.map((l,i)=>{if(!activeLink(l))return null;const a=p.assets[l.from],b=p.assets[l.to],dx=(b.x-a.x)/zoom,dy=(a.y-b.y)/zoom;
    const distance=Math.hypot(dx,dy),trim=Math.min(distance*.24,1.3),length=distance-2*trim;
    const angle=Math.atan2(dy,dx)-Math.PI/2,travel=(s.clock+frame%30/30*.04)%1;
    return <group key={i} position={position((a.x+b.x)/2,(a.y+b.y)/2,.7)} rotation={[0,0,angle]}>
     <mesh><cylinderGeometry args={[.024,.024,length,12]}/><meshStandardMaterial color={l.color} metalness={.5} roughness={.4}/></mesh>
     <mesh position={[0,length/2,0]}><coneGeometry args={[.10,.25,20]}/><meshStandardMaterial color={l.color} emissive={l.color} emissiveIntensity={.22}/></mesh>
     <mesh position={[0,-length/2+travel*length,.06]}><sphereGeometry args={[.075,16,12]}/><meshStandardMaterial color={l.color} emissive={l.color} emissiveIntensity={.7}/></mesh>
    </group>})}
  </ThreeCanvas>
  {p.labels.map((l,i)=>visible(l,s.phase)&&<div key={i} style={{position:'absolute',left:l.x,top:l.y,width:l.width,textAlign:'center',fontSize:l.size,lineHeight:1.15,fontWeight:720,color:l.color,overflowWrap:'anywhere',textShadow:'0 3px 10px #060C13'}}>{l.text}</div>)}
  {p.links.map((l,i)=>{if(!activeLink(l))return null;const a=p.assets[l.from],b=p.assets[l.to];return <div key={i} style={{position:'absolute',left:Math.max(20,Math.min(1500,(a.x+b.x)/2-190)),top:Math.max(100,(a.y+b.y)/2-65),width:380,fontSize:25,color:l.color,textAlign:'center',fontWeight:650,textShadow:'0 2px 6px #060C13'}}>{l.label}</div>})}
  <div style={{position:'absolute',left:160,right:160,bottom:56,textAlign:'center',color:'#F2F6FA',opacity:s.phase===0?1:Math.min(1,s.blend*2)}}>
   <div style={{fontWeight:750,fontSize:42,color:detail.warm?'#E4BB79':p.accent}}>{detail.title}</div>
   <div style={{fontSize:29,marginTop:12}}>{detail.description}</div>
  </div>
 </AbsoluteFill>;
}

type Point=[number,number,number];
const palette={quiet:'#365A70',active:'#68E5FF',success:'#6FECD4',failure:'#F08083',waiting:'#F5A55A'};
type Tone=keyof typeof palette;
function ArchitecturePlan({p,frame,s}:{p:ArchitectureScenePlan;frame:number;s:ReturnType<typeof shot04State>}){
 const phase=s.phase,clock=Math.max(0,Math.min(1,s.clock)),tick=Math.round(clock*100);
 const cardX=330,centerY=460,cardScale=p.layout==='hero'?1.85:1.55,cardHalf=2.52*cardScale*50;
 const centers=[775,1140,1555],widths=[278,294,310],height=252;
 const detail=lesson(phase);
 const cardRight=cardX+cardHalf+8,edge=(i:number,side:number)=>centers[i]+side*(widths[i]/2+3);
 const from=(x:number,y=centerY):Point=>position(x,y,.62);
 const line=(a:number,b:number):Point[]=>[from(a),from(b)];
 const routes=[line(cardRight,edge(0,-1)),line(edge(0,1),edge(1,-1)),line(edge(1,1),edge(2,-1))];
 const challenge:Point[]=[from(centers[1],centerY-height/2-5),from(centers[1],245),from(cardX,245),from(cardX,centerY-1.56*cardScale*50-8)];
 const states:Tone[]=phase===1?['waiting','quiet','quiet']:
  phase===2||phase===3?['active',clock>.36?'active':'quiet',clock>.78?'success':'quiet']:
  phase===4?clock<.45?['quiet','active','quiet']:['active','active',clock>.87?'success':'quiet']:
  phase===5?['failure','failure',clock>.72?'failure':'quiet']:
  phase===6?['active','success','success']:['quiet','quiet','quiet'];
 const statuses=phase===5?['OLD RESPONSE','MISMATCH',clock>.72?'REJECTED':'PENDING']:
  phase===1?['SIGNING','STANDBY','PENDING']:
  phase===2||phase===3?['SIGNED',clock>.36?'CHECKING':'STANDBY',clock>.78?'VERIFIED':'PENDING']:
  phase===4?clock<.45?['AWAITING','CHALLENGE','PENDING']:['FRESH PROOF','CHECKING',clock>.87?'VERIFIED':'PENDING']:
  phase===6?['SIGNED','PUBLIC KEY','VERIFIED']:['STANDBY','PUBLIC KEY','PENDING'];
 const moving=phase===2||phase===3||phase===4&&clock>=.45||phase===5;
 const pathTick=phase===4?Math.max(0,Math.min(100,Math.round((clock-.45)/.55*100))):tick;
 const routeProgress=pathTick*3/100,segment=Math.min(2,Math.floor(routeProgress)),localTick=Math.round((routeProgress-segment)*100);
 const routeColor=phase===5?palette.failure:p.accent;
 const challengeActive=phase===4&&clock<.45;
 const titleY=74,top=centerY-height/2;
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 42% 42%, '+p.background+' 0%, #04090F 100%)',overflow:'hidden',fontFamily:'Manrope Variable, sans-serif'}}>
  <ATPremiumTypographyGate/>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[0,0,20],zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <StudioLighting/>
   <AssetV4 id="payment-card@1" position={position(cardX,centerY)} scale={cardScale} rotation={[0.02,-0.10,0]} state={phase===1?'waiting':'quiet'} phase={clock}/>
   {phase===1&&<group position={position(cardX-.73*cardScale*100,centerY-.06*cardScale*100,.55)}>
    <mesh><torusGeometry args={[.68,.016,8,48]}/><meshBasicMaterial color={palette.waiting} transparent opacity={.55+.3*Math.sin(frame*.08)**2}/></mesh>
   </group>}
   {phase===3&&[255,405].map((x,i)=><AssetV4 key={i} id="payment-card@1" position={position(x,700)} scale={.48} rotation={[0,0,0]} state="quiet" phase={clock}/>)}
   {centers.map((x,i)=>{
    const tone=palette[states[i]],w=widths[i]/100,h=height/100;
    return <group key={i} position={position(x,centerY)}>
     <ATPremiumHousingV1 size={[w,h,.22]} position={[0,0,0]} color={tone} metalness={.12} roughness={.40}/>
     <ATPremiumHousingV1 size={[w-.035,h-.035,.13]} position={[0,0,.14]} color="#0D2034" metalness={.05} roughness={.65}/>
     <mesh position={[-w/2+.24,.38,.30]}><sphereGeometry args={[.052,12,10]}/><meshBasicMaterial color={tone}/></mesh>
     <mesh position={[0,-.22,.30]}><boxGeometry args={[w-.32,.012,.02]}/><meshBasicMaterial color="#345469"/></mesh>
     <ATPremiumHousingV1 size={[w-.36,.52,.06]} position={[0,-.72,.24]} color="#142D43" metalness={.05} roughness={.65}/>
    </group>;
   })}
   {routes.map((points,i)=><ATTrafficPathV3 key={i} points={points} frame={localTick}
     color={moving&&i===segment?routeColor:p.accent} opacity={moving&&i===segment?1:.22}
     transits={moving&&i===segment?(p.flowStyle==='packets'?[{id:'one',startFrame:0,endFrame:100,kind:'request',scale:.65},{id:'two',startFrame:28,endFrame:100,kind:'request',scale:.5}]:[{id:'pulse',startFrame:0,endFrame:100,kind:'response',scale:.65}]):[]}/>)}
   {challengeActive&&<ATTrafficPathV3 points={challenge} frame={Math.round(clock/.45*100)} color={p.accent} transits={[{id:'challenge',startFrame:0,endFrame:100,kind:'request',scale:.65}]}/>}
  </ThreeCanvas>
  <div style={{position:'absolute',top:titleY,left:100,right:100,textAlign:'center',fontSize:47,fontWeight:800,color:'#F5FCFF',letterSpacing:'.012em'}}>{p.heading}</div>
  <div style={{position:'absolute',left:570,right:570,top:142,height:2,background:'linear-gradient(90deg,transparent,'+p.accent+',transparent)',opacity:.65}}/>
  {challengeActive&&<div style={{position:'absolute',top:205,left:535,width:410,textAlign:'center',fontSize:24,fontWeight:700,color:p.accent}}>Fresh challenge</div>}
  <div style={{position:'absolute',left:80,width:500,top:168,textAlign:'center',fontSize:27,fontWeight:750,color:'#F5FCFF'}}>SECURE PAYMENT CARD</div>
  <div style={{position:'absolute',left:80,width:500,top:625,textAlign:'center',fontSize:25,fontWeight:700,color:phase===1?palette.waiting:'#A8C6D9'}}>Private key stays inside</div>
  {centers.map((x,i)=><div key={i} style={{position:'absolute',left:x-widths[i]/2+18,top:top+28,width:widths[i]-36,height:height-48,color:'#F5FCFF'}}>
   <div style={{fontSize:27,fontWeight:800,lineHeight:1.08,minHeight:63,overflowWrap:'anywhere'}}>{p.modules[i].title}</div>
   <div style={{fontSize:20,fontWeight:750,color:palette[states[i]],paddingLeft:20,whiteSpace:'nowrap'}}>{statuses[i]}</div>
   <div style={{position:'absolute',top:149,left:0,right:0,fontSize:21,fontWeight:620,lineHeight:1.1,textAlign:'center',color:'#C4DAE8',overflowWrap:'anywhere'}}>{p.modules[i].detail}</div>
  </div>)}
  <div style={{position:'absolute',left:160,right:160,bottom:56,textAlign:'center',color:'#F2F6FA',opacity:phase===0?1:Math.min(1,s.blend*2)}}>
   <div style={{fontWeight:750,fontSize:42,color:detail.warm?'#E4BB79':p.accent}}>{detail.title}</div>
   <div style={{fontSize:29,marginTop:12}}>{detail.description}</div>
  </div>
 </AbsoluteFill>;
}
