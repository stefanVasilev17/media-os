import React from 'react';
import {useCurrentFrame,useVideoConfig} from 'remotion';
import {P2World} from './P2World';
import {p2PresentationAt,p2StateAt,requireP2RenderProps,type P2RenderProps} from './p2Timing';
export {EP0072_SHOT01_COMPOSITION} from './p2Timing';
/** No fallback times, no embedded audio, no synthetic production take. Worker muxes the private selected Take. */
export function Shot01GeneratedScene(props:P2RenderProps){
 const frame=useCurrentFrame(),config=useVideoConfig();
 const cues=requireP2RenderProps(props,config.durationInFrames,config.fps);
 return <P2World state={p2StateAt(frame,cues)} presentation={p2PresentationAt(frame,cues,config.durationInFrames)}/>;
}
