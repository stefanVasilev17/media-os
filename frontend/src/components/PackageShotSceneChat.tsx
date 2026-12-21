import {useCallback,useEffect,useRef,useState} from 'react';
import {directorMutation} from '../auth/localSession';
import '../styles/shotRevisionAgent.css';

type Revision={revision:number;message:string;reply:string;visualDirection:string;changeSummary:string};
type Run={renderId:string;revision:number;status:string;progress:number;error?:string;artifactSha256?:string;videoUrl?:string;durationInFrames:number};
type State={shotKey:string;title:string;eligible:boolean;locked:boolean;aiReady:boolean;renderEnabled:boolean;blocker?:string;
  voiceTakeId?:string;maximumFrames?:number;revisions:Revision[];runs:Run[]};
type Preview={authorizationToken:string;model:string;maxChargeMicros:number;revision:number};

async function request<T>(path:string,body?:unknown,preview?:Preview):Promise<T>{
  const response=body===undefined?await fetch(path,{cache:'no-store'}):await directorMutation(path,{method:'POST',
    headers:{'Content-Type':'application/json',...(preview?{'X-MediaOS-Preview-Authorization':preview.authorizationToken,
      'X-MediaOS-AI-Max-Charge-Micros':String(preview.maxChargeMicros)}:{})},body:JSON.stringify(body)});
  if(!response.ok)throw Error('MediaOS '+response.status+': '+(await response.text()).slice(0,600));
  return response.json() as Promise<T>;
}

export function PackageShotSceneChat({packageId,shotKey,disabled=false,onRevisionState}:{
  packageId:string;shotKey:string;disabled?:boolean;onRevisionState?:(hasRevisions:boolean)=>void
}){
  const base='/api/v1/episode-packages/'+encodeURIComponent(packageId)+'/shots/'+encodeURIComponent(shotKey)+'/scene-chat';
  const [state,setState]=useState<State|null>(null),[message,setMessage]=useState(''),[preview,setPreview]=useState<Preview|null>(null);
  const [busy,setBusy]=useState(false),[error,setError]=useState('');
  const pending=useRef(false),generation=useRef(0);
  const apply=useCallback((value:State)=>{
    if(value.shotKey!==shotKey)throw Error('Wrong SHOT context');
    setState(value);onRevisionState?.(value.revisions.length>0||value.locked);
  },[shotKey,onRevisionState]);
  const refresh=useCallback(async()=>{
    const serial=++generation.current;
    try{const value=await request<State>(base);if(serial===generation.current)apply(value);}
    catch(cause){if(serial===generation.current)setError(String(cause));}
  },[base,apply]);
  useEffect(()=>{setState(null);setMessage('');setPreview(null);setError('');void refresh();return()=>{generation.current++;};},[refresh]);
  const running=state?.runs.some(r=>r.status==='QUEUED'||r.status==='RUNNING');
  useEffect(()=>{if(!running)return;const timer=window.setInterval(()=>void refresh(),5000);return()=>window.clearInterval(timer);},[running,refresh]);
  const revision=state?.revisions.at(-1)?.revision??0;
  const current=state?.runs.find(r=>r.revision===revision);
  const canEdit=!!state?.eligible&&!state.locked&&!state.blocker&&!!state.voiceTakeId&&!running&&!busy&&!disabled;
  async function perform(action:()=>Promise<void>){
    if(pending.current||disabled)return;
    pending.current=true;setBusy(true);setError('');
    try{await action();}catch(cause){setError(String(cause));setPreview(null);}
    finally{pending.current=false;setBusy(false);}
  }
  return <section className="shot-revision-panel" aria-label={shotKey+' DeepSeek scene chat'}>
    <h3>{shotKey} · DeepSeek Scene Chat</h3>
    {!state&&!error&&<p>Loading SHOT context…</p>}
    {error&&<p role="alert">{error}</p>}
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
        <textarea aria-label="SHOT correction" rows={3} maxLength={6000} disabled={!canEdit||!state.aiReady}
          value={message} onChange={e=>{setMessage(e.target.value);setPreview(null);}} placeholder="Describe the visual correction for this SHOT only."/>
        <div className="shot-revision-actions">
          <button type="button" disabled={!canEdit||!state.aiReady||!message.trim()} onClick={()=>void perform(async()=>{
            setPreview(await request<Preview>(base+'/preview',{expectedRevision:revision,message:message.trim()}));
          })}>Preview DeepSeek request</button>
          {preview&&<button type="button" disabled={!canEdit||!state.aiReady||preview.revision!==revision}
            onClick={()=>void perform(async()=>{
              apply(await request<State>(base+'/run',{expectedRevision:revision,message:message.trim()},preview));
              setPreview(null);setMessage('');
            })}>Approve DeepSeek · max ${(preview.maxChargeMicros/1000000).toFixed(6)}</button>}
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
  </section>;
}
