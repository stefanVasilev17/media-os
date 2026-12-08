import React from 'react';
import {useCurrentFrame,useVideoConfig} from 'remotion';
import {ATPrimaryNode,ATFlowArrow} from '../../components/architectural-thinking/ATArchitecturePrimitives';
import {ATBackground} from '../../components/architectural-thinking/ATVisualPrimitives';
import {frameState,parseSyntheticPreview} from './scene-plan-adapter';

export type LocalPreviewProps={preview:unknown};
/** Independently animated existing primitives. No production router import or image backdrop. */
export const ScenePlanPreviewScene:React.FC<LocalPreviewProps>=({preview})=>{
  const frame=useCurrentFrame();
  const config=useVideoConfig();
  const validated=parseSyntheticPreview(preview);
  if(config.fps!==30||config.width!==1920||config.height!==1080||config.durationInFrames!==validated.result.plan.durationInFrames)throw Error('SCENE_PLAN_PREVIEW_VIDEO_CONFIG_MISMATCH');
  const state=frameState(validated,frame);
  return <ATBackground>
    <style>{'.scene-plan-preview-world, .scene-plan-preview-world * { box-sizing: border-box; }'}</style>
    <div className="scene-plan-preview-world" style={{position:'absolute',inset:0}}>
      {state.flows.map(({id,...props})=><ATFlowArrow key={id} {...props}/>)}
      {state.nodes.map(({id,...props})=><ATPrimaryNode key={id} compact {...props}/>)}
    </div>
  </ATBackground>;
};
