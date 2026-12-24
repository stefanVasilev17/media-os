import React,{useEffect,useState} from 'react';
import {AbsoluteFill,delayRender,continueRender,cancelRender} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import '@fontsource-variable/manrope';
import {lesson} from '../src/episodes/ep0072/shot04Architecture';
import type {shot04State} from '../src/episodes/ep0072/shot04Timing';
import type {HighFidelityArchitectureScenePlan} from '../scene-plan-schema.mjs';
import {PremiumPaymentCardV3,PremiumServicePanelV3,PremiumDataConnectorV3,CARD_SIZE_V3,type Point} from './Components';
import {architectureState} from './choreography.mjs';
const pos=(x:number,y:number,z=0):Point=>[(x-960)/100,(540-y)/100,z];
const clamp=(v:number)=>Math.max(0,Math.min(1,v));
export function PremiumArchitectureSceneV4({p,frame,s}:{p:HighFidelityArchitectureScenePlan;frame:number;s:ReturnType<typeof shot04State>}){
 const [fontReady,setFontReady]=useState(false);
 const [fontHandle]=useState(()=>delayRender('Load local Manrope for V180 native surfaces'));
 useEffect(()=>{
  let alive=true;
  Promise.all([500,600,720,800].map(w=>document.fonts.load(w+' 32px "Manrope Variable"','SECURE PAYMENT')))
   .then(faces=>{if(faces.some(f=>!f.length||f.some(x=>x.status!=='loaded')))throw Error('V180_LOCAL_FONT_UNAVAILABLE');if(alive)setFontReady(true);})
   .catch(err=>{if(alive)cancelRender(err instanceof Error?err:new Error(String(err)));});
  return()=>{alive=false;};
 },[]);
 useEffect(()=>{if(fontReady)continueRender(fontHandle);},[fontReady,fontHandle]);
 const phase=s.phase,c=clamp(s.clock),detail=lesson(phase),a=architectureState(phase,c);
 const cardX=314,cardY=536,scale=p.layout==='hero'?1:.92,cardRight=cardX+CARD_SIZE_V3[0]*scale*50+2;
 const xs=[800,1214,1630],widths=[350,350,350],y=548,height=310;
 const from=(x:number,y:number):Point=>pos(x,y,.51);
 const edge=(i:number,side:number)=>xs[i]+side*(widths[i]/2+2);
 const links:Point[][]=[[from(cardRight,y),from(edge(0,-1),y)],[from(edge(0,1),y),from(edge(1,-1),y)],[from(edge(1,1),y),from(edge(2,-1),y)]];
 const challenge:Point[]=[from(xs[1],y-height/2-2),from(xs[1],270),from(cardRight+35,270),from(cardRight+35,cardY-138),from(cardRight,cardY-138)];
 const mini=[790,990],miniScale=.18,miniY=833,miniTop=miniY-CARD_SIZE_V3[1]*miniScale*50-2,junctionX=1090,junctionY=746,verifierBottom=y+height/2+2;
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 29% 24%, '+p.background+' 0%, #080F1D 65%, #050911 100%)',overflow:'hidden',fontFamily:'Manrope Variable, sans-serif'}}>
  {fontReady&&<ThreeCanvas width={1920} height={1080} orthographic camera={{position:[0,0,20],zoom:100,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <ambientLight intensity={.82}/><hemisphereLight args={['#DCEEFF','#243750',1.0]}/>
   <directionalLight position={[-4,7,9]} color="#E2F0FF" intensity={1.35}/>
   <directionalLight position={[6,-3,6]} color="#A1D8EE" intensity={.40}/>
   <PremiumPaymentCardV3 position={pos(cardX,cardY)} scale={scale} signing={phase===1||phase===4&&c>=.38&&c<.60} frame={frame}/>
   {xs.map((x,i)=><PremiumServicePanelV3 key={i} position={pos(x,y)} width={widths[i]/100} height={height/100} title={p.modules[i].title} detail={p.modules[i].detail} status={a.statuses[i]} tone={a.tones[i]} accent={p.accent} kind={i as 0|1|2}/>)}
   {links.map((points,i)=><PremiumDataConnectorV3 key={i} points={points} active={a.flow&&a.segment===i&&a.progress<.99} completed={a.flow&&(a.segment>i||a.progress>=.99)} progress={a.local} color={phase===5&&i>=1&&a.checked?'#F08083':i===2&&a.verified?'#6FECD4':p.accent} style={p.flowStyle}/>)}
   {(phase===4||phase===5)&&<PremiumDataConnectorV3 points={challenge} active={a.challenge} completed={!a.challenge} progress={clamp(c/.38)} color={p.accent} style={p.flowStyle} arrow/>}
   {phase===3&&<>
    {mini.map((x,i)=><React.Fragment key={x}>
     <PremiumPaymentCardV3 position={pos(x,miniY)} scale={miniScale} compact frame={frame}/>
     <PremiumDataConnectorV3 points={i===0?[from(x,miniTop),from(x,junctionY),from(junctionX,junctionY)]:[from(x,miniTop),from(x,764),from(junctionX,764),from(junctionX,junctionY)]} active={c>=i*.12&&c<.52} completed={c>=.52} progress={clamp((c-i*.12)/(.52-i*.12))} color={p.accent} style={p.flowStyle}/>
    </React.Fragment>)}
    <PremiumDataConnectorV3 points={[from(junctionX,junctionY),from(xs[1],junctionY),from(xs[1],verifierBottom)]} active={c>=.52&&c<.66} completed={c>=.66} progress={clamp((c-.52)/.14)} color={p.accent} style={p.flowStyle} arrow/>
   </>}
  </ThreeCanvas>}
  <div style={{position:'absolute',top:59,left:100,right:100,textAlign:'center',fontSize:47,fontWeight:800,color:'#F5FCFF',letterSpacing:'.014em'}}>{p.heading}</div>
  <div style={{position:'absolute',left:490,right:490,top:131,height:2,background:'linear-gradient(90deg,transparent,'+p.accent+',transparent)',opacity:.62}}/>
  {(phase===4||phase===5)&&<div style={{position:'absolute',top:220,left:640,width:470,textAlign:'center',fontSize:24,fontWeight:600,letterSpacing:'.035em',color:p.accent}}>FRESH CHALLENGE</div>}
  {phase===3&&<div style={{position:'absolute',left:1100,top:812,width:610,fontSize:23,fontWeight:600,color:'#B5D2E6'}}>Independent signed proofs · one verifier</div>}
  <div style={{position:'absolute',left:580,right:100,bottom:45,textAlign:'center',color:'#F2F6FA',opacity:phase===0?1:Math.min(1,s.blend*2),background:'rgba(12,35,48,.65)',border:'1px solid '+(detail.warm?'#846E4B':'#315C70'),borderRadius:13,padding:'14px 24px'}}>
   <div style={{fontWeight:750,fontSize:34,color:detail.warm?'#E4BB79':p.accent}}>{detail.title}</div>
   <div style={{fontSize:25,marginTop:5,fontWeight:500}}>{detail.description}</div>
  </div>
 </AbsoluteFill>;
}
