import type {Cue,Event,SceneSpec} from './timeline';
const cue=(id:string,startFrame:number,endFrame:number):Cue=>({id,startFrame,endFrame});
export const requestDemo:SceneSpec={
 fps:30,durationInFrames:180,
 nodes:[
  {key:'server',assetId:'enterprise-server@4',position:[-4.1,.35,0],rotation:[.20,-.26,0],scale:1.04},
  {key:'router',assetId:'traffic-router@4',position:[0,.35,0],rotation:[.32,-.12,0],scale:1.04,selectedRoute:0},
  {key:'data',assetId:'database@1',position:[4.1,.35,0],rotation:[.14,-.2,0],scale:1.06,visible:false}
 ],
 links:[
  {key:'incoming',from:{node:'server',port:'out-1'},to:{node:'router',port:'in'}},
  {key:'selected',from:{node:'router',port:'out-2'},to:{node:'data',port:'in'}}
 ],
 cues:[cue('request',0,30),cue('wait',30,54),cue('reveal',30,54),cue('decide',54,78),cue('lookup',78,114),cue('return',114,150),cue('confirm',150,165),cue('quiet',165,180)],
 events:[
  {preset:'state-activate@1',cueId:'request',target:'server'},{preset:'request-travel@1',cueId:'request',target:'incoming'},
  {preset:'state-wait@1',cueId:'wait',target:'server'},{preset:'asset-arrive@1',cueId:'reveal',target:'data'},
  {preset:'route-select@1',cueId:'decide',target:'router',route:1},{preset:'state-activate@1',cueId:'decide',target:'router'},
  {preset:'request-travel@1',cueId:'lookup',target:'selected'},{preset:'state-wait@1',cueId:'lookup',target:'router'},
  {preset:'response-return@1',cueId:'return',target:'selected'},{preset:'state-success@1',cueId:'return',target:'data'},
  {preset:'state-success@1',cueId:'confirm',target:'router'},{preset:'state-success@1',cueId:'confirm',target:'server'},
  {preset:'state-quiet@1',cueId:'quiet',target:'data'}
 ]
};
export const recoveryDemo:SceneSpec={
 fps:30,durationInFrames:150,
 nodes:[
  {key:'switch',assetId:'circuit-breaker@1',position:[-3.1,.4,0],rotation:[.22,-.23,0],scale:1.12,breakerOpen:false},
  {key:'service',assetId:'enterprise-server@4',position:[3.1,.4,0],rotation:[.18,-.21,0],scale:1.04}
 ],
 links:[{key:'edge',from:{node:'switch',port:'out-1'},to:{node:'service',port:'in'}}],
 cues:[cue('focus',0,24),cue('open',24,42),cue('blocked',42,72),cue('restore',72,96),cue('retry',96,126),cue('done',126,150)],
 events:[
  {preset:'camera-focus@1',cueId:'focus',target:'switch'},{preset:'state-activate@1',cueId:'focus',target:'switch'},
  {preset:'breaker-open@1',cueId:'open',target:'switch'},{preset:'state-failure@1',cueId:'open',target:'switch'},
  {preset:'camera-wide@1',cueId:'blocked'},{preset:'transfer-blocked@1',cueId:'blocked',target:'edge'},
  {preset:'breaker-close@1',cueId:'restore',target:'switch'},{preset:'state-restore@1',cueId:'restore',target:'switch'},
  {preset:'retry-transfer@1',cueId:'retry',target:'edge'},{preset:'state-activate@1',cueId:'retry',target:'service'},
  {preset:'state-success@1',cueId:'done',target:'service'},{preset:'state-quiet@1',cueId:'done',target:'switch'}
 ]
};
export const legacyDemo:SceneSpec={
 fps:30,durationInFrames:72,
 nodes:[
  {key:'laptop',assetId:'client-laptop@3',position:[-2.6,.6,0],rotation:[.15,-.24,0],visible:false,scale:1.1},
  {key:'mail',assetId:'mail-service@3',position:[2.6,.6,0],rotation:[.15,-.24,0],scale:1.1}
 ],
 links:[],
 cues:[cue('arrive',0,24),cue('focus',24,48),cue('collapse',48,72)],
 events:[{preset:'asset-arrive@1',cueId:'arrive',target:'laptop'},{preset:'camera-focus@1',cueId:'focus',target:'laptop'},
  {preset:'camera-wide@1',cueId:'collapse'},{preset:'asset-collapse@1',cueId:'collapse',target:'mail'}]
};
export const DEMOS=[{id:'AT-Motion-Request',spec:requestDemo},{id:'AT-Motion-Recovery',spec:recoveryDemo},{id:'AT-Motion-Legacy',spec:legacyDemo}];
