import React from 'react';
import {Composition,getInputProps,registerRoot} from 'remotion';
import {ScenePlanContinuityPreviewScene,AdmittedScenePlan} from './ScenePlanPreviewScene';
import {parseContinuitySequence,parseAdmittedScenePlan} from './scene-plan-adapter';

// Local synthetic only. Deliberately not imported into FactoryRoot or worker registry.
const Root:React.FC=()=>{
  const input=getInputProps() as {sequence?:unknown;scope?:string;episodeKey?:string;shotKey?:string;scenePlanJson?:string};
  // Offline fixture only: exercises the exact component registered by FactoryRoot,
  // without any backend, worker claim, media upload or render admission.
  if(input.scope==='ADMITTED_SCENE_PLAN_V1'||input.scope==='ADMITTED_SCENE_PLAN_CONTINUITY_V2'){
    const props={scope:input.scope,episodeKey:input.episodeKey,shotKey:input.shotKey,scenePlanJson:input.scenePlanJson};
    const checked=parseAdmittedScenePlan(props);
    return <Composition id="AT-LOCAL-ADMITTED-CONTINUITY" component={AdmittedScenePlan}
      width={1920} height={1080} fps={30} durationInFrames={checked.plan.durationInFrames} defaultProps={props}/>;
  }
  const {sequence}=input;
  const checked=parseContinuitySequence(sequence);
  return <Composition id="AT-LOCAL-SCENE-PLAN-CONTINUITY" component={ScenePlanContinuityPreviewScene}
    width={1920} height={1080} fps={30} durationInFrames={checked.plans[checked.shotIndex].durationInFrames}
    defaultProps={{sequence}}/>;
};
registerRoot(Root);
