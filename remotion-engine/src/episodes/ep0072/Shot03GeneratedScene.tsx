import React from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {ATCameraRigV4,Card} from './Shot02Hardware';
import {shot02Layout,cameraFor,project} from './shot02Layout';
import {COMPOSITION,HOLD,requireProps,shot03State,type Props} from './shot03Timing';
import {architectureMarkup} from './shot03Architecture';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {AT_PREMIUM_BACKGROUND} from '../../components/architectural-thinking/ATPremiumGlassV1';
export {COMPOSITION as EP0072_SHOT03_COMPOSITION};

const mix=(a:number,b:number,t:number)=>a+(b-a)*t;
const inherited=shot02Layout({widen:1,opening:1,compact:1,macro:1,nodeReveal:[1,1,1,1,1],labels:[true,true,true,true,true],comparison:false,settlement:false,decision:true,focus:'chip'});
// Project the real card into a fixed left lane, using the same orthographic camera as SHOT02.
const unit=cameraFor({x:0,y:0,zoom:1});
const o=project([0,0,0],unit),px=project([1,0,0],unit),py=project([0,1,0],unit);
const a=px.x-o.x,b=py.x-o.x,c=px.y-o.y,d=py.y-o.y,det=a*d-b*c;
const zoom=142,dx=(960-380)/zoom,dy=(540-440)/zoom;
const target={x:(dx*d-b*dy)/det,y:(a*dy-dx*c)/det,zoom};
export function Shot03GeneratedScene(props:Props){
 const frame=useCurrentFrame(),v=useVideoConfig(),t=requireProps(props,v.durationInFrames,v.fps,v.width,v.height),s=shot03State(frame,t);
 if(frame<HOLD)return <AbsoluteFill><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>;
 const cam={x:mix(inherited.cardCamera.x,target.x,s.transition),y:mix(inherited.cardCamera.y,target.y,s.transition),zoom:mix(inherited.cardCamera.zoom,target.zoom,s.transition)};
 return <AbsoluteFill style={{background:AT_PREMIUM_BACKGROUND,overflow:'hidden'}}>
  <ATPremiumTypographyGate/>
  <div style={{position:'absolute',left:95,top:520,width:570,height:145,background:'radial-gradient(ellipse at center,#1AA9CA35 0%,#0C638A16 38%,transparent 72%)',opacity:s.transition,pointerEvents:'none'}}/>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[4.9,3.55,22],zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <ATCameraRigV4 spec={cam}/><ambientLight intensity={.88}/><hemisphereLight args={['#D2E8F4','#1A2631',1.15]}/><directionalLight position={[-7,10,9]} color="#FFF0DB" intensity={3.4}/><directionalLight position={[8,6,-6]} color="#74EAFF" intensity={2.8}/>
   <Card pose={inherited.card} reader={.65}/>
  </ThreeCanvas>
  {/* Only internally generated SVG with fixed text and deterministic numeric geometry. */}
  <div style={{position:'absolute',inset:0,pointerEvents:'none'}} dangerouslySetInnerHTML={{__html:architectureMarkup(frame,t)}}/>
  {s.predecessorOpacity>0&&<AbsoluteFill style={{opacity:s.predecessorOpacity}}><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>}
 </AbsoluteFill>;
}
