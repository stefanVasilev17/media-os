import { useEffect, useRef, useState } from 'react';
import { correctionHistoryError, parseCorrectionHistory, type CorrectionHistory, type Finding } from './conceptCorrectionHistory';

type Request = <R>(path:string,body?:unknown)=>Promise<R>;
type State = {kind:'idle'|'loading'}|{kind:'error';message:string}|{kind:'ready';history:CorrectionHistory};

function FindingDetails({finding:f}:{finding:Finding}){
  return <><p><strong>{f.severity}</strong> · {f.id}</p><p><code>{f.fieldPath}</code></p>
    <p><strong>Evidence:</strong> {f.evidence}</p><p><strong>Requested correction:</strong> {f.correction}</p></>;
}

export function CorrectionHistoryDetails({history:h}:{history:CorrectionHistory}){
  return <div className="correction-history-details">
    <p><strong>Independent QA recommendation:</strong> {h.recommendation}</p>
    <p><strong>Advisory only.</strong> Global learning: {h.globalLearningStatus}. This is not Director approval or permission to start work.</p>
    <p>{h.entries.length} findings · {h.entries.filter(e=>e.reevaluation.status==='RESOLVED').length} resolved · {h.regressions.length} regressions · {h.unresolvedClaims.length} unresolved claims</p>
    <details><summary>Verified artifact lineage ({h.artifacts.length})</summary>
      {h.artifacts.map(a=><div key={a.requestId}><strong>{a.operation}</strong><p>Request: <code>{a.requestId}</code></p><p>SHA-256: <code>{a.sha256}</code></p></div>)}
    </details>
    <h4>Finding → correction → re-evaluation</h4>
    {h.entries.map(e=><article className="correction-history-entry" key={e.finding.id}>
      <FindingDetails finding={e.finding}/>
      <h5>Correction · {e.correction.disposition}</h5>
      <p>{e.correction.reason}</p><p>Scope: {e.correction.scope}</p>
      {e.correction.changedPaths.length?<ul>{e.correction.changedPaths.map((p,i)=><li key={i}><code>{p}</code></li>)}</ul>:<p>No changed paths.</p>}
      <h5>Independent re-evaluation · {e.reevaluation.status}</h5><p>{e.reevaluation.evidence}</p>
      <p><strong>Next action:</strong> {e.reevaluation.nextAction}</p>
      {e.learningReview&&<details><summary>Proposed learning — {e.learningReview.recommendation} (not approved)</summary>
        <p>{e.learningReview.proposedLearning}</p><p><strong>Reason:</strong> {e.learningReview.reason}</p>
        <p><strong>Regression check:</strong> {e.learningReview.regressionCheck}</p></details>}
    </article>)}
    <h4>Regressions ({h.regressions.length})</h4>
    {h.regressions.length?h.regressions.map(f=><article className="correction-history-entry" key={f.id}><FindingDetails finding={f}/></article>):<p>No regressions reported in this evidence.</p>}
    <h4>Unresolved claims ({h.unresolvedClaims.length})</h4>
    {h.unresolvedClaims.length?<ul>{h.unresolvedClaims.map((v,i)=><li key={i}>{v}</li>)}</ul>:<p>No unresolved claims reported in this evidence.</p>}
  </div>;
}

// The keyed child clears all evidence when batch or task snapshot changes.
export function DirectorCorrectionHistory({batchId,request,snapshot='',eligible=true}:{batchId:string;request:Request;snapshot?:string;eligible?:boolean}){
  return <CorrectionHistoryPanel key={batchId+':'+snapshot+':'+eligible} batchId={batchId} request={request} eligible={eligible}/>;
}
function CorrectionHistoryPanel({batchId,request,eligible}:{batchId:string;request:Request;eligible:boolean}){
  const [state,setState]=useState<State>({kind:'idle'});
  const generation=useRef(0),inFlight=useRef(false);
  useEffect(()=>()=>{generation.current++;inFlight.current=false;},[]);
  async function load(){
    if(!eligible||inFlight.current)return;
    const token=++generation.current;inFlight.current=true;setState({kind:'loading'});
    try{
      const history=parseCorrectionHistory(await request<unknown>('/'+batchId+'/agent-tasks/correction-history'),batchId);
      if(generation.current===token)setState({kind:'ready',history});
    }catch(error){if(generation.current===token)setState({kind:'error',message:correctionHistoryError(error)});}
    finally{if(generation.current===token)inFlight.current=false;}
  }
  return <section className="correction-history" aria-label="Director correction history">
    <h3>Director correction history</h3>
    <p>Read the current validated evidence for this run. No agent, approval or learning activation is triggered.</p>
    {!eligible?<p>Available after all four operations are contract-validated and conflict-free.</p>:<>
      <button disabled={state.kind==='loading'} onClick={()=>void load()}>{state.kind==='ready'?'Refresh correction history':'Load correction history'}</button>
      {state.kind==='loading'&&<p role="status">Reading verified correction history…</p>}
      {state.kind==='error'&&<p role="alert">{state.message}</p>}
      {state.kind==='ready'&&<CorrectionHistoryDetails history={state.history}/>}
    </>}
  </section>;
}
