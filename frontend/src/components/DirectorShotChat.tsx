import {useCallback,useEffect,useRef,useState} from 'react';
import {directorMutation} from '../auth/localSession';
import '../styles/shotRevisionAgent.css';

type Revision={id:string;lockedRenderId:string|null;baseCommit:string;runId:string|null;message:string|null;status:string|null;phase:string|null;summary:string|null;prNumber:number|null;commitSha:string|null;legacyRender?:boolean};
type Release={id?:string;commitSha?:string;state:string;ready:boolean;enabled?:boolean;diagnostics?:string|null;planCandidate?:boolean};
type ReleasePreflight={admissionReady:boolean;commitSha:string;requiresBuildConsent:boolean;mode?:'DYNAMIC';runtimeCommit?:string};
type Render={renderId?:string;state:string;commitSha?:string;progress?:number;videoUrl?:string;artifactSha256?:string;reviewLocked?:boolean};
type Scene={enabled:boolean;revisions:Revision[]};
type Task={id:string;instruction:string;maxCalls:number;maxMicros:number;sourceRevisionId:string};
type Preview={token:string;baseCommit:string;expiresAt:string;maxCalls:number;maxMicros:number;permissions:string};
const budget={maxCalls:5,maxMicros:5000000};
const runs='/api/v1/control/development/runs';
async function read<T>(r:Response):Promise<T>{
 if(!r.ok){
  const reason=r.headers.get('X-MediaOS-Denial-Reason');
  const known=['CSRF_COOKIE_MISSING','CSRF_COOKIE_HEADER_MISMATCH','CSRF_VALIDATION_REJECTED','DIRECTOR_ACCESS_DENIED'];
  const body=await r.json().catch(()=>null);
  const releaseCodes=['RELEASE_CONSENT_AUDIT','RELEASE_DRAFT_CURRENT','RELEASE_COMMIT_IDENTITY','RELEASE_GITHUB_SOURCE','RELEASE_WORKER_PREFLIGHT','RELEASE_PRODUCTION_BUSY','RELEASE_PRODUCTION_EVIDENCE_UNAVAILABLE','RELEASE_ALREADY_ATTEMPTED','RELEASE_DYNAMIC_RUNTIME_NOT_READY','RELEASE_DYNAMIC_CANDIDATE_SCOPE'];
  const detail=reason&&known.includes(reason)?' ['+reason+']':releaseCodes.includes(body?.code)||/^SCENE_PREVIEW_[A-Z_]+$/.test(body?.code??'')?' ['+body.code+']':'';
  throw Error('Request not confirmed (HTTP '+r.status+')'+detail+'. No automatic retry.');
 }
 return r.json();
}
function post<T>(path:string,body:object,cap?:number){
 return directorMutation(path,{method:'POST',headers:{'Content-Type':'application/json',...(cap===undefined?{}:{'X-MediaOS-AI-Max-Charge-Micros':String(cap)})},body:JSON.stringify(body)}).then(read<T>);
}
type Scope={packageId:string;episodeId?:never}|{episodeId:string;packageId?:never};
export function DirectorShotChat({packageId,episodeId,shotKey,locked,disabled,onRevision,onSelection}:Scope&{shotKey:string;locked:boolean;disabled:boolean;onRevision?:(id:string|null)=>void;onSelection?:(id:string|null,legacyRender:boolean)=>void}){
 const shot='/shots/'+encodeURIComponent(shotKey)+'/scene-chat/';
 const base=episodeId!==undefined?'/api/v1/episodes/'+encodeURIComponent(episodeId)+shot+'revisions'
  :'/api/v1/episode-packages/'+encodeURIComponent(packageId)+shot+'coding-revisions';
 const [scene,setScene]=useState<Scene>(),[message,setMessage]=useState(''),[pending,setPending]=useState<{task:Task;preview:Preview}|null>(null);
 const [busy,setBusy]=useState(false),[error,setError]=useState(''),[pollError,setPollError]=useState(false);
 const [production,setProduction]=useState<{run:string;release:Release;render:Render}>();
 const mutating=useRef(false),reading=useRef<AbortController|null>(null);
 const refresh=useCallback(async()=>{
  if(reading.current)return;
  const controller=new AbortController();reading.current=controller;
  const timer=window.setTimeout(()=>controller.abort(),15000);
  try{const state=await fetch(base,{cache:'no-store',signal:controller.signal}).then(read<Scene>);if(reading.current===controller)setScene(state);}
  catch(e){if(reading.current===controller)setError(String(e));}
  finally{window.clearTimeout(timer);if(reading.current===controller)reading.current=null;}
 },[base]);
 useEffect(()=>{setScene(undefined);setProduction(undefined);setPending(null);setMessage('');setError('');void refresh();return()=>{const r=reading.current;reading.current=null;r?.abort();};},[refresh]);
 const revisions=scene?.revisions??[];
 const active=revisions.find(r=>r.status==='QUEUED'||r.status==='RUNNING');
 const uncertain=revisions.find(r=>r.status==='UNCERTAIN');
 const current=revisions.find(r=>r.status==='READY'&&r.phase==='DRAFT_PR'&&r.commitSha&&r.prNumber);
 const unused=revisions.find(r=>!r.runId&&(!current||r.baseCommit===current.commitSha));
 const latestAttempt=revisions.find(r=>!!r.runId);
 const previousVideo=!!latestAttempt&&latestAttempt.id!==current?.id;
 const selectedRun=current?.runId??null;
 const selectedProduction=production?.run===selectedRun?production:undefined;
 const isPlanShot=packageId==='9dac04aa-6177-4a24-8f82-3b76d9242c68'&&shotKey==='SHOT04';
 useEffect(()=>{if(!active&&!pending)return;const timer=window.setInterval(()=>void refresh(),5000);return()=>window.clearInterval(timer);},[active?.id,pending,refresh]);
 useEffect(()=>{
  if(!selectedRun)return;
  let alive=true;let controller:AbortController|undefined;
  const poll=async()=>{
   if(controller||mutating.current)return;
   controller=new AbortController();const timeout=window.setTimeout(()=>controller?.abort(),15000);
   try{const [release,render]=await Promise.all([
    fetch(runs+'/'+selectedRun+'/scene-release',{cache:'no-store',signal:controller.signal}).then(read<Release>),
    fetch(runs+'/'+selectedRun+'/scene-render',{cache:'no-store',signal:controller.signal}).then(read<Render>)]);
    if(alive){setProduction({run:selectedRun,release,render});setPollError(false);}
   }catch(e){if(alive)setPollError(true);}finally{window.clearTimeout(timeout);controller=undefined;}
  };
  void poll();const timer=window.setInterval(()=>void poll(),5000);return()=>{alive=false;controller?.abort();window.clearInterval(timer);};
 },[selectedRun]);
 const selected=active??current;
 const callbacks=useRef({onRevision,onSelection});
 useEffect(()=>{callbacks.current={onRevision,onSelection};},[onRevision,onSelection]);
 useEffect(()=>{callbacks.current.onRevision?.(selected?.legacyRender?selected.id:null);callbacks.current.onSelection?.(selected?.id??null,!!selected?.legacyRender);},[selected?.id,selected?.legacyRender]);
 const rendering=selectedProduction?.render.state==='QUEUED'||selectedProduction?.render.state==='RUNNING';
 const editable=!!scene?.enabled&&!active&&!uncertain&&!busy&&!disabled&&!rendering;
 async function perform(action:()=>Promise<void>){
  if(mutating.current||disabled)return;
  const old=reading.current;reading.current=null;old?.abort();
  mutating.current=true;setBusy(true);setError('');
  try{await action();}catch(e){setPending(null);setError(String(e));await refresh();}
  finally{mutating.current=false;setBusy(false);}
 }
 async function send(){
  if(!editable||!message.trim()||pending)return;
  let target=unused;
  if(!target){
   const created=await post<{id:string}>(base,{parentRevisionId:current?.id??null});
   const updated=await fetch(base,{cache:'no-store'}).then(read<Scene>);
   setScene(updated);target=updated.revisions.find(r=>r.id===created.id&&!r.runId);
   if(!target)throw Error('The editable revision could not be confirmed.');
  }
  const task={id:crypto.randomUUID(),instruction:message.trim(),...budget,sourceRevisionId:target.id};
  const preview=await post<Preview>(runs+'/preview',task);
  if(preview.baseCommit!==target.baseCommit||preview.maxCalls!==task.maxCalls||preview.maxMicros!==task.maxMicros)throw Error('The source or budget changed.');
  setPending({task,preview});
 }
 async function approveAndRender(){
  if(!current?.commitSha||!current.runId||!selectedProduction)return;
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
  const render=await post<Render>(runs+'/'+run+'/scene-render',{revisionId:current.id,commitSha:commit,confirmCpuRender:true});
  setProduction({run,release,render});
 }
 return <section className="shot-revision-panel" aria-label={shotKey+' Director Chat'}>
  <h3>{shotKey} · Director Chat</h3>
  {locked&&<p>The original locked video remains unchanged.</p>}
  <div className="shot-revision-messages" aria-live="polite">
   {revisions.filter(r=>r.runId).slice().reverse().map(r=><div key={r.id}>
    <div className="shot-revision-message user"><span>Director</span><p>{r.message}</p></div>
    <div className="shot-revision-message agent"><span>DeepSeek</span><p>{r.status==='READY'?'Scene draft ready.':r.status==='QUEUED'||r.status==='RUNNING'?'Working on your correction…':r.status==='UNCERTAIN'?'An earlier request needs reconciliation.':r.summary?.includes('JSON_VALIDATION')?'DeepSeek returned invalid JSON. No new scene was published.':'Correction not completed.'}</p>{(r.status==='BLOCKED'||r.status==='CANCELLED')&&r.summary&&<p>{r.summary.slice(0,320)}</p>}</div>
   </div>)}
   {!scene&&!error&&<p>Loading conversation…</p>}
   {scene&&!scene.enabled&&<p>Creative corrections are currently unavailable.</p>}
   {uncertain&&<p role="status">An earlier AI operation is unresolved. No additional paid request will be sent.</p>}
   {error&&<p role="alert">{error}</p>}
   {pollError&&<p role="status">Status connection interrupted. Checking again; no new render is submitted.</p>}
   {current&&selectedProduction&&!active&&<>
    {!isPlanShot&&current.prNumber&&<p><a href={'https://github.com/stefanVasilev17/media-os/pull/'+current.prNumber} target="_blank" rel="noreferrer">Review exact scene source</a></p>}
    {isPlanShot&&!selectedProduction.release.ready&&selectedProduction.release.state==='AWAITING_APPROVAL'&&!selectedProduction.release.planCandidate&&<p>Earlier scene is reference only. Send a new correction to create a renderable scene.</p>}
    {selectedProduction.render.state==='NOT_QUEUED'&&(selectedProduction.release.ready||(selectedProduction.release.state==='AWAITING_APPROVAL'&&selectedProduction.release.enabled&&(!isPlanShot||selectedProduction.release.planCandidate)))&&
     <button type="button" disabled={busy||disabled} onClick={()=>void perform(approveAndRender)}>{isPlanShot||selectedProduction.release.ready?'Render SHOT':'Prepare reviewed scene'}</button>}
    {rendering&&<p role="status">Rendering your video… {selectedProduction.render.progress??0}%</p>}
    {selectedProduction.render.state==='FAILED'&&<p>Render failed. Your previous video is unchanged.</p>}
    {selectedProduction.render.state==='SUCCEEDED'&&selectedProduction.render.commitSha===current.commitSha&&selectedProduction.render.videoUrl&&<><p>{previousVideo?'Previous successful render — not the latest correction.':'Latest successful render'}</p><video controls playsInline preload="metadata" style={{width:'100%'}} src={selectedProduction.render.videoUrl}/></>}
    {selectedProduction.render.reviewLocked&&<p>Visual revision locked.</p>}
    {isPlanShot&&!previousVideo&&selectedProduction.render.state==='SUCCEEDED'&&selectedProduction.render.commitSha===current.commitSha&&selectedProduction.render.renderId&&selectedProduction.render.artifactSha256&&!selectedProduction.render.reviewLocked&&
     <button type="button" disabled={busy||disabled} onClick={()=>void perform(async()=>{
      if(!window.confirm('Lock this exact MP4? Existing SHOT locks remain unchanged.'))return;
      const render=await post<Render>(runs+'/'+current.runId+'/scene-render',{revisionId:current.id,commitSha:current.commitSha,confirmVisualLock:true,lockRenderId:selectedProduction.render.renderId,artifactSha256:selectedProduction.render.artifactSha256});
      setProduction({...selectedProduction,render});
     })}>LOCK visual revision</button>}
   </>}
  </div>
  {pending&&<div className="shot-revision-message agent"><p>Approve up to {pending.preview.maxCalls} DeepSeek calls, maximum ${(pending.preview.maxMicros/1e6).toFixed(2)}. Authorization expires at {new Date(pending.preview.expiresAt).toLocaleTimeString()}.</p>
   <button type="button" disabled={!editable||Date.now()>=Date.parse(pending.preview.expiresAt)} onClick={()=>void perform(async()=>{
    await post(runs+'/start',{task:pending.task,token:pending.preview.token},pending.preview.maxMicros);
    setPending(null);setMessage('');await refresh();
   })}>Approve DeepSeek</button>
   <button type="button" disabled={busy} onClick={()=>setPending(null)}>Cancel</button></div>}
  <form onSubmit={e=>{e.preventDefault();if(editable&&!pending)void perform(send);}}>
   {!editable&&<p role="status">You can write or paste your correction now. Sending is paused until {uncertain?'the unresolved AI operation is reconciled':active?'the current correction finishes':rendering?'the current render finishes':busy||disabled?'the current operation finishes':'scene availability is confirmed'}.</p>}
   <textarea rows={3} maxLength={12000} aria-label={shotKey+' visual correction'} placeholder="Describe the visual correction…" style={{userSelect:"text",WebkitUserSelect:"text",pointerEvents:"auto",touchAction:"auto"}} value={message} onChange={e=>{setMessage(e.target.value);setPending(null);}}/>
   <button type="submit" disabled={!editable||!message.trim()||!!pending}>Send</button>
  </form>
 </section>;
}
