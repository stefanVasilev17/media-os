import {useEffect,useState} from 'react';
import {ArrowLeft,ChevronRight,RefreshCw,Send} from 'lucide-react';
import {directorMutation} from '../auth/localSession';
import type {GitHubFeedback} from '../api/controlCenterApi';
import '../styles/controlCenter.css';
import {DirectorShotChat} from '../components/DirectorShotChat';
import type {StudioSceneProposal} from '../components/universalSceneChatMode.mjs';

type Input={id:string;instruction:string;maxCalls:number;maxMicros:number};
type Preview={token:string;expiresAt:string;runMinutes:number;maxCalls:number;maxMicros:number;baseCommit:string;permissions:string};
type Step={seq:number;role:string;state:string;maxMicros:number;chargedOrHeldMicros:number|null;reservationState:string|null;tools?:string[];sceneEditProposal?:StudioSceneProposal|null};
type Verification={state:string;deploymentId:string|null;maven:string|null;frontend:string|null;provider?:string};
type Release={round:number;state:string;commitSha:string;prNumber:number;branch:string;deploymentId:string|null;previousDeploymentId:string|null;diagnostics:string|null};
type Run={releases:Release[];productionTask:boolean;id:string;instruction:string;state:string;phase:string;baseCommit:string;maxCalls:number;maxMicros:number;usedCalls:number;committedMicros:number;expiresAt:string;cancelRequested:boolean;summary:string|null;prNumber:number|null;commitSha:string|null;branch:string|null;files:string[];steps:Step[];verification?:Verification};
type View={enabled:boolean;runs:Run[]};
const endpoint='/api/v1/control/development/runs';
const studioPrefix='[MEDIAOS_STUDIO_V1]\n';
const isStudio=(r:Run)=>r.instruction.startsWith(studioPrefix);
const displayInstruction=(r:Run)=>isStudio(r)?r.instruction.slice(studioPrefix.length):r.instruction;
async function req<T>(suffix='',body?:object,cap?:number):Promise<T>{
  const response=body?await directorMutation(endpoint+suffix,{method:'POST',cache:'no-store',headers:{'Content-Type':'application/json',...(cap===undefined?{}:{'X-MediaOS-AI-Max-Charge-Micros':String(cap)})},body:JSON.stringify(body)}):await fetch(endpoint+suffix,{cache:'no-store'});
  if(!response.ok)throw new Error('Request not confirmed (HTTP '+response.status+'). Refresh before another action.');
  return await response.json() as T;
}
const money=(micros:number)=>'$'+(micros/1000000).toFixed(4);
const phase=(value:string)=>value.toLowerCase().replaceAll('_',' ');
const releaseEligible=(r:Run,d:Release,enabled:boolean,now=Date.now())=>enabled&&r.state==='READY'&&!r.cancelRequested&&d.state==='AWAITING_APPROVAL'&&d.commitSha===r.commitSha&&Date.parse(r.expiresAt)>now;
export {releaseEligible};
const active=(r:Run)=>r.state==='RUNNING'||r.state==='QUEUED'||r.releases.some(d=>['AWAITING_APPROVAL','APPROVED','DISPATCHING','PENDING'].includes(d.state))||
  (r.state==='READY'&&!r.cancelRequested&&Date.parse(r.expiresAt)>Date.now()&&r.maxCalls-r.usedCalls>=2&&r.releases.some(d=>d.commitSha===r.commitSha&&d.state==='BUILD_FAILED'&&d.round<3&&d.diagnostics));
const github='https://github.com/stefanVasilev17/media-os';
export function AutonomousDevelopmentPage(){
  const params=new URLSearchParams(window.location.hash.split('?')[1]||'');
  const legacy=params.get('mode')==='engineering';
  const sceneRevision=params.get('revision'),sceneVersion=params.get('version'),shotKey=params.get('shot');
  const uuid=(v:string|null):v is string=>!!v&&/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/.test(v);
  const sceneContext=!legacy&&uuid(sceneRevision)&&uuid(sceneVersion)?`Selected scene ${/^SHOT[0-9]{2,4}$/.test(shotKey??'')?shotKey:'SHOT'} (source revision ${sceneRevision}, version ${sceneVersion}). Verify these identifiers with read_scene before answering.\n`:'';
  const [view,setView]=useState<View>();
  const [instruction,setInstruction]=useState('');
  const [calls,setCalls]=useState(5);
  const [dollars,setDollars]=useState(legacy?'3.00':'1.00');
  const [pending,setPending]=useState<{input:Input;preview:Preview}>();
  const [selected,setSelected]=useState<string>();
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState('');
  const [feedback,setFeedback]=useState<GitHubFeedback>();
  const [feedbackFor,setFeedbackFor]=useState<string>();
  const [confirm,setConfirm]=useState<{id:string;sha:string}>();
  async function refresh(){try{setView(await req<View>());}catch(e){setError((e as Error).message);}}
  useEffect(()=>{void refresh();const timer=window.setInterval(()=>void refresh(),5000);return()=>window.clearInterval(timer);},[]);
  const visibleRuns=view?.runs.filter(r=>legacy?!isStudio(r):isStudio(r))??[];
  const current=visibleRuns.find(r=>r.id===selected)||visibleRuns[0];
  const sceneProposal=!legacy&&current?.state==='READY'&&current.phase==='STUDIO_COMPLETE'&&!current.cancelRequested
    ?[...current.steps].reverse().find(step=>step.sceneEditProposal)?.sceneEditProposal:undefined;
  const maximum=Math.min(12000000,calls*(legacy?1417321:329492));
  const cap=Number(dollars)*1000000;
  async function preview(){
    setBusy(true);setError('');try{
      const input={id:crypto.randomUUID(),instruction:(legacy?'':studioPrefix)+sceneContext+instruction.trim(),maxCalls:calls,maxMicros:Math.round(cap)};
      const quote=await req<Preview>('/preview',input);
      if(quote.maxCalls!==input.maxCalls||quote.maxMicros!==input.maxMicros||!Number.isSafeInteger(quote.maxMicros)||! /^[0-9a-f]{40}$/.test(quote.baseCommit)||!Number.isFinite(Date.parse(quote.expiresAt))||Date.parse(quote.expiresAt)<=Date.now())throw new Error('Task authorization quote does not match the request.');
      setPending({input,preview:quote});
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
  async function deploy(){
    if(!confirm)return;
    const {id,sha}=confirm;
    if(current?.id!==id||!current.releases.some(d=>d.commitSha===sha&&releaseEligible(current,d,!!view?.enabled))){setConfirm(undefined);return;}
    setConfirm(undefined);setBusy(true);setError('');
    try{await req<Run>('/'+id+'/deploy',{commitSha:sha});await refresh();}
    catch(e){setError((e as Error).message);await refresh();}finally{setBusy(false);}
  }
  async function readFeedback(id:string){
    setBusy(true);setError('');try{setFeedback(await req<GitHubFeedback>('/'+id+'/feedback'));setFeedbackFor(id);}catch(e){setError((e as Error).message);}finally{setBusy(false);}
  }
  return <main className="media-os-page control-center autonomous-development">
    <header className="cc-heading"><a href="#/control"><ArrowLeft size={18}/> Control Center</a><h1>{legacy?'Development Workspace':'DeepSeek Studio'}</h1><button onClick={()=>void refresh()} disabled={busy}><RefreshCw size={17}/> Refresh</button></header>
    {error&&<p role="alert" className="cc-error">{error}</p>}
    <section className="cc-main auto-compose"><h2>{legacy?'New engineering task':'Director conversation'}</h2>
      {!!sceneContext&&<p>Selected SHOT · {shotKey}. Studio reads the verified current scene without modifying the approved graph.</p>}
      <textarea aria-label="Engineering task" maxLength={legacy?12000:12000-studioPrefix.length-sceneContext.length} value={instruction} placeholder={legacy?"What should MediaOS improve?":"Ask about a scene, continue a creative task or request a source proposal…"} disabled={busy||!!pending} onChange={e=>setInstruction(e.target.value)}/>
      <details className="auto-limits"><summary>Task limits · {calls} AI calls · up to ${dollars}</summary>
        <label>Maximum AI operations <select value={calls} disabled={busy||!!pending} onChange={e=>setCalls(Number(e.target.value))}>{[3,4,5,6,7,8,9,10].map(n=><option key={n}>{n}</option>)}</select></label>
        <label>Maximum task cost (USD) <input type="number" min="0.31" max="12" step="0.01" value={dollars} disabled={busy||!!pending} onChange={e=>setDollars(e.target.value)}/></label>
        <p>{legacy?'One 30-minute DeepSeek task budget, including up to three corrections.':'One 30-minute Flash task budget for autonomous tool calls and independent review. No automatic Pro escalation.'} Deploying any commit takes a separate approval and may incur Railway charges. Do not enter secrets or private assets.</p>
      </details>
      <button disabled={busy||!!pending||!view?.enabled||!instruction.trim()||!Number.isFinite(cap)||cap<1||cap>maximum} onClick={()=>void preview()}><Send size={18}/> Preview task</button>
      {view&&!view.enabled&&<p>Autonomous mode is unavailable. Existing manual tasks remain accessible.</p>}
      {pending&&<section className="cc-approval auto-approval"><h3>Authorize this task</h3><p>Up to {pending.preview.maxCalls} AI operations · maximum {money(pending.preview.maxMicros)} · {pending.preview.runMinutes} minutes</p>
        <p>{pending.preview.permissions}</p><p>Source commit <code>{pending.preview.baseCommit}</code></p>
        <button disabled={busy} onClick={()=>setPending(undefined)}>Cancel</button><button disabled={busy} onClick={()=>void start()}>Authorize task and start</button>
      </section>}
    </section>
    {visibleRuns.length>0&&<section className="cc-main auto-history"><h2>{legacy?'Tasks':'Conversation history'}</h2>
      <div className="auto-runs">{visibleRuns.map(r=><button key={r.id} className={current?.id===r.id?'auto-selected':''} onClick={()=>{setSelected(r.id);setFeedback(undefined);setConfirm(undefined);}}>
        <span>{displayInstruction(r).slice(0,125)}</span><small>{r.state}</small><ChevronRight size={16}/></button>)}</div>
    </section>}
    {current&&<section className="cc-main auto-result"><h2>Task result</h2><p className="cc-message director">{displayInstruction(current)}</p>
      <div className="auto-status"><strong>{(current.phase==='STUDIO_COMPLETE'||current.phase==='STUDIO_SCENE_ANSWER')?'Answer ready':current.phase==='UNIVERSAL_SCENE_READY'?'Graph correction reviewed and saved':current.state==='READY'?(current.releases.at(-1)?phase(current.releases.at(-1)!.state):'Draft PR ready for review'):phase(current.phase)}</strong><small>{current.state} · {current.usedCalls}/{current.maxCalls} operations · authorized until {new Date(current.expiresAt).toLocaleString()}</small></div>
      <p>Source base: <code>{current.baseCommit}</code> · budget committed {money(current.committedMicros)} of {money(current.maxMicros)}</p>
      <p>Recorded charge: {money(current.steps.filter(s=>s.reservationState==='SETTLED').reduce((n,s)=>n+(s.chargedOrHeldMicros||0),0))} · held: {money(current.steps.filter(s=>s.reservationState==='UNCERTAIN'||s.reservationState==='RESERVED').reduce((n,s)=>n+(s.chargedOrHeldMicros||0),0))}</p>
      {active(current)&&<><p>MediaOS continues on the server. Stopping prevents future work; it does not cancel a dispatched Railway deployment.</p><button disabled={busy||current.cancelRequested} onClick={()=>void cancel(current.id)}>{current.cancelRequested?'Stopping after current operation':'Stop further operations'}</button></>}
      <details open={current.state!=='READY'}><summary>Agent activity ({current.steps.length})</summary>
        <ol className="auto-steps">{current.steps.map(s=><li key={s.seq}><span>{phase(s.role)}{s.tools?.length?` · ${s.tools.map(phase).join(', ')}`:''}</span><small>{s.state}</small></li>)}</ol>
      </details>
      {current.summary&&<p className="auto-summary">{current.summary}</p>}
      {sceneProposal&&<section aria-label="Prepared scene edit"><h3>Proposed scene correction</h3>
        <p>Scene editing uses its own exact-version authorization and independent review. This proposal has not changed the scene.</p>
        {sceneProposal.packageId?<DirectorShotChat key={current.id+sceneProposal.version} packageId={sceneProposal.packageId} shotKey={sceneProposal.shot}
          locked={false} disabled={busy||!!pending} studioProposal={sceneProposal}/>:
         sceneProposal.episodeId?<DirectorShotChat key={current.id+sceneProposal.version} episodeId={sceneProposal.episodeId} shotKey={sceneProposal.shot}
          locked={false} disabled={busy||!!pending} studioProposal={sceneProposal}/>:null}
      </section>}
      {!!current.files.length&&<details><summary>Changed files ({current.files.length})</summary><ul>{current.files.map(p=><li key={p}><code>{p}</code></li>)}</ul></details>}
      {current.prNumber&&<><a className="auto-pr" target="_blank" rel="noreferrer" href={'https://github.com/stefanVasilev17/media-os/pull/'+current.prNumber}>Open draft PR #{current.prNumber} <ChevronRight size={18}/></a>
        {!current.productionTask&&<section aria-label="Historical verification"><h3>Historical verification: {phase(current.verification?.state??'NOT_REQUESTED')}</h3>
          <p>Test target: <code>{current.commitSha}</code></p>
          {current.verification?.maven&&<p>Maven: {phase(current.verification.maven)} · Frontend: {phase(current.verification.frontend??'NOT_RUN')}</p>}
          {current.verification?.deploymentId&&<p>Railway QA deployment: <code>{current.verification.deploymentId}</code></p>}
          {current.verification?.provider==='LEGACY'&&<p>Historical verification. Not a Railway QA result.</p>}
          {current.verification?.state==='NOT_RUN'&&<p>Verification was not started: the draft may include unsupported paths or the grant was no longer active.</p>}
          {current.verification?.state==='UNCERTAIN'&&<p>Dispatch was not confirmed. Ask the Railway QA owner to reconcile it; do not repeat the task.</p>}
          {current.verification?.state==='UNAVAILABLE'&&<p>Could not confirm results before the polling deadline. This is not a pass.</p>}
        </section>}
        <p>AI review is advisory. Task authorization does not merge or deploy a commit.</p>
        <button disabled={busy||current.state!=='READY'} onClick={()=>void readFeedback(current.id)}>Refresh other GitHub &amp; Railway statuses</button></>}
      {current.productionTask&&(legacy||current.releases.length>0||!!current.prNumber)&&<section className="auto-releases" aria-label="Production deployment"><h3>Production Backend</h3>
        {!current.releases.length&&<p>No production candidate recorded. Operations and Render Worker changes are draft only.</p>}
        {[...current.releases].reverse().map(d=><article key={d.round} className="auto-release">
          <strong>{d.round===0?'Initial candidate':`Correction ${d.round} of 3`} · {phase(d.state)}</strong>
          <p>Exact commit: <code>{d.commitSha}</code></p>
          <a href={`${github}/pull/${d.prNumber}/files`} target="_blank" rel="noreferrer">Review source diff · draft #{d.prNumber}</a>
          {d.deploymentId&&<p>Railway deployment: <code>{d.deploymentId}</code></p>}
          {d.previousDeploymentId&&<p>Previous deployment (rollback reference): <code>{d.previousDeploymentId}</code></p>}
          {d.state==='HEALTHY'&&<p>Railway confirmed this commit is active and passed the deployment healthcheck.</p>}
          {d.state==='BUILD_FAILED'&&<p>Railway confirmed a build failure. Only compiler diagnostics in the candidate scope can trigger a correction within the remaining grant.</p>}
          {d.diagnostics&&<details><summary>Compiler diagnostics from Railway</summary><pre>{d.diagnostics}</pre></details>}
          {d.state==='DEPLOY_FAILED'&&<p>Deployment failed outside the confirmed build-correction path. Inspect Railway and roll back if needed.</p>}
          {d.state==='UNCERTAIN'&&<p>Production outcome not confirmed. Reconcile in Railway before taking further action; do not redeploy automatically.</p>}
          {d.state==='NOT_DISPATCHED'&&<p>Preflight changed after approval. No deployment was requested.</p>}
          {releaseEligible(current,d,!!view?.enabled)&&<>
            {confirm?.id===current.id&&confirm.sha===d.commitSha?<div className="cc-approval"><p>Deploy this exact SHA to the existing Production Backend? This can interrupt service and incur Railway build charges. It will not deploy the Render Worker.</p><button disabled={busy} onClick={()=>setConfirm(undefined)}>Cancel</button><button disabled={busy} onClick={()=>void deploy()}>Approve &amp; Deploy</button></div>
            :<button disabled={busy} onClick={()=>setConfirm({id:current.id,sha:d.commitSha})}>Review production deployment</button>}
          </>}
        </article>)}
      </section>}
      {feedback&&feedbackFor===current.id&&<section><h3>Other GitHub &amp; Railway statuses</h3>{feedback.checks.length?feedback.checks.map((c,i)=><p key={i}>{c.name}: {c.status} {c.conclusion}</p>):<p>No recorded build checks.</p>}{feedback.railway?.length?feedback.railway.map((d,i)=><p key={i}>{d.service}: {d.state} <a href={d.detailsUrl} target="_blank" rel="noreferrer">Details</a></p>):<p>No Railway deployment status for this commit.</p>}</section>}
      {current.state==='UNCERTAIN'&&<p>Do not repeat this task automatically. Inspect recorded calls and any existing draft.</p>}
    </section>}
    <a className="auto-pr" href={legacy?"#/control/development":"#/control/development?mode=engineering"}>{legacy?"DeepSeek Studio":"Existing engineering workspace"} <ChevronRight size={18}/></a>
    <a className="auto-pr" href="#/control/development?agent=development&manual=1">Individual agents & previous tasks <ChevronRight size={18}/></a>
  </main>;
}
