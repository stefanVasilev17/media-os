import {useEffect,useRef,useState} from 'react';
type Request=<R>(path:string,body?:unknown)=>Promise<R>;
type Concept={id:string;conceptKey:string;hash:string;payload:Record<string,unknown>};
type Finding={id:string;path:string;severity:string;status:string;evidenceSha256:string};
type Outstanding={finding:Finding;evidence:unknown;editorialReviewPossible:boolean};
type Decision={id:string;conceptRevisionId:string;conceptHash:string;contextHash:string;decision:string;policyVersion:string;data:unknown;actor:string;auditId:string;createdAt:string};
type View={draftBatchId:string;sourceBatchId:string;packetId:string;sourceRevision:number;contextHash:string;revised:{id:string;key:string;hash:string;payload:Record<string,unknown>}[];original:Record<string,unknown>[];feedback:unknown;revisionMetadata:Record<string,unknown>;qa:{recommendation:string;reviews:unknown;regressions:unknown;learningReviews:unknown;unresolvedFeedbackIds:unknown;globalLearningStatus:string};outstanding:Outstanding[];current:boolean;decision:Decision|null;provenance:string};
type RiskInput={category:string;justification:string;editorialOnlyConfirmed:boolean;majorConfirmed:boolean};
const categories=['UNKNOWN','EDITORIAL_DISCRETION','TECHNICAL_ACCURACY','RESEARCH_EVIDENCE','SECURITY','AUTHORIZATION','DATA_INTEGRITY','PROTECTED_FIELD','MANDATORY_PRODUCTION_POLICY'];
const emptyRisk:RiskInput={category:'UNKNOWN',justification:'',editorialOnlyConfirmed:false,majorConfirmed:false};
const pretty=(x:unknown)=>typeof x==='string'?x:JSON.stringify(x,null,2);
const accepted=(d:Decision|null)=>d?.decision==='ACCEPTED_STANDARD'||d?.decision==='ACCEPTED_WITH_OVERRIDE';
export function DirectorAcceptancePanel({batchId,concept,request,disabled,approved,onEligibility}:{batchId:string;concept:Concept;request:Request;disabled:boolean;approved:boolean;onEligibility:(eligible:boolean)=>void}){
  const [view,setView]=useState<View|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState('');
  const [note,setNote]=useState(''),[confirmed,setConfirmed]=useState(false),[mandatoryReviewed,setMandatoryReviewed]=useState(false),[consequences,setConsequences]=useState(false);
  const [risks,setRisks]=useState<Record<string,RiskInput>>({});
  const lastContext=useRef('');
  const active=useRef(0),working=useRef(false),pending=useRef<{fingerprint:string;requestId:string}|null>(null);
  const path='/'+batchId+'/director-acceptance';
  useEffect(()=>()=>{active.current++;working.current=false;},[]);
  const locked=busy||disabled||approved||!!view?.decision;
  const eligible=!!view&&view.current&&accepted(view.decision)&&view.decision?.conceptRevisionId===concept.id&&view.decision.conceptHash===concept.hash&&view.decision.contextHash===view.contextHash&&view.decision.policyVersion==='mediaos.director-acceptance.v1.1';
  useEffect(()=>{onEligibility(eligible&&!busy&&!error&&!disabled);},[eligible,busy,error,disabled,onEligibility]);
  function resetConfirmation(){setConfirmed(false);setMandatoryReviewed(false);setConsequences(false);}
  async function perform(action:(token:number)=>Promise<void>){
    if(working.current)return;
    const token=++active.current;working.current=true;setBusy(true);setError('');onEligibility(false);
    try{await action(token);}catch{if(active.current===token){setError('Director acceptance unavailable or conflicting. Refresh the exact evidence and retry.');setView(null);resetConfirmation();}}
    finally{if(active.current===token){setBusy(false);working.current=false;}}
  }
  async function load(token:number,clear:boolean){
    const v=await request<View>(path);
    if(v.draftBatchId!==batchId||v.provenance!=='OFFLINE_UNATTESTED_V2'||v.qa.globalLearningStatus!=='NOT_APPROVED'||!v.revised.some(c=>c.id===concept.id&&c.hash===concept.hash)||!(/^[a-f0-9]{64}$/.test(v.contextHash)))throw Error('Mismatched acceptance context');
    if(active.current===token){
      if(clear||lastContext.current!==v.contextHash){setRisks({});setNote('');pending.current=null;}
      lastContext.current=v.contextHash;resetConfirmation();setView(v);
    }
  }
  function changeRisk(id:string,patch:Partial<RiskInput>){
    setRisks(old=>({...old,[id]:{...(old[id]??emptyRisk),...patch}}));setConfirmed(false);setConsequences(false);
  }
  const outstanding=view?.outstanding??[];
  const standard=!!view&&view.current&&view.qa.recommendation==='PASS_ADVISORY'&&outstanding.length===0;
  const overridePossible=!!view&&view.current&&view.qa.recommendation==='REVISION_REQUIRED'&&outstanding.length>0&&outstanding.every(o=>o.editorialReviewPossible);
  const allRiskReady=overridePossible&&outstanding.every(o=>{
    const r=risks[o.finding.id];return !!r&&r.category==='EDITORIAL_DISCRETION'&&r.editorialOnlyConfirmed&&r.justification.trim().length>=30&&r.justification.length<=2000&&(o.finding.severity!=='MAJOR'||r.majorConfirmed);
  });
  const baseReady=!!view&&!locked&&confirmed&&note.trim().length>=10&&note.length<=2000;
  function submit(decision:string){
    if(!view||!baseReady)return;
    if(decision==='ACCEPTED_STANDARD'&&(!standard||!mandatoryReviewed))return;
    if(decision==='ACCEPTED_WITH_OVERRIDE'&&(!allRiskReady||!mandatoryReviewed||!consequences))return;
    const overrides=decision==='ACCEPTED_WITH_OVERRIDE'?outstanding.map(o=>({findingId:o.finding.id,path:o.finding.path,severity:o.finding.severity,evidenceSha256:o.finding.evidenceSha256,...risks[o.finding.id]})):[];
    const body={conceptRevisionId:concept.id,expectedConceptHash:concept.hash,expectedContextHash:view.contextHash,decision,note,confirmed,mandatoryReviewed,consequencesAcknowledged:consequences,overrides};
    const fingerprint=JSON.stringify(body);
    if(pending.current?.fingerprint!==fingerprint)pending.current={fingerprint,requestId:crypto.randomUUID()};
    const requestId=pending.current.requestId;
    void perform(async token=>{
      const d=await request<Decision>(path,{...body,requestId});
      if(d.conceptRevisionId!==concept.id||d.conceptHash!==concept.hash||d.contextHash!==view.contextHash||d.decision!==decision)throw Error('Mismatched receipt');
      if(active.current===token){setView({...view,decision:d});resetConfirmation();}
      await load(token,false);
    });
  }
  return <section aria-label="Director acceptance workspace">
    <h2>Director Acceptance — policy v1.1</h2>
    <p>Offline unattested evidence. Reviewer identity, independent execution, external delivery and research truth are NOT VERIFIED. Acceptance is editorial only; all mandatory gates are checked again by the server before separate episode approval.</p>
    <p>Selected concept {concept.conceptKey} · <code>{concept.hash}</code></p>
    <button disabled={busy||disabled} onClick={()=>void perform(async token=>{await load(token,false);})}>Load / refresh acceptance evidence</button>
    {busy&&<p role="status">Checking exact acceptance evidence…</p>}{error&&<p role="alert">{error}</p>}
    {view&&<>
      <p>Source v{view.sourceRevision} · {view.sourceBatchId} · packet {view.packetId}</p><p>Context SHA-256: <code>{view.contextHash}</code></p>
      {!view.current&&<p role="alert">Source is stale, conflicting or has new feedback. Acceptance and approval are blocked; reject or prepare a new candidate.</p>}
      <h3>Original / revised comparison</h3>
      {view.revised.map((c,i)=><details key={c.id} open={c.id===concept.id}><summary>Concept {c.key} · {pretty(c.payload.title)}</summary>
        {Object.keys(c.payload).map(k=>{
          const before=view.original[i]?.[k],after=c.payload[k],paths=view.revisionMetadata.changedPaths,changed=Array.isArray(paths)&&paths.includes('payload.concepts['+i+'].'+k);
          return <div className="correction-history-entry" key={k}><strong>{k} {changed?'— changed':''}</strong><div className="concept-grid">
            <article><h4>Original</h4><pre>{pretty(before)}</pre></article><article><h4>Revised</h4><pre>{pretty(after)}</pre></article>
          </div></div>;
        })}
      </details>)}
      <h3>Feedback and correction journal</h3><details><summary>All selected feedback</summary><pre>{pretty(view.feedback)}</pre></details><details><summary>Actual changed paths and revision journal</summary><pre>{pretty(view.revisionMetadata)}</pre></details>
      <h3>Supplied QA — {view.qa.recommendation}</h3>
      <details><summary>All QA reviews and unresolved feedback</summary><pre>{pretty(view.qa.reviews)}</pre><pre>{pretty(view.qa.unresolvedFeedbackIds)}</pre></details>
      <details><summary>Reported regressions</summary><pre>{pretty(view.qa.regressions)}</pre></details>
      <h3>Learning candidates — NOT_APPROVED</h3><details><summary>Learning review evidence</summary><pre>{pretty(view.qa.learningReviews)}</pre></details>
      <h3>Outstanding findings ({outstanding.length})</h3>
      {outstanding.map(o=>{
        const item=o.finding,r=risks[item.id]??emptyRisk;
        return <article className="correction-history-entry" key={item.id}>
          <h4>{item.severity} · {item.status} · {item.path}</h4>
          <p><code>{item.id}</code></p><details><summary>Exact finding evidence</summary><pre>{pretty(o.evidence)}</pre><p>{item.evidenceSha256}</p></details>
          {!o.editorialReviewPossible?<p>Non-overridable or outside the conservative editorial field boundary.</p>:!view.decision&&<><label>Category for {item.id}<select disabled={locked} value={r.category} onChange={e=>changeRisk(item.id,{category:e.target.value,editorialOnlyConfirmed:false,majorConfirmed:false})}>{categories.map(c=><option key={c}>{c}</option>)}</select></label>
          {r.category==='EDITORIAL_DISCRETION'&&<>
            <label>Individual justification for {item.id}<textarea maxLength={2000} value={r.justification} disabled={locked} onChange={e=>changeRisk(item.id,{justification:e.target.value})}/></label>
            <label><input type="checkbox" checked={r.editorialOnlyConfirmed} disabled={locked} onChange={e=>changeRisk(item.id,{editorialOnlyConfirmed:e.target.checked})}/>I confirm this exact finding is purely editorial, with no technical, evidence, security, integrity or mandatory-policy issue.</label>
            {item.severity==='MAJOR'&&<label><input type="checkbox" checked={r.majorConfirmed} disabled={locked} onChange={e=>changeRisk(item.id,{majorConfirmed:e.target.checked})}/>Additional MAJOR risk confirmation</label>}
          </>}</>}
        </article>;
      })}
      {view.decision?<section><h3>Immutable Director decision — {view.decision.decision}</h3><p>Selected revision {view.decision.conceptRevisionId} · {view.decision.actor} · {view.decision.createdAt}</p><details><summary>Decision, accepted risks and audit</summary><pre>{pretty(view.decision)}</pre></details>
        {eligible&&!approved?<p>Eligible for separate episode approval below, subject to current server gates. Offline provenance is unchanged.</p>:!approved?<p>Episode approval unavailable for this selection or stale context.</p>:null}
        {view.decision.decision==='REJECTED'&&<p>Record new structured feedback below and seal a new revision packet. No agent is dispatched automatically.</p>}
      </section>:!approved&&<>
        <p>Standard acceptance: {standard?'Available after review':'Not eligible'} · Editorial override: {overridePossible?'Requires individual classification and justification':'Not eligible'}</p>
        <label>Director decision note<textarea value={note} maxLength={2000} disabled={locked} onChange={e=>{setNote(e.target.value);setConfirmed(false);}}/></label>
        <label><input type="checkbox" checked={mandatoryReviewed} disabled={locked} onChange={e=>{setMandatoryReviewed(e.target.checked);setConfirmed(false);}}/>I reviewed technical accuracy, mandatory policy, protected fields, research limitations and the full batch evidence. No mandatory violation is being waived.</label>
        {overridePossible&&<label><input type="checkbox" checked={consequences} disabled={locked} onChange={e=>{setConsequences(e.target.checked);setConfirmed(false);}}/>I acknowledge the consequences of each individual editorial risk.</label>}
        <label><input type="checkbox" checked={confirmed} disabled={locked} onChange={e=>setConfirmed(e.target.checked)}/>I explicitly confirm my decision for the exact selected concept and context.</label>
        <button disabled={!baseReady||!standard||!mandatoryReviewed} onClick={()=>submit('ACCEPTED_STANDARD')}>Accept concept</button>
        <button disabled={!baseReady||!allRiskReady||!mandatoryReviewed||!consequences} onClick={()=>submit('ACCEPTED_WITH_OVERRIDE')}>Accept with editorial override</button>
        <button disabled={!baseReady} onClick={()=>submit('REJECTED')}>Reject / request new revision</button>
        <p>Rejection preserves evidence. A new revision requires separate feedback and explicit handoff.</p>
      </>}
    </>}
  </section>;
}
