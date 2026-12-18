import React from 'react';
import {Composition,registerRoot} from 'remotion';
import {AssetGallery,AssetCloseup,OriginalAssets,pageCount} from './Preview';
import {MODEL_IDS} from './geometry';
const Root=()=> <>
 {Array.from({length:pageCount},(_,page)=><Composition key={page} id={'AT-V4-Gallery-'+page} component={AssetGallery} defaultProps={{page}} durationInFrames={90} fps={30} width={1920} height={1080}/>)}
 {MODEL_IDS.map((id,i)=><Composition key={id} id={'AT-V4-Closeup-'+i} component={AssetCloseup} defaultProps={{id}} durationInFrames={90} fps={30} width={960} height={540}/>)}
 <Composition id="AT-V4-Originals" component={OriginalAssets} durationInFrames={90} fps={30} width={1920} height={1080}/>
</>;
registerRoot(Root);
