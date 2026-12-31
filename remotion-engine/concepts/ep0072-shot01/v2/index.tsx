import React from 'react';
import {Composition, registerRoot} from 'remotion';
import {Film} from './Film';
// Silent full-length preview for Director review. Not registered in the factory.
registerRoot(() => <Composition id="Shot01Film" component={Film} width={1920} height={1080} fps={30} durationInFrames={900}/>);
