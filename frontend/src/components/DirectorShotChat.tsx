import {useCallback,useEffect,useRef,useState} from 'react';
import {directorMutation} from '../auth/localSession';
import '../styles/shotRevisionAgent.css';
import {GRAPH_BUDGET,checkedGraphHead,graphModeCanEdit,graphSelectionMatches,resolvePreviewTask,savedGraphRecoveryAvailable,savedGraphReviewMatches,studioProposalMatches,graphChatInstruction,directorMessageText,STUDIO_SCENE_TOOLS_PREFIX,type StudioSceneProposal,type UniversalHead,type GraphRenderSelection} from './universalSceneChatMode.mjs';

type Revision={id:string;lockedRenderId:string|null;baseCommit:string;runId:string|null;message:string|null;status:string|null;phase:string|null;summary:string|null;prNumber:number|null;commitSha:string|null;legacyRender?:boolean};
type Release={id?:string;commitSha?:string;state:string;ready:boolean;enabled?:boolean;diagnostics?:string|null;planCandidate?:boolean};
type ReleasePreflight={admissionReady:boolean;commitSha:string;requiresBuildConsent:boolean;mode?:'DYNAMIC';runtimeCommit?:string};
type Render={renderId?:string;state:string;commitSha?:string;compositionId?:string;shotKey?:string;updatedAt?:string;progress?:number;videoUrl?:string;artifactSha256?:string;reviewLocked?:boolean};
type FirstPassRender=Render&{firstPass?:boolean;packageId?:string;versionId?:string;sourceRevisionId?:string;maximumFrames?:number;ready?:boolean};
type Scene={enabled:boolean;revisions:Revision[];universal?:UniversalHead|null;universalCreationAvailable?:boolean;approvedSceneAssets?:string[]};
type Task={id:string;instruction:string;maxCalls:number;maxMicros:number;sourceRevisionId:string;sceneVersionId?:string};
type Preview={token:string;baseCommit:string;expiresAt:string;maxCalls:number;maxMicros:number;permissions:string;sceneVersionId?:string|null};
type RecoveryTask={id:string;commitSha:string;candidateSha?:string;sceneVersionId?:string};
const budget={maxCalls:5,maxMicros:5000000};
function checkedRender(r:Render,commit:string|undefined,planShot:boolean){
 if(r.state==='NOT_QUEUED'&&!r.videoUrl)return r;
 if(!commit||r.commitSha!==commit||!r.renderId||
    planShot&&(r.shotKey!=='SHOT04'||r.compositionId!=='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL')||
    r.videoUrl&&r.videoUrl!=='/api/v1/remotion/renders/'+r.renderId+'/video')throw Error('Render identity mismatch for the selected SHOT.');
 return r;
}
const runs='/api/v1/control/development/runs';
async function read<T>(r:Response):Promise<T>{
 if(!r.ok){
  const reason=r.headers.get('X-MediaOS-Denial-Reason');
  const known=['CSRF_COOKIE_MISSING','CSRF_COOKIE_HEADER_MISMATCH','CSRF_VALIDATION_REJECTED','DIRECTOR_ACCESS_DENIED'];
  const body=await r.json().catch(()=>null);
  const releaseCodes=['RELEASE_CONSENT_AUDIT','RELEASE_DRAFT_CURRENT','RELEASE_COMMIT_IDENTITY','RELEASE_GITHUB_SOURCE','RELEASE_WORKER_PREFLIGHT','RELEASE_PRODUCTION_BUSY','RELEASE_PRODUCTION_EVIDENCE_UNAVAILABLE','RELEASE_ALREADY_ATTEMPTED','RELEASE_DYNAMIC_RUNTIME_NOT_READY','RELEASE_DYNAMIC_CANDIDATE_SCOPE'];
  const detail=reason&&known.includes(reason)?' ['+reason+']':releaseCodes.includes(body?.code)||/^(SCENE_PREVIEW|RECOVERY)_[A-Z_]+$/.test(body?.code??'')?' ['+body.code+']':'';
  throw Error('Request not confirmed (HTTP '+r.status+')'+detail+'. No automatic retry.');
 }
 return r.json();
}
function post<T>(path:string,body:object,cap?:number){
 return directorMutation(path,{method:'POST',headers:{'Content-Type':'application/json',...(cap===undefined?{}:{'X-MediaOS-AI-Max-Charge-Micros':String(cap)})},body:JSON.stringify(body)}).then(read<T>);
}
type Scope={packageId:string;episodeId?:never}|{episodeId:string;packageId?:never};
export function DirectorShotChat({packageId,episodeId,shotKey,locked,disabled,onRevision,onSelection,onLocked,studioProposal}:Scope&{shotKey:string;locked:boolean;disabled:boolean;studioProposal?:StudioSceneProposal;onLocked?:()=>void;onRevision?:(id:string|null)=>void;onSelection?:(id:string|null,legacyRender:boolean,graph?:GraphRenderSelection)=>void}){
 const shot='/shots/'+encodeURIComponent(shotKey)+'/scene-chat/';
 const base=episodeId!==undefined?'/api/v1/episodes/'+encodeURIComponent(episodeId)+shot+'revisions'
  :'/api/v1/episode-packages/'+encodeURIComponent(packageId)+shot+'coding-revisions';
 const [scene,setScene]=useState<Scene>(),[message,setMessage]=useState(''),[pending,setPending]=useState<{task:Task;preview:Preview}|null>(null);
 const [recovery,setRecovery]=useState<{run:string;task:RecoveryTask;preview:Preview}|null>(null);
 const [busy,setBusy]=useState(false),[error,setError]=useState(''),[pollError,setPollError]=useState(false);
 const [production,setProduction]=useState<{run:string;release:Release;render:Render}>();
 const [firstPass,setFirstPass]=useState<FirstPassRender>();
 const mutating=useRef(false),mutationEpoch=useRef(0),reading=useRef<AbortController|null>(null);
 const refresh=useCallback(async()=>{
  if(reading.current)return;
  const controller=new AbortController();reading.current=controller;
  const timer=window.setTimeout(()=>controller.abort(),15000);
  try{const state=await fetch(base,{cache:'no-store',signal:controller.signal}).then(read<Scene>);if(reading.current===controller){checkedGraphHead(state.universal);setScene(state);}}
  catch(e){if(reading.current===controller)setError(String(e));}
  finally{window.clearTimeout(timer);if(reading.current===controller)reading.current=null;}
 },[base]);
 useEffect(()=>{setScene(undefined);setProduction(undefined);setPending(null);setRecovery(null);setMessage(studioProposal?.instruction??'');setError('');void refresh();return()=>{const r=reading.current;reading.current=null;r?.abort();};},[refresh,studioProposal?.instruction,studioProposal?.version,studioProposal?.revision]);
 const revisions=scene?.revisions??[];
 const graphHead=scene?.universal??null;
 const graphMode=!!graphHead;
 const firstPassRun=packageId&&graphHead?.reviewRunId?graphHead.reviewRunId:null;
 const firstPassRendering=firstPass?.state==='QUEUED'||firstPass?.state==='RUNNING';
 const active=revisions.find(r=>r.status==='QUEUED'||r.status==='RUNNING');
 const uncertain=revisions.find(r=>r.status==='UNCERTAIN');
 const current=revisions.find(r=>r.status==='READY'&&r.phase==='DRAFT_PR'&&r.commitSha&&r.prNumber);
 const unused=revisions.find(r=>!r.runId&&(graphHead?r.baseCommit===graphHead.rootCommit:(!current||r.baseCommit===current.commitSha)));
 const latestAttempt=revisions.find(r=>!!r.runId);
 const previousVideo=!!latestAttempt&&latestAttempt.id!==current?.id;
 const selectedRun=graphMode?null:current?.runId??null;
 const selectedProduction=production?.run===selectedRun?production:undefined;
 const isPlanShot=packageId==='9dac04aa-6177-4a24-8f82-3b76d9242c68'&&shotKey==='SHOT04';
 const checkedFirstPass=useCallback((value:FirstPassRender)=>{
   if(!value.firstPass)return undefined;
   if(!graphHead||value.packageId!==packageId||value.shotKey!==shotKey||value.versionId!==graphHead.versionId||
      value.sourceRevisionId!==graphHead.sourceRevisionId||value.commitSha!==graphHead.rootCommit||
      (value.videoUrl&&value.videoUrl!=='/api/v1/remotion/renders/'+value.renderId+'/video')||
      (value.renderId&&value.compositionId!=='AT-FACTORY-REVISION-SHOT'))
     throw Error('First-pass render identity mismatch.');
   return value;
 },[packageId,shotKey,graphHead?.versionId,graphHead?.sourceRevisionId,graphHead?.rootCommit]);
 useEffect(()=>{
   setFirstPass(undefined);
   if(!firstPassRun||isPlanShot)return;
   let alive=true,reading=false;const controller=new AbortController();
   const poll=async()=>{
     if(reading||mutating.current)return;
     reading=true;const epoch=mutationEpoch.current;
     try{
       const value=checkedFirstPass(await fetch(runs+'/'+firstPassRun+'/scene-render',{cache:'no-store',signal:controller.signal}).then(read<FirstPassRender>));
       if(alive&&!mutating.current&&epoch===mutationEpoch.current)setFirstPass(value);
     }catch(e){if(alive&&!controller.signal.aborted)setError(String(e));}
     finally{reading=false;}
   };
   void poll();const timer=window.setInterval(()=>void poll(),5000);
   return()=>{alive=false;controller.abort();window.clearInterval(timer);};
 },[firstPassRun,isPlanShot,checkedFirstPass]);
 useEffect(()=>{if(!active&&!pending&&!recovery)return;const timer=window.setInterval(()=>void refresh(),5000);return()=>window.clearInterval(timer);},[active?.id,pending,recovery,refresh]);
 useEffect(()=>{
  if(!selectedRun)return;
  let alive=true;
  const controllers=new Set<AbortController>();
  let renderBusy=false,releaseBusy=false;
  const polling=async(kind:'render'|'release')=>{
   if(mutating.current||(kind==='render'?renderBusy:releaseBusy))return;
   if(kind==='render')renderBusy=true;else releaseBusy=true;
   const epoch=mutationEpoch.current,controller=new AbortController();controllers.add(controller);
   const timeout=window.setTimeout(()=>controller.abort(),15000);
   const currentPoll=()=>alive&&!mutating.current&&epoch===mutationEpoch.current;
   try{
    if(kind==='render'){
     const render=checkedRender(await fetch(runs+'/'+selectedRun+'/scene-render',{cache:'no-store',signal:controller.signal}).then(read<Render>),current?.commitSha??undefined,isPlanShot);
     if(currentPoll()){setProduction(prev=>({run:selectedRun,release:prev?.run===selectedRun?prev.release:{state:'CHECKING',ready:false},render}));setPollError(false);}
    }else{
     const release=await fetch(runs+'/'+selectedRun+'/scene-release',{cache:'no-store',signal:controller.signal}).then(read<Release>);
     if(currentPoll())setProduction(prev=>({run:selectedRun,release,render:prev?.run===selectedRun?prev.render:{state:'CHECKING'}}));
    }
   }catch(e){if(currentPoll()&&kind==='render')setPollError(true);}
   finally{window.clearTimeout(timeout);controllers.delete(controller);if(kind==='render')renderBusy=false;else releaseBusy=false;}
  };
  void polling('render');void polling('release');
  const rt=window.setInterval(()=>void polling('render'),5000),lt=window.setInterval(()=>void polling('release'),15000);
  return()=>{alive=false;controllers.forEach(c=>c.abort());window.clearInterval(rt);window.clearInterval(lt);};
 },[selectedRun,current?.commitSha,isPlanShot]);
 const selected=active??(graphMode?revisions.find(r=>r.id===graphHead?.sourceRevisionId):current);
 const callbacks=useRef({onRevision,onSelection});
 useEffect(()=>{callbacks.current={onRevision,onSelection};},[onRevision,onSelection]);
 const graphVersion=graphHead?.versionId??null;
 const graphBusy=!!graphHead&&(!!active||!!uncertain||busy||!!pending||!!recovery||firstPassRendering);
 useEffect(()=>{
  callbacks.current.onRevision?.(selected?.legacyRender?selected.id:null);
  callbacks.current.onSelection?.(selected?.id??null,!!selected?.legacyRender,
   scene?{versionId:graphVersion,busy:graphBusy}:undefined);
 },[selected?.id,selected?.legacyRender,!!scene,graphVersion,graphBusy]);
 const rendering=selectedProduction?.render.state==='QUEUED'||selectedProduction?.render.state==='RUNNING';
 const proposalMatches=!studioProposal||(studioProposalMatches(graphHead,studioProposal)&&studioProposal.shot===shotKey&&
   (studioProposal.packageId??undefined)===packageId&&(studioProposal.episodeId??undefined)===episodeId);
 const editable=proposalMatches&&!!scene?.enabled&&(!isPlanShot||graphMode||scene.universalCreationAvailable===true)&&(!graphMode||graphModeCanEdit(scene,locked))&&!active&&!uncertain&&!busy&&!disabled&&!rendering&&!firstPassRendering;
 const pendingMatches=!!pending&&(graphMode?graphSelectionMatches(graphHead,pending.task):!pending.task.sceneVersionId);
 const canRecoverGraph=!studioProposal&&editable&&savedGraphRecoveryAvailable(graphHead,latestAttempt);
 const recoveryMatches=!!recovery&&(recovery.task.sceneVersionId
   ?savedGraphReviewMatches(graphHead,recovery.task,recovery.preview)&&latestAttempt?.runId===recovery.run
   :!graphMode&&latestAttempt?.runId===recovery.run);
 async function perform(action:()=>Promise<void>){
  if(mutating.current||disabled)return;
  const old=reading.current;reading.current=null;old?.abort();
  mutating.current=true;mutationEpoch.current++;setBusy(true);setError('');
  try{await action();}catch(e){setPending(null);setError(String(e));await refresh();}
  finally{mutationEpoch.current++;mutating.current=false;setBusy(false);}
 }
 async function send(){
  if(!editable||!message.trim()||pending||recovery)return;
  if(studioProposal&&(!proposalMatches||message!==studioProposal.instruction))throw Error('Studio proposal no longer matches the current scene.');
  let effectiveGraph=graphHead;
  const initialize=!locked&&!graphHead&&scene?.universalCreationAvailable===true;
  let target=initialize?undefined:unused;
  if(!target){
   const created=await post<{id:string}>(base,{parentRevisionId:initialize||graphMode?null:current?.id??null,...(initialize?{initializeUniversal:true}:{})});
   const updated=await fetch(base,{cache:'no-store'}).then(read<Scene>);
   const freshHead=checkedGraphHead(updated.universal);
   if(initialize){
    if(!freshHead||freshHead.sourceRevisionId!==created.id||!freshHead.editable)throw Error('New universal draft is not verified. No paid request submitted.');
    effectiveGraph=freshHead;
   }else if((freshHead?.versionId??null)!==(graphHead?.versionId??null))throw Error('Scene version changed; refresh and review the current scene.');
   setScene(updated);target=updated.revisions.find(r=>r.id===created.id&&!r.runId);
   if(!target)throw Error('The editable revision could not be confirmed.');
  }
  if(effectiveGraph&&target.baseCommit!==effectiveGraph.rootCommit)throw Error('Scene root changed.');
  const task:Task={id:crypto.randomUUID(),instruction:graphChatInstruction(message,graphHead,studioProposal),...(effectiveGraph?GRAPH_BUDGET:isPlanShot?{maxCalls:3,maxMicros:1000000}:budget),sourceRevisionId:target.id,...(effectiveGraph?{sceneVersionId:effectiveGraph.versionId}:{})};
  const preview=await post<Preview>(runs+'/preview',task);
  const approvedTask=resolvePreviewTask(preview,task,target.baseCommit);
  if(!approvedTask)throw Error('The source, scene version or quoted budget could not be confirmed.');
  setPending({task:approvedTask,preview});
 }
 async function prepareRecovery(){
  const run=latestAttempt?.runId;
  if(!editable||!run||pending||recovery)return;
  if(graphMode){
   if(!graphHead||!canRecoverGraph)return;
   const task={id:crypto.randomUUID(),commitSha:graphHead.rootCommit,sceneVersionId:graphHead.versionId};
   const preview=await post<Preview>(runs+'/'+run+'/recovery/preview',task);
   if(!savedGraphReviewMatches(graphHead,task,preview))throw Error('Saved scene review quote or identity changed. No AI call submitted.');
   setRecovery({run,task,preview});return;
  }
  if(!isPlanShot||latestAttempt?.status!=='BLOCKED'||latestAttempt?.phase!=='AI_REVIEW')return;
  const saved=await fetch(runs+'/'+run+'/recovery/status',{cache:'no-store'}).then(read<{eligible:boolean;code:string;reviewCode:string;baseCommit:string;candidateSha:string|null}>);
  if(!saved.eligible||!saved.candidateSha)throw Error('Saved scene recovery blocked ['+saved.code+']; previous review ['+saved.reviewCode+']. No AI call submitted.');
  const task={id:crypto.randomUUID(),commitSha:saved.baseCommit,candidateSha:saved.candidateSha};
  const preview=await post<Preview>(runs+'/'+run+'/recovery/preview',task);
  if(preview.maxCalls!==1||preview.maxMicros!==329492)throw Error('Unexpected review-only authorization.');
  setRecovery({run,task,preview});
 }
 async function approveAndRender(){
  if(graphMode||!current?.commitSha||!current.runId||!selectedProduction)return;
  const commit=current.commitSha,run=current.runId;
  let release=selectedProduction.release;
  if(!release.ready){
   const preflight=await fetch(runs+'/'+run+'/scene-release?preflightCommit='+encodeURIComponent(commit),{cache:'no-store'}).then(read<ReleasePreflight>);
   if(!preflight.admissionReady||preflight.commitSha!==commit)throw Error('Scene admission not confirmed.');
   if(preflight.mode==='DYNAMIC'&&!preflight.requiresBuildConsent){
    if(!window.confirm('Approve this reviewed scene and one paid CPU render of '+shotKey+'? Original voice and locked video remain unchanged.'))return;
    release=await post<Release>(runs+'/'+run+'/scene-release',{commitSha:commit,confirmDynamicScene:true});
   }else{
    if(!preflight.requiresBuildConsent)throw Error('Unknown release mode.');
    if(!window.confirm('I reviewed the entire exact commit '+commit+' and approve one paid Railway Worker build. There is no confirmed hard monetary cap.'))return;
    release=await post<Release>(runs+'/'+run+'/scene-release',{commitSha:commit,confirmReviewedBuild:true});
    setProduction({run,release,render:selectedProduction.render});return;
   }
   setProduction({run,release,render:selectedProduction.render});
   if(!release.ready||release.commitSha!==commit)throw Error('Scene admitted but not yet confirmed ready.');
  }else{
   if(release.commitSha!==commit)throw Error('Release does not match the reviewed scene.');
   if(!window.confirm('Approve one paid CPU review render of '+shotKey+'? Original voice and locked video remain unchanged.'))return;
  }
  const render=checkedRender(await post<Render>(runs+'/'+run+'/scene-render',{revisionId:current.id,commitSha:commit,confirmCpuRender:true}),commit,isPlanShot);
  setProduction({run,release,render});
 }
 return <section className="shot-revision-panel" aria-label={shotKey+' Director Chat'}>
  <h3>{shotKey} · {studioProposal?'Studio scene edit':'Director Chat'}</h3>
  {studioProposal&&<p>Prepared by DeepSeek. The proposed instruction will be submitted to the existing protected scene editor only after a new scene-specific cost approval.</p>}
  {studioProposal&&scene&&!proposalMatches&&<p role="status">This proposal is no longer applicable to the current editable scene. No additional operation will be submitted.</p>}
  {graphHead&&!studioProposal&&<p><a href={'#/control/development?'+new URLSearchParams({shot:shotKey,revision:graphHead.sourceRevisionId,version:graphHead.versionId}).toString()}>Open in DeepSeek Studio · explore this scene and its source</a></p>}
  {locked&&<p>The original locked video remains unchanged.</p>}
  {!studioProposal&&firstPass&&firstPassRun&&graphHead&&packageId&&!isPlanShot&&<div className="shot-revision-message agent">
   <p>Reviewed package scene · {firstPass.state==='NOT_QUEUED'?(firstPass.ready?'Ready for one bounded review render':'Waiting for verified Worker readiness'):firstPass.state}</p>
   {firstPass.state==='NOT_QUEUED'&&firstPass.ready&&firstPass.maximumFrames&&
    <button type="button" disabled={busy||disabled||locked||!!active||!!uncertain||!!pending||!!recovery} onClick={()=>void perform(async()=>{
      if(!window.confirm('Approve one CPU review render of '+shotKey+' with a maximum of '+firstPass.maximumFrames+' frames? Original voice remains unchanged.'))return;
      const value=checkedFirstPass(await post<FirstPassRender>(runs+'/'+firstPassRun+'/scene-render',{revisionId:graphHead.sourceRevisionId,
        commitSha:graphHead.rootCommit,confirmCpuRender:true,maximumFrames:firstPass.maximumFrames}));
      if(!value)throw Error('First-pass render was not confirmed.');setFirstPass(value);
    })}>Render SHOT · {firstPass.maximumFrames} frames</button>}
   {firstPassRendering&&<progress max={100} value={firstPass.progress??0} aria-label="SHOT render progress"/>}
   {firstPass.state==='FAILED'&&<p>No automatic retry. Previous locked scenes remain unchanged.</p>}
   {firstPass.state==='SUCCEEDED'&&firstPass.videoUrl&&<video controls playsInline preload="metadata" style={{width:'100%'}} src={firstPass.videoUrl}/>}
   {firstPass.state==='SUCCEEDED'&&firstPass.renderId&&firstPass.artifactSha256&&!firstPass.reviewLocked&&!locked&&
     <button type="button" disabled={busy||disabled||!!active||!!uncertain||!!pending||!!recovery} onClick={()=>void perform(async()=>{
       if(!window.confirm('LOCK the exact reviewed visual MP4 permanently?'))return;
       const value=checkedFirstPass(await post<FirstPassRender>(runs+'/'+firstPassRun+'/scene-render',{revisionId:graphHead.sourceRevisionId,
         commitSha:graphHead.rootCommit,confirmVisualLock:true,lockRenderId:firstPass.renderId,artifactSha256:firstPass.artifactSha256}));
       if(!value?.reviewLocked)throw Error('Visual LOCK was not confirmed.');setFirstPass(value);await refresh();
     })}>LOCK visual revision</button>}
   {firstPass.reviewLocked&&firstPass.renderId&&!locked&&
     <button type="button" disabled={busy||disabled} onClick={()=>void perform(async()=>{
       if(!window.confirm('Select this exact reviewed MP4 as the canonical SHOT and continue production?'))return;
       await post('/api/v1/episode-packages/'+encodeURIComponent(packageId)+'/film/locks/'+encodeURIComponent(shotKey),
         {renderId:firstPass.renderId,confirmLock:true});onLocked?.();await refresh();
     })}>LOCK SHOT</button>}
   {locked&&<p>Canonical SHOT LOCK · immutable.</p>}
  </div>}
  {graphHead&&<div className="shot-revision-graph-head" role="status"><strong>Universal scene · {graphHead.versionId.slice(0,8)}</strong><p>{graphHead.reviewRunId?'Independently reviewed graph version.':'Initial scene graph.'} Original voice and timing are preserved. Use Revision video for the exact reviewed graph when its renderer is verified.</p>{!graphHead.editable&&<p>Editing is paused until the current scene and supported capabilities are verified.</p>}</div>}
  {(graphHead||scene?.universalCreationAvailable)&&!!scene?.approvedSceneAssets?.length&&<details className="shot-revision-graph-head"><summary>Approved Premium Asset Library ({scene.approvedSceneAssets.length})</summary><p>Request these original components by name in your correction.</p><ul>{scene.approvedSceneAssets.map(name=><li key={name}>{name}</li>)}</ul></details>}
  <div className="shot-revision-messages" aria-live="polite">
   {revisions.filter(r=>r.runId).slice().reverse().map(r=><div key={r.id}>
    <div className="shot-revision-message user"><span>Director</span><p>{directorMessageText(r.message)}</p></div>
    <div className="shot-revision-message agent"><span>DeepSeek</span><p>{r.status==='READY'?(r.phase==='STUDIO_SCENE_ANSWER'?'Answer ready.':r.phase==='UNIVERSAL_SCENE_READY'?'Graph correction reviewed and saved.':'Scene draft ready.'):r.status==='QUEUED'||r.status==='RUNNING'?'Working on your correction…':r.status==='UNCERTAIN'?'An earlier request needs reconciliation.':r.summary?.includes('JSON_VALIDATION')?'DeepSeek returned invalid JSON. No new scene was published.':'Correction not completed.'}</p>{(r.status==='BLOCKED'||r.status==='CANCELLED'||r.phase==='UNIVERSAL_SCENE_READY'||r.phase==='STUDIO_SCENE_ANSWER')&&r.summary&&<p>{r.phase==='STUDIO_SCENE_ANSWER'?r.summary:r.summary.slice(0,1200)}</p>}</div>
   </div>)}
   {!scene&&!error&&<p>Loading conversation…</p>}
   {scene&&!scene.enabled&&<p>Creative corrections are currently unavailable.</p>}
   {uncertain&&<p role="status">An earlier AI operation is unresolved. No additional paid request will be sent.</p>}
   {pollError&&<p role="status">Status connection interrupted. Checking again; no new render is submitted.</p>}
   {!studioProposal&&!graphMode&&current&&selectedProduction&&!active&&<>
    {!isPlanShot&&current.prNumber&&<p><a href={'https://github.com/stefanVasilev17/media-os/pull/'+current.prNumber} target="_blank" rel="noreferrer">Review exact scene source</a></p>}
    {isPlanShot&&!selectedProduction.release.ready&&selectedProduction.release.state==='AWAITING_APPROVAL'&&!selectedProduction.release.planCandidate&&<p>Earlier scene is reference only. Send a new correction to create a renderable scene.</p>}
    {selectedProduction.render.state==='NOT_QUEUED'&&(selectedProduction.release.ready||(selectedProduction.release.state==='AWAITING_APPROVAL'&&selectedProduction.release.enabled&&(!isPlanShot||selectedProduction.release.planCandidate)))&&
     <button type="button" disabled={busy||disabled} onClick={()=>void perform(approveAndRender)}>{isPlanShot||selectedProduction.release.ready?'Render SHOT':'Prepare reviewed scene'}</button>}
    {rendering&&<div role="status"><p>{selectedProduction.render.state==='QUEUED'?'Render queued…':(selectedProduction.render.progress??0)<=5?'Rendering frames… frame progress not yet reported.':'Rendering your video… '+selectedProduction.render.progress+'%'}</p><progress max={100} value={(selectedProduction.render.progress??0)>5?selectedProduction.render.progress:undefined} aria-label="Render progress"/></div>}
    {selectedProduction.render.state==='FAILED'&&<p>Render failed. Your previous video is unchanged.</p>}
    {selectedProduction.render.state==='SUCCEEDED'&&selectedProduction.render.commitSha===current.commitSha&&selectedProduction.render.videoUrl&&<><p>{previousVideo?'Previous successful render — not the latest correction.':'Latest successful render'}</p><video controls playsInline preload="metadata" style={{width:'100%'}} src={selectedProduction.render.videoUrl}/></>}
    {selectedProduction.render.reviewLocked&&<p>Visual revision locked.</p>}
    {isPlanShot&&!previousVideo&&selectedProduction.render.state==='SUCCEEDED'&&selectedProduction.render.commitSha===current.commitSha&&selectedProduction.render.renderId&&selectedProduction.render.artifactSha256&&!selectedProduction.render.reviewLocked&&
     <button type="button" disabled={busy||disabled} onClick={()=>void perform(async()=>{
      if(!window.confirm('Lock this exact MP4? Existing SHOT locks remain unchanged.'))return;
      const render=checkedRender(await post<Render>(runs+'/'+current.runId+'/scene-render',{revisionId:current.id,commitSha:current.commitSha,confirmVisualLock:true,lockRenderId:selectedProduction.render.renderId,artifactSha256:selectedProduction.render.artifactSha256}),current.commitSha??undefined,isPlanShot);
      setProduction({...selectedProduction,render});
     })}>LOCK visual revision</button>}
   </>}
  </div>
  {error&&<div className="shot-revision-message system" role="alert"><p>{error}</p></div>}
  {busy&&<p role="status">Request in progress…</p>}
  {pending&&<div className="shot-revision-message agent shot-revision-graph-approval"><p>Approve up to {pending.preview.maxCalls} DeepSeek calls, maximum ${(pending.preview.maxMicros/1e6).toFixed(2)}. Authorization expires at {new Date(pending.preview.expiresAt).toLocaleTimeString()}.</p>{pending.task.sceneVersionId&&<p>Selected graph {pending.task.sceneVersionId.slice(0,8)} · {pending.preview.permissions}</p>}{!pendingMatches&&<p role="alert">The selected scene changed. Cancel and prepare a new correction.</p>}
   <button type="button" disabled={!editable||!pendingMatches||Date.now()>=Date.parse(pending.preview.expiresAt)} onClick={()=>void perform(async()=>{
    if(!pendingMatches)throw Error('Scene selection changed.');
    await post(runs+'/start',{task:pending.task,token:pending.preview.token},pending.preview.maxMicros);
    setPending(null);setMessage('');await refresh();
   })}>Approve DeepSeek</button>
   <button type="button" disabled={busy} onClick={()=>setPending(null)}>Cancel</button></div>}
  {!studioProposal&&!pending&&!recovery&&(canRecoverGraph||(!graphMode&&isPlanShot&&editable&&latestAttempt?.status==='BLOCKED'&&latestAttempt.phase==='AI_REVIEW'))&&
   <button type="button" onClick={()=>void perform(prepareRecovery)}>Review saved scene only</button>}
  {recovery&&<div className="shot-revision-message agent shot-revision-graph-approval">
   <p>Approve one independent DeepSeek review of the saved scene, maximum ${(recovery.preview.maxMicros/1e6).toFixed(6)}. No generation or render.</p>
   {recovery.task.sceneVersionId&&<p>Selected graph {recovery.task.sceneVersionId.slice(0,8)} · {recovery.preview.permissions}</p>}
   {!recoveryMatches&&<p role="alert">The selected scene changed. Cancel and prepare a fresh review.</p>}
   <button type="button" disabled={!editable||!recoveryMatches||Date.now()>=Date.parse(recovery.preview.expiresAt)} onClick={()=>void perform(async()=>{
    if(!recoveryMatches)throw Error('Saved review selection changed.');
    const request=recovery;setRecovery(null);await post(runs+'/'+request.run+'/recovery/start',{task:request.task,token:request.preview.token},request.preview.maxMicros);await refresh();
   })}>Approve review only</button>
   <button type="button" disabled={busy} onClick={()=>setRecovery(null)}>Cancel</button></div>}
  <form onSubmit={e=>{e.preventDefault();if(editable&&!pending&&!recovery)void perform(send);}}>
   {!editable&&<p role="status">You can write or paste your correction now. Sending is paused until {uncertain?'the unresolved AI operation is reconciled':active?'the current correction finishes':rendering?'the current render finishes':busy||disabled?'the current operation finishes':'scene availability is confirmed'}.</p>}
   <textarea rows={3} maxLength={12000-STUDIO_SCENE_TOOLS_PREFIX.length} aria-label={shotKey+' Director message'} placeholder={graphMode?'Ask a question or describe a visual correction…':'Describe the visual correction…'} style={{userSelect:"text",WebkitUserSelect:"text",pointerEvents:"auto",touchAction:"auto"}} value={message} readOnly={!!studioProposal} onChange={e=>{setMessage(e.target.value);setPending(null);}}/>
   <button type="submit" disabled={!editable||!message.trim()||!!pending||!!recovery}>{studioProposal?'Preview scene edit cost':'Send'}</button>
  </form>
 </section>;
}
