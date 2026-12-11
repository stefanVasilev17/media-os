import React from 'react';
import {useCurrentFrame,useVideoConfig} from 'remotion';
import {ATPrimaryNode,ATFlowArrow} from '../../components/architectural-thinking/ATArchitecturePrimitives';
import {ATBackground} from '../../components/architectural-thinking/ATVisualPrimitives';
import {planFrameState,parseAdmittedScenePlan,admittedFrameState,parseSyntheticPreview,parseContinuitySequence,continuityFrameState,type AdmittedPlan,type ContinuitySequence,type Plan} from './scene-plan-adapter';

export type LocalPreviewProps={preview:unknown};
/** Independently animated existing primitives. No production router import or image backdrop. */
export const ScenePlanPreviewScene:React.FC<LocalPreviewProps>=({preview})=>{
  return <ScenePlanWorld plan={parseSyntheticPreview(preview).result.plan}/>;
};

export const AdmittedScenePlan:React.FC<{scope?:string;scenePlanJson?:string;episodeKey?:string;shotKey?:string}>=props=>{
  const admitted=parseAdmittedScenePlan(props);
  return <ScenePlanWorld plan={admitted.plan} admitted={admitted}/>;
};

/** Separate local native composition; never registered by FactoryRoot. */
export const ScenePlanContinuityPreviewScene:React.FC<{sequence:unknown}>=({sequence})=>{
  const checked=parseContinuitySequence(sequence);
  return <ScenePlanWorld plan={checked.plans[checked.shotIndex]} continuity={checked}/>;
};

const ScenePlanWorld:React.FC<{plan:Plan;continuity?:ContinuitySequence;admitted?:AdmittedPlan}>=({plan,continuity,admitted})=>{
  const frame=useCurrentFrame();
  const config=useVideoConfig();
  if(config.fps!==30||config.width!==1920||config.height!==1080||config.durationInFrames!==plan.durationInFrames)throw Error('SCENE_PLAN_PREVIEW_VIDEO_CONFIG_MISMATCH');
  const state=admitted?admittedFrameState(admitted,frame):continuity?continuityFrameState(continuity,frame):planFrameState(plan,frame);
  return <ATBackground>
    <style>{'.scene-plan-preview-world, .scene-plan-preview-world * { box-sizing: border-box; }'}</style>
    <div className="scene-plan-preview-world" style={{position:'absolute',inset:0}}>
      {state.flows.map(({id,...props})=><ATFlowArrow key={id} {...props}/>)}
      {state.nodes.map(({id,...props})=><ATPrimaryNode key={id} compact {...props}/>)}
    </div>
  </ATBackground>;
};
