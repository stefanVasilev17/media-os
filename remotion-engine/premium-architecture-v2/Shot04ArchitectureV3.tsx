import React from 'react';
import {AbsoluteFill} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {StudioLighting} from '../src/components/architectural-thinking/ATPremiumPaymentAssetsV4';
import {ATPremiumTypographyGate} from '../src/components/architectural-thinking/ATPremiumTypographyGate';
import {lesson} from '../src/episodes/ep0072/shot04Architecture';
import type {shot04State} from '../src/episodes/ep0072/shot04Timing';
import type {PremiumArchitectureScenePlan} from '../scene-plan-schema.mjs';
import {PremiumPaymentCardV2,PremiumServicePanelV2,PremiumDataConnectorV2,CARD_SIZE,type Point,type Tone} from './Components';
const pos=(x:number,y:number,z=0):Point=>[(x-960)/100,(540-y)/100,z];
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
export function PremiumArchitectureSceneV3({p,frame,s}:{p:PremiumArchitectureScenePlan;frame:number;s:ReturnType<typeof shot04State>}){
 const phase=s.phase,c=clamp(s.clock),detail=lesson(phase);
 const cardX=325,cardY=488,scale=p.layout==='hero'?1:0.91,cardRight=cardX+CARD_SIZE[0]*scale*50+2;
 const xs=[770,1145,1555],widths=[300,320,350],y=505,height=310;
 const from=(x:number,y:number):Point=>pos(x,y,.51);
 const edge=(i:number,side:number)=>xs[i]+side*(widths[i]/2+2);
 const links:Point[][]=[[from(cardRight,y),from(edge(0,-1),y)],[from(edge(0,1),y),from(edge(1,-1),y)],[from(edge(1,1),y),from(edge(2,-1),y)]];
 const challenge:Point[]=[from(xs[1],y-height/2-2),from(xs[1],240),from(cardRight+42,240),from(cardRight+42,cardY-122),from(cardRight,cardY-122)];
 const challengeActive=(phase===4||phase===5)&&c<.42;
 const flow=phase===2||phase===3||(phase===4||phase===5)&&c>=.42;
 const progress=(phase===4||phase===5)?clamp((c-.42)/.58):c;
 const segment=Math.min(2,Math.floor(progress*3)),local=clamp(progress*3-segment);
 const failed=phase===5&&c>=.42,verified=flow&&!failed&&progress>.94;
 const tones:Tone[]=[phase===1?'waiting':flow?'active':'quiet',challengeActive?'active':flow&&segment>=1?(failed?'failure':'active'):'quiet',failed&&progress>.94?'failure':verified?'success':'quiet'];
 const statuses=[phase===1?'SIGNING':challengeActive?'AWAITING':flow?(failed?'OLD RESPONSE':'SIGNED'):'STANDBY',challengeActive?'CHALLENGE':flow&&segment>=1?(failed?'MISMATCH':'CHECKING'):'PUBLIC KEY',failed&&progress>.94?'REJECTED':verified?'VERIFIED':'PENDING'];
 if(phase===6){tones[0]='active';tones[1]='success';tones[2]='success';statuses[0]='SIGNED';statuses[1]='PUBLIC KEY';statuses[2]='VERIFIED';}
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 38% 43%, '+p.background+' 0%, #040812 88%)',overflow:'hidden',fontFamily:'Manrope Variable, sans-serif'}}>
  <ATPremiumTypographyGate/>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[0,0,20],zoom:100,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <StudioLighting/>
   <PremiumPaymentCardV2 position={pos(cardX,cardY)} scale={scale} signing={phase===1||phase===4&&c>=.42&&c<.60} frame={frame}/>
   {phase===3&&[730,850].map((x,i)=><PremiumPaymentCardV2 key={i} position={pos(x,765)} scale={.24} compact frame={frame}/>)}
   {xs.map((x,i)=><PremiumServicePanelV2 key={i} position={pos(x,y)} width={widths[i]/100} height={height/100} title={p.modules[i].title} detail={p.modules[i].detail} status={statuses[i]} tone={tones[i]} accent={p.accent} kind={i as 0|1|2}/>)}
   {links.map((points,i)=><PremiumDataConnectorV2 key={i} points={points} active={flow&&segment===i} progress={local} color={failed?'#F08083':p.accent} style={p.flowStyle}/>)}
   {(phase===4||phase===5)&&<PremiumDataConnectorV2 points={challenge} active={challengeActive} progress={clamp(c/.42)} color={p.accent} style={p.flowStyle}/>}
  </ThreeCanvas>
  <div style={{position:'absolute',top:61,left:100,right:100,textAlign:'center',fontSize:48,fontWeight:800,color:'#F5FCFF',letterSpacing:'.012em'}}>{p.heading}</div>
  <div style={{position:'absolute',left:570,right:570,top:132,height:2,background:'linear-gradient(90deg,transparent,'+p.accent+',transparent)',opacity:.65}}/>
  {challengeActive&&<div style={{position:'absolute',top:188,left:600,width:455,textAlign:'center',fontSize:26,fontWeight:750,color:p.accent}}>Fresh challenge</div>}
  {phase===3&&<div style={{position:'absolute',left:930,top:741,width:440,fontSize:26,fontWeight:720,color:'#B5D2E6'}}>Each card has its own key</div>}
  <div style={{position:'absolute',left:160,right:160,bottom:56,textAlign:'center',color:'#F2F6FA',opacity:phase===0?1:Math.min(1,s.blend*2)}}>
   <div style={{fontWeight:750,fontSize:42,color:detail.warm?'#E4BB79':p.accent}}>{detail.title}</div>
   <div style={{fontSize:29,marginTop:12}}>{detail.description}</div>
  </div>
 </AbsoluteFill>;
}
