import {useCallback,useEffect,useRef,useState} from 'react';
import {directorMutation} from '../auth/localSession';
type Readiness={ready:boolean;episodeKey:string;shotKey:string;selectedTakeId:string|null;narrationSha256:string|null;durationInFrames:number;cueFrames:Record<string,number>;expectedSourceCommit:string;blockers:string[]};
type Result={renderId?:string;status:string;compositionId?:string;progress?:number;error?:string;videoUrl?:string};
type DirectorVoice={approvedCurrentRevision:boolean;selectedTakeId:string|null;narrationSha256:string};
type Props={packageId:string;refreshVersion:number;directorVoice?:DirectorVoice|null;disabled?:boolean;quiet?:boolean};
const COMPOSITION='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL';
async function checked<T>(response:Response):Promise<T>{if(!response.ok)throw Error('MediaOS '+response.status+': '+(await response.text()).slice(0,300));return response.json() as Promise<T>;}
export function Ep0072Shot04RenderPanel({packageId,refreshVersion,directorVoice,disabled=false,quiet=false}:Props){
 const base='/api/v1/episode-packages/'+encodeURIComponent(packageId)+'/shots/SHOT04';
 const [ready,setReady]=useState<Readiness|null>(null),[job,setJob]=useState<Result|null>(null),[error,setError]=useState(''),[busy,setBusy]=useState(false),[checking,setChecking]=useState(true),[consent,setConsent]=useState(false);
 const inFlight=useRef(false),requestVersion=useRef(0);
 const refresh=useCallback(async()=>{
  const current=++requestVersion.current;
  setChecking(true);setReady(null);setConsent(false);setError('');
  try{
   const [r,j]=await Promise.all([fetch(base+'/ep0072-render-readiness',{cache:'no-store'}).then(checked<Readiness>),fetch(base+'/ep0072-render-status',{cache:'no-store'}).then(checked<Result>)]);
   if(r.episodeKey!=='EP0072'||r.shotKey!=='SHOT04'||j.compositionId!==COMPOSITION)throw Error('Wrong SHOT receipt');
   if(current!==requestVersion.current)return;
   setReady(r);setJob(j);
  }catch(e){if(current===requestVersion.current)setError(String(e));}
  finally{if(current===requestVersion.current)setChecking(false);}
 },[base]);
 useEffect(()=>{void refresh();return()=>{requestVersion.current++;};},[refresh,refreshVersion,directorVoice?.selectedTakeId,directorVoice?.approvedCurrentRevision,directorVoice?.narrationSha256]);
 useEffect(()=>{if(job?.status!=='QUEUED'&&job?.status!=='RENDERING')return;const timer=window.setInterval(()=>void refresh(),5000);return()=>window.clearInterval(timer);},[job?.status,refresh]);
 useEffect(()=>{if(disabled)setConsent(false);},[disabled]);
 const voiceMatches=!quiet||!!directorVoice?.approvedCurrentRevision&&directorVoice.selectedTakeId===ready?.selectedTakeId&&directorVoice.narrationSha256===ready?.narrationSha256;
 const eligible=!!ready?.ready&&!!ready.selectedTakeId&&voiceMatches&&!checking&&!disabled&&!busy;
 const occupied=job?.status==='QUEUED'||job?.status==='RENDERING'||job?.status==='READY';
 async function queue(){
  if(!eligible||!ready||!consent||inFlight.current||occupied)return;
  if(!window.confirm('Render exactly one EP0072 SHOT04 candidate with the approved Take and verified provider cues? This uses bounded shared CPU and private object storage. No new voice generation.'))return;
  inFlight.current=true;setBusy(true);setError('');setConsent(false);
  try{
   const output=await checked<Result>(await directorMutation(base+'/ep0072-render',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({requestId:window.crypto.randomUUID(),expectedNarrationSha256:ready.narrationSha256,expectedVoiceTakeId:ready.selectedTakeId,expectedSourceCommit:ready.expectedSourceCommit,maximumFrames:ready.durationInFrames,confirmCpuRender:true})}));
   if(output.compositionId!==COMPOSITION)throw Error('Unexpected render composition');
   setJob(output);
  }catch(e){const failure=String(e)+' Inspect latest render before retrying.';await refresh();setError(failure);}
  finally{inFlight.current=false;setBusy(false);}
 }
 return <div className={quiet?'director-minimal-render director-minimal-new-render':'episode-package-voice-paid'}>
  {!quiet&&<h3>SHOT04 · Production render</h3>}
  <p className={quiet?'director-minimal-muted':undefined}>V2 · Challenge & signature · Premium payment objects</p>
  <p className={quiet?'director-minimal-muted':undefined} role="status">{checking?'Checking render readiness…':ready?.ready&&voiceMatches?'READY FOR RENDER':ready?.blockers.length?'Not ready: '+ready.blockers.join(' · '):'Render preflight pending'}{ready?' · '+ready.durationInFrames+' frames · '+Object.keys(ready.cueFrames).length+' aligned phrases':''}</p>
  <button type="button" className={quiet?'director-minimal-subtle':'episode-preparation-secondary'} disabled={busy||checking||disabled} onClick={()=>void refresh()}>Refresh render readiness</button>
  {!occupied&&<><label className={quiet?'director-minimal-confirm':'episode-package-confirm'}><input type="checkbox" checked={consent} disabled={!eligible} onChange={e=>setConsent(e.target.checked)}/>I approve one new video render using Railway CPU and the existing approved voice.</label><button type="button" className={quiet?'director-minimal-primary':'episode-package-voice-primary'} disabled={!eligible||!consent||occupied} onClick={()=>void queue()}>{busy?'Queuing…':'Render SHOT04'}</button></>}
  {job&&job.status!=='EMPTY'&&<p role="status">{job.status}{typeof job.progress==='number'?' · '+job.progress+'%':''}{job.error?' · '+job.error:''}</p>}
  {job?.status==='READY'&&job.videoUrl&&<video controls playsInline preload="metadata" className={quiet?'director-minimal-video':undefined} style={{width:'100%'}} src={job.videoUrl}/>}
  {error&&<p role="alert">{error}</p>}
 </div>;
}
