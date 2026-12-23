import {useCallback,useEffect,useRef,useState} from 'react';
import {directorMutation} from '../auth/localSession';
import '../styles/shotRevisionAgent.css';

type Revision={id:string;lockedRenderId:string|null;baseCommit:string;runId:string|null;message:string|null;status:string|null;phase:string|null;summary:string|null;prNumber:number|null;commitSha:string|null;legacyRender?:boolean};
type Feedback={commitSha:string;checks:{name:string;status:string;conclusion:string}[]};
type Release={id?:string;commitSha?:string;state:string;ready:boolean;enabled?:boolean;diagnostics?:string|null};
type ReleasePreflight={admissionReady:boolean;commitSha:string;requiresBuildConsent:boolean;mode?:'DYNAMIC';runtimeCommit?:string};
type Render={renderId?:string;state:string;commitSha?:string;progress?:number;videoUrl?:string;artifactSha256?:string;reviewLocked?:boolean};
type Scene={enabled:boolean;revisions:Revision[]};
type Task={id:string;instruction:string;maxCalls:number;maxMicros:number;sourceRevisionId:string};
type Preview={token:string;baseCommit:string;expiresAt:string;maxCalls:number;maxMicros:number;permissions:string};
const correctionBudgets=[{label:'Quick · up to 5 calls',maxCalls:5,maxMicros:5000000},{label:'Standard · up to 7 calls',maxCalls:7,maxMicros:9000000},{label:'Complex · up to 10 calls',maxCalls:10,maxMicros:12000000}] as const;
const runs='/api/v1/control/development/runs';
async function read<T>(r:Response):Promise<T>{
 if(!r.ok){
  const reason=r.headers.get('X-MediaOS-Denial-Reason');
  const known=['CSRF_COOKIE_MISSING','CSRF_COOKIE_HEADER_MISMATCH','CSRF_VALIDATION_REJECTED','DIRECTOR_ACCESS_DENIED'];
  const body=await r.json().catch(()=>null);
  const releaseCodes=['RELEASE_CONSENT_AUDIT','RELEASE_DRAFT_CURRENT','RELEASE_COMMIT_IDENTITY','RELEASE_GITHUB_SOURCE','RELEASE_WORKER_PREFLIGHT','RELEASE_PRODUCTION_BUSY','RELEASE_PRODUCTION_EVIDENCE_UNAVAILABLE','RELEASE_ALREADY_ATTEMPTED','RELEASE_DYNAMIC_RUNTIME_NOT_READY','RELEASE_DYNAMIC_CANDIDATE_SCOPE'];
  const detail=reason&&known.includes(reason)?' ['+reason+']':releaseCodes.includes(body?.code)?' ['+body.code+']':'';
  throw Error('Request not confirmed (HTTP '+r.status+')'+detail+'. Refresh before trying again.');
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
 const [revisionId,setRevisionId]=useState<string|null>(null);
 const [budgetIndex,setBudgetIndex]=useState(0);
 const [scene,setScene]=useState<Scene>(),[message,setMessage]=useState(''),[pending,setPending]=useState<{task:Task;preview:Preview}|null>(null);
 const [busy,setBusy]=useState(false),[error,setError]=useState(''),[feedback,setFeedback]=useState<Feedback>();
 const [production,setProduction]=useState<{run:string;release:Release;render:Render}>();
 const mutating=useRef(false),reading=useRef<AbortController|null>(null);
 const refresh=useCallback(async()=>{
  if(reading.current)return;
  const controller=new AbortController();reading.current=controller;
  const timer=window.setTimeout(()=>controller.abort(),15000);
  try{
   const s=await fetch(base,{cache:'no-store',signal:controller.signal}).then(read<Scene>);
   if(reading.current===controller)setScene(s);
  }catch(e){if(reading.current===controller)setError(String(e));}
  finally{window.clearTimeout(timer);if(reading.current===controller)reading.current=null;}
 },[base]);
 useEffect(()=>{void refresh();return()=>{const r=reading.current;reading.current=null;r?.abort();};},[refresh]);
 const active=!!scene?.revisions.some(r=>r.status==='QUEUED'||r.status==='RUNNING');
 useEffect(()=>{if(!active||busy)return;const timer=window.setInterval(()=>void refresh(),5000);return()=>window.clearInterval(timer);},[active,busy,refresh]);
 const current=scene?.revisions.find(r=>r.id===revisionId);
 const selectedRun=current?.status==='READY'?current.runId:null;
 useEffect(()=>{
  if(!selectedRun)return;
  let alive=true;let controller:AbortController|undefined;
  const refreshProduction=async()=>{
   if(controller)return;
   controller=new AbortController();const timeout=window.setTimeout(()=>controller?.abort(),15000);
   try{
    const [release,render]=await Promise.all([
      fetch(runs+'/'+selectedRun+'/scene-release',{cache:'no-store',signal:controller.signal}).then(read<Release>),
      fetch(runs+'/'+selectedRun+'/scene-render',{cache:'no-store',signal:controller.signal}).then(read<Render>)]);
    if(alive){setProduction({run:selectedRun,release,render});void refresh();}
   }catch(e){if(alive)setError(String(e));}finally{window.clearTimeout(timeout);controller=undefined;}
  };
  void refreshProduction();const timer=window.setInterval(()=>void refreshProduction(),8000);
  return()=>{alive=false;controller?.abort();window.clearInterval(timer);};
 },[selectedRun,refresh]);
 const selectedProduction=production?.run===selectedRun?production:undefined;
 const editable=!!scene?.enabled&&(!current||!current.runId||current.status==='READY')&&!active&&!busy&&!disabled;
 async function prepareCorrection(){
  if(!editable||!message.trim())return;
  const instruction=message.trim(),budget=correctionBudgets[budgetIndex];
  // Reuse an unused revision; otherwise fork the selected exact draft automatically.
  let target=current;
  if(!target||target.runId){
   const created=await post<{id:string;legacyRender?:boolean}>(base,{parentRevisionId:current?.id??null});
   const updated=await fetch(base,{cache:'no-store'}).then(read<Scene>);
   target=updated.revisions.find(r=>r.id===created.id);
   if(!target||target.runId)throw Error('Editable revision not confirmed.');
   setScene(updated);setRevisionId(target.id);onRevision?.(created.legacyRender?target.id:null);onSelection?.(target.id,!!created.legacyRender);
   setFeedback(undefined);setProduction(undefined);
  }
  const task={id:crypto.randomUUID(),instruction,maxCalls:budget.maxCalls,maxMicros:budget.maxMicros,sourceRevisionId:target.id};
  const preview=await post<Preview>(runs+'/preview',task);
  if(preview.baseCommit!==target.baseCommit||preview.maxCalls!==task.maxCalls||preview.maxMicros!==task.maxMicros)throw Error('The pinned base or authorized budget changed.');
  setPending({task,preview});
 }
 async function perform(action:()=>Promise<void>){
  if(mutating.current||disabled)return;
  const old=reading.current;reading.current=null;old?.abort();
  mutating.current=true;setBusy(true);setError('');
  try{await action();}catch(e){await refresh();setError(String(e));setPending(null);}
  finally{mutating.current=false;setBusy(false);}
 }
 function choose(id:string|null,legacyRender=!!scene?.revisions.find(r=>r.id===id)?.legacyRender){setRevisionId(id);onRevision?.(legacyRender?id:null);onSelection?.(id,legacyRender);setPending(null);setMessage('');setFeedback(undefined);setProduction(undefined);}
 return <section className="shot-revision-panel" aria-label={shotKey+' Director Chat'}>
  <h3>{shotKey} · Director Chat</h3>
  <p>{locked?'The locked video stays unchanged. Create a separate visual revision.':'Create a separate visual revision.'} For EP0072 SHOT04, DeepSeek composes existing Premium 3D assets, animated links and labels as a bounded scene plan. Other SHOTs retain their reviewed-source workflow. Voice, cues and locked media stay unchanged.</p>
  {!scene&&!error&&<p role="status">Loading revisions…</p>}
  {error&&<p role="alert">{error}</p>}
  <button type="button" disabled={busy} onClick={()=>{setError('');void refresh();}}>Refresh revisions</button>
  {scene&&<>
   {!scene.enabled&&<p>Correction is unavailable. Check the pinned scene source and DeepSeek engineering gates. Native SHOTs also require episode writes and a Director-locked Script.</p>}
   <button type="button" disabled={!scene.enabled||busy||disabled||(!!current&&current.status!=='READY')} onClick={()=>void perform(async()=>{
    const result=await post<{id:string;legacyRender?:boolean}>(base,{parentRevisionId:current?.id??null});
    choose(result.id,!!result.legacyRender);
    if(selectedProduction?.release.state==='BUILD_FAILED'&&selectedProduction.release.diagnostics)setMessage('Repair the confirmed compiler failures from the selected revision. Keep unrelated scene and asset changes intact.');
    await refresh();
   })}>{current?'Continue from selected draft':'Create editable revision'}</button>
   <label>Visual revision <select value={revisionId??''} disabled={busy||disabled} onChange={e=>choose(e.target.value||null)}>
    <option value="">Original SHOT</option>{scene.revisions.map(r=><option key={r.id} value={r.id}>{r.id.slice(0,8)} · {r.status??'Editable'}</option>)}
   </select></label>
  </>}
  {scene&&scene.revisions.some(r=>r.runId&&r.id!==revisionId)&&
   <div className="shot-revision-messages" aria-label="Previous Director Chat messages">
    {scene.revisions.filter(r=>r.runId&&r.id!==revisionId).slice().reverse().map(r=>
     <div key={r.id}>
      <div className="shot-revision-message user"><span>Director</span><p>{r.message}</p></div>
      <div className="shot-revision-message agent"><span>DeepSeek</span><p>{r.status} · {r.phase}</p><p>{r.summary}</p>
       <button type="button" disabled={busy||disabled} onClick={()=>choose(r.id)}>Select revision {r.id.slice(0,8)}</button>
      </div>
     </div>)}
   </div>}
  {current&&<>
   <p>Pinned base: <code>{current.baseCommit}</code></p>
   {current.runId?<div className="shot-revision-messages" aria-live="polite">
    <div className="shot-revision-message user"><span>Director</span><p>{current.message}</p></div>
    <div className="shot-revision-message agent"><span>DeepSeek</span><p>{current.status} · {current.phase}</p><p>{current.summary}</p>
     {current.status==='READY'&&current.commitSha&&current.prNumber&&<p><a href={'https://github.com/stefanVasilev17/media-os/pull/'+current.prNumber} target="_blank" rel="noreferrer">Draft PR #{current.prNumber}</a> · <code>{current.commitSha}</code>. Draft only. Review the full exact commit before approving scene admission. Unreviewed code cannot render.</p>}
     {current.status==='READY'&&current.commitSha&&<button type="button" disabled={busy||disabled} onClick={()=>void perform(async()=>{
      const result=await fetch(runs+'/'+current.runId+'/feedback',{cache:'no-store'}).then(read<Feedback>);
      if(result.commitSha!==current.commitSha)throw Error('Build feedback does not match the selected commit.');
      setFeedback(result);
     })}>Read GitHub checks for this commit</button>}
     {feedback&&<ul>{feedback.checks.length===0?<li>No GitHub checks reported for this commit.</li>:feedback.checks.map((c,i)=><li key={i}>{c.name}: {c.conclusion||c.status}</li>)}</ul>}
     {current.status==='READY'&&current.runId&&current.commitSha&&selectedProduction&&<>
      <p>Worker release: {selectedProduction.release.state} · {selectedProduction.release.ready?'Exact source ready':'Not ready for rendering'}</p>
      {selectedProduction.release.state==='AWAITING_APPROVAL'&&selectedProduction.release.enabled&&
       <button type="button" disabled={busy||disabled} onClick={()=>void perform(async()=>{
        let preflight:ReleasePreflight;
        try{preflight=await fetch(runs+'/'+current.runId+'/scene-release?preflightCommit='+encodeURIComponent(current.commitSha!),{cache:'no-store'}).then(read<ReleasePreflight>);}
        catch(e){
         if(String(e).includes('RELEASE_PRODUCTION_BUSY')){
          const detail=await fetch(runs+'/'+current.runId+'/scene-release?blockers=true',{cache:'no-store'}).then(read<{blockers:{kind:string;state:string;count:number}[]}>).catch(()=>null);
          if(detail)throw Error('Production work remains protected: '+(detail.blockers.map(b=>b.kind+' '+b.state+' ('+b.count+')').join(', ')||'No current blockers; refresh before retrying.'));
         }
         throw e;
        }
        if(!preflight.admissionReady||preflight.commitSha!==current.commitSha)throw Error('Scene admission not confirmed.');
        if(preflight.mode==='DYNAMIC'&&!preflight.requiresBuildConsent){
         // This explicit Prepare click approves only the exact reviewed data receipt; no build or render.
         const release=await post<Release>(runs+'/'+current.runId+'/scene-release',{commitSha:current.commitSha,confirmDynamicScene:true});
         setProduction({run:current.runId!,release,render:selectedProduction.render});return;
        }
        if(!preflight.requiresBuildConsent)throw Error('Unknown release mode.');
        if(!window.confirm('I reviewed the entire exact commit '+current.commitSha+' and approve one paid Railway Worker build. There is no confirmed hard monetary cap.'))return;
        const release=await post<Release>(runs+'/'+current.runId+'/scene-release',{commitSha:current.commitSha,confirmReviewedBuild:true});
        setProduction({run:current.runId!,release,render:selectedProduction.render});
       })}>Prepare reviewed scene</button>}
      {selectedProduction.release.diagnostics&&<p role="status">{selectedProduction.release.diagnostics} — Continue from this draft for a bounded correction.</p>}
      {selectedProduction.release.ready&&selectedProduction.release.commitSha===current.commitSha&&selectedProduction.render.state==='NOT_QUEUED'&&
       <button type="button" disabled={busy||disabled} onClick={()=>void perform(async()=>{
        if(!window.confirm('Approve one paid CPU review render of '+shotKey+' at '+current.commitSha+'? The locked video remains unchanged.'))return;
        const render=await post<Render>(runs+'/'+current.runId+'/scene-render',{revisionId:current.id,commitSha:current.commitSha,confirmCpuRender:true});
        setProduction({run:current.runId!,release:selectedProduction.release,render});
       })}>Render SHOT</button>}
      {selectedProduction.render.state!=='NOT_QUEUED'&&selectedProduction.render.commitSha===current.commitSha&&<p>Review render: {selectedProduction.render.state} {selectedProduction.render.progress??0}%</p>}
      {selectedProduction.render.state==='SUCCEEDED'&&selectedProduction.render.commitSha===current.commitSha&&selectedProduction.render.videoUrl&&
       <video controls playsInline preload="metadata" style={{width:'100%'}} src={selectedProduction.render.videoUrl}/>}
      {selectedProduction.render.reviewLocked&&<p role="status">Visual revision LOCKED · original SHOT lock unchanged.</p>}
      {packageId==='9dac04aa-6177-4a24-8f82-3b76d9242c68'&&shotKey==='SHOT04'&&selectedProduction.render.state==='SUCCEEDED'&&selectedProduction.render.commitSha===current.commitSha&&selectedProduction.render.renderId&&selectedProduction.render.artifactSha256&&!selectedProduction.render.reviewLocked&&
       <button type="button" disabled={busy||disabled} onClick={()=>void perform(async()=>{
        if(!window.confirm('LOCK this exact reviewed MP4 as a separate immutable visual revision? Existing SHOT locks remain unchanged.'))return;
        const render=await post<Render>(runs+'/'+current.runId+'/scene-render',{revisionId:current.id,commitSha:current.commitSha,confirmVisualLock:true,lockRenderId:selectedProduction.render.renderId,artifactSha256:selectedProduction.render.artifactSha256});
        setProduction({run:current.runId!,release:selectedProduction.release,render});
       })}>LOCK visual revision</button>}
     </>}
     {current.status==='UNCERTAIN'&&<p>Reconcile the existing request before sending another paid correction.</p>}
    </div>
   </div>:null}
  </>}
  {scene&&(!current||!current.runId||current.status==='READY')&&<>
    <textarea rows={3} maxLength={12000} aria-label={shotKey+' visual correction'} placeholder="Describe the Three.js scene or Premium Asset changes." disabled={!editable} value={message} onChange={e=>{setMessage(e.target.value);setPending(null);}}/>
    <label>Correction budget <select aria-label="Correction budget" value={budgetIndex} disabled={!editable} onChange={e=>{setBudgetIndex(Number(e.target.value));setPending(null);}}>
     {correctionBudgets.map((b,i)=><option key={i} value={i}>{b.label} · max ${(b.maxMicros/1000000).toFixed(2)}</option>)}
    </select></label>
    <button type="button" disabled={!editable||!message.trim()||!!pending} onClick={()=>void perform(prepareCorrection)}>Prepare visual correction</button>
    {pending&&<><p>{pending.preview.permissions} Approval expires at {new Date(pending.preview.expiresAt).toLocaleTimeString()}.</p>
     <button type="button" disabled={!editable||pending.task.sourceRevisionId!==current?.id} onClick={()=>void perform(async()=>{
      await post(runs+'/start',{task:pending.task,token:pending.preview.token},pending.preview.maxMicros);
      setPending(null);setMessage('');await refresh();
     })}>Approve DeepSeek and draft commit · max ${(pending.preview.maxMicros/1e6).toFixed(2)}</button></>}
  </>}
 </section>;
}

