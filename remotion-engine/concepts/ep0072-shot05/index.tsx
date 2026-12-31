import React from 'react';
import {Composition, registerRoot} from 'remotion';
import {ConceptA} from './ConceptA';
import {ConceptB} from './ConceptB';
import {ConceptC} from './ConceptC';
// Director selection only. Not registered in the factory and never rendered by the production worker.
registerRoot(() => <>{Object.entries({ConceptA, ConceptB, ConceptC}).map(([id, component]) =>
  <Composition key={id} id={id} component={component} width={1920} height={1080} fps={30} durationInFrames={1}/>)}</>);
