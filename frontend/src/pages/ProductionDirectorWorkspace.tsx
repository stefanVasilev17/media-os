import {useEffect,useRef,useState} from 'react';
import {ArrowLeft,RefreshCw,Send,ShieldCheck} from 'lucide-react';
import {controlCenterApi,controlRoute,type ControlTask,type DelegationPlan,type PaidPreview,type ToolPreview} from '../api/controlCenterApi';
import {directorWorkspaceRoute,nextSpecialist,validPaidPreview,readDirectorSession,type DirectorSession} from '../lib/productionDirectorFlow';
import '../styles/controlCenter.css';

type Approval={kind:'plan';root:string;value:DelegationPlan}|{kind:'paid';task:string;action:'start'|'continue';value:PaidPreview}|{kind:'tool';task:string;value:ToolPreview};
const label=(s:string)=>s.replaceAll('-',' ').replace(/\b\w/g,c=>c.toUpperCase());
const errorText=(e:unknown)=>e instanceof Error?e.message:String(e);

export function ProductionDirectorWorkspace({episodeId,taskId,embedded=false}:{episodeId:string;taskId?:string;embedded?:boolean}){
  const Container=embedded?'section':'main';
  const [history,setHistory]=useState<ControlTask[]>([]);
  const [session,setSession]=useState<DirectorSession>();
  const [configured,setConfigured]=useState(false);
  const [loaded,setLoaded]=useState(false);
  const [instruction,setInstruction]=useState('');
  const [approval,setApproval]=useState<Approval>();
  const [error,setError]=useState('');
  const [busy,setBusy]=useState(false);
  const [fresh,setFresh]=useState(false);
  const requestId=useRef<string>(crypto.randomUUID());
  const lock=useRef(false);
  const active=useRef(true);
  const selected=useRef(taskId);
  async function reload(id=selected.current){
    setFresh(false);
    const list=await controlCenterApi.view(episodeId,'director');
    const detail=id?await readDirectorSession(episodeId,id):undefined;
    if(!active.current)return;
    setHistory(list.tasks.filter(t=>t.agent==='director'&&!t.parentTaskId));
    setConfigured(list.providerConfigured);setSession(detail);setLoaded(true);setFresh(true);
    return detail;
  }
  async function perform(work:()=>Promise<void>){
    if(lock.current)return;
    lock.current=true;setBusy(true);setError('');
    try{await work();}catch(e){if(active.current){setError(errorText(e)+' Check the saved task before taking another action. No automatic retry.');setApproval(undefined);setFresh(false);}}
    finally{lock.current=false;if(active.current)setBusy(false);}
  }
  useEffect(()=>{
    active.current=true;
    void perform(async()=>{await reload();});
    return ()=>{active.current=false;};
  },[]);
  const current=session;
  const next=current?nextSpecialist(current.children):undefined;
  const completed=current?.children.filter(c=>c.task.state==='COMPLETE').length||0;
  const pendingRoot=current?.root.state==='QUEUED'&&current.children.length===0;
  const completeRoot=current?.root.state==='COMPLETE'&&current.children.length===0;
  const rootTools=current?.children.length===0&&current.root.state==='WAITING_TOOLS';
  const actionable=rootTools&&current?{task:current.root,view:current.view}:next;
  const ready=fresh&&!busy&&!approval;
  function select(id?:string){window.location.hash=directorWorkspaceRoute(episodeId,id);}
  async function previewPlan(root:ControlTask,mode:'LOCAL_RULES'|'MODEL_RESULT'){
    const value=await controlCenterApi.delegation(episodeId,root.id,mode) as DelegationPlan;
    if(!value.token||!value.assignments?.length)throw new Error('No confirmed specialist plan.');
    setApproval({kind:'plan',root:root.id,value});
  }
  async function send(){
    const text=instruction.trim();if(!text||!ready)return;
    await perform(async()=>{
      const task=await controlCenterApi.enqueue(episodeId,'director',text,requestId.current);
      if(!active.current)return;
      // Preserve the saved identity in the URL so reload never repeats the intake.
      selected.current=task.id;window.history.replaceState(null,'',directorWorkspaceRoute(episodeId,task.id));
      requestId.current=crypto.randomUUID();setInstruction('');
      await reload(task.id);
      await previewPlan(task,'LOCAL_RULES');
    });
  }
  async function paid(task:string,action:'start'|'continue'){
    const value=await controlCenterApi.action<PaidPreview>(episodeId,task,'preview-'+action);
    if(!validPaidPreview(value))throw new Error('Missing, invalid or expired cost authorization.');
    setApproval({kind:'paid',task,action,value});
  }
  async function approve(){
    if(!approval||!fresh)return;
    const a=approval;setApproval(undefined);
    await perform(async()=>{
      setFresh(false);
      let updated:DirectorSession|undefined;
      try{
        if(a.kind==='plan')await controlCenterApi.delegation(episodeId,a.root,a.value.mode,a.value.token);
        else if(a.kind==='paid'){
          if(!validPaidPreview(a.value))throw new Error('Cost authorization expired. Prepare a new preview.');
          await controlCenterApi.action(episodeId,a.task,a.action,undefined,a.value.token,a.value.maxChargeMicros);
        }else await controlCenterApi.action(episodeId,a.task,'execute-tool',a.value.callId,a.value.token);
      }finally{updated=await reload();}
      // Only a successful operation can advance to a new cost-free preview.
      // Never dispatch the next paid call in this callback.
      if(updated?.view.providerConfigured){
        if(a.kind==='paid'&&a.task===updated.root.id&&updated.root.state==='COMPLETE'&&!updated.children.length){
          await previewPlan(updated.root,'MODEL_RESULT');
        }else{
          const stage=nextSpecialist(updated.children);
          if(stage?.task.state==='QUEUED')await paid(stage.task.id,'start');
        }
      }
    });
  }
  return <Container className="media-os-page control-center production-director-workspace autonomous-development">
    <header className="cc-heading"><a href="#/control"><ArrowLeft size={17}/> Control Center</a><h1>Video Director</h1><button disabled={busy} onClick={()=>void perform(async()=>{setApproval(undefined);await reload();})}><RefreshCw size={17}/> Refresh</button></header>
    <div className="cc-status"><ShieldCheck size={18}/>{configured?'AI route configured · approve each paid operation':'AI route unavailable for this episode · planning and saved results remain available'}</div>
    {error&&<p role="alert" className="cc-error">{error}</p>}
    <section className="cc-main auto-compose">
      <h2>Director chat</h2>
      <form className="cc-compose" onSubmit={e=>{e.preventDefault();void send();}}>
        <textarea aria-label="Director instruction" placeholder="Describe the new video, learning goals and technical topic…" value={instruction} maxLength={12000} disabled={busy} onChange={e=>{setInstruction(e.target.value);requestId.current=crypto.randomUUID();}}/>
        <button disabled={!loaded||!ready||!instruction.trim()}><Send size={17}/> Plan video</button>
      </form>
      <p className="production-director-muted">One command prepares a dependency-ordered production plan. You approve the costs and review drafts here; no agent chat switching is required.</p>
      {history.length>0&&<details><summary>Saved Director tasks ({history.length})</summary><div className="auto-runs">{history.map(t=><button type="button" className={current?.root.id===t.id?'auto-selected':''} key={t.id} disabled={busy} onClick={()=>select(t.id)}>{t.instruction}<small>{t.state}</small></button>)}</div></details>}
    </section>
    {current&&<section className="cc-main auto-result">
      <h2>Current production plan</h2><div className="cc-message director"><small>You</small><p>{current.root.instruction}</p></div>
      {current.children.length===0&&<>
        {pendingRoot&&<div className="production-director-actions"><button disabled={!ready} onClick={()=>void perform(()=>previewPlan(current.root,'LOCAL_RULES'))}>Review standard video plan</button><button disabled={!ready||!configured} onClick={()=>void perform(()=>paid(current.root.id,'start'))}>Let AI choose specialists</button></div>}
        {completeRoot&&<button disabled={!ready} onClick={()=>void perform(()=>previewPlan(current.root,'MODEL_RESULT'))}>Review AI delegation</button>}
        {current.view.messages.filter(m=>m.role==='AGENT').map(m=><div key={m.id} className="cc-message agent"><small>Director AI</small><p>{m.content}</p></div>)}
        {!pendingRoot&&!completeRoot&&!rootTools&&<p>Director task: {current.root.state}. Refresh to inspect the saved outcome; do not retry an uncertain call.</p>}
      </>}
      {current.children.length>0&&<>
        <div className="production-director-progress"><strong>{completed} / {current.children.length} specialists complete</strong><progress value={completed} max={current.children.length} aria-label="Specialist progress"/></div>
        {current.children.map(({task,view})=><article className="production-director-stage" key={task.id}>
          <div className="production-director-stage-head"><strong>{label(task.agent)}</strong><span>{task.state}</span></div>
          <p>{task.instruction}</p>
          {!!view.prerequisites?.length&&<small>Requires: {view.prerequisites.map(p=>label(p.agent)+' ('+p.state+')').join(', ')}</small>}
          {view.messages.filter(m=>m.role==='AGENT').map(m=><details key={m.id}><summary>Specialist result</summary><pre>{m.content}</pre></details>)}
          {view.artifacts.map(a=><details key={a.call_id}><summary>Draft: {a.title}</summary><pre>{a.content}</pre></details>)}
        </article>)}
        {completed===current.children.length?<p role="status">All specialist planning responses saved. Review the combined draft results. Native episode locks, voice and rendering still require their existing approval flows.</p>:!next&&<p role="status">Execution paused: an earlier stage is unresolved, blocked or in flight. Refresh its saved status; no automatic retry.</p>}
      </>}
      {actionable&&<section className="production-director-next"><h3>Next: {label(actionable.task.agent)}</h3>
        {actionable.task.state==='QUEUED'&&<button disabled={!ready||!configured} onClick={()=>void perform(()=>paid(actionable.task.id,'start'))}>Preview next AI call</button>}
        {actionable.task.state==='WAITING_TOOLS'&&<>{actionable.view.pendingTools.map(tool=><div key={tool.id}><p>{tool.name}</p><pre>{tool.arguments}</pre><button disabled={!ready||!configured} onClick={()=>void perform(async()=>setApproval({kind:'tool',task:actionable.task.id,value:await controlCenterApi.action<ToolPreview>(episodeId,actionable.task.id,'preview-tool',tool.id)}))}>Review tool action</button></div>)}{actionable.view.pendingTools.length===0&&<button disabled={!ready||!configured} onClick={()=>void perform(()=>paid(actionable.task.id,'continue'))}>Preview continuation</button>}</>}
      </section>}
    </section>}
    {approval&&<section className="cc-approval" aria-label="Director approval"><h2>{approval.kind==='plan'?'Review specialist plan':approval.kind==='paid'?'Confirm AI spending':'Confirm tool action'}</h2>
      {approval.kind==='plan'?<><p>No AI charge for creating these tasks.</p><ol>{approval.value.assignments.map(a=><li key={a.agent}><strong>{label(a.agent)}</strong> — {a.instruction}{a.dependsOn?.length?<small> Requires {a.dependsOn.map(label).join(', ')}</small>:null}</li>)}</ol></>:approval.kind==='paid'?<p>{approval.value.model} · maximum USD {(approval.value.maxChargeMicros/1000000).toFixed(6)} · {approval.value.maxOutputTokens} output tokens</p>:<><p>{approval.value.tool} · {approval.value.writesDraft?'Unapproved draft write':'Read only'}</p><pre>{approval.value.arguments}</pre></>}
      <button disabled={busy} onClick={()=>setApproval(undefined)}>Cancel</button><button disabled={busy||!fresh} onClick={()=>void approve()}>{approval.kind==='plan'?'Create specialist tasks':'Authorize once'}</button>
    </section>}
    <div className="production-director-actions"><a href={'#/episodes/'+episodeId+'/prepare'}>Native research, script and scene review</a><a href={controlRoute(episodeId,'director',current?.root.id)}>Manual agent workspace</a></div>
  </Container>;
}
