import React from 'react';
import {useCurrentFrame,useVideoConfig} from 'remotion';
import {PremiumPaymentWorld} from './PremiumPaymentWorld';
import {requireP2RenderProps,type P2RenderProps} from './p2Timing';
export {EP0072_SHOT01_COMPOSITION} from './p2Timing';
/** The original private approved audio, cue identity and duration contract are unchanged. */
export function Shot01GeneratedScene(props:P2RenderProps){
 const frame=useCurrentFrame(),config=useVideoConfig();
 if(config.width!==1920||config.height!==1080)throw Error('EP0072_P2_RENDER_DIMENSION_INVALID');
 const cues=requireP2RenderProps(props,config.durationInFrames,config.fps);
 return <PremiumPaymentWorld frame={frame} cues={cues} duration={config.durationInFrames}/>;
}
