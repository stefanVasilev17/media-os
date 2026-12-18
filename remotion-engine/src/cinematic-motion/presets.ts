import {MODEL_IDS,MODELS} from '../cinematic-v4/geometry.ts';
import {localPorts} from '../cinematic-v4/catalog.ts';
import {IDS} from '../cinematic-v3/assetRegistry.ts';
export const STATUS='REVIEW_ONLY_NEVER_AUTO_PROMOTE' as const;
export type Channel='visibility'|'state'|'route'|'breaker'|'flow'|'camera';
export type Target='ANY_CINEMATIC'|'V4_STATE'|'ROUTER_V4'|'BREAKER_V1'|'V4_PORT_PAIR'|'CAMERA';
type Definition={title:string;channel:Channel;target:Target;aliases:readonly string[]};
export const PRESETS={
 'asset-arrive@1':{title:'Reveal component',channel:'visibility',target:'ANY_CINEMATIC',aliases:['ARRIVE','REVEAL']},
 'asset-collapse@1':{title:'Collapse component',channel:'visibility',target:'ANY_CINEMATIC',aliases:['COLLAPSE','EXIT']},
 'state-activate@1':{title:'Activate',channel:'state',target:'V4_STATE',aliases:['ACTIVATE','ACTIVE']},
 'state-wait@1':{title:'Wait for dependency',channel:'state',target:'V4_STATE',aliases:['WAIT','WAITING']},
 'state-success@1':{title:'Confirmed success',channel:'state',target:'V4_STATE',aliases:['SUCCESS','CONFIRMED']},
 'state-failure@1':{title:'Explicit failure',channel:'state',target:'V4_STATE',aliases:['FAILURE','FAIL']},
 'state-restore@1':{title:'Resume processing',channel:'state',target:'V4_STATE',aliases:['RESTORE','RECOVER']},
 'state-quiet@1':{title:'Return to quiet',channel:'state',target:'V4_STATE',aliases:['QUIET','IDLE']},
 'route-select@1':{title:'Select route',channel:'route',target:'ROUTER_V4',aliases:['ROUTE_SELECT','ROUTING_DECISION']},
 'breaker-open@1':{title:'Open circuit',channel:'breaker',target:'BREAKER_V1',aliases:['BREAKER_OPEN','OPEN_CIRCUIT']},
 'breaker-close@1':{title:'Close circuit',channel:'breaker',target:'BREAKER_V1',aliases:['BREAKER_CLOSE','CLOSE_CIRCUIT']},
 'request-travel@1':{title:'Request transfer',channel:'flow',target:'V4_PORT_PAIR',aliases:['REQUEST','REQUEST_TRAVEL']},
 'response-return@1':{title:'Response transfer',channel:'flow',target:'V4_PORT_PAIR',aliases:['RESPONSE','RETURN']},
 'transfer-blocked@1':{title:'Blocked transfer',channel:'flow',target:'V4_PORT_PAIR',aliases:['BLOCKED_TRANSFER','BLOCKED']},
 'retry-transfer@1':{title:'Explicit retry',channel:'flow',target:'V4_PORT_PAIR',aliases:['RETRY','RETRY_TRANSFER']},
 'camera-focus@1':{title:'Focus on decision',channel:'camera',target:'CAMERA',aliases:['FOCUS','PUSH_IN']},
 'camera-wide@1':{title:'Reveal architecture context',channel:'camera',target:'CAMERA',aliases:['WIDE','PULL_BACK']}
} as const satisfies Record<string,Definition>;
for(const preset of Object.values(PRESETS)){Object.freeze(preset.aliases);Object.freeze(preset);}
Object.freeze(PRESETS);
export type PresetId=keyof typeof PRESETS;
export const TARGET_ASSETS:Readonly<Record<Target,readonly string[]>>=Object.freeze({
 ANY_CINEMATIC:Object.freeze([...IDS,...MODEL_IDS]),V4_STATE:Object.freeze(MODEL_IDS.filter(id=>MODELS[id]().some(p=>p.role==='state'))),
 ROUTER_V4:Object.freeze(['traffic-router@4']),BREAKER_V1:Object.freeze(['circuit-breaker@1']),
 V4_PORT_PAIR:Object.freeze(MODEL_IDS.filter(id=>localPorts(id).length>0)),CAMERA:Object.freeze([...IDS,...MODEL_IDS])
});
export const PRESET_IDS=Object.freeze(Object.keys(PRESETS) as PresetId[]);
const normalize=(q:string)=>q.trim().toUpperCase().replace(/[\s.-]+/g,'_');
const index=new Map<string,PresetId>();
for(const id of PRESET_IDS)for(const key of [id,id.split('@')[0],...PRESETS[id].aliases]){
 const normalized=normalize(key),previous=index.get(normalized);
 if(previous&&previous!==id)throw Error('Motion alias collision: '+normalized);
 index.set(normalized,id);
}
export function lookupMotion(query:string){
 const key=normalize(query);
 if(!/^[A-Z][A-Z0-9_]{0,79}(@[0-9]{1,6})?$/.test(key))throw Error('INVALID_MOTION_QUERY');
 const found=index.get(key);
 if(found)return {decision:'REVIEW_EXISTING' as const,id:found};
 const base=index.get(key.split('@')[0]);
 return base?{decision:key.split('@')[1]===base.split('@')[1]?'REVIEW_EXISTING' as const:'REVIEW_VERSION_MISMATCH' as const,id:base}:{decision:'MISSING_BEHAVIOR' as const};
}
export function motionCatalog(){
 return {schemaVersion:'mediaos.remotion-motion-candidates.v1',minimumEpisode:6,assetSourceCommit:'f83cbbc4e49481c74ca126f81dfe8df8b19ac515',status:STATUS, fps:30,targetAssets:TARGET_ASSETS,
  presets:PRESET_IDS.map(id=>({id,...PRESETS[id],status:STATUS}))};
}
