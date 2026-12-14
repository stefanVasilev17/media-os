import {useCallback,useEffect,useRef,useState} from 'react';
import {directorMutation} from '../auth/localSession';
const PACKAGE='9dac04aa-6177-4a24-8f82-3b76d9242c68';
const COMPOSITION='EP0072-SHOT01-P2-V4-VISUAL';
const SOURCE='acc5df8a42ac7d1ae289ab347ab47a522bfffc097645a4d98cd265baee267a5b';
const NARRATION='1e6c9a07697991271b12dc824acdb6857413ad0853f43440ed6fecf5a1ff8029';
type Ready={ready:boolean;episodeKey:string;shotKey:string;packageId:string;selectedTakeId:string|null;narrationSha256:string|null;sourceSha256:string;durationInFrames:number;cueFrames:Record<string,number>;expectedSourceCommit:string;blockers:string[]};
type Job={status:string;compositionId:string;renderId?:string;progress?:number;error?:string;videoUrl?:string};
async function checked<T>(r:Response):Promise<T>{if(!r.ok)throw Error('MediaOS '+r.status+': '+(await r.text()).slice(0,300));return r.json() as Promise<T>;}
type DirectorVoice={approvedCurrentRevision:boolean;selectedTakeId:string|null;narrationSha256:string};
export function Ep0072Shot01RenderPanel({packageId,refreshVersion,directorVoice,disabled=false,quiet=false}:{packageId:string;refreshVersion:number;directorVoice?:DirectorVoice|null;disabled?:boolean;quiet?:boolean}){
 const base='/api/v1/episode-packages/'+encodeURIComponent(packageId)+'/shots/SHOT01';
 const [ready,setReady]=useState<Ready|null>(null),[job,setJob]=useState<Job|null>(null),[error,setError]=useState(''),[busy,setBusy]=useState(false),[checking,setChecking]=useState(true),[consent,setConsent]=useState(false),[uncertain,setUncertain]=useState(false);
 const inFlight=useRef(false),version=useRef(0);
 const refresh=useCallback(async()=>{
  const current=++version.current;setChecking(true);setReady(null);setConsent(false);setError('');
  try{
   if(packageId!==PACKAGE)throw Error('Wrong EP0072 package');
   const [r,j]=await Promise.all([fetch(base+'/ep0072-render-readiness',{cache:'no-store'}).then(checked<Ready>),fetch(base+'/ep0072-render-status',{cache:'no-store'}).then(checked<Job>)]);
   if(r.packageId!==PACKAGE||r.episodeKey!=='EP0072'||r.shotKey!=='SHOT01'||j.compositionId!==COMPOSITION)throw Error('Wrong P2 render receipt');
   if(current!==version.current)return;setReady(r);setJob(j);
   if(j.renderId)setUncertain(false);
  }catch(e){if(current===version.current)setError(String(e));}
  finally{if(current===version.current)setChecking(false);}
 },[base,packageId]);
 useEffect(()=>{void refresh();return()=>{version.current++;};},[refresh,refreshVersion,directorVoice?.selectedTakeId,directorVoice?.approvedCurrentRevision,directorVoice?.narrationSha256]);
 useEffect(()=>{if(disabled)setConsent(false);},[disabled]);
 useEffect(()=>{if(job?.status!=='QUEUED'&&job?.status!=='RENDERING')return;const timer=window.setInterval(()=>void refresh(),5000);return()=>window.clearInterval(timer);},[job?.status,refresh]);
 const occupied=['QUEUED','RENDERING','READY'].includes(job?.status??'');
 const voiceMatches=!quiet||!!directorVoice?.approvedCurrentRevision&&directorVoice.selectedTakeId===ready?.selectedTakeId&&directorVoice.narrationSha256===ready?.narrationSha256;
 const eligible=voiceMatches&&!disabled&&!!ready?.ready&&ready.sourceSha256===SOURCE&&ready.narrationSha256===NARRATION&&!!ready.selectedTakeId&&Object.keys(ready.cueFrames).length===8&&!!job&&!checking&&!busy&&!uncertain&&!occupied;
 async function queue(){
  if(!eligible||!ready||!consent||inFlight.current)return;
  if(!window.confirm('Render exactly one EP0072 SHOT01 P2 review using the approved private Take and real cues? This uses existing Railway CPU and private object storage. No new voice generation.'))return;
  inFlight.current=true;setBusy(true);setConsent(false);setError('');
  try{
   const output=await checked<Job>(await directorMutation(base+'/ep0072-render',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({requestId:window.crypto.randomUUID(),expectedNarrationSha256:ready.narrationSha256,expectedVoiceTakeId:ready.selectedTakeId,expectedSourceCommit:ready.expectedSourceCommit,maximumFrames:ready.durationInFrames,confirmCpuRender:true})}));
   if(output.compositionId!==COMPOSITION||!output.renderId)throw Error('Unexpected render receipt');setJob(output);
  }catch(e){setUncertain(true);const failure=String(e)+' Inspect latest render; no automatic retry.';await refresh();setError(failure);}
  finally{inFlight.current=false;setBusy(false);}
 }
 return <div className={quiet?'director-minimal-render director-minimal-new-render':'episode-package-voice-paid'}>
  <h3>SHOT01 · P2 v4 Living Payment Architecture</h3>
  <p>Private Director review — render, watch, request corrections. Not approved for publication.</p>
  <p role="status">{checking?'Checking live render readiness…':eligible?'READY FOR RENDER':ready?.blockers.length?'Not ready: '+ready.blockers.join(' · '):'Render preflight pending'}{ready?' · '+ready.durationInFrames+' frames · '+Object.keys(ready.cueFrames).length+' aligned phrases':''}</p>
  <button type="button" className="episode-preparation-secondary" disabled={busy||checking||disabled} onClick={()=>void refresh()}>Refresh render readiness</button>
  <label className="episode-package-confirm"><input type="checkbox" checked={consent} disabled={!eligible} onChange={e=>setConsent(e.target.checked)}/>I approve one new video render using Railway CPU and the existing approved voice.</label>
  <button type="button" className="episode-package-voice-primary" disabled={!eligible||!consent} onClick={()=>void queue()}>{busy?'Queuing…':'Render SHOT01'}</button>
  {uncertain&&<p role="alert">Previous result is uncertain. Inspect existing job before a separate deliberate retry.</p>}
  {job&&job.status!=='EMPTY'&&<p role="status">{job.status}{typeof job.progress==='number'?' · '+job.progress+'%':''}{job.error?' · '+job.error:''}</p>}
  {job?.status==='READY'&&job.videoUrl&&<video controls playsInline preload="metadata" style={{width:'100%'}} src={job.videoUrl}/>}
  {error&&<p role="alert">{error}</p>}
 </div>;
}
