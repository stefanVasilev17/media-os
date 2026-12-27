import {useCallback,useEffect,useRef,useState} from 'react';
import {directorMutation} from '../auth/localSession';
type Readiness={ready:boolean;episodeKey:string;shotKey:string;selectedTakeId:string|null;narrationSha256:string|null;durationInFrames:number;cueFrames:Record<string,number>;expectedSourceCommit:string|null;blockers:string[];universalVersionId?:string|null;universalRenderReady?:boolean};
type Result={renderId?:string;status:string;compositionId?:string;progress?:number;error?:string;videoUrl?:string;currentSourceCommit?:boolean;universalVersionId?:string;reviewRunId?:string;sourceRevisionId?:string;commitSha?:string;artifactSha256?:string;reviewLocked?:boolean};
type DirectorVoice={approvedCurrentRevision:boolean;selectedTakeId:string|null;narrationSha256:string};
type Props={graphSelection?:import('./universalSceneChatMode.mjs').GraphRenderSelection;packageId:string;refreshVersion:number;directorVoice?:DirectorVoice|null;lockedVideoUrl?:string;sourceRevisionId?:string|null;disabled?:boolean;quiet?:boolean};
const COMPOSITION='EP0072-SHOT04-CHALLENGE-PROOF-V1-VISUAL';
async function checked<T>(response:Response):Promise<T>{if(!response.ok)throw Error('MediaOS '+response.status+': '+(await response.text()).slice(0,300));return response.json() as Promise<T>;}
export function Ep0072Shot04RenderPanel({packageId,refreshVersion,directorVoice,lockedVideoUrl,sourceRevisionId,graphSelection,disabled=false,quiet=false}:Props){
 const base='/api/v1/episode-packages/'+encodeURIComponent(packageId)+'/shots/SHOT04';
 const version=graphSelection?.versionId??null;
 const query=version?'?universalVersionId='+encodeURIComponent(version):sourceRevisionId?'?sourceRevisionId='+encodeURIComponent(sourceRevisionId):'';
 const [ready,setReady]=useState<Readiness|null>(null),[job,setJob]=useState<Result|null>(null),[error,setError]=useState(''),[busy,setBusy]=useState(false),[checking,setChecking]=useState(true),[consent,setConsent]=useState(false);
 const inFlight=useRef(false),requestVersion=useRef(0);
 const refresh=useCallback(async()=>{
  const current=++requestVersion.current;
  setChecking(true);setReady(null);setConsent(false);setError('');
  try{
   const [r,j]=await Promise.all([fetch(base+'/ep0072-render-readiness'+query,{cache:'no-store'}).then(checked<Readiness>),fetch(base+'/ep0072-render-status'+query,{cache:'no-store'}).then(checked<Result>)]);
   if(r.episodeKey!=='EP0072'||r.shotKey!=='SHOT04'||j.compositionId!==COMPOSITION||
      (r.universalVersionId??null)!==version||(version&&j.universalVersionId!==version))throw Error('Wrong SHOT or graph receipt');
   if(current!==requestVersion.current)return;
   setReady(r);setJob(j);
  }catch(e){if(current===requestVersion.current)setError(String(e));}
  finally{if(current===requestVersion.current)setChecking(false);}
 },[base,query,version]);
 useEffect(()=>{setJob(null);void refresh();return()=>{requestVersion.current++;};},[refresh,refreshVersion,directorVoice?.selectedTakeId,directorVoice?.approvedCurrentRevision,directorVoice?.narrationSha256]);
 useEffect(()=>{if(job?.status!=='QUEUED'&&job?.status!=='RENDERING')return;const timer=window.setInterval(()=>void refresh(),5000);return()=>window.clearInterval(timer);},[job?.status,refresh]);
 useEffect(()=>{if(disabled)setConsent(false);},[disabled]);
 const voiceMatches=!quiet||!!directorVoice?.approvedCurrentRevision&&directorVoice.selectedTakeId===ready?.selectedTakeId&&directorVoice.narrationSha256===ready?.narrationSha256;
 const allowReview=!lockedVideoUrl||!!sourceRevisionId;
 const eligible=!!ready?.ready&&!!ready.selectedTakeId&&!!ready.expectedSourceCommit&&voiceMatches&&!checking&&!disabled&&!busy&&allowReview&&!graphSelection?.busy&&(!version||ready.universalRenderReady===true&&ready.universalVersionId===version);
 const occupied=job?.status==='QUEUED'||job?.status==='RENDERING'||(job?.status==='READY'&&job.currentSourceCommit!==false);
 async function queue(){
  if(!eligible||!ready||!consent||inFlight.current||occupied)return;
  if(!window.confirm('Render exactly one EP0072 SHOT04 candidate with the approved Take and verified provider cues? This uses bounded shared CPU and private object storage. No new voice generation.'))return;
  inFlight.current=true;setBusy(true);setError('');setConsent(false);
  try{
   const output=await checked<Result>(await directorMutation(base+'/ep0072-render',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({requestId:window.crypto.randomUUID(),expectedNarrationSha256:ready.narrationSha256,expectedVoiceTakeId:ready.selectedTakeId,expectedSourceCommit:ready.expectedSourceCommit,maximumFrames:ready.durationInFrames,confirmCpuRender:true,sourceRevisionId:version?null:sourceRevisionId,universalVersionId:version})}));
   if(output.compositionId!==COMPOSITION||(version&&output.universalVersionId!==version))throw Error('Unexpected render composition or graph version');
   setJob(output);
  }catch(e){const failure=String(e)+' Inspect latest render before retrying.';await refresh();setError(failure);}
  finally{inFlight.current=false;setBusy(false);}
 }
 async function lockGraph(){
  if(!version||graphSelection?.busy||disabled||busy||!job?.renderId||!job.reviewRunId||!job.sourceRevisionId||!job.commitSha||!job.artifactSha256||job.universalVersionId!==version||job.status!=='READY'||job.reviewLocked)return;
  if(!window.confirm('LOCK the exact reviewed SHOT04 visual revision? Existing predecessor locks and original film remain unchanged.'))return;
  setBusy(true);setError('');
  try{
   const output=await checked<{renderId:string;universalVersionId:string;reviewLocked:boolean}>(await directorMutation('/api/v1/control/development/runs/'+job.reviewRunId+'/scene-render',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({revisionId:job.sourceRevisionId,commitSha:job.commitSha,confirmVisualLock:true,lockRenderId:job.renderId,artifactSha256:job.artifactSha256})}));
   if(output.renderId!==job.renderId||output.universalVersionId!==version||!output.reviewLocked)throw Error('Exact visual LOCK not confirmed');
   await refresh();
  }catch(e){setError(String(e));}finally{setBusy(false);}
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
  {version&&job?.status==='READY'&&job.universalVersionId===version&&job.reviewLocked&&<p role="status">Visual revision locked.</p>}
  {version&&job?.status==='READY'&&job.universalVersionId===version&&job.artifactSha256&&!job.reviewLocked&&<button type="button" className={quiet?'director-minimal-primary':'episode-package-voice-primary'} disabled={busy||disabled||graphSelection?.busy} onClick={()=>void lockGraph()}>LOCK visual revision</button>}
  {error&&<p role="alert">{error}</p>}
 </div>;
}
