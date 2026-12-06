import { useEffect,useRef,useState } from 'react';
import { FeedbackAwarePreview } from './FeedbackAwarePreview';
type Request=<R>(path:string,body?:unknown)=>Promise<R>;
type Feedback={id:string;revision:number;conceptKey:string;field:string;severity:string;correction:string};
type Summary={packetId:string;sourceRevision:number;sha256:string};
type Link={targetAgentRun:string;recommendation:string;advisoryOnly:true;globalLearningStatus:string;handoffDeliveryVerified:false;matches:{feedbackId:string;findingId:string;path:string;status:string;fieldChanged:boolean}[];regressionCount:number;unresolvedClaimCount:number};
type Packet={packetId:string;sourceBatch:string;sourceRevision:number;sourceAgentRun:string|null;sha256:string;input:Record<string,unknown>;linkedEvidence:Link|null};
export function FeedbackRevisionPanel({batchId,revision,request,approved,disabled,onOpenDraft}:{batchId:string;revision:number;request:Request;approved:boolean;disabled:boolean;onOpenDraft:(id:string)=>void}){
  const [feedback,setFeedback]=useState<Feedback[]>([]),[packets,setPackets]=useState<Summary[]>([]),[selected,setSelected]=useState<string[]>([]),[packet,setPacket]=useState<Packet|null>(null);
  const [busy,setBusy]=useState(false),[error,setError]=useState(''),[loaded,setLoaded]=useState(false),[target,setTarget]=useState(''),[message,setMessage]=useState('');
  const active=useRef(0),working=useRef(false),pending=useRef<{fingerprint:string;id:string}|null>(null);
  const path='/'+batchId+'/feedback-revision';
  useEffect(()=>()=>{active.current++;working.current=false;},[]);
  const locked=busy||disabled||approved;
  async function perform(action:(token:number)=>Promise<void>){
    if(working.current)return;
    const token=++active.current;working.current=true;setBusy(true);setError('');setMessage('');
    try{await action(token);}catch{if(active.current===token){setPacket(null);setError('Feedback packet or target QA is unavailable, disabled or conflicting. Refresh before retrying.');}}
    finally{if(active.current===token){setBusy(false);working.current=false;}}
  }
  async function load(token:number){
    const [h,p]=await Promise.all([request<{feedback:Feedback[]}>('/'+batchId+'/feedback'),request<Summary[]>(path)]);
    if(active.current===token){setFeedback(h.feedback.filter(f=>f.revision===revision));setPackets(p);setLoaded(true);}
  }
  function seal(){
    const ids=[...selected].sort(),fingerprint=JSON.stringify([revision,ids]);
    if(pending.current?.fingerprint!==fingerprint)pending.current={fingerprint,id:crypto.randomUUID()};
    const requestId=pending.current.id;
    void perform(async token=>{setPacket(null);const p=await request<Packet>(path,{requestId,expectedRevision:revision,feedbackIds:ids});if(active.current===token){setPacket(p);pending.current=null;setMessage('Immutable packet saved. No agent dispatched.');}await load(token);});
  }
  function open(id:string){
    void perform(async token=>{setPacket(null);setTarget('');const p=await request<Packet>(path+'/'+id);if(active.current===token)setPacket(p);});
  }
  function link(){
    if(!packet)return;
    const id=packet.packetId,hash=packet.sha256;
    void perform(async token=>{setPacket(null);const p=await request<Packet>(path+'/'+id+'/link',{targetAgentRun:target.trim(),expectedPacketSha256:hash,confirmLink:true});if(active.current===token){setPacket(p);setMessage('Advisory QA evidence linked. No approval or delivery attestation.');}});
  }
  return <section aria-label="Feedback revision handoff">
    <h2>Feedback-to-agent revision</h2>
    <p>Seal exact original concepts and selected Director corrections into a private, immutable handoff. This does not dispatch an agent. The existing v1 agent contract has no automatic feedback input.</p>
    <button disabled={busy||disabled} onClick={()=>void perform(load)}>Load revision packets</button>
    {busy&&<p role="status">Reading or saving revision evidence…</p>}{error&&<p role="alert">{error}</p>}{message&&<p role="status">{message}</p>}
    {loaded&&<>
      {!approved&&<><h3>Select current feedback (1–10)</h3>{feedback.map(f=><label key={f.id}><input type="checkbox" checked={selected.includes(f.id)} disabled={locked||(!selected.includes(f.id)&&selected.length>=10)} onChange={e=>setSelected(old=>e.target.checked?[...old,f.id]:old.filter(id=>id!==f.id))}/> Concept {f.conceptKey} · {f.field} · {f.severity} — {f.correction}</label>)}
      <button disabled={locked||selected.length===0||selected.length>10} onClick={seal}>Seal immutable revision input</button></>}
      <h3>Saved revision packets</h3>{packets.map(p=><button key={p.packetId} disabled={busy||disabled} onClick={()=>open(p.packetId)}>v{p.sourceRevision} · {p.sha256.slice(0,12)}</button>)}
    </>}
    {packet&&<article className="correction-history-entry">
      <h3>Sealed source v{packet.sourceRevision}</h3><p>Packet: <code>{packet.packetId}</code></p><p>SHA-256: <code>{packet.sha256}</code></p>
      <p>Source agent run: {packet.sourceAgentRun??'Manual concept batch'}</p>
      <button disabled={busy||disabled} onClick={()=>void navigator.clipboard.writeText(JSON.stringify({sha256:packet.sha256,input:packet.input},null,2)).then(()=>setMessage('Private packet copied. Share only with an authorized agent.'),()=>setError('Clipboard unavailable.'))}>Copy private revision input</button>
      <FeedbackAwarePreview key={packet.packetId+':'+packet.sha256} path={path+'/'+packet.packetId+'/offline-v2'} request={request} disabled={disabled||busy||approved||packet.sourceRevision!==revision} onOpenDraft={onOpenDraft}/>
      {packet.linkedEvidence?<><h4>Recorded advisory QA correspondence</h4><p>Target run: {packet.linkedEvidence.targetAgentRun}</p><p>Recommendation: {packet.linkedEvidence.recommendation} · {packet.linkedEvidence.regressionCount} regressions · {packet.linkedEvidence.unresolvedClaimCount} unresolved claims</p>
        <p>Handoff delivery NOT VERIFIED · Global learning NOT APPROVED. This is historical evidence, not current approval or proof of execution.</p>
        {packet.linkedEvidence.matches.map(m=><p key={m.feedbackId}>{m.path} · {m.status} · Field changed: {m.fieldChanged?'Yes':'No'} · QA finding {m.findingId}</p>)}</>:
        !approved&&packet.sourceRevision===revision&&<><label>Distinct completed target agent run UUID<input value={target} disabled={locked} onChange={e=>setTarget(e.target.value)}/></label>
        <button disabled={locked||!(/^[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/i.test(target.trim()))||target.trim()===packet.sourceAgentRun} onClick={link}>Verify and link advisory QA evidence</button></>}
    </article>}
  </section>;
}
