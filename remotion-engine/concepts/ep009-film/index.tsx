import React from 'react';
import {Composition, getInputProps, registerRoot, Sequence, useCurrentFrame} from 'remotion';
import {previewCues} from '../../src/episodes/ep009/timeline';
import {factoryScenes} from '../../src/factory/generated-scene-registry';

/** Local check only: any list of [shot, frame] of the real EP009 scenes with synthetic cue times. */
type Props = {items?: [number, number][]; rate?: number};
const p = getInputProps() as Props, items = p.items ?? [[1, 0]];
const Sheet: React.FC = () => {
  const i = useCurrentFrame(), [n, f] = items[i], shot = 'SHOT' + String(n).padStart(2, '0'), {cues, total} = previewCues(shot, p.rate), S = factoryScenes['EP009-' + shot];
  return <Sequence from={i - (f < 0 ? total + f : f)} key={i}><S verifiedCues={cues} durationInFrames={total}/></Sequence>;
};
registerRoot(() => <Composition id="Sheet" component={Sheet} width={1920} height={1080} fps={30} durationInFrames={items.length}/>);
