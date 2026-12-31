import React from 'react';
import {Composition, registerRoot} from 'remotion';
import {OrbitD} from './OrbitD';
import {CurveE} from './CurveE';
import {CardF} from './CardF';
// Silent ten-second motion studies for Director selection only. Not registered in the factory.
registerRoot(() => <>{Object.entries({OrbitD, CurveE, CardF}).map(([id, component]) =>
  <Composition key={id} id={id} component={component} width={1920} height={1080} fps={30} durationInFrames={300}/>)}</>);
