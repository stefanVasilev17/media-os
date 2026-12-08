/** Local-only adapter for Integration 02 Plan. No worker admission, media or arbitrary components. */
export const HISTORICAL_BLOB='54203dca0680da3f80ccb10e9cf3868378192778';
export const HISTORICAL_COMMIT='24f537d7eab6f819261edb649c41a93d2ce7c844';
export type NodePlan={id:string;component:'ATPrimaryNode';blob:string;label:string;centerX:number;top:number;width:number;height:number;revealStart:number;revealEnd:number};
export type FlowPlan={id:string;component:'ATFlowArrow';blob:string;startX:number;startY:number;endX:number;endY:number;startFrame:number;endFrame:number};
export type Plan={durationInFrames:number;nodes:readonly NodePlan[];flows:readonly FlowPlan[];fingerprint:string};
export type SyntheticPreview={scope:'SYNTHETIC_LOCAL_ONLY';episodeKey:'EP900';shotKey:'SHOT01';referenceCommit:string;sourceSha256:string;result:{status:'PLAN_PREVIEW_ONLY';canQueueRender:false;canDispatchAi:false;previewSha256:string;blockers:readonly string[];plan:Plan}};
const fail=(reason:string):never=>{throw new Error('SCENE_PLAN_PREVIEW_'+reason);};
function obj(value:unknown,keys:string):Record<string,unknown>{
  if(value===null||typeof value!=='object'||Array.isArray(value))return fail('OBJECT_REQUIRED');
  const fields=keys.split(' '), actual=Object.keys(value);
  if(actual.length!==fields.length||fields.some(k=>!Object.prototype.hasOwnProperty.call(value,k)))return fail('UNEXPECTED_FIELDS');
  return value as Record<string,unknown>;
}
function str(value:unknown,pattern:RegExp):string{if(typeof value!=='string'||!pattern.test(value))return fail('INVALID_TEXT');return value;}
function int(value:unknown,min:number,max:number):number{if(typeof value!=='number'||!Number.isInteger(value)||value<min||value>max)return fail('INVALID_INTEGER');return value;}
function arr(value:unknown,min:number,max:number):unknown[]{if(!Array.isArray(value)||value.length<min||value.length>max)return fail('INVALID_ARRAY');return value;}
const id=/^[A-Za-z][A-Za-z0-9_-]{0,49}$/;
const sha=/^[a-f0-9]{64}$/;
const requiredBlockers=['PROTOTYPE_IMAGES_AND_DIRECTOR_SELECTION_NOT_INDEPENDENTLY_VERIFIED','AUDIO_OBJECT_BYTES_NOT_REVERIFIED_IN_PREVIEW','REFERENCE_SOURCE_IS_NOT_DEPLOYED_WORKER_ATTESTATION','NATIVE_REMOTION_ADAPTER_AND_RENDER_ADMISSION_NOT_IMPLEMENTED'];
function window(start:unknown,end:unknown,duration:number):[number,number]{const s=int(start,0,duration-1),e=int(end,1,duration);if(e<=s)fail('INVALID_CUE_WINDOW');return [s,e];}
/** Defensive wire-shape and geometry checks, not cryptographic or Director authentication. */
export function parseSyntheticPreview(input:unknown):SyntheticPreview{
  const envelope=obj(input,'scope episodeKey shotKey referenceCommit sourceSha256 result');
  if(envelope.scope!=='SYNTHETIC_LOCAL_ONLY'||envelope.episodeKey!=='EP900'||envelope.shotKey!=='SHOT01'||envelope.referenceCommit!==HISTORICAL_COMMIT)fail('SCOPE_OR_REFERENCE');
  const result=obj(envelope.result,'status canQueueRender canDispatchAi previewSha256 blockers plan');
  if(result.status!=='PLAN_PREVIEW_ONLY'||result.canQueueRender!==false||result.canDispatchAi!==false)fail('NOT_READ_ONLY');
  const blockers=arr(result.blockers,4,4).map(b=>str(b,/^[A-Z_]{1,100}$/));
  if(requiredBlockers.some(b=>!blockers.includes(b)))fail('MISSING_AUTHORITY_BLOCKER');
  const p=obj(result.plan,'durationInFrames nodes flows fingerprint');
  const duration=int(p.durationInFrames,1,108000),ids=new Set<string>();
  const unique=(v:unknown)=>{const s=str(v,id);if(ids.has(s))fail('DUPLICATE_ID');ids.add(s);return s;};
  const nodes=arr(p.nodes,1,20).map((value):NodePlan=>{
    const n=obj(value,'id component blob label centerX top width height revealStart revealEnd');
    if(n.component!=='ATPrimaryNode'||n.blob!==HISTORICAL_BLOB)fail('NODE_COMPONENT_OR_BLOB');
    const centerX=int(n.centerX,0,1920),top=int(n.top,0,1080),width=int(n.width,160,900),height=int(n.height,120,800);
    if(centerX-width/2<0||centerX+width/2>1920||top+height>1080)fail('NODE_OUTSIDE_CANVAS');
    const label=str(n.label,/^[^\p{Cc}\p{Cf}]{1,40}$/u);if(!label.trim())fail('EMPTY_LABEL');
    const [revealStart,revealEnd]=window(n.revealStart,n.revealEnd,duration);
    return Object.freeze({id:unique(n.id),component:'ATPrimaryNode',blob:HISTORICAL_BLOB,label,centerX,top,width,height,revealStart,revealEnd});
  });
  for(let i=0;i<nodes.length;i++)for(let j=i+1;j<nodes.length;j++){
    const a=nodes[i],b=nodes[j];if(Math.abs(a.centerX-b.centerX)<(a.width+b.width)/2&&a.top<b.top+b.height&&b.top<a.top+a.height)fail('NODE_OVERLAP');
  }
  const flows=arr(p.flows,0,40).map((value):FlowPlan=>{
    const f=obj(value,'id component blob startX startY endX endY startFrame endFrame');
    if(f.component!=='ATFlowArrow'||f.blob!==HISTORICAL_BLOB)fail('FLOW_COMPONENT_OR_BLOB');
    const startX=int(f.startX,0,1920),endX=int(f.endX,0,1920),startY=int(f.startY,0,1080),endY=int(f.endY,0,1080);
    // First slice uses horizontal left-to-right links only; no inferred port or routing logic.
    if(startX>=endX||startY!==endY)fail('UNSUPPORTED_ROUTE');
    const [startFrame,endFrame]=window(f.startFrame,f.endFrame,duration);
    const from=nodes.filter(n=>n.centerX+Math.ceil(n.width/2)===startX&&n.top+Math.floor(n.height/2)===startY);
    const to=nodes.filter(n=>n.centerX-Math.ceil(n.width/2)===endX&&n.top+Math.floor(n.height/2)===endY);
    if(from.length!==1||to.length!==1||from[0]===to[0])fail('AMBIGUOUS_OR_MISSING_PORT');
    if(startFrame<from[0].revealEnd||startFrame<to[0].revealEnd)fail('FLOW_BEFORE_REVEAL');
    if(nodes.some(n=>n!==from[0]&&n!==to[0]&&startY>=n.top&&startY<=n.top+n.height&&startX<n.centerX+n.width/2&&endX>n.centerX-n.width/2))fail('ROUTE_CROSSES_NODE');
    return Object.freeze({id:unique(f.id),component:'ATFlowArrow',blob:HISTORICAL_BLOB,startX,startY,endX,endY,startFrame,endFrame});
  });
  return Object.freeze({scope:'SYNTHETIC_LOCAL_ONLY',episodeKey:'EP900',shotKey:'SHOT01',referenceCommit:HISTORICAL_COMMIT,sourceSha256:str(envelope.sourceSha256,sha),result:Object.freeze({status:'PLAN_PREVIEW_ONLY',canQueueRender:false,canDispatchAi:false,previewSha256:str(result.previewSha256,sha),blockers:Object.freeze(blockers),plan:Object.freeze({durationInFrames:duration,nodes:Object.freeze(nodes),flows:Object.freeze(flows),fingerprint:str(p.fingerprint,sha)})})});
}
/** Half-open frame window: hidden before start, complete on end-1 (including final frame). */
export function progress(frame:number,start:number,end:number):number{return Math.max(0,Math.min(1,(frame-start+1)/(end-start)));}
export function frameState(preview:SyntheticPreview,frame:number){
  const plan=preview.result.plan;int(frame,0,plan.durationInFrames-1);
  return {nodes:plan.nodes.filter(n=>frame>=n.revealStart).map(n=>{
    const reveal=progress(frame,n.revealStart,n.revealEnd);
    // Compensate reviewed primitive's intrinsic reveal scaling to keep route endpoints stable.
    return {id:n.id,title:n.label,left:n.centerX,top:n.top,width:n.width,height:n.height,reveal,active:0,visualScale:1/(.965+reveal*.035)};
  }),flows:plan.flows.filter(f=>frame>=f.startFrame).map(f=>({id:f.id,frame,reveal:progress(frame,f.startFrame,f.endFrame),activity:frame<f.endFrame?1:0,startX:f.startX,startY:f.startY,endX:f.endX,endY:f.endY}))};
}
