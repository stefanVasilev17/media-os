import { useEffect,useRef,useState } from 'react';
type Concept={id:string;conceptKey:string;hash:string;revision:number;payload:Record<string,unknown>};
type Feedback={id:string;conceptRevisionId:string;revision:number;conceptKey:string;hash:string;field:string;severity:string;evidence:string;correction:string;actor:string;createdAt:string};
type Review={id:string;feedbackId:string;conceptRevisionId:string;revision:number;hash:string;outcome:string;fieldChanged:boolean;evidence:string;actor:string;createdAt:string};
type History={feedback:Feedback[];reviews:Review[];writable:boolean};
type Request=<R>(path:string,body?:unknown)=>Promise<R>;
const fields=['title','hook','centralQuestion','viewerPromise','architecturalConflict','humanBusinessConsequence','storyOutline','normalPath','failurePath','ahaMoments','shorts','seriesRole','relatedEpisodeReferences','architectureNodes','sources','assumptions','openQuestions','scores','componentCandidates','effort','risks','thumbnailConcept'];
const errorText=(e:unknown)=>e instanceof Error&&/^HTTP 404\b/.test(e.message)?'Director feedback is disabled or unavailable.':'Feedback could not be saved or loaded. Refresh before retrying; the same unchanged request will reuse its ID.';
export function DirectorFeedbackPanel({batchId,revision,concepts,request,approved,agentImported,disabled}:{batchId:string;revision:number;concepts:Concept[];request:Request;approved:boolean;agentImported:boolean;disabled:boolean}){
  const [history,setHistory]=useState<History|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState('');
  const [key,setKey]=useState(concepts[0]?.conceptKey??''),[field,setField]=useState('hook'),[severity,setSeverity]=useState('MAJOR'),[evidence,setEvidence]=useState(''),[correction,setCorrection]=useState('');
  const [reviewId,setReviewId]=useState(''),[outcome,setOutcome]=useState('PARTIAL'),[reviewEvidence,setReviewEvidence]=useState('');
  const pending=useRef<{fingerprint:string;id:string}|null>(null),active=useRef(0),working=useRef(false);
  const target=concepts.find(c=>c.conceptKey===key);
  const path='/'+batchId+'/feedback';
  useEffect(()=>()=>{active.current++;working.current=false;},[]);
  const locked=disabled||busy||approved||!history?.writable;
  async function perform(action:()=>Promise<History>,clear?:()=>void){
    if(working.current)return;
    const token=++active.current;working.current=true;setBusy(true);setError('');setHistory(null);
    try{const result=await action();if(active.current===token){setHistory(result);clear?.();}}
    catch(e){if(active.current===token)setError(errorText(e));}
    finally{if(active.current===token){setBusy(false);working.current=false;}}
  }
  function send(body:Record<string,unknown>,review=false){
    const fingerprint=JSON.stringify([review,body]);
    if(pending.current?.fingerprint!==fingerprint)pending.current={fingerprint,id:crypto.randomUUID()};
    const requestId=pending.current.id;
    const payload=review?{feedbackId:body.feedbackId,review:{...(body.review as Record<string,unknown>),requestId}}:{...body,requestId};
    void perform(()=>request<History>(path+(review?'/review':''),payload),()=>{pending.current=null;if(review){setReviewId('');setReviewEvidence('');}else{setEvidence('');setCorrection('');}});
  }
  const eligible=history?.feedback.filter(f=>f.revision<revision&&concepts.some(c=>c.conceptKey===f.conceptKey&&!history.reviews.some(r=>r.feedbackId===f.id&&r.conceptRevisionId===c.id)))??[];
  const reviewFinding=eligible.find(f=>f.id===reviewId),reviewTarget=concepts.find(c=>c.conceptKey===reviewFinding?.conceptKey);
  return <section aria-label="Structured Director feedback">
    <h2>Structured Director feedback</h2>
    <p>Save a correction against an exact concept revision. Feedback is an immutable Director record, not agent execution, independent QA or episode approval.</p>
    {agentImported&&<p>Agent-imported drafts remain immutable. Feedback can be recorded; linking a later agent run requires a separate workflow.</p>}
    <button disabled={busy||disabled} onClick={()=>void perform(()=>request<History>(path))}>Load / refresh feedback</button>
    {busy&&<p role="status">Loading or saving feedback…</p>}{error&&<p role="alert">{error}</p>}
    {history&&<>
      {history.feedback.length===0&&<p>No Director feedback recorded.</p>}
      {history.feedback.map(f=><article className="correction-history-entry" key={f.id}>
        <h3>Concept {f.conceptKey} · v{f.revision} · {f.severity}</h3><p><code>{f.field}</code></p>
        <p><strong>Evidence:</strong> {f.evidence}</p><p><strong>Requested correction:</strong> {f.correction}</p>
        <details><summary>Original revision provenance</summary><p>{f.conceptRevisionId}</p><p>{f.hash}</p><p>{f.actor} · {f.createdAt}</p></details>
        {history.reviews.filter(r=>r.feedbackId===f.id).map(r=><div key={r.id}><p><strong>Director review v{r.revision}: {r.outcome}</strong> · Field changed: {r.fieldChanged?'Yes':'No'}</p><p>{r.evidence}</p><details><summary>Review provenance</summary><p>{r.conceptRevisionId}</p><p>{r.hash}</p><p>{r.actor} · {r.createdAt}</p></details></div>)}
        {!history.reviews.some(r=>r.feedbackId===f.id)&&<p>Awaiting Director review of a later revision.</p>}
      </article>)}
      {!approved&&history.writable&&<>
        <h3>Record correction</h3>
        <label>Concept<select value={key} disabled={locked} onChange={e=>setKey(e.target.value)}>{concepts.map(c=><option key={c.id}>{c.conceptKey}</option>)}</select></label>
        <label>Field<select value={field} disabled={locked} onChange={e=>setField(e.target.value)}>{fields.map(f=><option key={f}>{f}</option>)}</select></label>
        <label>Severity<select value={severity} disabled={locked} onChange={e=>setSeverity(e.target.value)}><option>BLOCKER</option><option>MAJOR</option><option>MINOR</option></select></label>
        <label>Evidence<textarea maxLength={2000} value={evidence} disabled={locked} onChange={e=>setEvidence(e.target.value)}/></label>
        <label>Requested correction<textarea maxLength={2000} value={correction} disabled={locked} onChange={e=>setCorrection(e.target.value)}/></label>
        <button disabled={locked||!target||evidence.trim().length<10||correction.trim().length<10} onClick={()=>target&&send({conceptRevisionId:target.id,expectedRevision:revision,expectedHash:target.hash,field,severity,evidence,correction})}>Save Director correction</button>
        {eligible.length>0&&<><h3>Review a later revision</h3><label>Feedback<select disabled={locked} value={reviewId} onChange={e=>setReviewId(e.target.value)}><option value="">Select feedback</option>{eligible.map(f=><option key={f.id} value={f.id}>{f.conceptKey} v{f.revision} · {f.field} · {f.correction.slice(0,70)}</option>)}</select></label>
        <label>Director outcome<select value={outcome} disabled={locked} onChange={e=>setOutcome(e.target.value)}><option>PARTIAL</option><option>UNRESOLVED</option><option>RESOLVED</option></select></label>
        <label>Review evidence<textarea value={reviewEvidence} maxLength={2000} disabled={locked} onChange={e=>setReviewEvidence(e.target.value)}/></label>
        <button disabled={locked||!reviewTarget||reviewEvidence.trim().length<10} onClick={()=>reviewTarget&&send({feedbackId:reviewId,review:{conceptRevisionId:reviewTarget.id,expectedRevision:revision,expectedHash:reviewTarget.hash,outcome,evidence:reviewEvidence}},true)}>Save Director review</button></>}
      </>}
    </>}
  </section>;
}
