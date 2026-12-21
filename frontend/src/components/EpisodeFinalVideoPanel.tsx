import {useEffect,useState,type FormEvent} from 'react';
import {directorMutation} from '../auth/localSession';

type Assembly = {renderId:string; status:'QUEUED'|'RUNNING'|'SUCCEEDED'|'FAILED'; lineage:{shotKey:string;shotRevision:number;frames:number}[]; videoUrl?:string; downloadUrl?:string; artifactSha256?:string; error?:string};
type State = {ready:boolean;reason?:string;assembly?:Assembly};

export function EpisodeFinalVideoPanel({episodeId}:{episodeId:string}) {
  const url=`/api/v1/episodes/${encodeURIComponent(episodeId)}/final-video`;
  const [state,setState]=useState<State>();
  const [error,setError]=useState('');
  const [busy,setBusy]=useState(false);
  const assembly=state?.assembly;
  const active=assembly?.status==='QUEUED'||assembly?.status==='RUNNING';
  useEffect(()=>{
    const c=new AbortController(); let timer:number;
    async function refresh(){
      try {
        const res=await fetch(url,{signal:c.signal,cache:'no-store'});
        if(!res.ok) throw new Error(`Final video unavailable (HTTP ${res.status}).`);
        const data:State=await res.json();
        if(c.signal.aborted) return;
        setState(data); setError('');
        if(data.assembly?.status==='RUNNING'||data.assembly?.status==='QUEUED') timer=window.setTimeout(refresh,3000);
      } catch(e){ if(!c.signal.aborted) { setError(String(e)); if(active) timer=window.setTimeout(refresh,3000); } }
    }
    void refresh();
    return ()=>{c.abort();window.clearTimeout(timer);};
  },[url,active]);
  async function queue(event:FormEvent<HTMLFormElement>){
    event.preventDefault();
    const directorNote=String(new FormData(event.currentTarget).get('directorNote')||'').trim();
    if(busy||!state?.ready||(assembly&&assembly.status!=='FAILED')||directorNote.length<10||!window.confirm('Assemble every locked SHOT in the locked Script order?'))return;
    setBusy(true);setError('');
    try {
      const res=await directorMutation(url,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({decision:'DIRECTOR_APPROVE_FINAL_ASSEMBLY',directorNote,retryOf:assembly?.status==='FAILED'?assembly.renderId:undefined})});
      if(!res.ok)throw new Error((await res.json().catch(()=>null))?.message||`Assembly rejected (HTTP ${res.status}).`);
      setState({ready:true,assembly:await res.json()});
    }catch(e){setError(String(e));}finally{setBusy(false);}
  }
  return <section className="revision-video-panel" aria-label="Final episode video">
    <h2>Final episode video</h2>
    {error&&<p role="alert">{error}</p>}
    {!state&&!error&&<p>Checking the locked SHOTs…</p>}
    {state&&!state.ready&&<p>{state.reason}</p>}
    {state?.ready&&(!assembly||assembly.status==='FAILED')&&<form onSubmit={event=>void queue(event)}>
      <label>Director assembly note<textarea name="directorNote" minLength={10} maxLength={1200} required /></label>
      <button disabled={busy} type="submit">{assembly?.status==='FAILED'?'Approve assembly retry':'Approve final assembly'}</button>
    </form>}
    {assembly&&<><p role="status">Assembly: {assembly.status}</p>
      <ol>{assembly.lineage.map(row=><li key={row.shotKey}>{row.shotKey} · revision {row.shotRevision} · {row.frames} frames</li>)}</ol>
      {assembly.error&&<p role="alert">{assembly.error}</p>}
      {assembly.videoUrl&&<video aria-label="Final episode preview" controls playsInline preload="metadata" src={assembly.videoUrl}/>}
      {assembly.downloadUrl&&<p><a href={assembly.downloadUrl}>Download final MP4</a></p>}
      {assembly.artifactSha256&&<p>SHA-256 <code>{assembly.artifactSha256}</code></p>}
    </>}
  </section>;
}
