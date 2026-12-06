import { useEffect,useRef,useState } from 'react';
type Request=<R>(path:string,body?:unknown)=>Promise<R>;
type Ids={targetRun:string;revisionRequest:string;qaRequest:string};
type Handoff={schemaVersion:string;binding:Record<string,unknown>;input:Record<string,unknown>;directives:{feedbackId:string;path:string;editable:boolean}[]};
type Result={revisionSha256:string;qaSha256?:string;verdict?:{feedbackCount:number;changedFieldCount:number;unresolvedCount:number;regressionCount:number;recommendation:string;advisoryOnly:boolean;deliveryVerified:boolean}};
export function FeedbackAwarePreview({path,request,disabled}:{path:string;request:Request;disabled:boolean}){
  const [ids,setIds]=useState<Ids|null>(null),[handoff,setHandoff]=useState<Handoff|null>(null),[revision,setRevision]=useState(''),[qa,setQa]=useState(''),[result,setResult]=useState<Result|null>(null),[busy,setBusy]=useState(false),[error,setError]=useState('');
  const token=useRef(0),working=useRef(false);
  useEffect(()=>()=>{token.current++;working.current=false;},[]);
  async function perform(action:(n:number)=>Promise<void>){
    if(working.current)return;
    const n=++token.current;working.current=true;setBusy(true);setError('');setResult(null);
    try{await action(n);}catch{if(token.current===n)setError('Offline contract is disabled, unavailable or invalid. No results accepted.');}
    finally{if(token.current===n){setBusy(false);working.current=false;}}
  }
  function prepare(){
    const next=ids??{targetRun:crypto.randomUUID(),revisionRequest:crypto.randomUUID(),qaRequest:crypto.randomUUID()};
    setIds(next);
    void perform(async n=>{setHandoff(null);const h=await request<Handoff>(path+'?'+new URLSearchParams(next));if(token.current===n)setHandoff(h);});
  }
  function copy(text:string){void navigator.clipboard.writeText(text).catch(()=>setError('Clipboard unavailable.'));}
  function revisionPrompt(){
    if(!handoff)return;
    const template={schemaVersion:'mediaos.feedback-aware-agent-revision.v2',binding:handoff.binding,concepts:(handoff.input.packet as {concepts:unknown[]}).concepts,changedPaths:[],journal:handoff.directives.map(d=>({feedbackId:d.feedbackId,path:d.path,disposition:d.editable?'RETAINED':'DEFERRED',reason:'Explain actual disposition',learningCandidate:null}))};
    copy('Act as the Concept Revision Agent. Return ONLY the revision JSON object. Preserve the binding exactly. Change only selected editable top-level paths. Report all actual changed paths exactly once. Every feedback ID must have a journal entry. CHANGED iff its field changed; protected fields must be DEFERRED. Preserve all other concept fields. A learning candidate is optional, never approved. Use the private input and output template below; replace placeholders honestly.\nINPUT:\n'+JSON.stringify(handoff,null,2)+'\nOUTPUT TEMPLATE:\n'+JSON.stringify(template,null,2));
  }
  function qaPrompt(){
    if(!handoff||!result?.revisionSha256)return;
    const template={schemaVersion:'mediaos.feedback-aware-agent-qa.v2',binding:handoff.binding,revisionSha256:result.revisionSha256,reviews:handoff.directives.map(d=>({feedbackId:d.feedbackId,path:d.path,status:d.editable?'UNRESOLVED':'DEFERRED',evidence:'Explain observed evidence',nextAction:'State next action'})),unresolvedFeedbackIds:handoff.directives.map(d=>d.feedbackId),regressions:[],learningReviews:[],recommendation:'REVISION_REQUIRED',globalLearningStatus:'NOT_APPROVED'};
    copy('Act as an independent Concept QA reviewer. Compare original input and exact revised concepts; return ONLY the QA JSON object. Preserve binding and revisionSha256. Review every feedback ID once. RESOLVED requires actual field change and justified evidence. Report every non-resolved ID in unresolvedFeedbackIds. Protected fields must be DEFERRED. Report regressions as {path,severity,evidence}, and review every non-null journal learning candidate as {feedbackId,candidate,recommendation,reason,regressionCheck}; recommendation is ACCEPT_CANDIDATE, REFINE or REJECT. Global learning remains NOT_APPROVED. PASS_ADVISORY only if no unresolved feedback and no reported regression; this is not research verification or approval.\nINPUT:\n'+JSON.stringify(handoff,null,2)+'\nREVISION:\n'+revision+'\nOUTPUT TEMPLATE:\n'+JSON.stringify(template,null,2));
  }
  function validate(withQa:boolean){
    if(!ids||!handoff)return;
    void perform(async n=>{const r=await request<Result>(path+'/validate',{...ids,revisionJson:revision,qaJson:withQa?qa:null});if(token.current===n)setResult(r);});
  }
  return <section aria-label="Offline feedback-aware contract">
    <h3>Feedback-aware v2 — offline preview</h3>
    <p>Prepare private input and validate supplied revision and QA JSON. No Work dispatch, durable run claim, verified delivery, import or approval.</p>
    <button disabled={disabled||busy} onClick={prepare}>Prepare offline v2 input</button>
    {error&&<p role="alert">{error}</p>}
    {handoff&&<>
      <p>Editable fields are limited to selected feedback. Protected fields must be deferred.</p>
      {handoff.directives.map(d=><p key={d.feedbackId}><code>{d.path}</code> · {d.editable?'Editable':'Protected — defer'}</p>)}
      <button disabled={disabled||busy} onClick={()=>void navigator.clipboard.writeText(JSON.stringify(handoff,null,2)).catch(()=>setError('Clipboard unavailable.'))}>Copy private v2 input</button>
      <button disabled={disabled||busy} onClick={revisionPrompt}>Copy revision agent prompt</button>
      <label>Revision JSON<textarea value={revision} maxLength={200000} disabled={disabled||busy} onChange={e=>{setRevision(e.target.value);setResult(null);}}/></label>
      <button disabled={disabled||busy||!revision.trim()} onClick={()=>validate(false)}>Validate revision and calculate QA digest</button>
      {result?.revisionSha256&&<button disabled={disabled||busy} onClick={qaPrompt}>Copy independent QA prompt</button>}
      <label>Independent QA JSON<textarea value={qa} maxLength={200000} disabled={disabled||busy} onChange={e=>{setQa(e.target.value);setResult(null);}}/></label>
      <button disabled={disabled||busy||!revision.trim()||!qa.trim()} onClick={()=>validate(true)}>Validate offline revision and QA</button>
      {result&&<div role="status"><p>Canonical revision SHA-256: <code>{result.revisionSha256}</code></p>
        {result.verdict?<p>{result.verdict.recommendation} · {result.verdict.changedFieldCount} changed fields · {result.verdict.unresolvedCount} unresolved feedback · {result.verdict.regressionCount} regressions</p>:<p>Revision structure valid; independent QA still required.</p>}
        <p>Advisory only. Delivery and reviewer independence NOT VERIFIED.</p>
        <details><summary>Validation details</summary><pre>{JSON.stringify(result,null,2)}</pre></details>
      </div>}
      <button disabled={disabled||busy} onClick={()=>{setIds(null);setHandoff(null);setRevision('');setQa('');setResult(null);setError('');}}>Clear preview / new context</button>
    </>}
  </section>;
}
