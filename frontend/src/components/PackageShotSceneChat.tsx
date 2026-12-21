import {useCallback,useEffect,useRef,useState} from 'react';
import {directorMutation} from '../auth/localSession';
import '../styles/shotRevisionAgent.css';

type Revision={revision:number;message:string;reply:string;visualDirection:string;changeSummary:string};
type Run={renderId:string;revision:number;status:string;progress:number;error?:string;artifactSha256?:string;videoUrl?:string;durationInFrames:number};
type State={shotKey:string;title:string;eligible:boolean;locked:boolean;aiReady:boolean;renderEnabled:boolean;blocker?:string;
  voiceTakeId?:string;maximumFrames?:number;revisions:Revision[];runs:Run[]};
async function request<T>(path:string,body?:unknown,signal?:AbortSignal):Promise<T>{
  const response=body===undefined?await fetch(path,{cache:'no-store',signal}):await directorMutation(path,{method:'POST',
    headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});
  if(!response.ok)throw Error('MediaOS '+response.status+': '+(await response.text()).slice(0,600));
  return response.json() as Promise<T>;
}

export function PackageShotSceneHistory({packageId,shotKey,disabled=false,onRevisionState}:{
  packageId:string;shotKey:string;disabled?:boolean;onRevisionState?:(hasRevisions:boolean)=>void
}){
  const base='/api/v1/episode-packages/'+encodeURIComponent(packageId)+'/shots/'+encodeURIComponent(shotKey)+'/scene-chat';
  const [state,setState]=useState<State|null>(null);
  const [busy,setBusy]=useState(false),[error,setError]=useState('');
  const pending=useRef(false),read=useRef<AbortController|null>(null);
  const callback=useRef(onRevisionState);
  useEffect(()=>{callback.current=onRevisionState;},[onRevisionState]);
  const apply=useCallback((value:State)=>{
    if(value.shotKey!==shotKey||!Array.isArray(value.revisions)||!Array.isArray(value.runs))throw Error('Invalid SHOT context');
    setState(value);callback.current?.(value.revisions.length>0||value.locked);
  },[shotKey]);
  const refresh=useCallback(async()=>{
    if(read.current)return;
    const controller=new AbortController();
    read.current=controller;
    const timer=window.setTimeout(()=>controller.abort(),15000);
    try {
      const value=await request<State>(base,undefined,controller.signal);
      if(read.current===controller){apply(value);setError('');}
    } catch(cause) {
      if(read.current===controller)setError(controller.signal.aborted?'SHOT context timed out. Try refreshing.':String(cause));
    } finally {
      window.clearTimeout(timer);
      if(read.current===controller)read.current=null;
    }
  },[base,apply]);
  useEffect(()=>{
    setState(null);setError('');void refresh();
    return()=>{const active=read.current;read.current=null;active?.abort();};
  },[refresh]);
  const running=state?.runs.some(r=>r.status==='QUEUED'||r.status==='RUNNING');
  useEffect(()=>{if(!running||busy)return;const timer=window.setInterval(()=>void refresh(),5000);return()=>window.clearInterval(timer);},[running,busy,refresh]);
  const revision=state?.revisions.at(-1)?.revision??0;
  const current=state?.runs.find(r=>r.revision===revision);
  const canEdit=!!state?.eligible&&!state.locked&&!state.blocker&&!!state.voiceTakeId&&!running&&!busy&&!disabled;
  async function perform(action:()=>Promise<void>){
    if(pending.current||disabled)return;
    pending.current=true;
    const active=read.current;read.current=null;active?.abort();
    setBusy(true);setError('');
    try{await action();}catch(cause){setError(String(cause));}
    finally{pending.current=false;setBusy(false);}
  }
  return <details className="shot-revision-panel">
    <summary>Earlier scene revisions and video history</summary>
    {!state&&!error&&<p role="status">Loading SHOT context…</p>}
    {error&&<p role="alert">{error}</p>}
    {!state&&error&&<button type="button" onClick={()=>void refresh()}>Refresh SHOT</button>}
    {state&&<>
      {state.locked&&<p role="status">Video LOCK — immutable, read-only history.</p>}
      {state.blocker&&<p role="status">{state.blocker}</p>}
      {state.eligible&&!state.aiReady&&<p>DeepSeek SHOT AI is disabled or not configured. No provider fallback.</p>}
      {state.voiceTakeId&&<p>Approved voice retained. Corrections change only the native visual scene.</p>}
      <div className="shot-revision-messages" aria-live="polite">
        {state.revisions.map(r=><div key={r.revision}>
          <div className="shot-revision-message user"><span>Director</span><p>{r.message}</p></div>
          <div className="shot-revision-message agent"><span>DeepSeek · V{r.revision}</span><p>{r.reply}</p>
            <p>{r.changeSummary}</p><details><summary>Native scene revision</summary><pre style={{whiteSpace:'pre-wrap'}}>{r.visualDirection}</pre></details>
          </div>
        </div>)}
      </div>
      {state.eligible&&!state.locked&&<>
        <div className="shot-revision-actions">
          {!!revision&&!current&&<button type="button" disabled={!canEdit||!state.renderEnabled||!state.maximumFrames}
            onClick={()=>void perform(async()=>{
              if(!window.confirm('Render one candidate V'+revision+' ('+state.maximumFrames+' frames) using the existing approved voice and Railway CPU?'))return;
              await request(base+'/render',{revision,maximumFrames:state.maximumFrames,decision:'DIRECTOR_APPROVE_VIDEO_RENDER'});
              await refresh();
            })}>Approve & Render V{revision}</button>}
        </div>
      </>}
      {state.runs.map(r=><article key={r.renderId}>
        <p>V{r.revision} · {r.status} · {r.progress}% {r.error||''}</p>
        {r.videoUrl&&<video controls playsInline preload="metadata" style={{width:'100%'}} src={r.videoUrl}/>}
        {r.videoUrl&&r.artifactSha256&&r.revision===revision&&!state.locked&&<button type="button" disabled={!canEdit||!state.renderEnabled}
          onClick={()=>void perform(async()=>{
            if(!window.confirm('LOCK the exact reviewed MP4 V'+r.revision+' permanently?'))return;
            apply(await request<State>(base+'/lock',{revision:r.revision,renderId:r.renderId,artifactSha256:r.artifactSha256,decision:'DIRECTOR_LOCK_VIDEO'}));
          })}>Video LOCK V{r.revision}</button>}
      </article>)}
      <button type="button" disabled={busy} onClick={()=>void refresh()}>Refresh SHOT</button>
    </>}
  </details>;
}
