import React from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {AssetV4,StudioLighting} from '../../components/architectural-thinking/ATPremiumPaymentAssetsV4';
import {COMPOSITION,HOLD,requireProps,shot04State,type Props} from './shot04Timing';
import {architectureMarkup} from './shot04Architecture';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
export {COMPOSITION as EP0072_SHOT04_COMPOSITION};

// Screen-space anchors use the same fixed teaching lanes, with a front-facing orthographic studio.
const zoom=100;
const position=(x:number,y:number):[number,number,number]=>[(x-960)/zoom,(540-y)/zoom,0];
export function Shot04GeneratedScene(props:Props){
 const frame=useCurrentFrame(),v=useVideoConfig(),t=requireProps(props,v.durationInFrames,v.fps,v.width,v.height),s=shot04State(frame,t);
 if(frame<HOLD)return <AbsoluteFill><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>;
 // The original locked predecessor remains pixel-exact through HOLD; the existing
 // eased dissolve reveals the new library geometry without retiming any narration.
 return <AbsoluteFill style={{background:'#000000',overflow:'hidden'}}>
  <ATPremiumTypographyGate/>
  {/* Only internally generated SVG with fixed text and deterministic numeric geometry. */}
  <div style={{position:'absolute',inset:0,pointerEvents:'none'}} dangerouslySetInnerHTML={{__html:architectureMarkup(frame,t)}}/>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[0,0,20],zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <StudioLighting/>
   <AssetV4 id="payment-card@1" position={position(380,440)} rotation={[.17,-.22,0]} scale={1.82} state="quiet" phase={s.clock}/>
   <AssetV4 id="payment-terminal@1" position={position(1080,490)} rotation={[.12,-.18,0]} scale={1.0} state={s.phase===0||s.phase===1?'quiet':'active'} phase={s.clock}/>
  </ThreeCanvas>
  {s.predecessorOpacity>0&&<AbsoluteFill style={{opacity:s.predecessorOpacity}}><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>}
 </AbsoluteFill>;
}
