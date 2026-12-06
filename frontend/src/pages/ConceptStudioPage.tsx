
import { useCallback, useEffect, useRef, useState } from 'react';
import '../styles/conceptStudio.css';
import { ConceptAgentRunPanel } from './ConceptAgentRunPanel';
import { DirectorCorrectionHistory } from './DirectorCorrectionHistory';
import { DirectorFeedbackPanel } from './DirectorFeedbackPanel';
import { FeedbackRevisionPanel } from './FeedbackRevisionPanel';
import { DirectorAcceptancePanel } from './DirectorAcceptancePanel';

type Concept = { id:string; conceptKey:string; hash:string; revision:number; payload:Record<string,unknown> };
type Summary = { id:string; topic:string; revision:number; approved:boolean };
type Approval = { episodeId:string; episodeNumber:string; conceptRevisionId:string; nextAction:string; paidWorkAuthorized:false };
type Batch = Omit<Summary,'approved'> & { concepts:Concept[]; history:Concept[]; approval:Approval|null; agentImport?:{agentBatchId:string;sourceRequestId:string;qaRequestId:string;sourceRevision:number}|null; offlineImport?:{sourceBatchId:string;packetId:string;sourceRevision:number;identity:Record<string,unknown>;evidence:Record<string,unknown>}|null };
const base='/api/v1/concept-batches';
async function request<T>(path:string, body?:unknown):Promise<T>{
  const response=await fetch(base+path,{cache:'no-store',...(body===undefined?{}:{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)})});
  if(!response.ok)throw new Error('HTTP '+response.status+' — '+(await response.text()).slice(0,600)+'; refresh before retrying.');
  return response.json() as Promise<T>;
}
export async function conceptStudioEnabled():Promise<boolean>{
  try{return (await request<{enabled:boolean}>('/capability')).enabled;}catch{return false;}
}
const show=(v:unknown)=>typeof v==='string'?v:JSON.stringify(v,null,2)??'';
const template={schemaVersion:'mediaos.concept.v1',channelKey:'architectural-thinking',policyReference:'AT-ADP-v1.0/2026-12-05',title:'',hook:'',centralQuestion:'',viewerPromise:'',architecturalConflict:'',humanBusinessConsequence:'',storyOutline:['','',''],normalPath:'',failurePath:'',ahaMoments:['','',''],shorts:['PARADOX','MECHANISM','TRADE_OFF'].map(type=>({type,hook:'',mechanism:'',payoff:'',verticalIntent:''})),seriesRole:'ENTRY',relatedEpisodeReferences:[],architectureNodes:[''],sources:[{reference:'',claim:'',status:'PROVISIONAL'}],assumptions:[],openQuestions:[''],scores:{viewPotential:null,premiumAudienceFit:null,visualStorytelling:null,engineeringDepth:null,rationale:'',confidence:'UNKNOWN'},componentCandidates:[{name:'',status:'UNKNOWN'}],effort:'',risks:[],thumbnailConcept:'',targetDurationSeconds:720};
export function ConceptStudioPage(){
  const [enabled,setEnabled]=useState<boolean|null>(null),[rows,setRows]=useState<Summary[]>([]),[batch,setBatch]=useState<Batch|null>(null);
  const [topic,setTopic]=useState(''),[origin,setOrigin]=useState('CHATGPT'),[raw,setRaw]=useState(''),[selected,setSelected]=useState(''),[note,setNote]=useState('');
  const [number,setNumber]=useState(''),[mode,setMode]=useState('NEW'),[target,setTarget]=useState(''),[briefRevision,setBriefRevision]=useState('1');
  const [busy,setBusy]=useState(false),[error,setError]=useState(''),[message,setMessage]=useState('');
  const pending=useRef<{fingerprint:string;requestId:string}|null>(null);
  const chosen=batch?.concepts.find(c=>c.id===selected);
  const [acceptance,setAcceptance]=useState<{batchId:string;conceptId:string;eligible:boolean}|null>(null);
  const activeSelection=useRef({batchId:batch?.id,conceptId:chosen?.id});
  activeSelection.current={batchId:batch?.id,conceptId:chosen?.id};
  const acceptanceChanged=useCallback((eligible:boolean)=>{
    if(batch?.id&&chosen?.id&&activeSelection.current.batchId===batch.id&&activeSelection.current.conceptId===chosen.id)
      setAcceptance(old=>old?.batchId===batch.id&&old.conceptId===chosen.id&&old.eligible===eligible?old:{batchId:batch.id,conceptId:chosen.id,eligible});
  },[batch?.id,chosen?.id]);
  const offlineEligible=!!batch&&!!chosen&&acceptance?.batchId===batch.id&&acceptance.conceptId===chosen.id&&acceptance.eligible;
  async function refresh(){setRows(await request<Summary[]>(''));}
  async function perform(action:()=>Promise<void>){setBusy(true);setError('');setMessage('');try{await action();}catch(e){setError(String(e));}finally{setBusy(false);}}
  function install(b:Batch){setAcceptance(null);setBatch(b);setSelected(b.approval?.conceptRevisionId||'');setTopic(b.topic);setNote('');setRaw(JSON.stringify(b.concepts.map(c=>c.payload),null,2));}
  useEffect(()=>{void conceptStudioEnabled().then(ok=>{setEnabled(ok);if(ok)void perform(refresh);});},[]);
  const prompt='Create exactly three distinct Architectural Thinking concepts for topic: '+topic+'. Apply AT Approval-Driven Production v1.0, ~12 minutes, new architecture value every minute, three distinct Aha moments and three Shorts. English audience copy. Scores are editorial hypotheses, not analytics or RPM. Component suggestions are UNKNOWN unless evidence is supplied; sources and uncertainties explicit. Return ONLY a JSON array with three objects following this template; replace placeholders, use empty arrays where allowed: '+JSON.stringify(template);
  async function save(){
    const concepts=JSON.parse(raw) as unknown;
    if(!Array.isArray(concepts))throw new Error('Import a JSON array of three concepts.');
    const saved=batch?await request<Batch>('/'+batch.id+'/revisions',{expectedRevision:batch.revision,concepts})
      :await request<Batch>('',{topic,sourceOrigin:origin,concepts});
    install(saved);await refresh();
  }
  async function approve(){
    if(!batch||!chosen||(batch.offlineImport&&!offlineEligible))return;
    const input={expectedRevision:batch.revision,conceptRevisionId:chosen.id,expectedHash:chosen.hash,decision:'DIRECTOR_APPROVE',directorNote:note,mode,episodeNumber:number,targetEpisodeId:mode==='ATTACH'?target:null,expectedBriefRevision:mode==='ATTACH'?Number(briefRevision):null};
    const fingerprint=JSON.stringify(input);if(pending.current?.fingerprint!==fingerprint)pending.current={fingerprint,requestId:crypto.randomUUID()};
    const result=await request<Approval>('/'+batch.id+'/approve',{...input,requestId:pending.current.requestId});
    setBatch({...batch,approval:result});await refresh();
  }
  if(enabled===null)return <main className="media-os-page">Checking Concept Studio…</main>;
  if(!enabled)return <main className="media-os-page"><a href="#/">Back to episodes</a><h1>Concept Studio</h1><p>Feature disabled or Director access unavailable.</p></main>;
  return <main className="media-os-page concept-studio">
    <a href="#/">Back to episodes</a><h1>Concept Studio</h1><p>Compare three editorial concepts. Approval prepares Research only; no paid AI, voice or render is started.</p>
    {error&&<p role="alert">{error}</p>}{message&&<p role="status">{message}</p>}
    <section><h2>Saved batches</h2><button disabled={busy} onClick={()=>{setAcceptance(null);setBatch(null);setTopic('');setRaw('');setSelected('');setNote('');}}>New batch</button>
    <button disabled={busy} onClick={()=>void perform(refresh)}>Refresh saved batches</button>
    {rows.map(r=><button key={r.id} disabled={busy} onClick={()=>void perform(async()=>install(await request<Batch>('/'+r.id)))}>{r.topic} · v{r.revision} · {r.approved?'Approved':'Draft'}</button>)}</section>
    <ConceptAgentRunPanel<Batch> request={request} onImported={async saved=>{install(saved);await refresh();}}/>
    {batch?.agentImport&&<section><h2>Verified agent provenance</h2><p>Imported source v{batch.agentImport.sourceRevision} from run {batch.agentImport.agentBatchId}. This draft cannot be manually overwritten; the existing Director approval still applies.</p></section>}
    {batch?.agentImport&&<DirectorCorrectionHistory batchId={batch.agentImport.agentBatchId} request={request} snapshot={batch.id+':'+batch.revision}/>}
    {batch?.offlineImport&&<section><h2>Offline unattested draft — review only</h2><p>Source batch {batch.offlineImport.sourceBatchId} · v{batch.offlineImport.sourceRevision} · packet {batch.offlineImport.packetId}. Delivery and reviewer identity NOT VERIFIED. This immutable draft requires separate Director acceptance before episode approval.</p><details><summary>Offline provenance and supplied QA evidence</summary><pre>{JSON.stringify(batch.offlineImport,null,2)}</pre></details></section>}
    {!batch?.approval&&!batch?.agentImport&&!batch?.offlineImport&&<section><h2>{batch?'Request changes / new revision':'Import concepts'}</h2><label>Topic<input value={topic} disabled={!!batch||busy} onChange={e=>setTopic(e.target.value)}/></label>
    {!batch&&<label>Source origin<select value={origin} onChange={e=>setOrigin(e.target.value)}><option>CHATGPT</option><option>MANUAL</option></select></label>}
    <button disabled={busy||!topic.trim()} onClick={()=>void perform(async()=>{await navigator.clipboard.writeText(prompt);setMessage('Prompt copied. Generate in ChatGPT and paste the JSON array below.');})}>Copy concept-generation prompt</button>
    <label>Three concept objects (JSON)<textarea rows={9} value={raw} onChange={e=>setRaw(e.target.value)} disabled={busy}/></label>
    <button disabled={busy||!topic.trim()||!raw.trim()} onClick={()=>void perform(save)}>{batch?'Save new revision':'Import & save for later'}</button></section>}
    {batch&&<section><h2>Compare · {batch.topic} · revision {batch.revision}</h2>
      <p>Source and component assertions are imported hypotheses, not independently verified registry or research results. Scores are editorial, not measured demand or revenue.</p>
      <div className="concept-grid">{batch.concepts.map(c=><article key={c.id} className={selected===c.id?'concept-selected':''}>
        <label><input type="radio" name="concept" checked={selected===c.id} disabled={busy||!!batch.approval} onChange={()=>{setAcceptance(null);setSelected(c.id);setNote('');}}/> Concept {c.conceptKey}</label>
        <h3>{show(c.payload.title)}</h3><p>{show(c.payload.hook)}</p><p><strong>Conflict:</strong> {show(c.payload.architecturalConflict)}</p>
        <p><strong>Viewer promise:</strong> {show(c.payload.viewerPromise)}</p><p><strong>Effort:</strong> {show(c.payload.effort)}</p>
        <details><summary>Full concept · sources, scores, Shorts and architecture</summary>{Object.entries(c.payload).map(([k,v])=><div key={k}><strong>{k}</strong><pre>{show(v)}</pre></div>)}</details>
      </article>)}</div>
      <details><summary>Immutable revision history ({batch.history.length})</summary>{batch.history.map(c=><p key={c.id}>v{c.revision} · {c.conceptKey} · {show(c.payload.title)} · {c.hash.slice(0,12)}</p>)}</details>
    </section>}
    {batch?.offlineImport&&chosen&&<DirectorAcceptancePanel key={batch.id+':'+chosen.id+':'+chosen.hash} batchId={batch.id} concept={chosen} request={request} disabled={busy} approved={!!batch.approval} onEligibility={acceptanceChanged}/>}
    {batch?.offlineImport&&!chosen&&!batch.approval&&<p>Select a concept to open the Director acceptance workspace.</p>}
    {batch&&<DirectorFeedbackPanel key={batch.id+':'+batch.revision+':'+!!batch.approval} batchId={batch.id} revision={batch.revision} concepts={batch.concepts} request={request} approved={!!batch.approval} agentImported={!!batch.agentImport} disabled={busy}/>}
    {batch&&<FeedbackRevisionPanel key={'feedback-revision:'+batch.id+':'+batch.revision+':'+!!batch.approval} batchId={batch.id} revision={batch.revision} request={request} approved={!!batch.approval} disabled={busy} onOpenDraft={id=>void perform(async()=>{install(await request<Batch>('/'+id));await refresh();})}/>}
    {batch?.approval?<section><h2>Approved — {batch.approval.episodeNumber}</h2><p>{batch.approval.nextAction==='RESEARCH_READY'?'RESEARCH_READY: research handoff only.':'The episode has advanced beyond initial Research handoff.'} This approval did not authorize paid work.</p><a href={'#/episodes/'+batch.approval.episodeId+'/prepare'}>Open existing episode workspace</a></section>:
    chosen&&(!batch?.offlineImport||offlineEligible)&&<section><h2>Approve &amp; Start Development</h2><p>Selected: {show(chosen.payload.title)}. Exact revision {chosen.revision}.</p>
      <label>Target<select value={mode} disabled={busy} onChange={e=>setMode(e.target.value)}><option value="NEW">New episode</option><option value="ATTACH">Attach exact matching untouched draft</option></select></label>
      <label>Episode number<input value={number} disabled={busy} onChange={e=>setNumber(e.target.value)} placeholder="EP007"/></label>
      {mode==='NEW'?<button disabled={busy} onClick={()=>void perform(async()=>setNumber((await request<{episodeNumber:string}>('/next-number')).episodeNumber))}>Get next episode number</button>:<>
      <p>Attach refuses any existing content mismatch or started stage; it never overwrites a brief.</p><label>Target workspace UUID<input value={target} disabled={busy} onChange={e=>setTarget(e.target.value)}/></label><label>Expected brief revision<input type="number" min="1" value={briefRevision} disabled={busy} onChange={e=>setBriefRevision(e.target.value)}/></label></>}
      <label>Director review note<textarea value={note} disabled={busy} onChange={e=>setNote(e.target.value)}/></label>
      <button disabled={busy||note.trim().length<10||!/^EP[0-9]{3}$/.test(number)||(mode==='ATTACH'&&(!target||Number(briefRevision)<1))} onClick={()=>void perform(approve)}>Approve &amp; Start Development</button>
      <p>Existing episode creation/write gates still apply. Approval does not authorize paid work.</p>
    </section>}
  </main>;
}
