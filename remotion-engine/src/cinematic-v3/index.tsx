import React from 'react';
import {Composition,registerRoot} from 'remotion';
import {OutlookV3,Showcase,SHOWCASE_IDS} from './Scenes';
const Root=()=> <>
 <Composition id="AT-Cinematic-V3-Outlook" component={OutlookV3} durationInFrames={360} fps={30} width={1920} height={1080}/>
 <Composition id="AT-Cinematic-V3-Preview" component={OutlookV3} durationInFrames={180} fps={15} width={1920} height={1080}/>
 {SHOWCASE_IDS.map((assetId,i)=><Composition key={assetId} id={'AT-Cinematic-V3-Asset-'+i} component={Showcase} defaultProps={{assetId}} durationInFrames={90} fps={30} width={1920} height={1080}/>)}
</>;
registerRoot(Root);
