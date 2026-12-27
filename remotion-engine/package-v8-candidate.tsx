import React from 'react';
import {AbsoluteFill,useCurrentFrame,useVideoConfig} from 'remotion';
import {SimpleProofSceneV8} from './premium-reference-v8/Shot04SimpleProof';
import {UniversalSceneVisual} from './src/universal/UniversalSceneVisual';
import {projectPackageV8Frame,validatePackageV8Graph,v8BaseNodes,v8Cues} from './package-v8-graph.mjs';
import {validatePlan,syntheticSimpleProofPlan} from './scene-plan-schema.mjs';
import {requireTimeline,shot04State} from './src/episodes/ep0072/shot04Timing';

export type PackageV8CandidateProps={plan:unknown;graph:unknown;cueFrames:Record<string,number>;durationInFrames:number;reference?:boolean};
// Candidate-only composition. Production admission and the immutable render origin
// are deliberately not inferred from these props.
export function PackageV8Candidate(props:PackageV8CandidateProps){
 const frame=useCurrentFrame(),config=useVideoConfig(),p=validatePlan(props.plan);
 if(p.version!==8||config.durationInFrames!==props.durationInFrames||config.fps!==30||config.width!==1920||config.height!==1080)throw Error('PACKAGE_V8_CANDIDATE_INVALID');
 const t=requireTimeline(props.cueFrames,config.durationInFrames),s=shot04State(frame,t);
 const verified=validatePackageV8Graph(props.graph,p,props.cueFrames,t.duration);
 if(props.reference===true)return <SimpleProofSceneV8 p={p} frame={frame} s={s}/>;
 const projection=projectPackageV8Frame(verified.graph,p,props.cueFrames,t.duration,frame);
 return <AbsoluteFill>
  <SimpleProofSceneV8 p={p} frame={frame} s={s} projection={projection}/>
  <UniversalSceneVisual graph={verified.graph} cues={verified.cues} transparent omitIds={projection.legacyIds}/>
 </AbsoluteFill>;
}
const plan={...syntheticSimpleProofPlan(),resultWidth:360};
const cueFrames=Object.fromEntries(Array.from({length:6},(_,i)=>['SHOT04-B0'+(i+1),90+i*30]));
export const packageV8Fixture:PackageV8CandidateProps={plan,cueFrames,durationInFrames:270,graph:{
 version:'11111111-1111-4111-8111-111111111111',shot:'22222222-2222-4222-8222-222222222222',
 voiceSha256:'a'.repeat(64),frames:270,cueIds:v8Cues(cueFrames,270).map(c=>c.id),nodes:v8BaseNodes(plan)
}};
