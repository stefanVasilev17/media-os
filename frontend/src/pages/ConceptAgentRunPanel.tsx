import { useEffect, useRef, useState } from 'react';
import { DirectorCorrectionHistory } from './DirectorCorrectionHistory';

const operations = ['GENERATE_CONCEPTS','REVIEW_CONCEPTS','REVISE_CONCEPTS','REEVALUATE_CONCEPTS'] as const;
type Operation = typeof operations[number];
type Task = { requestId:string; batchId:string; operation:Operation; status:string;
  version:number; failure:string|null; contractValidated:boolean; resultConflict:boolean;
  executionRequired?:boolean; executionClaimed?:boolean; resultAuthorized?:boolean };
type Result = { requestId:string; payload?:{ topic:string; concepts:Record<string,unknown>[] };
  recommendation?:string; [key:string]:unknown };
type Props<T> = { request:<R>(path:string,body?:unknown)=>Promise<R>; onImported:(draft:T)=>Promise<void> };

export async function agentOperationRequestId(batch:string, operation:Operation):Promise<string> {
  const digest = new Uint8Array(await crypto.subtle.digest('SHA-256',
    new TextEncoder().encode('mediaos:agent-request:v1:'+batch+':'+operation))).slice(0,16);
  digest[6]=(digest[6]&15)|128;
  digest[8]=(digest[8]&63)|128;
  const h=Array.from(digest,b=>b.toString(16).padStart(2,'0')).join('');
  return h.slice(0,8)+'-'+h.slice(8,12)+'-'+h.slice(12,16)+'-'+h.slice(16,20)+'-'+h.slice(20);
}

export function ConceptAgentRunPanel<T>({request,onImported}:Props<T>) {
  const [available,setAvailable]=useState(false),[runs,setRuns]=useState<string[]>([]),[run,setRun]=useState('');
  const [topic,setTopic]=useState(''),[tasks,setTasks]=useState<Task[]>([]),[result,setResult]=useState<Result|null>(null);
  const [busy,setBusy]=useState(false),[error,setError]=useState(''),[message,setMessage]=useState('');
  const [loadedRun,setLoadedRun]=useState('');
  const busyRef=useRef(false), currentRun=useRef('');
  const path=(id:string)=>'/'+id+'/agent-tasks';
  function select(id:string) {
    currentRun.current=id;setRun(id);setLoadedRun('');setTasks([]);setTopic('');setResult(null);setMessage('');setError('');
  }
  useEffect(()=>{
    let cancelled=false;
    void request<string[]>('/agent-runs').then(ids=>{
      if(cancelled)return;
      setAvailable(true);setRuns(ids);select(ids[0]??crypto.randomUUID());
    }).catch(()=>{if(!cancelled)setAvailable(false);});
    return ()=>{cancelled=true;};
  },[request]);

  const hasActiveTask=tasks.some(v=>!['CONTRACT_VALIDATED','BLOCKED','FAILED','CANCELLED'].includes(v.status));
  useEffect(()=>{
    if(!available||!run)return;
    let cancelled=false,inFlight=false;
    async function poll() {
      if(cancelled||inFlight||busyRef.current)return;
      inFlight=true;
      try{
        const values=await request<Task[]>(path(run));
        if(!cancelled&&!busyRef.current&&currentRun.current===run) {
          setTasks(values);setLoadedRun(run);
        }
      }catch{ /* Explicit refresh surfaces failures; do not loop aggressively. */ }
      finally{inFlight=false;}
    }
    void poll();
    const timer=hasActiveTask?window.setInterval(()=>void poll(),5000):undefined;
    return ()=>{cancelled=true;if(timer!==undefined)window.clearInterval(timer);};
  },[available,run,request,hasActiveTask]);

  async function perform(action:()=>Promise<void>) {
    if(busyRef.current)return;
    busyRef.current=true;setBusy(true);setError('');setMessage('');
    try{await action();}catch(e){setError(String(e));}finally{busyRef.current=false;setBusy(false);}
  }
  async function refresh(id:string) {
    const values=await request<Task[]>(path(id));
    if(currentRun.current===id){setTasks(values);setLoadedRun(id);}
    setRuns(await request<string[]>('/agent-runs'));
  }
  const taskFor=(operation:Operation)=>tasks.find(t=>t.operation===operation);
  const valid=(t:Task|undefined)=>!!t?.contractValidated&&!t.resultConflict;
  const next=operations.findIndex(op=>!taskFor(op));
  const nextOperation=next>=0?operations[next]:null;
  const ready=loadedRun===run&&!!nextOperation&&operations.slice(0,next).every(op=>valid(taskFor(op)));
  async function dispatch(operation:Operation) {
    const id=run;
    const requestId=await agentOperationRequestId(id,operation);
    await request<Task>(path(id),{requestId,operation,confirmDispatch:true,
      topic:operation==='GENERATE_CONCEPTS'?topic.trim():null});
    await refresh(id);
    setMessage('Director request recorded. Agent result will be verified by MediaOS.');
  }
  async function preview(task:Task) {
    const value=await request<Result>(path(run)+'/'+task.requestId+'/result');
    if(value.requestId!==task.requestId)throw new Error('Result identity changed.');
    setResult(value);
  }
  const source=taskFor('REVISE_CONCEPTS'),qa=taskFor('REEVALUATE_CONCEPTS');
  const finalPass=valid(source)&&valid(qa)&&result?.requestId===qa?.requestId&&result?.recommendation==='PASS_ADVISORY';
  async function importDraft() {
    if(!source||!qa||!finalPass)return;
    const draft=await request<T>(path(run)+'/import',{sourceRequestId:source.requestId,
      qaRequestId:qa.requestId,confirmImport:true});
    await onImported(draft);
    setMessage('Verified draft imported. Select a concept and review before Director approval.');
  }
  if(!available)return null;
  return <section aria-label="Agent concept workflow">
    <h2>Agent-assisted concept workflow</h2>
    <p>Each operation requires your explicit request. MediaOS stages the private input, verifies the returned artifact and keeps the existing episode approval separate.</p>
    <button disabled={busy} onClick={()=>select(crypto.randomUUID())}>New agent run</button>
    <label>Saved agent run<select value={runs.includes(run)?run:''} disabled={busy} onChange={e=>{if(e.target.value)select(e.target.value);}}>
      <option value="">New run</option>{runs.map(id=><option key={id} value={id}>{id}</option>)}
    </select></label>
    <button disabled={busy||!run} onClick={()=>void perform(()=>refresh(run))}>Refresh task status</button>
    {tasks.length===0&&<label>Topic<input value={topic} maxLength={260} disabled={busy}
      onChange={e=>setTopic(e.target.value)}/></label>}
    {operations.map(op=>{
      const task=taskFor(op);
      return <article key={op}><strong>{op}</strong><p>{task?task.status+(task.resultConflict?' · RESULT CONFLICT':'')+(task.failure?' · '+task.failure:''):'Not requested'}</p>
        {task?.executionRequired&&<p>Work execution: {task.resultAuthorized?'Result digest authorized':task.executionClaimed?'Claim recorded — awaiting result':'Awaiting execution claim'}. {task.status==='UNKNOWN'?'Recovery only; do not generate again.':''}</p>}
        {task&&valid(task)&&<button disabled={busy} onClick={()=>void perform(()=>preview(task))}>Review verified result</button>}
      </article>;
    })}
    {nextOperation&&<button disabled={busy||!ready||!run||(next===0&&topic.trim().length<3)}
      onClick={()=>void perform(()=>dispatch(nextOperation))}>Confirm &amp; request {nextOperation}</button>}
    {result&&<div><h3>Verified artifact preview</h3>
      {result.recommendation&&<p>Independent QA: {result.recommendation} (advisory, not Director approval)</p>}
      {Array.isArray(result.payload?.concepts)&&<div className="concept-grid">{result.payload.concepts.map((c,i)=><article key={i}>
        <h3>{String(c.title??'Concept')}</h3><p>{String(c.hook??'')}</p><p>{String(c.architecturalConflict??'')}</p>
      </article>)}</div>}
      <details><summary>Full verified artifact</summary><pre>{JSON.stringify(result,null,2)}</pre></details>
    </div>}
    {run&&<DirectorCorrectionHistory batchId={run} request={request}
      eligible={loadedRun===run&&tasks.length===4&&operations.every(op=>taskFor(op)?.status==='CONTRACT_VALIDATED'&&valid(taskFor(op)))}
      snapshot={JSON.stringify(tasks.map(t=>[t.requestId,t.version,t.status,t.contractValidated,t.resultConflict]))}/>}
    {valid(source)&&valid(qa)&&<p>Final pilot import requires a current PASS_ADVISORY reevaluation. Review the final QA artifact first.</p>}
    <button disabled={busy||!finalPass} onClick={()=>void perform(importDraft)}>Import verified draft into Concept Studio</button>
    {error&&<p role="alert">{error}</p>}{message&&<p role="status">{message}</p>}
  </section>;
}
