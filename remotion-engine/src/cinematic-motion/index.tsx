import React from 'react';
import {Composition,registerRoot} from 'remotion';
import {AnimatedArchitecture} from './Scene';
import {DEMOS} from './demos';
const Root=()=> <>{DEMOS.map(({id,spec})=><Composition key={id} id={id} component={AnimatedArchitecture}
 defaultProps={{spec}} durationInFrames={spec.durationInFrames} fps={spec.fps} width={960} height={540}/>)}</>;
registerRoot(Root);
