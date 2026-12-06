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
      <label>Revision JSON<textarea value={revision} maxLength={200000} disabled={disabled||busy} onChange={e=>{setRevision(e.target.value);setResult(null);}}/></label>
      <button disabled={disabled||busy||!revision.trim()} onClick={()=>validate(false)}>Validate revision and calculate QA digest</button>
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
