import React from 'react';
import {AbsoluteFill,Img,useCurrentFrame,useVideoConfig} from 'remotion';
import {ThreeCanvas} from '@remotion/three';
import {AssetV4,StudioLighting} from '../../components/architectural-thinking/ATPremiumPaymentAssetsV4';
import {COMPOSITION,HOLD,requireProps,shot04State,type Props} from './shot04Timing';
import {lesson,routes} from './shot04Architecture';
import {PackageV8Candidate} from '../../../package-v8-candidate';
import {hasPackageGraph,decodePackageV8Render} from '../../../package-v8-render-contract.mjs';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
export {COMPOSITION as EP0072_SHOT04_COMPOSITION};

const zoom=100;
import {shot04VisualLayout as layout} from './shot04VisualLayout.ts';

const position=(x:number,y:number,z=0):[number,number,number]=>[(x-960)/zoom,(540-y)/zoom,z];
const ice='#86EAF2',warm='#E4BB79';
function Caption({x,y,width,children,size=30,color='#F2F6FA'}:{x:number;y:number;width:number;children:React.ReactNode;size?:number;color?:string}){
 return <div style={{position:'absolute',left:x,top:y,width,textAlign:'center',fontSize:size,lineHeight:1.22,fontWeight:720,color,textShadow:'0 3px 10px #060C13'}}>{children}</div>;
}
export function Shot04GeneratedScene(props:Props){
 const frame=useCurrentFrame(),v=useVideoConfig(),t=requireProps(props,v.durationInFrames,v.fps,v.width,v.height),s=shot04State(frame,t);
 const packageGraph=hasPackageGraph(props)?decodePackageV8Render(props):null;
 if(frame<HOLD)return <AbsoluteFill><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>;
 if(packageGraph)return <AbsoluteFill>
  <PackageV8Candidate plan={packageGraph.plan} graph={packageGraph.graph} cueFrames={props.cueFrames} durationInFrames={t.duration}/>
  {s.predecessorOpacity>0&&<AbsoluteFill style={{opacity:s.predecessorOpacity}}><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>}
 </AbsoluteFill>;
 const detail=lesson(s.phase),paths=routes(s.phase,s.clock);
 const opacity=s.phase===0?1:Math.min(1,s.blend*2);
 return <AbsoluteFill style={{background:'radial-gradient(ellipse at 50% 44%,#183243 0%,#0A1722 56%,#04090F 100%)',overflow:'hidden',fontFamily:'Manrope Variable, sans-serif'}}>
  <ATPremiumTypographyGate/>
  <ThreeCanvas width={1920} height={1080} orthographic camera={{position:[0,0,20],zoom,near:.1,far:100}} style={{backgroundColor:'transparent'}} gl={{alpha:true,antialias:true}}>
   <StudioLighting/>
   <AssetV4 id="payment-card@1" position={position(layout.cardX,layout.cardY)} rotation={[.25,-.34,.06]} scale={layout.cardScale} state="quiet" phase={s.clock}/>
   <AssetV4 id="payment-terminal@1" position={position(layout.terminalX,layout.terminalY)} rotation={[.28,-.29,-.04]} scale={layout.terminalScale} state={s.phase<2?'quiet':'active'} phase={s.clock}/>
   {s.key>0&&<AssetV4 id="credential-vault@1" position={position(layout.cardX,684,.6)} rotation={[.18,-.25,0]} scale={layout.vaultScale} state="quiet" phase={0}/>}
   {paths.map(({direction,y,progress})=>{
    const sign=direction==='right'?1:-1;
    return <group key={direction} position={position(960,y,.7)}>
     <mesh rotation={[0,0,Math.PI/2]}><cylinderGeometry args={[.026,.026,6.0,12]}/><meshStandardMaterial color="#668D9D" metalness={.55} roughness={.35}/></mesh>
     <mesh position={[sign*3.02,0,0]} rotation={[0,0,-sign*Math.PI/2]}><coneGeometry args={[.115,.30,20]}/><meshStandardMaterial color={ice} emissive={ice} emissiveIntensity={.18}/></mesh>
     {progress>0&&progress<1&&<mesh position={[sign*(-2.95+5.9*progress),0,.05]} scale={[1.8,1,1]}><sphereGeometry args={[.085,18,12]}/><meshStandardMaterial color={ice} emissive={ice} emissiveIntensity={.65}/></mesh>}
    </group>;
   })}
  </ThreeCanvas>
  <Caption x={160} y={90} width={1600} size={61}>Signing without sharing the secret</Caption>
  <Caption x={170} y={575} width={440} size={37}>EMV card</Caption>
  <Caption x={1290} y={575} width={460} size={37}>Payment terminal</Caption>
  {s.key>0&&<div data-boundary="secure-chip" style={{opacity:s.key}}><Caption x={110} y={779} width={560} color={warm}>Private key · stays in the chip</Caption></div>}
  <div style={{opacity}}>
   {paths.map(route=><Caption key={route.direction} x={640} y={route.y-59} width={640} color={ice}>{route.label}</Caption>)}
   <Caption x={1170} y={632} width={700} size={28} color={ice}>{detail.verifier}</Caption>
   <Caption x={665} y={797} width={1170} size={46} color={detail.warm?warm:ice}>{detail.title}</Caption>
   <Caption x={665} y={873} width={1170} size={31}>{detail.description}</Caption>
  </div>
  {s.predecessorOpacity>0&&<AbsoluteFill style={{opacity:s.predecessorOpacity}}><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>}
 </AbsoluteFill>;
}
