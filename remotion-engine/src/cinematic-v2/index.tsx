import React from 'react';
import {Composition,registerRoot} from 'remotion';
import {OutlookBenchmark} from './OutlookBenchmark';
const Root=()=> <>
 <Composition id="AT-Cinematic-V2-Outlook-Benchmark" component={OutlookBenchmark} durationInFrames={360} fps={30} width={1920} height={1080}/>
 <Composition id="AT-Cinematic-V2-Outlook-Preview" component={OutlookBenchmark} durationInFrames={180} fps={15} width={1920} height={1080}/>
</>;
registerRoot(Root);
