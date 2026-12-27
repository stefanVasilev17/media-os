import {useCallback,useEffect,useRef,useState} from 'react';
import {directorMutation} from '../auth/localSession';
type Readiness={ready:boolean;episodeKey:string;shotKey:string;selectedTakeId:string|null;narrationSha256:string|null;durationInFrames:number;cueFrames:Record<string,number>;expectedSourceCommit:string|null;blockers:string[]};
type Result={renderId?:string;status:string;compositionId?:string;progress?:number;error?:string;videoUrl?:string;currentSourceCommit?:boolean;universalVersionId?:string;reviewRunId?:string;sourceRevisionId?:string;rootCommit?:string;artifactSha256?:string;reviewLocked?:boolean};
type DirectorVoice={approvedCurrentRevision:boolean;selectedTakeId:string|null;narrationSha256:string};
type Props={packageId:string;refreshVersion:number;directorVoice?:DirectorVoice|null;lockedVideoUrl?:string;sourceRevisionId?:string|null;universalVersionId?:string|null;disabled?:boolean;quiet?:boolean;onLocked?:()=>void};
const COMPOSITION='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL';
async function checked<T>(response:Response):Promise<T>{if(!response.ok)throw Error('MediaOS '+response.status+': '+(await response.text()).slice(0,300));return response.json() as Promise<T>;}
export function Ep0072Shot04RenderPanel({packageId,refreshVersion,directorVoice,lockedVideoUrl,sourceRevisionId,universalVersionId,disabled=false,quiet=false,onLocked}:Props){
 const base='/api/v1/episode-packages/'+encodeURIComponent(packageId)+'/shots/SHOT04';
 const query=universalVersionId?'?universalVersionId='+encodeURIComponent(universalVersionId):sourceRevisionId?'?sourceRevisionId='+encodeURIComponent(sourceRevisionId):'';
 const [ready,setReady]=useState<Readiness|null>(null),[job,setJob]=useState<Result|null>(null),[error,setError]=useState(''),[busy,setBusy]=useState(false),[checking,setChecking]=useState(true),[consent,setConsent]=useState(false);
 const inFlight=useRef(false),requestVersion=useRef(0);
 const refresh=useCallback(async()=>{
  const current=++requestVersion.current;
  setChecking(true);setReady(null);setConsent(false);setError('');
  try{
   const [r,j]=await Promise.all([fetch(base+'/ep0072-render-readiness'+query,{cache:'no-store'}).then(checked<Readiness>),fetch(base+'/ep0072-render-status'+query,{cache:'no-store'}).then(checked<Result>)]);
   if(r.episodeKey!=='EP0072'||r.shotKey!=='SHOT04'||j.compositionId!==COMPOSITION)throw Error('Wrong SHOT receipt');
   if(current!==requestVersion.current)return;
   setReady(r);setJob(j);
  }catch(e){if(current===requestVersion.current)setError(String(e));}
  finally{if(current===requestVersion.current)setChecking(false);}
 },[base,query]);
 useEffect(()=>{setJob(null);void refresh();return()=>{requestVersion.current++;};},[refresh,refreshVersion,directorVoice?.selectedTakeId,directorVoice?.approvedCurrentRevision,directorVoice?.narrationSha256]);
 useEffect(()=>{if(job?.status!=='QUEUED'&&job?.status!=='RENDERING')return;const timer=window.setInterval(()=>void refresh(),5000);return()=>window.clearInterval(timer);},[job?.status,refresh]);
 useEffect(()=>{if(disabled)setConsent(false);},[disabled]);
 const voiceMatches=!quiet||!!directorVoice?.approvedCurrentRevision&&directorVoice.selectedTakeId===ready?.selectedTakeId&&directorVoice.narrationSha256===ready?.narrationSha256;
 const allowReview=!lockedVideoUrl||!!sourceRevisionId;
 const eligible=!!ready?.ready&&!!ready.selectedTakeId&&!!ready.expectedSourceCommit&&voiceMatches&&!checking&&!disabled&&!busy&&allowReview;
 const occupied=!!universalVersionId&&!!job?.renderId||job?.status==='QUEUED'||job?.status==='RENDERING'||(job?.status==='READY'&&job.currentSourceCommit!==false);
 async function queue(){
  if(!eligible||!ready||!consent||inFlight.current||occupied)return;
  if(!window.confirm('Render exactly one EP0072 SHOT04 candidate with the approved Take and verified provider cues? This uses bounded shared CPU and private object storage. No new voice generation.'))return;
  inFlight.current=true;setBusy(true);setError('');setConsent(false);
  try{
   const output=await checked<Result>(await directorMutation(base+'/ep0072-render',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({requestId:window.crypto.randomUUID(),expectedNarrationSha256:ready.narrationSha256,expectedVoiceTakeId:ready.selectedTakeId,expectedSourceCommit:ready.expectedSourceCommit,maximumFrames:ready.durationInFrames,confirmCpuRender:true,sourceRevisionId:universalVersionId?null:sourceRevisionId,universalVersionId})}));
   if(output.compositionId!==COMPOSITION)throw Error('Unexpected render composition');
   setJob(output);
  }catch(e){const failure=String(e)+' Inspect latest render before retrying.';await refresh();setError(failure);}
  finally{inFlight.current=false;setBusy(false);}
 }
 async function lockGraph(){
  if(!universalVersionId||!job?.renderId||job.universalVersionId!==universalVersionId||job.status!=='READY'||!job.reviewRunId||!job.sourceRevisionId||!job.rootCommit||!job.artifactSha256||job.reviewLocked||busy||disabled||inFlight.current)return;
  if(!window.confirm('LOCK this exact reviewed visual revision? Existing SHOT LOCKs and original artifacts remain unchanged.'))return;
  inFlight.current=true;setBusy(true);setError('');
  try{
   await checked(await directorMutation('/api/v1/control/development/runs/'+encodeURIComponent(job.reviewRunId)+'/scene-render',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({revisionId:job.sourceRevisionId,commitSha:job.rootCommit,confirmVisualLock:true,lockRenderId:job.renderId,artifactSha256:job.artifactSha256})}));
   await refresh();
  }catch(e){setError(String(e));}finally{inFlight.current=false;setBusy(false);}
 }
 async function lockCanonical(){
  if(!universalVersionId||!job?.renderId||job.universalVersionId!==universalVersionId||!job.reviewLocked||job.status!=='READY'||lockedVideoUrl||checking||busy||disabled||inFlight.current)return;
  if(!window.confirm('LOCK the exact reviewed SHOT04 MP4 as the canonical SHOT? Preserve the original SHOT01 film and all existing LOCKs. No new render or assembly.'))return;
  inFlight.current=true;setBusy(true);setError('');
  try{
   const film=await checked<{locks:{shotKey:string;renderId:string}[]}>(await directorMutation('/api/v1/episode-packages/'+encodeURIComponent(packageId)+'/film/locks/SHOT04',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({renderId:job.renderId,confirmLock:true})}));
   if(!film.locks.some(l=>l.shotKey==='SHOT04'&&l.renderId===job.renderId))throw Error('Unexpected canonical LOCK receipt. Refresh before retry.');
   onLocked?.();await refresh();
  }catch(e){setError(String(e));}finally{inFlight.current=false;setBusy(false);}
 }
 return <div className={quiet?'director-minimal-render director-minimal-new-render':'episode-package-voice-paid'}>
  {!quiet&&<h3>SHOT04 · Production render</h3>}
  <p className={quiet?'director-minimal-muted':undefined}>Challenge & signature · Premium payment objects</p>
  {sourceRevisionId&&ready?.expectedSourceCommit&&<p>Revision source: <code>{ready.expectedSourceCommit}</code></p>}
  {job?.status==='READY'&&job.currentSourceCommit===false&&<p>Previous render · not from the currently deployed scene source.</p>}
  <p className={quiet?'director-minimal-muted':undefined} role="status">{checking?'Checking render readiness…':ready?.ready&&voiceMatches?'READY FOR RENDER':ready?.blockers.length?'Not ready: '+ready.blockers.join(' · '):'Render preflight pending'}{ready?' · '+ready.durationInFrames+' frames · '+Object.keys(ready.cueFrames).length+' aligned phrases':''}</p>
  <button type="button" className={quiet?'director-minimal-subtle':'episode-preparation-secondary'} disabled={busy||checking||disabled} onClick={()=>void refresh()}>Refresh render readiness</button>
  {!occupied&&allowReview&&<><label className={quiet?'director-minimal-confirm':'episode-package-confirm'}><input type="checkbox" checked={consent} disabled={!eligible} onChange={e=>setConsent(e.target.checked)}/>I approve one new video render using Railway CPU and the existing approved voice.</label><button type="button" className={quiet?'director-minimal-primary':'episode-package-voice-primary'} disabled={!eligible||!consent||occupied} onClick={()=>void queue()}>{busy?'Queuing…':'Render SHOT04'}</button></>}
  {job&&job.status!=='EMPTY'&&<p role="status">{job.status}{typeof job.progress==='number'?' · '+job.progress+'%':''}{job.error?' · '+job.error:''}</p>}
  {lockedVideoUrl?<video key={lockedVideoUrl} controls playsInline preload="metadata" className={quiet?'director-minimal-video':undefined} style={{width:'100%'}} src={lockedVideoUrl} aria-label="Original locked SHOT04 video"/>:null}
  {allowReview&&job?.status==='READY'&&job.videoUrl&&<video key={job.videoUrl} controls playsInline preload="metadata" className={quiet?'director-minimal-video':undefined} style={{width:'100%'}} src={job.videoUrl} aria-label="SHOT04 review video"/>}
  {universalVersionId&&job?.status==='READY'&&job.universalVersionId===universalVersionId&&(job.reviewLocked?<p>Reviewed visual revision LOCKED.</p>:<button type="button" disabled={busy||disabled||!job.artifactSha256} onClick={()=>void lockGraph()}>LOCK visual revision</button>)}
  {universalVersionId&&job?.universalVersionId===universalVersionId&&job.reviewLocked&&job.status==='READY'&&!lockedVideoUrl&&<button type="button" disabled={busy||disabled||checking} onClick={()=>void lockCanonical()}>LOCK canonical SHOT04</button>}
  {lockedVideoUrl&&<p>Canonical SHOT04 LOCKED.</p>}
  {error&&<p role="alert">{error}</p>}
 </div>;
}
