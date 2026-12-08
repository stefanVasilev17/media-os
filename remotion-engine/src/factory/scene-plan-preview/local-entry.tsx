import React from 'react';
import {Composition,getInputProps,registerRoot} from 'remotion';
import {ScenePlanPreviewScene,type LocalPreviewProps} from './ScenePlanPreviewScene';
import {parseSyntheticPreview} from './scene-plan-adapter';

// Deliberately separate from factory/index.ts and generate-factory-registry.mjs.
// This entry is for an explicit local native check only, never registered with the worker.
const Root:React.FC=()=>{
  const props=getInputProps() as Partial<LocalPreviewProps>;
  const preview=parseSyntheticPreview(props.preview);
  return <Composition id="AT-LOCAL-SCENE-PLAN-PREVIEW" component={ScenePlanPreviewScene}
    width={1920} height={1080} fps={30} durationInFrames={preview.result.plan.durationInFrames}
    defaultProps={{preview}}/>;
};
registerRoot(Root);
