import {useCallback,useEffect,useRef,useState} from 'react';
import {directorMutation} from '../auth/localSession';
type Readiness={ready:boolean;episodeKey:string;shotKey:string;selectedTakeId:string|null;narrationSha256:string|null;durationInFrames:number;cueFrames:Record<string,number>;expectedSourceCommit:string;blockers:string[]};
type Result={renderId?:string;status:string;compositionId?:string;progress?:number;error?:string;videoUrl?:string};
const COMPOSITION='EP006-SHOT01-HUMAN-ACTION-V1-VISUAL';
async function checked<T>(response:Response):Promise<T>{if(!response.ok)throw Error('MediaOS '+response.status+': '+(await response.text()).slice(0,300));return response.json() as Promise<T>;}
export function Ep006Shot01RenderPanel({packageId,refreshVersion}:{packageId:string;refreshVersion:number}){
 const base='/api/v1/episode-packages/'+encodeURIComponent(packageId)+'/shots/SHOT01';
 const [ready,setReady]=useState<Readiness|null>(null),[job,setJob]=useState<Result|null>(null),[error,setError]=useState(''),[busy,setBusy]=useState(false),[consent,setConsent]=useState(false);
 const inFlight=useRef(false);
 const refresh=useCallback(async()=>{
  const [r,j]=await Promise.all([checked<Readiness>(await fetch(base+'/ep006-render-readiness',{cache:'no-store'})),checked<Result>(await fetch(base+'/ep006-render-status',{cache:'no-store'}))]);
  if(r.episodeKey!=='EP006'||r.shotKey!=='SHOT01'||(j.compositionId&&j.compositionId!==COMPOSITION))throw Error('Wrong SHOT receipt');
  setReady(r);setJob(j);setConsent(false);
 },[base]);
 useEffect(()=>{void refresh().catch(e=>setError(String(e)));},[refresh,refreshVersion]);
 useEffect(()=>{if(job?.status!=='QUEUED'&&job?.status!=='RENDERING')return;const timer=window.setInterval(()=>void refresh().catch(e=>setError(String(e))),5000);return()=>window.clearInterval(timer);},[job?.status,refresh]);
 async function queue(){
  if(!ready?.ready||!ready.selectedTakeId||!consent||inFlight.current||job?.status==='QUEUED'||job?.status==='RENDERING'||job?.status==='READY')return;
  if(!window.confirm('Render exactly one EP006 SHOT01 candidate with the approved Take and verified provider cues? This uses bounded shared CPU and private object storage. No new voice generation.'))return;
  inFlight.current=true;setBusy(true);setError('');setConsent(false);
  try{
   const output=await checked<Result>(await directorMutation(base+'/ep006-render',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({requestId:window.crypto.randomUUID(),expectedNarrationSha256:ready.narrationSha256,expectedVoiceTakeId:ready.selectedTakeId,expectedSourceCommit:ready.expectedSourceCommit,maximumFrames:ready.durationInFrames,confirmCpuRender:true})}));
   if(output.compositionId!==COMPOSITION)throw Error('Unexpected render composition');
   setJob(output);
  }catch(e){setError(String(e)+' Inspect latest render before retrying.');await refresh().catch(()=>undefined);}
  finally{inFlight.current=false;setBusy(false);}
 }
 const occupied=job?.status==='QUEUED'||job?.status==='RENDERING'||job?.status==='READY';
 return <section className="episode-package-voice-paid">
  <h3>SHOT01 · Production render</h3>
  <p>{ready?.ready?'READY FOR RENDER':'Render preflight pending'}{ready?' · '+ready.durationInFrames+' frames · '+Object.keys(ready.cueFrames).length+' aligned phrases':''}</p>
  {ready?.blockers.map(b=><p key={b}>{b}</p>)}
  <button type="button" className="episode-preparation-secondary" disabled={busy} onClick={()=>void refresh().catch(e=>setError(String(e)))}>Refresh render readiness</button>
  {!occupied&&<><label className="episode-package-confirm"><input type="checkbox" checked={consent} disabled={!ready?.ready||busy} onChange={e=>setConsent(e.target.checked)}/>I approve one bounded CPU render using the existing approved voice.</label><button type="button" className="episode-package-voice-primary" disabled={!ready?.ready||!consent||busy||occupied} onClick={()=>void queue()}>Render SHOT01</button></>}
  {job&&job.status!=='EMPTY'&&<p>{job.status}{typeof job.progress==='number'?' · '+job.progress+'%':''}{job.error?' · '+job.error:''}</p>}
  {job?.status==='READY'&&job.videoUrl&&<video controls preload="metadata" style={{width:'100%'}} src={job.videoUrl}/>}
  {error&&<p role="alert">{error}</p>}
 </section>;
}
