import React from 'react';
import {AbsoluteFill,Img,Composition,registerRoot,useCurrentFrame,useVideoConfig} from 'remotion';
import {COMPOSITION,HOLD,requireProps,shot04State,type Props} from './src/episodes/ep0072/shot04Timing';
import {Shot04PlanVisual} from './shot04-plan-visual';
import {validatePlan,syntheticPlan} from './scene-plan-schema.mjs';
import {PackageV8Candidate} from './package-v8-candidate';
type Input=Props&{scenePlan:unknown;packageGraph?:unknown};
function Scene(props:Input){
 const frame=useCurrentFrame(),v=useVideoConfig(),t=requireProps(props,v.durationInFrames,v.fps,v.width,v.height),s=shot04State(frame,t);
 if(frame<HOLD)return <AbsoluteFill><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>;
 return <AbsoluteFill>{props.packageGraph!==undefined?<PackageV8Candidate plan={props.scenePlan} graph={props.packageGraph} cueFrames={props.cueFrames} durationInFrames={v.durationInFrames}/>:<Shot04PlanVisual plan={props.scenePlan} frame={frame} s={s}/>}
 {s.predecessorOpacity>0&&<AbsoluteFill style={{opacity:s.predecessorOpacity}}><Img src={props.previousLastFrameDataUri} style={{width:1920,height:1080,objectFit:'fill'}}/></AbsoluteFill>}</AbsoluteFill>;
}
registerRoot(()=> <Composition id={COMPOSITION} component={Scene} fps={30} width={1920} height={1080} durationInFrames={1}
 defaultProps={{scenePlan:syntheticPlan(),durationInFrames:1800} as Input} calculateMetadata={({props})=>{validatePlan(props.scenePlan);if(!Number.isInteger(props.durationInFrames)||props.durationInFrames<55||props.durationInFrames>9054)throw Error('SCENE_PLAN_DURATION');return {durationInFrames:props.durationInFrames};}}/>);
