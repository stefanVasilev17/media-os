import {Euler,Vector3} from 'three';
import {MODEL_IDS,type ModelId,type AssetState,type Vec} from '../cinematic-v4/geometry.ts';
import {localPorts} from '../cinematic-v4/catalog.ts';
import {IDS,type AssetId} from '../cinematic-v3/assetRegistry.ts';
import {PRESETS,PRESET_IDS,TARGET_ASSETS,type PresetId,type Channel} from './presets.ts';

export type CinematicId=ModelId|AssetId;
export type NodeSpec={key:string;assetId:CinematicId;position:Vec;rotation?:Vec;scale?:number;visible?:boolean;state?:AssetState;selectedRoute?:0|1|2;breakerOpen?:boolean};
export type Port={node:string;port:string};
export type LinkSpec={key:string;from:Port;to:Port};
export type Cue={id:string;startFrame:number;endFrame:number};
export type Event={preset:PresetId;cueId:string;target?:string;route?:0|1|2};
export type SceneSpec={durationInFrames:number;fps:30;nodes:NodeSpec[];links:LinkSpec[];cues:Cue[];events:Event[]};
export type Pose={key:string;assetId:CinematicId;position:Vec;rotation:Vec;scale:number;visibility:number;state:AssetState;phase:number;selectedRoute:0|1|2;breakerOpen:boolean};
type Timed=Event&{start:number;end:number};
export type Camera={center:Vec;zoom:number};
export type Flow={linkKey:string;preset:PresetId;progress:number;position:Vec;color:string;blocked:boolean};
export type Connection={key:string;points:Vec[]};
export type FrameState={nodes:Pose[];camera:Camera;flows:Flow[];connections:Connection[]};
const V4=new Set<string>(MODEL_IDS),V3=new Set<string>(IDS),STATE_MODELS=new Set(TARGET_ASSETS.V4_STATE),PRESET_SET=new Set<string>(PRESET_IDS);
const KEY=/^[A-Za-z][A-Za-z0-9_-]{0,59}$/;
const check=(condition:unknown,reason:string):void=>{if(!condition)throw Error(reason)};
const finite=(n:unknown):n is number=>typeof n==='number'&&Number.isFinite(n);
const vec=(v:unknown,limit:number):v is Vec=>Array.isArray(v)&&v.length===3&&v.every(n=>finite(n)&&Math.abs(n)<=limit);
const bounded=(n:unknown,min:number,max:number)=>Number.isInteger(n)&&Number(n)>=min&&Number(n)<=max;
const clamp=(x:number)=>Math.max(0,Math.min(1,x));
const ease=(x:number)=>{const a=clamp(x);return a*a*(3-2*a)};
const progress=(frame:number,e:Timed)=>e.end-e.start===1?1:clamp((frame-e.start)/(e.end-e.start-1));
const states:Partial<Record<PresetId,AssetState>>={'state-activate@1':'active','state-wait@1':'waiting','state-success@1':'success','state-failure@1':'failure','state-restore@1':'active','state-quiet@1':'quiet'};
const only=(value:object,fields:string[])=>value!==null&&typeof value==='object'&&!Array.isArray(value)&&Object.keys(value).every(k=>fields.includes(k));
function keyed<T>(items:T[],key:(item:T)=>string):Map<string,T>{
 const map=new Map<string,T>();for(const i of items){const k=key(i);check(typeof k==='string'&&KEY.test(k)&&!map.has(k),'INVALID_OR_DUPLICATE_KEY');map.set(k,i);}return map;
}
function latest(track:readonly Timed[],frame:number){let lo=0,hi=track.length-1,answer:Timed|undefined;while(lo<=hi){const m=(lo+hi)>>1;if(track[m].start<=frame){answer=track[m];lo=m+1}else hi=m-1;}return answer;}
function pose(node:NodeSpec,tracks:Map<string,Timed[]>,frame:number):Pose{
 const get=(channel:Channel)=>latest(tracks.get(node.key+':'+channel)??[],frame);
 const visibilityEvent=get('visibility'),stateEvent=get('state'),routeEvent=get('route'),breakerEvent=get('breaker');
 const visibility=visibilityEvent?(visibilityEvent.preset==='asset-arrive@1'?ease(progress(frame,visibilityEvent)):1-ease(progress(frame,visibilityEvent))):(node.visible===false?0:1);
 return {key:node.key,assetId:node.assetId,position:[...node.position],rotation:node.rotation?[...node.rotation]:[0,0,0],scale:node.scale??1,visibility,
  state:stateEvent?states[stateEvent.preset]!:node.state??'quiet',phase:stateEvent?.preset==='state-activate@1'||stateEvent?.preset==='state-restore@1'?ease(progress(frame,stateEvent)):0,
  selectedRoute:routeEvent?.route??node.selectedRoute??0,breakerOpen:breakerEvent?breakerEvent.preset==='breaker-open@1':node.breakerOpen??true};
}
export function worldPort(node:Pose,port:string):Vec{
 check(V4.has(node.assetId),'PORT_ANCHORS_REQUIRE_V4');
 const anchor=localPorts(node.assetId as ModelId).find(p=>p.id===port);check(anchor,'UNKNOWN_PORT');
 return new Vector3(...anchor!.position).multiplyScalar(node.scale*node.visibility)
  .applyEuler(new Euler(...node.rotation,'XYZ')).add(new Vector3(...node.position)).toArray() as Vec;
}
function curve(a:Vec,b:Vec,t:number,bend:number):Vec{
 const u=clamp(t),y=4*u*(1-u)*bend;
 return [a[0]+(b[0]-a[0])*u,a[1]+(b[1]-a[1])*u+y,a[2]+(b[2]-a[2])*u];
}
const FLOW_COLORS:Partial<Record<PresetId,string>>={'request-travel@1':'#27dce7','response-return@1':'#a0b7ff','transfer-blocked@1':'#ffb56f','retry-transfer@1':'#e0c18c'};
export function compileMotionScene(input:SceneSpec){
 check(input&&typeof input==='object'&&only(input,['durationInFrames','fps','nodes','links','cues','events']),'INVALID_SCENE');
 check(input.fps===30&&bounded(input.durationInFrames,2,18000),'INVALID_DURATION_OR_FPS');
 check(Array.isArray(input.nodes)&&input.nodes.length>0&&input.nodes.length<=12&&Array.isArray(input.links)&&input.links.length<=24&&Array.isArray(input.cues)&&input.cues.length>0&&input.cues.length<=128&&Array.isArray(input.events)&&input.events.length<=256,'SCENE_LIMIT');
 const s=structuredClone(input);
 const nodes=keyed(s.nodes,n=>n.key),links=keyed(s.links,l=>l.key),cues=keyed(s.cues,c=>c.id),tracks=new Map<string,Timed[]>();
 for(const n of s.nodes){
  check(only(n,['key','assetId','position','rotation','scale','visible','state','selectedRoute','breakerOpen']),'INVALID_NODE_FIELDS');
  check(V4.has(n.assetId)||V3.has(n.assetId),'MISSING_COMPONENT');
  check(vec(n.position,20)&&(!n.rotation||vec(n.rotation,Math.PI*2))&&(n.scale===undefined||finite(n.scale)&&n.scale>=.25&&n.scale<=3),'INVALID_POSE');
  check(n.visible===undefined||typeof n.visible==='boolean','INVALID_VISIBILITY');
  check(n.state===undefined||STATE_MODELS.has(n.assetId)&&['quiet','active','waiting','success','failure'].includes(n.state),'UNSUPPORTED_STATE');
  check(n.selectedRoute===undefined||n.assetId==='traffic-router@4'&&bounded(n.selectedRoute,0,2),'INVALID_ROUTE');
  check(n.breakerOpen===undefined||n.assetId==='circuit-breaker@1'&&typeof n.breakerOpen==='boolean','INVALID_BREAKER');
 }
 for(const l of s.links){
  check(only(l,['key','from','to'])&&l.from&&l.to&&only(l.from,['node','port'])&&only(l.to,['node','port'])&&l.from.node!==l.to.node,'INVALID_LINK');
  for(const endpoint of [l.from,l.to]){const n=nodes.get(endpoint.node);check(n&&V4.has(n.assetId)&&localPorts(n.assetId as ModelId).some(p=>p.id===endpoint.port),'UNKNOWN_OR_UNSUPPORTED_PORT');}
 }
 for(const c of s.cues)check(only(c,['id','startFrame','endFrame'])&&bounded(c.startFrame,0,s.durationInFrames-1)&&bounded(c.endFrame,1,s.durationInFrames)&&c.endFrame>c.startFrame,'INVALID_VERIFIED_CUE');
 for(const e of s.events){
  check(only(e,['preset','cueId','target','route'])&&PRESET_SET.has(e.preset),'MISSING_BEHAVIOR');
  const c=cues.get(e.cueId);check(c,'UNVERIFIED_CUE');
  const preset=PRESETS[e.preset],n=e.target?nodes.get(e.target):undefined,l=e.target?links.get(e.target):undefined;
  const valid=preset.target==='ANY_CINEMATIC'?!!n:preset.target==='V4_STATE'?!!n&&STATE_MODELS.has(n.assetId):preset.target==='ROUTER_V4'?n?.assetId==='traffic-router@4':preset.target==='BREAKER_V1'?n?.assetId==='circuit-breaker@1':preset.target==='V4_PORT_PAIR'?!!l:e.preset==='camera-focus@1'?!!n:e.target===undefined;
  check(valid,'INCOMPATIBLE_PRESET_TARGET');
  check(preset.channel==='route'?bounded(e.route,0,2):e.route===undefined,'INVALID_ROUTE_PARAMETER');
  if(['visibility','flow','camera'].includes(preset.channel))check(c!.endFrame-c!.startFrame>=2,'MOTION_CUE_TOO_SHORT');
  const k=preset.channel==='camera'?'camera':e.target+':'+preset.channel;
  const track=tracks.get(k)??[];track.push({...e,start:c!.startFrame,end:c!.endFrame});tracks.set(k,track);
 }
 for(const track of tracks.values()){track.sort((a,b)=>a.start-b.start);for(let i=1;i<track.length;i++)check(track[i-1].end<=track[i].start,'OVERLAPPING_CHANNEL_CUES');}
 for(const n of s.nodes){
  let visible=n.visible!==false;
  for(const e of tracks.get(n.key+':visibility')??[]){check(e.preset==='asset-arrive@1'?!visible:visible,'INVALID_VISIBILITY_TRANSITION');visible=e.preset==='asset-arrive@1';}
 }
 for(const l of s.links){
  const events=tracks.get(l.key+':flow')??[];
  for(const e of events){
   for(const endpoint of [l.from,l.to]){
    const n=nodes.get(endpoint.node)!;
    for(const visibility of tracks.get(n.key+':visibility')??[])check(visibility.end<=e.start||visibility.start>=e.end,'FLOW_DURING_VISIBILITY_MOTION');
    check(pose(n,tracks,e.start).visibility===1&&pose(n,tracks,e.end-1).visibility===1,'FLOW_TO_HIDDEN_NODE');
    if(n.assetId==='traffic-router@4'&&endpoint.port.startsWith('out-')){
     const route=Number(endpoint.port.slice(4))-1;for(const f of [e.start,e.end-1,...(tracks.get(n.key+':route')??[]).filter(x=>x.start>e.start&&x.start<e.end).map(x=>x.start)])check(pose(n,tracks,f).selectedRoute===route,'FLOW_ON_UNSELECTED_ROUTE');
    }
   }
   const a=pose(nodes.get(l.from.node)!,tracks,e.start),b=pose(nodes.get(l.to.node)!,tracks,e.start);
   check(new Vector3(...worldPort(a,l.from.port)).distanceTo(new Vector3(...worldPort(b,l.to.port)))>.10,'DEGENERATE_CONNECTION');
   const origin=e.preset==='response-return@1'?b:a;
   if(e.preset!=='transfer-blocked@1'&&origin.assetId==='circuit-breaker@1'){
    for(const f of [e.start,e.end-1,...(tracks.get(origin.key+':breaker')??[]).filter(x=>x.start>e.start&&x.start<e.end).map(x=>x.start)])check(!pose(nodes.get(origin.key)!,tracks,f).breakerOpen,'FLOW_FROM_OPEN_BREAKER');
   }
  }
 }
 const cameraTrack=tracks.get('camera')??[];
 const cameras: {event:Timed;from:Camera;to:Camera}[]=[];
 const wide:Camera={center:[0,0,0],zoom:1};
 let previous=wide;
 for(const e of cameraTrack){const target=nodes.get(e.target??'');
  if(target){check(pose(target,tracks,e.start).visibility===1&&pose(target,tracks,e.end-1).visibility===1,'CAMERA_TARGET_HIDDEN');
    for(const visibility of tracks.get(target.key+':visibility')??[])check(visibility.end<=e.start||visibility.start>=e.end,'CAMERA_DURING_VISIBILITY_MOTION');}
  const to:Camera=e.preset==='camera-wide@1'?wide:{center:[...target!.position],zoom:1.55};cameras.push({event:e,from:previous,to});previous=to;}
 function evaluate(frame:number):FrameState{
  check(bounded(frame,0,s.durationInFrames-1),'INVALID_RENDER_FRAME');
  const poses=s.nodes.map(n=>pose(n,tracks,frame)),pmap=new Map(poses.map(n=>[n.key,n]));
  const flows:Flow[]=[],connections:Connection[]=[];
  for(const l of s.links){
   const from=pmap.get(l.from.node)!,to=pmap.get(l.to.node)!;
   if(from.visibility!==1||to.visibility!==1)continue;
   const a=worldPort(from,l.from.port),b=worldPort(to,l.to.port);
   const e=latest(tracks.get(l.key+':flow')??[],frame);
   const inProgress=e!==undefined&&frame<e.end;
   const bend=inProgress&&(e.preset==='transfer-blocked@1'||e.preset==='retry-transfer@1')?-.46:0;
   connections.push({key:l.key,points:Array.from({length:13},(_,i)=>curve(a,b,i/12,bend))});
   if(inProgress){const t=e.preset==='transfer-blocked@1'?Math.min(.62,progress(frame,e)) : progress(frame,e);flows.push({linkKey:l.key,preset:e.preset,progress:t,position:curve(a,b,e.preset==='response-return@1'?1-t:t,bend),color:FLOW_COLORS[e.preset]!,blocked:e.preset==='transfer-blocked@1'&&t>=.62});}
  }
  const last=latest(cameraTrack,frame);let camera=wide;
  if(last){const c=cameras[cameraTrack.indexOf(last)],p=ease(progress(frame,last));camera={center:c.from.center.map((v,i)=>v+(c.to.center[i]-v)*p) as Vec,zoom:c.from.zoom+(c.to.zoom-c.from.zoom)*p};}
  return {nodes:poses,connections,flows,camera:{center:[...camera.center],zoom:camera.zoom}};
 }
 return Object.freeze({durationInFrames:s.durationInFrames,fps:s.fps,evaluate});
}
