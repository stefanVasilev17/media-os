import {useCallback,useEffect,useRef,useState} from 'react';
import {directorMutation} from '../auth/localSession';
const PACKAGE='9dac04aa-6177-4a24-8f82-3b76d9242c68';
const APPROVED_RENDER='78328b4d-6d3f-48e9-8ea9-5dc4beb86500';
const APPROVED_COMMIT='201ae58d7c65018858e13118af43aa2956e3be0f';
const PREVIOUS_RENDER='f8faf0a9-3eac-42ea-9e2d-72b4c6d414b4';
const SECOND_RENDER='2c67e4b3-45e2-4fc5-a479-a233ba4005ec';
const APPROVED_VIDEO='/api/v1/remotion/renders/'+APPROVED_RENDER+'/video';
type Candidate={status:string;shotKey:string;renderId:string;sourceCommit:string;durationInFrames:number;videoUrl:string;canLock:boolean;locked:boolean};
type Film={locks:{shotKey:string;renderId:string}[];state:string;shotCount:number;durationInFrames:number;renderIds:string[];videoUrl:string|null};
async function checked<T>(r:Response):Promise<T>{if(!r.ok)throw Error('MediaOS '+r.status+': '+(await r.text()).slice(0,300));return r.json() as Promise<T>;}
type DirectorVoice={approvedCurrentRevision:boolean;selectedTakeId:string|null;narrationSha256:string};
/** The Director-approved historical V5 asset is independent of the current application SHA. */
export function Ep0072Shot03RenderPanel({packageId,refreshVersion,disabled=false,quiet=false,onLocked}:{packageId:string;refreshVersion:number;directorVoice?:DirectorVoice|null;disabled?:boolean;quiet?:boolean;onLocked?:()=>void}){
 const base='/api/v1/episode-packages/'+encodeURIComponent(packageId)+'/film';
 const [candidate,setCandidate]=useState<Candidate|null>(null),[checking,setChecking]=useState(true),[busy,setBusy]=useState(false),[error,setError]=useState('');
 const inFlight=useRef(false),version=useRef(0);
 const refresh=useCallback(async()=>{
  const current=++version.current;setChecking(true);setError('');setCandidate(null);
  try{
   if(packageId!==PACKAGE)throw Error('Wrong EP0072 package');
   const items=await checked<Candidate[]>(await fetch(base+'/candidates/SHOT03',{cache:'no-store'}));
   const exact=Array.isArray(items)&&items.length===1?items[0]:null;
   if(!exact||exact.status!=='READY'||exact.shotKey!=='SHOT03'||exact.renderId!==APPROVED_RENDER||
      exact.sourceCommit!==APPROVED_COMMIT||exact.durationInFrames!==846||exact.videoUrl!==APPROVED_VIDEO||
      typeof exact.canLock!=='boolean'||typeof exact.locked!=='boolean'||(exact.canLock&&exact.locked))
    throw Error('Exact verified V5 MP4 is not available. No new render was started.');
   if(current===version.current)setCandidate(exact);
  }catch(e){if(current===version.current)setError(String(e));}
  finally{if(current===version.current)setChecking(false);}
 },[base,packageId]);
 useEffect(()=>{void refresh();return()=>{version.current++;};},[refresh,refreshVersion]);
 async function lock(){
  if(!candidate?.canLock||candidate.locked||disabled||checking||busy||inFlight.current||packageId!==PACKAGE)return;
  if(!window.confirm('Lock the exact Director-approved V5 SHOT03 MP4? SHOT01, SHOT02 and all original MP4s remain unchanged. No assembly, new video or voice will be generated.'))return;
  inFlight.current=true;setBusy(true);setError('');
  try{
   const film=await checked<Film>(await directorMutation(base+'/locks/SHOT03',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({renderId:APPROVED_RENDER,confirmLock:true})}));
   if(film.state!=='ASSEMBLY_REQUIRED'||film.shotCount!==3||film.durationInFrames!==0||
      film.locks.length!==3||film.locks[0].shotKey!=='SHOT01'||film.locks[0].renderId!==PREVIOUS_RENDER||
      film.locks[1].shotKey!=='SHOT02'||film.locks[1].renderId!==SECOND_RENDER||
      film.locks[2].shotKey!=='SHOT03'||film.locks[2].renderId!==APPROVED_RENDER||
      film.renderIds.length!==0||film.videoUrl!==null)
    throw Error('Unexpected lock receipt. Refresh saved status; no automatic retry.');
   setCandidate(old=>old?{...old,locked:true,canLock:false}:old);onLocked?.();
  }catch(e){setCandidate(null);setError(String(e)+' Refresh the saved status before any retry.');}
  finally{inFlight.current=false;setBusy(false);}
 }
 return <div className={quiet?'director-minimal-render director-minimal-new-render':'episode-package-voice-paid'}>
  <h3>SHOT03 · V5 Clean System Design</h3>
  <p>Director-approved private review. Publication is not approved.</p>
  {checking&&<p role="status">Verifying the exact saved V5 MP4…</p>}
  {candidate&&<>
   <p role="status">READY · 100% · 846 frames · 30 FPS</p>
   <video key={candidate.videoUrl} controls playsInline preload="metadata" style={{width:'100%'}} src={candidate.videoUrl}/>
   {candidate.locked?<p className="director-minimal-locked" role="status">SHOT03 locked · Original MP4 preserved · Assembly requires separate approval</p>:
    candidate.canLock?<button type="button" className="director-minimal-lock" disabled={disabled||checking||busy} onClick={()=>void lock()}>
     {busy?'Locking…':'Lock SHOT03 V5'}
    </button>:<p role="status">The saved MP4 is not lockable. Refresh verification.</p>}
  </>}
  <button type="button" className="episode-preparation-secondary" disabled={busy||checking||disabled} onClick={()=>{void refresh();onLocked?.();}}>Refresh saved V5 status</button>
  {error&&<p role="alert">{error}</p>}
 </div>;
}
