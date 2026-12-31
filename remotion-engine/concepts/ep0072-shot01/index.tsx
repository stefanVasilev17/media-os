import React from 'react';
import {Composition, registerRoot} from 'remotion';
import {CrackA} from './CrackA';
import {DiveB} from './DiveB';
import {SwarmC} from './SwarmC';
// Silent ten-second motion studies for Director selection only. Not registered in the factory.
registerRoot(() => <>{Object.entries({CrackA, DiveB, SwarmC}).map(([id, component]) =>
  <Composition key={id} id={id} component={component} width={1920} height={1080} fps={30} durationInFrames={300}/>)}</>);
