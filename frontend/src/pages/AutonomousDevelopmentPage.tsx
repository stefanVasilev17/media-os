import {useEffect,useState} from 'react';
import {ArrowLeft,ChevronRight,RefreshCw,Send} from 'lucide-react';
import type {GitHubFeedback} from '../api/controlCenterApi';
import '../styles/controlCenter.css';

type Input={id:string;instruction:string;maxCalls:number;maxMicros:number};
type Preview={token:string;expiresAt:string;runMinutes:number;maxCalls:number;maxMicros:number;baseCommit:string;permissions:string};
type Step={seq:number;role:string;state:string;dependencies:string[];handoff:string|null;maxMicros:number;chargedOrHeldMicros:number|null;reservationState:string|null};
type Run={id:string;instruction:string;state:string;phase:string;baseCommit:string;maxCalls:number;maxMicros:number;usedCalls:number;committedMicros:number;expiresAt:string;cancelRequested:boolean;summary:string|null;prNumber:number|null;commitSha:string|null;branch:string|null;files:string[];steps:Step[]};
type View={enabled:boolean;runs:Run[]};
const endpoint='/api/v1/control/development/runs';
async function req<T>(suffix='',body?:object,cap?:number):Promise<T>{
  const response=await fetch(endpoint+suffix,{method:body?'POST':'GET',cache:'no-store',headers:{...(body?{'Content-Type':'application/json'}:{}),...(cap===undefined?{}:{'X-MediaOS-AI-Max-Charge-Micros':String(cap)})},...(body?{body:JSON.stringify(body)}:{})});
  if(!response.ok)throw new Error('Request not confirmed (HTTP '+response.status+'). Refresh before another action.');
  return await response.json() as T;
}
const money=(micros:number)=>'$'+(micros/1000000).toFixed(4);
const phase=(value:string)=>value.toLowerCase().replaceAll('_',' ');
const active=(r:Run)=>r.state==='RUNNING'||r.state==='QUEUED';
export function AutonomousDevelopmentPage(){
  const [view,setView]=useState<View>();
  const [instruction,setInstruction]=useState('');
  const [calls,setCalls]=useState(5);
  const [dollars,setDollars]=useState('3.00');
  const [pending,setPending]=useState<{input:Input;preview:Preview}>();
  const [selected,setSelected]=useState<string>();
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState('');
  const [feedback,setFeedback]=useState<GitHubFeedback>();
  const [feedbackFor,setFeedbackFor]=useState<string>();
  async function refresh(){try{setView(await req<View>());}catch(e){setError((e as Error).message);}}
  useEffect(()=>{void refresh();const timer=window.setInterval(()=>void refresh(),5000);return()=>window.clearInterval(timer);},[]);
  const current=view?.runs.find(r=>r.id===selected)||view?.runs[0];
  const cap=Number(dollars)*1000000;
  async function preview(){
    setBusy(true);setError('');try{
      const input={id:crypto.randomUUID(),instruction:instruction.trim(),maxCalls:calls,maxMicros:Math.round(cap)};
      setPending({input,preview:await req<Preview>('/preview',input)});
    }catch(e){setError((e as Error).message);}finally{setBusy(false);}
  }
  async function start(){
    if(!pending)return;
    const {input,preview}=pending;setPending(undefined);setBusy(true);setError('');
    try{const run=await req<Run>('/start',{task:input,token:preview.token},preview.maxMicros);setSelected(run.id);setInstruction('');await refresh();}
    catch(e){setError((e as Error).message);await refresh();}finally{setBusy(false);}
  }
  async function cancel(id:string){
    setBusy(true);try{await req<Run>('/'+id+'/cancel',{});await refresh();}catch(e){setError((e as Error).message);}finally{setBusy(false);}
  }
  async function readFeedback(id:string){
    setBusy(true);setError('');try{setFeedback(await req<GitHubFeedback>('/'+id+'/feedback'));setFeedbackFor(id);}catch(e){setError((e as Error).message);}finally{setBusy(false);}
  }
  return <main className="media-os-page control-center autonomous-development">
    <header className="cc-heading"><a href="#/control"><ArrowLeft size={18}/> Control Center</a><h1>Development</h1><button onClick={()=>void refresh()} disabled={busy}><RefreshCw size={17}/> Refresh</button></header>
    {error&&<p role="alert" className="cc-error">{error}</p>}
    <section className="cc-main auto-compose"><h2>New engineering task</h2>
      <textarea aria-label="Engineering task" maxLength={12000} value={instruction} placeholder="What should MediaOS improve?" disabled={busy||!!pending} onChange={e=>setInstruction(e.target.value)}/>
      <details className="auto-limits"><summary>Task limits · {calls} AI calls · up to ${dollars}</summary>
        <label>Maximum AI operations <select value={calls} disabled={busy||!!pending} onChange={e=>setCalls(Number(e.target.value))}>{[3,4,5,6,7,8].map(n=><option key={n}>{n}</option>)}</select></label>
        <label>Maximum task cost (USD) <input type="number" min="0.31" max="12" step="0.01" value={dollars} disabled={busy||!!pending} onChange={e=>setDollars(e.target.value)}/></label>
        <p>One task authorization, 30 minutes. No monthly engineering ceiling. Do not enter credentials or private assets.</p>
      </details>
      <button disabled={busy||!!pending||!view?.enabled||!instruction.trim()||!Number.isFinite(cap)||cap<1||cap>Math.min(12000000,calls*1417321)} onClick={()=>void preview()}><Send size={18}/> Preview task</button>
      {view&&!view.enabled&&<p>Autonomous mode is unavailable. Existing manual tasks remain accessible.</p>}
      {pending&&<section className="cc-approval auto-approval"><h3>Authorize this task</h3><p>Up to {pending.preview.maxCalls} AI operations · maximum {money(pending.preview.maxMicros)} · {pending.preview.runMinutes} minutes</p>
        <p>{pending.preview.permissions}</p><p>Source commit <code>{pending.preview.baseCommit}</code></p>
        <button disabled={busy} onClick={()=>setPending(undefined)}>Cancel</button><button disabled={busy} onClick={()=>void start()}>Authorize task and start</button>
      </section>}
    </section>
    {view&&view.runs.length>0&&<section className="cc-main auto-history"><h2>Tasks</h2>
      <div className="auto-runs">{view.runs.map(r=><button key={r.id} className={current?.id===r.id?'auto-selected':''} onClick={()=>{setSelected(r.id);setFeedback(undefined);}}>
        <span>{r.instruction.slice(0,125)}</span><small>{r.state}</small><ChevronRight size={16}/></button>)}</div>
    </section>}
    {current&&<section className="cc-main auto-result"><h2>Task result</h2><p className="cc-message director">{current.instruction}</p>
      <div className="auto-status"><strong>{current.state==='READY'?'Draft PR ready for your review':phase(current.phase)}</strong><small>{current.state} · {current.usedCalls}/{current.maxCalls} operations</small></div>
      <p>Recorded charge: {money(current.steps.filter(s=>s.reservationState==='SETTLED').reduce((n,s)=>n+(s.chargedOrHeldMicros||0),0))} · held: {money(current.steps.filter(s=>s.reservationState==='UNCERTAIN'||s.reservationState==='RESERVED').reduce((n,s)=>n+(s.chargedOrHeldMicros||0),0))}</p>
      {active(current)&&<><p>MediaOS continues on the server when this page is closed.</p><button disabled={busy||current.cancelRequested} onClick={()=>void cancel(current.id)}>{current.cancelRequested?'Stopping after current operation':'Stop further operations'}</button></>}
      <details open={current.state!=='READY'}><summary>Agent activity ({current.steps.length})</summary>
        <ol className="auto-steps">{current.steps.map(s=><li key={s.seq}><span>{phase(s.role)}</span><small>{s.state}{s.dependencies.length?` · depends on ${s.dependencies.map(phase).join(', ')}`:''}</small>{s.handoff&&<p className="auto-handoff">Saved handoff: {s.handoff}</p>}</li>)}</ol>
      </details>
      {current.summary&&<p className="auto-summary">{current.summary}</p>}
      {!!current.files.length&&<details><summary>Changed files ({current.files.length})</summary><ul>{current.files.map(p=><li key={p}><code>{p}</code></li>)}</ul></details>}
      {current.prNumber&&<><a className="auto-pr" target="_blank" rel="noreferrer" href={'https://github.com/stefanVasilev17/media-os/pull/'+current.prNumber}>Open draft PR #{current.prNumber} <ChevronRight size={18}/></a>
        <p>AI review is advisory. Build, tests, protected integration and production release still require explicit approval.</p>
        <button disabled={busy||current.state!=='READY'} onClick={()=>void readFeedback(current.id)}>Refresh build & Railway feedback</button></>}
      {feedback&&feedbackFor===current.id&&<section><h3>Verified feedback</h3>{feedback.checks.length?feedback.checks.map((c,i)=><p key={i}>{c.name}: {c.status} {c.conclusion}</p>):<p>No recorded build checks.</p>}{feedback.railway?.length?feedback.railway.map((d,i)=><p key={i}>{d.service}: {d.state} <a href={d.detailsUrl} target="_blank" rel="noreferrer">Details</a></p>):<p>No Railway deployment status for this commit.</p>}</section>}
      {current.state==='UNCERTAIN'&&<p>Do not repeat this task automatically. Inspect recorded calls and any existing draft.</p>}
    </section>}
    <a className="auto-pr" href="#/control/development?agent=development&manual=1">Individual agents & previous tasks <ChevronRight size={18}/></a>
  </main>;
}
