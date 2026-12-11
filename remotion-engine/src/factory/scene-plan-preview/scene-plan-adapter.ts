/** Shared deterministic wire-plan validation. Synthetic and admitted render scopes remain separate. */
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
  const plan=parsePlan(result.plan);
  return Object.freeze({scope:'SYNTHETIC_LOCAL_ONLY',episodeKey:'EP900',shotKey:'SHOT01',referenceCommit:HISTORICAL_COMMIT,sourceSha256:str(envelope.sourceSha256,sha),result:Object.freeze({status:'PLAN_PREVIEW_ONLY',canQueueRender:false,canDispatchAi:false,previewSha256:str(result.previewSha256,sha),blockers:Object.freeze(blockers),plan})});
}
/** Only pure geometry and cue validation; no authority is conferred by parsing. */
export function parsePlan(value:unknown):Plan{
  const p=obj(value,'durationInFrames nodes flows fingerprint');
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
  return Object.freeze({durationInFrames:duration,nodes:Object.freeze(nodes),flows:Object.freeze(flows),fingerprint:str(p.fingerprint,sha)});
}
/** Half-open frame window: hidden before start, complete on end-1 (including final frame). */
export function progress(frame:number,start:number,end:number):number{return Math.max(0,Math.min(1,(frame-start+1)/(end-start)));}
export function frameState(preview:SyntheticPreview,frame:number){
  return planFrameState(preview.result.plan,frame);
}
export function planFrameState(plan:Plan,frame:number){
  int(frame,0,plan.durationInFrames-1);
  return {nodes:plan.nodes.filter(n=>frame>=n.revealStart).map(n=>{
    const reveal=progress(frame,n.revealStart,n.revealEnd);
    // Compensate reviewed primitive's intrinsic reveal scaling to keep route endpoints stable.
    return {id:n.id,title:n.label,left:n.centerX,top:n.top,width:n.width,height:n.height,reveal,active:0,visualScale:1/(.965+reveal*.035)};
  }),flows:plan.flows.filter(f=>frame>=f.startFrame).map(f=>({id:f.id,frame,reveal:progress(frame,f.startFrame,f.endFrame),activity:frame<f.endFrame?1:0,startX:f.startX,startY:f.startY,endX:f.endX,endY:f.endY}))};
}

/** Synthetic-only continuity sequence. Existing V1 production plan/admission unchanged.
 * Every SHOT contains the complete world at its end. Previous elements form an exact
 * ordered prefix of the next plan. Reserved carry windows are placeholders, not new
 * narration cues. Carry is derived from the validated chain, never from supplied IDs,
 * arbitrary phase offsets, a caller hash, or an approval flag. */
export type ContinuitySequence = Readonly<{
  scope:'SYNTHETIC_CONTINUITY_LOCAL_ONLY';
  episodeKey:'EP900';
  plans:readonly Plan[];
  shotIndex:number;
}>;
const sameNode=(a:NodePlan,b:NodePlan)=>a.id===b.id&&a.component===b.component&&a.blob===b.blob&&a.label===b.label&&a.centerX===b.centerX&&a.top===b.top&&a.width===b.width&&a.height===b.height;
const sameFlow=(a:FlowPlan,b:FlowPlan)=>a.id===b.id&&a.component===b.component&&a.blob===b.blob&&a.startX===b.startX&&a.startY===b.startY&&a.endX===b.endX&&a.endY===b.endY;
export function parseContinuitySequence(input:unknown):ContinuitySequence {
  const envelope=obj(input,'scope episodeKey plans shotIndex');
  if(envelope.scope!=='SYNTHETIC_CONTINUITY_LOCAL_ONLY'||envelope.episodeKey!=='EP900')fail('CONTINUITY_SCOPE');
  const plans=arr(envelope.plans,2,40).map(parsePlan);
  const shotIndex=int(envelope.shotIndex,0,plans.length-1);
  if(plans.some(p=>p.durationInFrames<3||p.durationInFrames>9000)||plans.reduce((n,p)=>n+p.durationInFrames,0)>180000)fail('CONTINUITY_FRAME_BUDGET');
  for(let i=1;i<plans.length;i++)validateCarryPair(plans[i-1],plans[i]);
  return Object.freeze({scope:'SYNTHETIC_CONTINUITY_LOCAL_ONLY',episodeKey:'EP900',plans:Object.freeze(plans),shotIndex});
}

function validateCarryPair(prior:Plan,next:Plan){
    if(next.nodes.length<prior.nodes.length||next.flows.length<prior.flows.length)fail('CONTINUITY_REMOVED_ELEMENT');
    for(let n=0;n<prior.nodes.length;n++){
      const a=prior.nodes[n],b=next.nodes[n];
      if(!sameNode(a,b)||b.revealStart!==0||b.revealEnd!==1)fail('CONTINUITY_NODE_CARRY');
    }
    for(let f=0;f<prior.flows.length;f++){
      const a=prior.flows[f],b=next.flows[f];
      // [1,2) is a canonical placeholder satisfying the original port validator.
      // The continuity renderer, not the original V1 renderer, shows it from frame 0.
      if(!sameFlow(a,b)||b.startFrame!==1||b.endFrame!==2)fail('CONTINUITY_FLOW_CARRY');
    }
    if(next.nodes.slice(prior.nodes.length).some(n=>n.revealStart===0)||next.flows.slice(prior.flows.length).some(f=>f.startFrame===0))fail('CONTINUITY_NEW_ELEMENT_AT_SEAM');
}

export const CONTINUITY_SCOPE='ADMITTED_SCENE_PLAN_CONTINUITY_V2';
const eligibleEpisode=/^EP(?:00[89]|0[1-9][0-9]|[1-9][0-9]{2,7})$/;
export type AdmittedPlan=Readonly<{plan:Plan;previous:Plan|null;phaseOffset:number}>;
/** Compact predecessor envelope, with no arbitrary phase or visual override.
 * This validates geometry and wire identity, NOT server ownership or CPU consent.
 * The entire JSON must be hashed and receipt-verified before worker admission. */
export function parseAdmittedScenePlan(props:{scope?:string;scenePlanJson?:string;episodeKey?:string;shotKey?:string}):AdmittedPlan {
  const episode=str(props.episodeKey,eligibleEpisode);
  if(episode==='EP900'||typeof props.scenePlanJson!=='string'||new TextEncoder().encode(props.scenePlanJson).length>64000)fail('EXECUTION_SCOPE');
  const json=JSON.parse(props.scenePlanJson as string);
  if(props.scope==='ADMITTED_SCENE_PLAN_V1'){
    if(props.shotKey!=='SHOT01')fail('EXECUTION_SCOPE');
    const plan=parsePlan(json);if(plan.durationInFrames>9000)fail('FRAME_BUDGET');
    return Object.freeze({plan,previous:null,phaseOffset:0});
  }
  if(props.scope!==CONTINUITY_SCOPE)fail('EXECUTION_SCOPE');
  const shot=str(props.shotKey,/^SHOT(?:0[2-9]|[1-3][0-9]|40)$/);
  const ordinal=Number(shot.slice(4));
  const wire=obj(json,'scope episodeKey shotKey plan predecessor predecessorStateSha256');
  if(wire.scope!==CONTINUITY_SCOPE||wire.episodeKey!==episode||wire.shotKey!==shot)fail('CONTINUITY_SCOPE');
  str(wire.predecessorStateSha256,sha);
  const p=obj(wire.predecessor,'shotKey renderId videoSha256 reviewSha256 planWireSha256 phaseOffset plan');
  if(p.shotKey!==`SHOT${String(ordinal-1).padStart(2,'0')}`)fail('CONTINUITY_PREDECESSOR_SHOT');
  str(p.renderId,/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/);
  for(const field of ['videoSha256','reviewSha256','planWireSha256'])str(p[field],sha);
  const previous=parsePlan(p.plan),plan=parsePlan(wire.plan);
  const before=ordinal-2,priorPhase=int(p.phaseOffset,2*before,8999*before);
  const phaseOffset=priorPhase+previous.durationInFrames-1;
  if(previous.durationInFrames<3||previous.durationInFrames>9000||plan.durationInFrames<3||plan.durationInFrames>9000||phaseOffset+plan.durationInFrames+ordinal-1>180000)fail('CONTINUITY_FRAME_BUDGET');
  validateCarryPair(previous,plan);
  return Object.freeze({plan,previous,phaseOffset});
}
export function admittedFrameState(admitted:AdmittedPlan,frame:number){
  return carryFrameState(admitted.plan,admitted.previous,admitted.phaseOffset,frame);
}

/** The actual ScenePlanWorld consumes these same primitive props. Frame zero repeats
 * the prior visual phase exactly (no frames are removed from the audio/video clock).
 * A carried flow is already complete and retains its exact final activity at the
 * seam; after the seam it becomes quiet. New objects still follow local cue windows.
 * This is render-prop evidence only, not decoded pixel or production authorization. */
export function continuityFrameState(sequence:ContinuitySequence,frame:number){
  const i=sequence.shotIndex,plan=sequence.plans[i];
  const prior=i===0?null:sequence.plans[i-1];
  const phaseOffset=sequence.plans.slice(0,i).reduce((n,p)=>n+p.durationInFrames-1,0);
  return carryFrameState(plan,prior,phaseOffset,frame);
}
function carryFrameState(plan:Plan,prior:Plan|null,phaseOffset:number,frame:number){
  const state=planFrameState(plan,frame);
  if(!prior)return state;
  const phase=phaseOffset+frame;
  const carried=new Set(prior.flows.map(f=>f.id));
  const flowProps=plan.flows.filter(f=>carried.has(f.id)||frame>=f.startFrame).map(f=>{
    if(!carried.has(f.id)){
      const props=state.flows.find(x=>x.id===f.id)!;
      return {...props,frame:phase};
    }
    const before=prior.flows.find(x=>x.id===f.id)!;
    return {id:f.id,frame:phase,reveal:1,activity:frame===0&&prior.durationInFrames-1<before.endFrame?1:0,startX:f.startX,startY:f.startY,endX:f.endX,endY:f.endY};
  });
  return {nodes:state.nodes,flows:flowProps};
}
