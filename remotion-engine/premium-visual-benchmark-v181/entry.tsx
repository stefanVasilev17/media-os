import React,{useEffect,useState} from 'react';
import {AbsoluteFill,Composition,registerRoot,delayRender,continueRender,cancelRender,useCurrentFrame} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import '@fontsource-variable/manrope';
import {PremiumPaymentCardV4,SpatialGlassContainerV1,NeonDataConnectorV4,CARD_SIZE_V4,type Point} from './Components';
import {CinematicBackgroundV1,PremiumStudioV1,SelectiveBloomV1} from './Lighting';
const pos=(x:number,y:number,z=0):Point=>[(x-960)/100,(540-y)/100,z];
export function V181Benchmark(){
 const frame=useCurrentFrame(),[ready,setReady]=useState(false),[handle]=useState(()=>delayRender('Local benchmark font'));
 useEffect(()=>{let alive=true;Promise.all([500,600,720,800].map(w=>document.fonts.load(w+' 32px "Manrope Variable"','SECURE PAYMENT'))).then(f=>{if(f.some(x=>!x.length))throw Error('Missing local Manrope');if(alive)setReady(true);}).catch(e=>{if(alive)cancelRender(e);});return()=>{alive=false;};},[]);
 useEffect(()=>{if(ready)continueRender(handle);},[ready,handle]);
 const x=314,y=528,cy=538,xs=[800,1214,1630],w=350,h=310,right=x+CARD_SIZE_V4[0]*50+2;
 const from=(a:number,b:number)=>pos(a,b,.51),edge=(i:number,side:number)=>xs[i]+side*(w/2+2);
 const links:Point[][]=[[from(right,cy),from(edge(0,-1),cy)],[from(edge(0,1),cy),from(edge(1,-1),cy)],[from(edge(1,1),cy),from(edge(2,-1),cy)]];
 return <AbsoluteFill style={{background:'#13284C',fontFamily:'Manrope Variable, sans-serif'}}>
  {ready&&<ThreeCanvas width={1920} height={1080} orthographic camera={{position:[0,0,20],zoom:100,near:.1,far:100}} gl={{alpha:false,antialias:true}}>
   <CinematicBackgroundV1/><PremiumStudioV1/>
   <PremiumPaymentCardV4 position={pos(x,y)} frame={frame}/>
   {xs.map((a,i)=><SpatialGlassContainerV1 key={i} position={pos(a,cy)} width={w/100} height={h/100} title={['Signed Proof','Verification','Trust Decision'][i]} detail={['RSA signature','Check signature','Fresh proof only'][i]} status={['SIGNED','SIGNATURE VALID','VERIFIED'][i]} tone={i===0?'active':'success'} accent="#00DFFF" kind={i as 0|1|2}/>)}
   {links.map((points,i)=><NeonDataConnectorV4 key={i} points={points} active completed progress={((frame+i*9)%30)/30} color={i===2?'#35F5B5':'#00DFFF'} arrow/>)}
   <NeonDataConnectorV4 points={[from(xs[1],cy-h/2-2),from(xs[1],251),from(right+35,251),from(right+35,y-135),from(right,y-135)]} color="#00DFFF" active completed progress={.94} arrow/>
   <SelectiveBloomV1/>
  </ThreeCanvas>}
  <div style={{position:'absolute',top:57,left:80,right:80,textAlign:'center',fontSize:47,fontWeight:800,color:'#F4FAFF',letterSpacing:'.013em'}}>HOW A CARD <span style={{color:'#83EDFF'}}>PROVES ITS IDENTITY</span></div>
  <div style={{position:'absolute',top:127,left:500,right:500,height:2,background:'linear-gradient(90deg, transparent, #55DAFF, transparent)'}}/>
  <div style={{position:'absolute',top:200,left:650,width:440,textAlign:'center',fontSize:24,fontWeight:600,letterSpacing:'.045em',color:'#9CEBFF'}}>FRESH CHALLENGE</div>
  <div style={{position:'absolute',left:590,right:104,bottom:72,textAlign:'center',fontSize:32,fontWeight:700,color:'#DDF5FF',padding:'18px 24px',borderRadius:18,background:'linear-gradient(120deg,rgba(34,75,120,.72),rgba(17,34,64,.55))',border:'1px solid #679DC5'}}>Only the signed proof leaves the card</div>
 </AbsoluteFill>;
}
registerRoot(()=> <Composition id="V181-Native-Benchmark" component={V181Benchmark} durationInFrames={90} fps={30} width={1920} height={1080}/>);
