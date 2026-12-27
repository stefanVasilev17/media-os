import React from 'react';
import {Composition,registerRoot} from 'remotion';
import {UniversalSceneVisual,validateUniversalVisual} from './src/universal/UniversalSceneVisual';
import {Ep003DatabaseParity} from './src/universal/Ep003DatabaseParity';
import {PackageV8Candidate,packageV8Fixture} from './package-v8-candidate';
// Isolated candidate only: candidate asset pins do not confer production approval.
const assetId='ep003-user-database@source-v1',assetSha='a599dccc2a46a155db2bd839d86b1dac9444fdb4';
const nativeSha='9ecc88a98954d9442e7cba3fcac25bb71624ec92';
const fixture={version:'11111111-1111-4111-8111-111111111111',shot:'22222222-2222-4222-8222-222222222222',voiceSha256:'a'.repeat(64),frames:120,cueIds:[],nodes:[
 {id:'card',kind:'container',properties:{x:470,y:540,width:350,height:180,text:'Request',color:'#123456',secondaryColor:'#443377'}},
 {id:'db',kind:'asset',asset:{id:assetId,blobSha:assetSha},properties:{x:1450,y:540}},
 {id:'request',kind:'connector',properties:{from:'card',to:'db',packet:'request',speed:1}},
 {id:'server',kind:'asset',asset:{id:'enterprise-server@4',blobSha:nativeSha},properties:{x:960,y:320,scale:.9,rotationX:.15,rotationY:-.3}}
]};
registerRoot(()=> <><Composition id="Universal-Scene-Candidate-V1" component={UniversalSceneVisual} fps={30} width={1920} height={1080} durationInFrames={120} defaultProps={{graph:fixture,cues:[],candidateAssets:true}}
 calculateMetadata={({props})=>({durationInFrames:validateUniversalVisual(props).frames})}/>
 <Composition id="Universal-EP003-Database-Parity-V1" component={Ep003DatabaseParity} fps={30} width={1920} height={1080} durationInFrames={120} defaultProps={{reference:false}}/>
 <Composition id="Universal-Package-V8-Candidate-V1" component={PackageV8Candidate} fps={30} width={1920} height={1080} durationInFrames={270} defaultProps={packageV8Fixture}/></>);
