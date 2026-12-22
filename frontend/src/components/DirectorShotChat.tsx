import {useCallback,useEffect,useRef,useState} from 'react';
import {directorMutation} from '../auth/localSession';
import '../styles/shotRevisionAgent.css';

type Revision={id:string;lockedRenderId:string|null;baseCommit:string;runId:string|null;message:string|null;status:string|null;phase:string|null;summary:string|null;prNumber:number|null;commitSha:string|null;legacyRender?:boolean};
type Feedback={commitSha:string;checks:{name:string;status:string;conclusion:string}[]};
type Scene={enabled:boolean;revisions:Revision[]};
type Task={id:string;instruction:string;maxCalls:number;maxMicros:number;sourceRevisionId:string};
type Preview={token:string;baseCommit:string;expiresAt:string;maxCalls:number;maxMicros:number;permissions:string};
const correctionBudgets=[{label:'Quick · up to 5 calls',maxCalls:5,maxMicros:5000000},{label:'Standard · up to 7 calls',maxCalls:7,maxMicros:9000000},{label:'Complex · up to 10 calls',maxCalls:10,maxMicros:12000000}] as const;
const runs='/api/v1/control/development/runs';
async function read<T>(r:Response):Promise<T>{
 if(!r.ok)throw Error('Request not confirmed (HTTP '+r.status+'). Refresh before trying again.');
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
 const [budgetIndex,setBudgetIndex]=useState(1);
 const [scene,setScene]=useState<Scene>(),[message,setMessage]=useState(''),[pending,setPending]=useState<{task:Task;preview:Preview}|null>(null);
 const [busy,setBusy]=useState(false),[error,setError]=useState(''),[feedback,setFeedback]=useState<Feedback>();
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
 const editable=!!scene?.enabled&&!!current&&!current.runId&&!busy&&!disabled;
 async function perform(action:()=>Promise<void>){
  if(mutating.current||disabled)return;
  const old=reading.current;reading.current=null;old?.abort();
  mutating.current=true;setBusy(true);setError('');
  try{await action();}catch(e){await refresh();setError(String(e));setPending(null);}
  finally{mutating.current=false;setBusy(false);}
 }
 function choose(id:string|null,legacyRender=!!scene?.revisions.find(r=>r.id===id)?.legacyRender){setRevisionId(id);onRevision?.(legacyRender?id:null);onSelection?.(id,legacyRender);setPending(null);setMessage('');setFeedback(undefined);}
 return <section className="shot-revision-panel" aria-label={shotKey+' Director Chat'}>
  <h3>{shotKey} · Director Chat</h3>
  <p>{locked?'The locked video stays unchanged. Create a separate visual revision.':'Create a separate visual revision.'} DeepSeek can draft multi-file Three.js scene changes and reuse or author Premium Asset code. Voice, cues, and locked media stay unchanged. This step does not build, test, deploy, or render the draft.</p>
  {!scene&&!error&&<p role="status">Loading revisions…</p>}
  {error&&<p role="alert">{error}</p>}
  <button type="button" disabled={busy} onClick={()=>{setError('');void refresh();}}>Refresh revisions</button>
  {scene&&<>
   {!scene.enabled&&<p>Correction is unavailable. Check the pinned scene source and DeepSeek engineering gates. Native SHOTs also require episode writes and a Director-locked Script.</p>}
   <button type="button" disabled={!scene.enabled||busy||disabled||(!!current&&current.status!=='READY')} onClick={()=>void perform(async()=>{
    const result=await post<{id:string;legacyRender?:boolean}>(base,{parentRevisionId:current?.id??null});
    choose(result.id,!!result.legacyRender);await refresh();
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
     {current.status==='READY'&&current.commitSha&&current.prNumber&&<p><a href={'https://github.com/stefanVasilev17/media-os/pull/'+current.prNumber} target="_blank" rel="noreferrer">Draft PR #{current.prNumber}</a> · <code>{current.commitSha}</code>. Draft only. Review the full exact commit before approving a Worker release. Unreviewed code cannot render.</p>}
     {current.status==='READY'&&current.commitSha&&<button type="button" disabled={busy||disabled} onClick={()=>void perform(async()=>{
      const result=await fetch(runs+'/'+current.runId+'/feedback',{cache:'no-store'}).then(read<Feedback>);
      if(result.commitSha!==current.commitSha)throw Error('Build feedback does not match the selected commit.');
      setFeedback(result);
     })}>Read GitHub checks for this commit</button>}
     {feedback&&<ul>{feedback.checks.length===0?<li>No GitHub checks reported for this commit.</li>:feedback.checks.map((c,i)=><li key={i}>{c.name}: {c.conclusion||c.status}</li>)}</ul>}
     {current.status==='UNCERTAIN'&&<p>Reconcile the existing request before sending another paid correction.</p>}
    </div>
   </div>:<>
    <textarea rows={3} maxLength={12000} aria-label={shotKey+' visual correction'} placeholder="Describe the Three.js scene or Premium Asset changes." disabled={!editable} value={message} onChange={e=>{setMessage(e.target.value);setPending(null);}}/>
    <label>Correction budget <select aria-label="Correction budget" value={budgetIndex} disabled={!editable} onChange={e=>{setBudgetIndex(Number(e.target.value));setPending(null);}}>
     {correctionBudgets.map((b,i)=><option key={i} value={i}>{b.label} · max ${(b.maxMicros/1000000).toFixed(2)}</option>)}
    </select></label>
    <button type="button" disabled={!editable||!message.trim()} onClick={()=>void perform(async()=>{
     const budget=correctionBudgets[budgetIndex];
     const task={id:crypto.randomUUID(),instruction:message.trim(),maxCalls:budget.maxCalls,maxMicros:budget.maxMicros,sourceRevisionId:current.id};
     const preview=await post<Preview>(runs+'/preview',task);if(preview.baseCommit!==current.baseCommit||preview.maxCalls!==task.maxCalls||preview.maxMicros!==task.maxMicros)throw Error('The pinned base or authorized budget changed.');
     setPending({task,preview});
    })}>Preview DeepSeek correction</button>
    {pending&&<><p>{pending.preview.permissions} Approval expires at {new Date(pending.preview.expiresAt).toLocaleTimeString()}.</p>
     <button type="button" disabled={!editable||pending.task.sourceRevisionId!==current.id} onClick={()=>void perform(async()=>{
      await post(runs+'/start',{task:pending.task,token:pending.preview.token},pending.preview.maxMicros);
      setPending(null);setMessage('');await refresh();
     })}>Approve DeepSeek and draft commit · max ${(pending.preview.maxMicros/1e6).toFixed(2)}</button></>}
   </>}
  </>}
 </section>;
}

