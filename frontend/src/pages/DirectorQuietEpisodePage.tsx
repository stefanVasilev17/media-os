import {directorMutation} from '../auth/localSession';
import {DirectorShotChat} from '../components/DirectorShotChat';
import {DIRECTOR_CHAT_VISIBLE} from '../lib/directorChat';
import {clock,nextShot,shotProgress,wordCount,type ShotVoice} from '../lib/shotProgress';
import {PackageShotSceneHistory} from '../components/PackageShotSceneChat';
import {importedEpisodeRoute} from '../api/episodePackageApi';
import { episodePreparationApi } from '../api/episodePreparationApi';
import { listEpisodeWorkspaces } from '../api/episodeWorkspaceApi';
import {useCallback,useEffect,useRef,useState} from 'react';
import {Check,ChevronLeft,ChevronRight,Download,Play,RefreshCw} from 'lucide-react';
import '../styles/directorQuietEpisode.css';
import {EpisodePublishingStudio} from '../components/EpisodePublishingStudio';
import {EpisodeReelsStudio} from '../components/EpisodeReelsStudio';
import {EpisodeDistributionStudio} from '../components/EpisodeDistributionStudio';
import {EpisodeReviewStudio} from '../components/EpisodeReviewStudio';
import {Ep006Shot01RenderPanel} from '../components/Ep006Shot01RenderPanel';
import {Ep007Shot01RenderPanel} from '../components/Ep007Shot01RenderPanel';
import {Ep0072Shot01RenderPanel} from '../components/Ep0072Shot01RenderPanel';
import {Ep0072Shot02RenderPanel} from '../components/Ep0072Shot02RenderPanel';
import {Ep0072Shot03RenderPanel} from '../components/Ep0072Shot03RenderPanel';
import {Ep0072Shot04RenderPanel} from '../components/Ep0072Shot04RenderPanel';
import {Ep007Shot02RenderPanel} from '../components/Ep007Shot02RenderPanel';
import {Ep007Shot03RenderPanel} from '../components/Ep007Shot03RenderPanel';
import {Ep007Shot04RenderPanel} from '../components/Ep007Shot04RenderPanel';
import {Ep007Shot05RenderPanel} from '../components/Ep007Shot05RenderPanel';
import {Ep007Shot06RenderPanel} from '../components/Ep007Shot06RenderPanel';
import {AuthoredSceneRenderPanel} from '../components/AuthoredSceneRenderPanel';
import {RenderAllPanel} from '../components/RenderAllPanel';
import {VoiceAllPanel} from '../components/VoiceAllPanel';
import {shown,voicesOpen,type VoiceAllState} from '../lib/voiceAll';
import type {RenderAllState} from '../lib/renderAll';

type Shot={shotKey:string;title:string};
type Episode={packageId:string;episodeKey:string;title:string;shots:Shot[]};
type Take={id:string;takeNumber:number;revision:number;durationSeconds:number|null;deliveryMode?:string};
type Voice={
  shotKey:string;revision:number;narration:string;voiceDirection:string;
  narrationSha256:string;takes:Take[];selectedTakeId:string|null;
  approvedCurrentRevision:boolean;canGenerate:boolean;canGenerateSlow:boolean;
  generationStatus:string;blockedReason:string;
};
type Readiness={
  ready:boolean;episodeKey:string;shotKey:string;selectedTakeId:string|null;
  narrationSha256:string|null;expectedSourceCommit:string;durationInFrames:number;
  blockers:string[];nextAction:string;
};
type Render={renderId:string;status:string;progress?:number;videoUrl?:string;compositionId?:string};
type SavedRender={renderId:string;shotKey:string;status:'READY';videoUrl:string;
  durationInFrames:number;scriptRevision:number;sourceCommit:string;
  finishedAt:string;canLock:boolean;locked:boolean};
type ShotLock={shotKey:string;renderId:string;lockedAt:string};
type FilmState={locks:ShotLock[];shotCount:number;videoUrl:string|null;
  state:string;renderIds:string[];durationInFrames:number;error?:string;preferOriginalPlayback?:boolean;filmId?:string|null;firstPassProduction?:boolean;assemblyAvailable?:boolean;assemblyFrames?:number};

type Tab='SHOT'|'FULL'|'PUBLISHING'|'REELS'|'DISTRIBUTION'|'REVIEW';
const tabs:[Tab,string][]=[['SHOT','SHOTs'],['FULL','Full Video'],['PUBLISHING','Publishing'],['REELS','Reels'],['DISTRIBUTION','Distribution'],['REVIEW','Review']];
// Every SHOT opens as a fresh screen so paid request IDs never cross SHOTs. This keeps that switch from flashing empty.
const seen=new Map<string,{episode:Episode;film:FilmState|null;voices:ShotVoice[]|null}>();

const base='/api/v1/episode-packages';
const compositions:Record<string,string>={
  SHOT01:'EP004-SHOT01-ORDINARY-WORKDAY-V1-VISUAL',
  SHOT02:'EP004-SHOT02-TWO-GATEWAYS-V1-VISUAL',
  SHOT03:'EP004-SHOT03-LIVING-GATEWAYS-V1-VISUAL',
  SHOT04:'EP004-SHOT04-CONTINUOUS-GATEWAYS-V1-VISUAL',
  SHOT05:'EP004-SHOT05-LIVING-ROUTE-CAUSALITY-V1-VISUAL',
  SHOT06:'EP004-SHOT06-SERVER-FLEET-V1-VISUAL',
  SHOT07:'EP004-SHOT07-CASCADING-FAILURE-V1-VISUAL',
  SHOT08:'EP004-SHOT08-REGIONAL-CONTAINMENT-V1-VISUAL',
  SHOT09:'EP004-SHOT09-HEALTH-VS-READINESS-V1-VISUAL',
  SHOT10:'EP004-SHOT10-CONTROLLED-RECOVERY-V1-VISUAL',
  SHOT11:'EP004-SHOT11-INCIDENT-CLOCK-V1-VISUAL',
  SHOT12:'EP004-SHOT12-CONTROLLED-RESTORATION-V1-VISUAL',
  SHOT13:'EP004-SHOT13-RESILIENT-DESIGN-V1-VISUAL',
  SHOT14:'EP004-SHOT14-ARCHITECTURE-PARADOX-V1-VISUAL',
  SHOT15:'EP004-SHOT15-HUMAN-CONSEQUENCE-V1-VISUAL'
};
async function result<T>(response:Response):Promise<T>{
  if(!response.ok)throw Error('HTTP '+response.status+': '+(await response.text()).slice(0,270));
  return response.json() as Promise<T>;
}
const errorText=(cause:unknown)=>cause instanceof Error?cause.message:String(cause);
const lockedVideoUrl=(renderId:string)=>
  '/api/v1/remotion/renders/'+encodeURIComponent(renderId)+'/video';

export function DirectorQuietEpisodePage({packageId,requestedShot,requestedTab}:{packageId:string;requestedShot?:string|null;requestedTab?:string|null}){
  const remembered=seen.get(packageId);
  const [episode,setEpisode]=useState<Episode|null>(remembered?.episode??null);
  const [activeShot,setActiveShot]=useState(requestedShot??'SHOT01');
  const [tab,setTab]=useState<Tab>(()=>tabs.find(([key])=>key===requestedTab?.toUpperCase())?.[0]??'SHOT');
  const [voice,setVoice]=useState<Voice|null>(null);
  const [script,setScript]=useState('');
  const [direction,setDirection]=useState('');
  const [chosenTake,setChosenTake]=useState('');
  const [readiness,setReadiness]=useState<Readiness|null>(null);
  const [render,setRender]=useState<Render|null>(null);
  const [savedRenders,setSavedRenders]=useState<SavedRender[]>([]);
  const [checkingSaved,setCheckingSaved]=useState(false);
  const [film,setFilm]=useState<FilmState|null>(remembered?.film??null);
  const [filmChecked,setFilmChecked]=useState(!!remembered?.film);
  const [voices,setVoices]=useState<ShotVoice[]|null>(remembered?.voices??null);
  const [filmError,setFilmError]=useState('');
  const [renderAll,setRenderAll]=useState<RenderAllState|null>(null);
  const [reviewShot,setReviewShot]=useState<string|null>(null);
  const [voiceAll,setVoiceAll]=useState<VoiceAllState|null>(null);
  const [voicesVersion,setVoicesVersion]=useState(0);
  const [exportError,setExportError]=useState('');
  const [exporting,setExporting]=useState('');
  const [fullPlaybackError,setFullPlaybackError]=useState('');
  const [fallbackIndex,setFallbackIndex]=useState<number|null>(null);
  const [loading,setLoading]=useState(true);
  const [busy,setBusy]=useState('');
  const [error,setError]=useState('');
  const [notice,setNotice]=useState('');
  const [voiceConsent,setVoiceConsent]=useState(false);
  const [cpuConsent,setCpuConsent]=useState(false);
  const voiceRequest=useRef<string|null>(null);
  const cpuRequest=useRef<string|null>(null);
  const serial=useRef(0);
  const savedSerial=useRef(0);
  async function openFactoryWorkspace(openShot=false) {
    if (!episode || busy || !/^EP(?:009|0[1-9][0-9]|[1-9][0-9]{2})$/.test(episode.episodeKey)) return;
    setBusy('factory');setError('');
    try {
      const existing = (await listEpisodeWorkspaces()).find(item => item.episodeNumber === episode.episodeKey);
      if (existing) {
        window.location.hash = '#/episodes/' + existing.id + (openShot ? '/video?shot='+encodeURIComponent(activeShot.replace('SHOT','SHOT ')) : '/prepare');return;
      }
      if (!window.confirm('Create a new Director workspace for this approved package? Original package, takes and locks remain unchanged.')) return;
      const created = await episodePreparationApi.create(episode.episodeKey, episode.title,
        'Develop the Director-approved episode package ' + packageId + ': ' + episode.title, '');
      window.location.hash = '#/episodes/' + created.id + '/prepare';
    } catch (reason) { setError(errorText(reason)); }
    finally { setBusy(''); }
  }
  const root=base+'/'+encodeURIComponent(packageId);
  const shotRoot=root+'/shots/'+encodeURIComponent(activeShot);
  const editing=!!voice&&(script!==voice.narration||direction!==voice.voiceDirection);
  const ep006Shot01=episode?.episodeKey==='EP006'&&activeShot==='SHOT01';
  const ep007Shot01=episode?.episodeKey==='EP007'&&activeShot==='SHOT01';
  const ep0072Shot01=episode?.episodeKey==='EP0072'&&activeShot==='SHOT01';
  const ep0072Shot02=episode?.episodeKey==='EP0072'&&activeShot==='SHOT02';
  const ep0072Shot03=episode?.episodeKey==='EP0072'&&activeShot==='SHOT03';
  const ep0072Shot04=episode?.episodeKey==='EP0072'&&activeShot==='SHOT04';
  const [codingSelection,setCodingSelection]=useState<{scope:string;id:string|null;legacy:boolean;graph?:{versionId:string|null;busy:boolean}}>();
  const codingScope=packageId+':'+activeShot;
  const graphSelection=ep0072Shot04&&codingSelection?.scope===codingScope?codingSelection.graph:undefined;
  const selectedUnadmitted=codingSelection?.scope===codingScope&&!!codingSelection.id&&!graphSelection?.versionId;
  const [shot04Selection,setShot04Selection]=useState<{packageId:string;id:string|null}>();
  const sourceRevisionId=ep0072Shot04&&shot04Selection?.packageId===packageId?shot04Selection?.id??null:null;
  const ep007Shot02=episode?.episodeKey==='EP007'&&activeShot==='SHOT02';
  const ep007Shot03=episode?.episodeKey==='EP007'&&activeShot==='SHOT03';
  const ep007Shot04=episode?.episodeKey==='EP007'&&activeShot==='SHOT04';
  const ep007Shot05=episode?.episodeKey==='EP007'&&activeShot==='SHOT05';
  const ep007Shot06=episode?.episodeKey==='EP007'&&activeShot==='SHOT06';
  const premiumShot=episode?.episodeKey==='EP005'&&(activeShot==='SHOT01'||activeShot==='SHOT02'||activeShot==='SHOT03'||activeShot==='SHOT04'||activeShot==='SHOT05'||activeShot==='SHOT06'||activeShot==='SHOT07'||activeShot==='SHOT08'||activeShot==='SHOT09'||activeShot==='SHOT10'||activeShot==='SHOT11'||activeShot==='SHOT12');
  const target=episode?.episodeKey==='EP004'?compositions[activeShot]:premiumShot?(activeShot==='SHOT12'?'EP005-SHOT12-REUSE-FINALE-V1-VISUAL':activeShot==='SHOT11'?'EP005-SHOT11-DELIVERY-COST-V1-VISUAL':activeShot==='SHOT10'?'EP005-SHOT10-BYTE-HIT-RATIO-V1-VISUAL':activeShot==='SHOT09'?'EP005-SHOT09-FAILOVER-CORRECT-DESTINATION-V1-VISUAL':activeShot==='SHOT08'?'EP005-SHOT08-MULTI-REGION-RELEASE-V1-VISUAL':activeShot==='SHOT07'?'EP005-SHOT07-DOWNLOADING-IN-PIECES-V1-VISUAL':activeShot==='SHOT06'?'EP005-SHOT06-CACHE-KEY-TRAP-V1-VISUAL':activeShot==='SHOT05'?'EP005-SHOT05-RIGHT-TO-DOWNLOAD-V1-VISUAL':activeShot==='SHOT04'?'EP005-SHOT04-DUPLICATE-WORK-V1-VISUAL':activeShot==='SHOT03'?'EP005-SHOT03-COLD-CACHE-V1-VISUAL':activeShot==='SHOT02'?'EP005-SHOT02-ENGINEERING-TIME-V1-VISUAL':'EP005-SHOT01-GTA-TRAFFIC-SHOCK-V1-VISUAL'):undefined;
  // Every SHOT without a historical dedicated panel uses the one general hand-written scene path.
  const authoredShot=!!activeShot&&!!episode&&!target&&!['EP001','EP002','EP003'].includes(episode.episodeKey)
    &&!(ep006Shot01||ep007Shot01||ep007Shot02||ep007Shot03||ep007Shot04||ep007Shot05||ep007Shot06||ep0072Shot01||ep0072Shot02||ep0072Shot03||ep0072Shot04);
  const renderMatches=!!voice?.approvedCurrentRevision&&!!readiness?.ready
    &&readiness.episodeKey===episode?.episodeKey&&readiness.shotKey===activeShot
    &&readiness.selectedTakeId===voice.selectedTakeId
    &&readiness.narrationSha256===voice.narrationSha256;

  const refreshFilm=useCallback(async()=>{
    setFilmError('');
    if(episode?.episodeKey==='EP003'){
      const legacy=await result<{status:string;videoUrl?:string;durationInFrames?:number}>(
        await fetch('/api/v1/remotion/renders/ep003/cumulative/latest-successful',
          {cache:'no-store'}));
      setFilm({locks:[],shotCount:legacy.status==='READY'?11:0,
        videoUrl:legacy.status==='READY'?legacy.videoUrl??null:null,
        state:legacy.status==='READY'?'READY':'EMPTY',renderIds:[],
        durationInFrames:legacy.durationInFrames??0});
      return;
    }
    if(!episode)return;
    const response=await fetch(root+'/film',{cache:'no-store'});
    if(response.status===404){setFilm(null);return;}
    const data=await result<FilmState>(response);
    setFilm(data);
  },[root,episode?.episodeKey]);

  useEffect(()=>{
    let active=true;
    const requested=requestedShot;
    setLoading(true);setError('');
    void fetch(root,{cache:'no-store'}).then(result<Episode>).then(data=>{
      if(!active)return;
      setEpisode(data);
      setActiveShot(requested&&data.shots.some(s=>s.shotKey===requested)
        ?requested:data.shots[0]?.shotKey??'SHOT01');
    }).catch(e=>{if(active)setError(errorText(e));})
      .finally(()=>{if(active)setLoading(false);});
    return()=>{active=false;};
  },[root,requestedShot]);

  const refreshVoice=useCallback(async()=>{
    const shot=activeShot;
    const data=await result<Voice>(await fetch(root+'/shots/'+encodeURIComponent(shot)+'/voice',
      {cache:'no-store'}));
    if(data.shotKey!==shot)throw Error('Voice returned a different SHOT. No action was taken.');
    setVoice(data);setScript(data.narration);setDirection(data.voiceDirection);
    setChosenTake(data.selectedTakeId??'');setVoiceConsent(false);
    return data;
  },[root,activeShot]);

  const refreshSavedRenders=useCallback(async()=>{
    const shot=activeShot;
    const request=++savedSerial.current;
    setCheckingSaved(true);
    try{
      const videos=await result<SavedRender[]>(await fetch(
        root+'/film/candidates/'+encodeURIComponent(shot),{cache:'no-store'}));
      if(request!==savedSerial.current)return;
      if(!Array.isArray(videos)||videos.some(item=>item.shotKey!==shot
          ||item.status!=='READY'))
        throw Error('MediaOS returned unexpected saved MP4 data.');
      setSavedRenders(videos);
    }finally{
      if(request===savedSerial.current)setCheckingSaved(false);
    }
  },[root,activeShot]);

  useEffect(()=>{
    if(episode?.episodeKey!=='EP004'&&episode?.episodeKey!=='EP005')return;
    setSavedRenders([]);
    void refreshSavedRenders().catch(reason=>setError(
      'Saved videos could not be loaded: '+errorText(reason)));
    return()=>{savedSerial.current++;};
  },[episode?.episodeKey,refreshSavedRenders]);

  const refreshRender=useCallback(async()=>{
    const shot=activeShot;
    if(!target){
      setReadiness(null);setRender(null);return;
    }
    const ready=await result<Readiness>(await fetch(root+'/shots/'+shot+(premiumShot?'/premium-render-readiness':'/render-readiness'),
      {cache:'no-store'}));
    if(ready.episodeKey!==episode?.episodeKey||ready.shotKey!==shot)
      throw Error('Wrong SHOT returned by render readiness.');
    const composition=target;
    const latest=/^[a-f0-9]{40}$/.test(ready.expectedSourceCommit)
      ?await result<Render>(await fetch('/api/v1/remotion/renders/compositions/'
        +encodeURIComponent(composition)+'/latest?profile=REVIEW&sourceCommit='
        +encodeURIComponent(ready.expectedSourceCommit),{cache:'no-store'})):null;
    setReadiness(ready);setCpuConsent(false);
    setRender(latest?.status==='EMPTY'?null:latest);
  },[root,activeShot,episode?.episodeKey,target,premiumShot]);

  useEffect(()=>{
    if(!episode)return;
    const current=++serial.current;let active=true;
    setVoice(null);setRender(null);setReadiness(null);
    setError('');setNotice('');setCpuConsent(false);setVoiceConsent(false);
    setScript('');setDirection('');setChosenTake('');
    void fetch(root+'/shots/'+encodeURIComponent(activeShot)+'/voice',{cache:'no-store'})
      .then(result<Voice>).then(v=>{
        if(!active||current!==serial.current)return;
        if(v.shotKey!==activeShot)throw Error('Wrong SHOT voice response.');
        setVoice(v);setScript(v.narration);setDirection(v.voiceDirection);
        setChosenTake(v.selectedTakeId??'');
      }).catch(e=>{if(active&&current===serial.current)setError(errorText(e));});
    return()=>{active=false;serial.current++;};
  },[activeShot,root,episode?.episodeKey]);

  useEffect(()=>{
    let active=true;
    setFilm(seen.get(packageId)?.film??null);setFilmError('');
    if(!episode)return;
    const filmRequest=episode.episodeKey==='EP003'
      ?fetch('/api/v1/remotion/renders/ep003/cumulative/latest-successful',
        {cache:'no-store'}).then(result<{status:string;videoUrl?:string;durationInFrames?:number}>)
        .then(legacy=>({locks:[],shotCount:legacy.status==='READY'?11:0,
          videoUrl:legacy.status==='READY'?legacy.videoUrl??null:null,
          state:legacy.status==='READY'?'READY':'EMPTY',renderIds:[],
          durationInFrames:legacy.durationInFrames??0} as FilmState))
      :fetch(root+'/film',{cache:'no-store'}).then(r=>r.status===404?null:result<FilmState>(r));
    void filmRequest.then(f=>{if(active)setFilm(f);})
      .catch(e=>{if(active)setFilmError(errorText(e));})
      .finally(()=>{if(active)setFilmChecked(true);});
    return()=>{active=false;};
  },[root,episode?.episodeKey]);

  // Durations and voice approvals for the film strip. Production never depends on this read.
  useEffect(()=>{
    if(!episode||episode.episodeKey==='EP003')return;
    let active=true;
    void fetch(root+'/voice-readiness',{cache:'no-store'}).then(result<{shots:ShotVoice[]}>)
      .then(value=>{if(active)setVoices(value.shots);}).catch(()=>undefined);
    return()=>{active=false;};
  },[root,episode?.episodeKey,voice?.revision,voice?.selectedTakeId,voice?.approvedCurrentRevision,voicesVersion]);

  useEffect(()=>{if(episode)seen.set(packageId,{episode,film,voices});},[packageId,episode,film,voices]);

  useEffect(()=>{
    if(tab!=='FULL'||(!film?.firstPassProduction&&episode?.episodeKey!=='EP004'&&episode?.episodeKey!=='EP005')
        ||film?.state==='READY'||film?.state==='ASSEMBLY_FAILED'
        ||(film?.locks.length??0)<2)return;
    const timer=window.setInterval(()=>{
      void refreshFilm().catch(reason=>setFilmError(errorText(reason)));
    },4000);
    return()=>window.clearInterval(timer);
  },[tab,episode?.episodeKey,film?.state,film?.locks.length,film?.firstPassProduction,refreshFilm]);

  useEffect(()=>{
    if(!voice?.approvedCurrentRevision||!target)return;
    void refreshRender().catch(e=>setError(errorText(e)));
  },[voice?.approvedCurrentRevision,voice?.selectedTakeId,episode?.episodeKey,refreshRender]);

  async function saveScript(){
    if(!voice||!editing||busy)return;
    setBusy('save');setError('');setNotice('');
    try{
      const updated=await result<Voice>(await fetch(shotRoot+'/voice/script',{
        method:'PUT',headers:{'Content-Type':'application/json'},
        body:JSON.stringify({expectedRevision:voice.revision,narration:script,
          voiceDirection:direction})
      }));
      setVoice(updated);setScript(updated.narration);setDirection(updated.voiceDirection);
      setChosenTake(updated.selectedTakeId??'');
      setReadiness(null);setRender(null);setCpuConsent(false);
      setNotice('Script saved · revision '+updated.revision+'. Generate or select a Take for this revision.');
    }catch(e){setError(errorText(e));}finally{setBusy('');}
  }

  async function generateVoice(){
    if(!voice||editing||busy||!voiceConsent||!voice.canGenerateSlow)return;
    if(!window.confirm('Generate one paid ElevenLabs Slow Natural Take for '+activeShot
      +' revision '+voice.revision+'? This uses the current saved script.'))return;
    const id=voiceRequest.current??window.crypto.randomUUID();voiceRequest.current=id;
    setBusy('voice');setError('');setNotice('');
    try{
      const updated=await result<Voice>(await fetch(shotRoot+'/voice/generate',{
        method:'POST',headers:{'Content-Type':'application/json'},
        body:JSON.stringify({expectedRevision:voice.revision,
          expectedNarrationSha256:voice.narrationSha256,requestId:id,
          confirmPaidElevenLabs:true,deliveryMode:'SLOW_NATURAL'})
      }));
      voiceRequest.current=null;
      setVoice(updated);setChosenTake(updated.selectedTakeId??'');
      setVoiceConsent(false);
      setNotice('Voice generated. Listen and approve the Take you want to use.');
    }catch(e){setError('Voice request outcome needs review: '+errorText(e)
      +'. Refresh this SHOT before requesting any additional paid Take.');}
    finally{setBusy('');}
  }

  async function approveVoice(){
    if(!voice||!chosenTake||editing||busy)return;
    if(!window.confirm('Approve selected voice Take for '+activeShot+'?'))return;
    setBusy('approve');setError('');setNotice('');
    try{
      const updated=await result<Voice>(await fetch(shotRoot+'/voice/approve',{
        method:'POST',headers:{'Content-Type':'application/json'},
        body:JSON.stringify({expectedRevision:voice.revision,
          takeId:chosenTake,decision:'DIRECTOR_APPROVE'})
      }));
      setVoice(updated);setChosenTake(updated.selectedTakeId??'');
      setNotice('Voice Take approved. Video rendering can now be checked.');
    }catch(e){setError(errorText(e));}finally{setBusy('');}
  }

  async function startRender(){
    if(!voice||!renderMatches||!readiness||!cpuConsent||editing||busy)return;
    if(!window.confirm('Render '+activeShot+' at 1920×1080 using the approved Take? '
      +'This consumes Railway CPU and private storage, but no ElevenLabs call.'))return;
    const id=cpuRequest.current??window.crypto.randomUUID();cpuRequest.current=id;
    setBusy('render');setError('');setNotice('');
    try{
      const job=await result<Render>(await fetch(shotRoot+(premiumShot?'/premium-render':'/render'),{
        method:'POST',headers:{'Content-Type':'application/json'},
        body:JSON.stringify({requestId:id,expectedNarrationSha256:readiness.narrationSha256,
          expectedVoiceTakeId:readiness.selectedTakeId,
          expectedSourceCommit:readiness.expectedSourceCommit,
          maximumFrames:readiness.durationInFrames,confirmCpuRender:true})
      }));
      if(job.compositionId!==target)throw Error('Render returned the wrong composition.');
      cpuRequest.current=null;setRender(job);setCpuConsent(false);
      setNotice(job.status==='READY'?'Existing render found. No new job was started.'
        :job.status==='QUEUED'?'Render queued.':'Render status: '+job.status);
    }catch(e){setError('Render request must be checked before retrying: '+errorText(e));}
    finally{setBusy('');}
  }

  async function lockShot(renderId:string){
    if(!renderId||busy)return;
    if(!window.confirm(episode?.episodeKey==='EP005'?'LOCK the reviewed SHOT12 and its exact 11 predecessor MP4s, then assemble the full EP005? No new Remotion render or voice generation.':'Director LOCK '+activeShot+' using this exact rendered MP4? '
      +'The consecutive locked SHOTs will be assembled into one full-video file.'))return;
    setBusy('lock');setError('');setNotice('');
    try{
      const current=await result<FilmState>(await fetch(
        root+'/film/locks/'+encodeURIComponent(activeShot),{
        method:'POST',headers:{'Content-Type':'application/json'},
        body:JSON.stringify({renderId,confirmLock:true})
      }));
      setFilm(current);
      void refreshSavedRenders().catch(reason=>setError(errorText(reason)));
      setNotice(current.state==='READY'
        ?activeShot+' locked. The Full Video tab has the latest continuous MP4.'
        :current.state==='ASSEMBLING'
          ?activeShot+' locked. The full episode is joining automatically; no video is re-rendered.'
          :activeShot+' locked. Full Video starts with SHOT01 and includes only consecutive locked SHOTs.');
    }catch(e){setError('Lock or film assembly did not finish: '+errorText(e)
      +'. Refresh Full Video to inspect saved state; do not render the SHOT again.');}
    finally{setBusy('');}
  }

  async function assembleFirstPass(){
    if(!film?.assemblyAvailable||!film.assemblyFrames||busy)return;
    if(!window.confirm('Approve one bounded final assembly of '+film.locks.length+' locked SHOTs ('+film.assemblyFrames+' frames)? Original MP4s remain immutable.'))return;
    setBusy('film');setFilmError('');
    try{
      const response=await directorMutation(root+'/film/assemble',{method:'POST',headers:{'Content-Type':'application/json'},
        body:JSON.stringify({confirmAssembly:true,maximumFrames:film.assemblyFrames})});
      setFilm(await result<FilmState>(response));
    }catch(e){setFilmError(errorText(e));}finally{setBusy('');}
  }
  async function retryFilm(){
    if(!film||film.state!=='ASSEMBLY_FAILED'||busy)return;
    if(!window.confirm('Retry joining the already locked SHOT MP4s? '
      +'This uses small assembly CPU and storage, but no new Remotion or ElevenLabs call.'))return;
    setBusy('film');setError('');setNotice('');
    try{
      const response=await fetch(root+'/film/retry',{method:'POST',
        headers:{'Content-Type':'application/json'},
        body:JSON.stringify({confirmRetry:true})});
      setFilm(await result<FilmState>(response));
      setNotice('The existing locked SHOTs were queued for a new lossless join.');
    }catch(e){setError(errorText(e));}
    finally{setBusy('');}
  }

  const archived=episode?.episodeKey==='EP003';
  const active=episode?.shots.find(s=>s.shotKey===activeShot);
  const locked=film?.locks.find(s=>s.shotKey===activeShot);
  const fullUrl=film?.videoUrl??null;
  const exportReady=film?.state==='READY'&&!!film.filmId&&!!fullUrl&&!film.preferOriginalPlayback
    &&!!episode&&!film.firstPassProduction&&episode.episodeKey!=='EP0072'&&film.shotCount===episode.shots.length&&film.locks.length===episode.shots.length;
  const exportUrl=(kind:string)=>root+'/film/'+kind+'?v='+encodeURIComponent(film?.filmId??'');
  async function exportText(kind:'transcript'|'subtitles'){
    if(!exportReady||!episode||exporting)return;
    setExportError('');setExporting(kind);
    try{
      const response=await fetch(exportUrl(kind),{cache:'no-store'});
      if(!response.ok)throw Error('HTTP '+response.status+': '+(await response.text()).slice(0,400));
      const blob=await response.blob();
      const url=URL.createObjectURL(blob);
      const link=document.createElement('a');
      link.href=url;link.download=episode.episodeKey+(kind==='transcript'?'_TRANSCRIPT_EN.txt':'_SUBTITLES_EN.srt');
      document.body.appendChild(link);link.click();link.remove();
      window.setTimeout(()=>URL.revokeObjectURL(url),1000);
    }catch(cause){setExportError(errorText(cause));}
    finally{setExporting('');}
  }
  const fallbackClips=episode?.episodeKey==='EP0072'?(film?.locks??[]):(film?.renderIds??[]).map(id=>film?.locks.find(lock=>lock.renderId===id));
  const canPlayOriginals=(episode?.episodeKey==='EP004'||episode?.episodeKey==='EP005'||episode?.episodeKey==='EP0072')&&fallbackClips.length>0&&
    fallbackClips.every(Boolean);
  const fallbackClip=fallbackIndex===null?undefined:fallbackClips[fallbackIndex];
  useEffect(()=>{
    setFallbackIndex(film?.preferOriginalPlayback&&canPlayOriginals?0:null);setFullPlaybackError('');
  },[fullUrl,film?.preferOriginalPlayback,canPlayOriginals]);
  const scopedVideos=savedRenders.filter(item=>item.shotKey===activeShot);
  const selectedVideo=locked
    ?scopedVideos.find(item=>item.renderId===locked.renderId)
    :(scopedVideos.find(item=>item.canLock)??scopedVideos[0]);
  const shotVideoUrl=locked?lockedVideoUrl(locked.renderId):selectedVideo?.videoUrl??null;
  const progress=shotProgress(episode?.shots??[],archived?(episode?.shots??[]).map(s=>s.shotKey):(film?.locks??[]).map(l=>l.shotKey),voices??[]);
  const lockedCount=progress.filter(s=>s.stage==='LOCKED').length;
  const upcoming=filmChecked&&voices?nextShot(progress):undefined;
  // The general scene path only: historical episodes keep their own panels, and a complete film has nothing left to render.
  const renderAllPossible=!!episode&&!archived&&filmChecked&&!filmError&&lockedCount<episode.shots.length
    &&!['EP001','EP002','EP003','EP004','EP005'].includes(episode.episodeKey);
  const voicing=tab==='FULL'&&!renderAll?.run&&voicesOpen(voiceAll);
  const runtime=progress.every(s=>s.seconds!==null)?progress.reduce((sum,s)=>sum+(s.seconds??0),0):null;
  const position=progress.findIndex(s=>s.shotKey===activeShot);
  const currentTakes=voice?.takes.filter(t=>t.revision===voice.revision)??[];
  const earlierTakes=voice?.takes.filter(t=>t.revision!==voice.revision)??[];
  const sealed=!!locked||!!archived;
  const chosen=currentTakes.find(take=>take.id===chosenTake);
  const now=!voice||!filmChecked||sealed?null:editing?'SCRIPT':voice.approvedCurrentRevision?'VIDEO':'VOICE';
  const step=(name:string,done:boolean)=>now===name?'now':done?'done':undefined;
  const leave=()=>!editing||window.confirm('Discard unsaved script edits?');
  function openTab(next:Tab){
    if(next===tab||!leave())return;
    if(editing&&voice){setScript(voice.narration);setDirection(voice.voiceDirection);}
    setTab(next);setError('');setNotice('');
    if(next==='FULL')void refreshFilm().catch(e=>setFilmError(errorText(e)));
  }
  function openShot(shotKey:string){
    if(shotKey===activeShot){openTab('SHOT');return;}
    if(!leave())return;
    setTab('SHOT');window.location.hash=importedEpisodeRoute(packageId,shotKey);
  }
  const takeRow=(take:Take)=><div className="director-minimal-take" key={take.id}>
    <label><input type="radio" name={'take-'+activeShot} value={take.id}
      checked={chosenTake===take.id}
      disabled={!!busy||editing||take.revision!==voice?.revision}
      onChange={()=>setChosenTake(take.id)}/>
      Take {take.takeNumber}
      {take.durationSeconds!==null&&<small className="director-minimal-muted">{clock(take.durationSeconds)}</small>}
      {take.id===voice?.selectedTakeId&&voice.approvedCurrentRevision&&<span className="shot-state" data-state="done"><Check size={14}/> Approved</span>}
    </label>
    <audio controls preload="none" src={shotRoot+'/voice/takes/'
      +encodeURIComponent(take.id)+'/audio'} aria-label={'Listen to Take '+take.takeNumber}/>
  </div>;
  const generate=<div className="director-minimal-generate">
    <label className="director-minimal-confirm">
      <input type="checkbox" checked={voiceConsent}
        disabled={!!archived||!voice?.canGenerateSlow||editing||!!busy}
        onChange={e=>setVoiceConsent(e.target.checked)}/>
      I approve one paid ElevenLabs Take
    </label>
    <button type="button" className={currentTakes.length?'director-minimal-subtle':'director-minimal-primary'}
      disabled={!!archived||!voice?.canGenerateSlow||!voiceConsent||editing||!!busy}
      onClick={()=>void generateVoice()}>
      {busy==='voice'?'Generating…':'Generate voice'}
    </button>
    {renderAllPossible&&voices&&voices.filter(item=>!item.approvedCurrentRevision).length>1&&
      <button type="button" className="director-minimal-subtle" disabled={!!busy} onClick={()=>openTab('FULL')}>Generate all voices at once</button>}
    {voice?.blockedReason&&!voice.canGenerateSlow&&<p className="director-minimal-muted">{voice.blockedReason}</p>}
  </div>;
  return <main className="director-minimal">
    {!episode&&loading&&<p className="director-minimal-muted">Opening episode…</p>}
    {!episode&&error&&<p className="director-minimal-error" role="alert">{error}</p>}
    {episode&&<>
      <header className="director-minimal-heading">
        <h1><span>{episode.episodeKey}</span> {episode.title}</h1>
        <nav className="episode-tabs" aria-label="Episode workspace">
          {tabs.map(([key,name])=><button type="button" key={key} aria-current={tab===key?'page':undefined}
            onClick={()=>openTab(key)}>{name}</button>)}
          {DIRECTOR_CHAT_VISIBLE&&/^EP(?:009|0[1-9][0-9]|[1-9][0-9]{2})$/.test(episode.episodeKey)&&
            <button type="button" disabled={!!busy} onClick={()=>void openFactoryWorkspace()}>Open Director production workspace</button>}
        </nav>
      </header>
      <div className={'director-minimal-body'+(tab!=='SHOT'&&tab!=='FULL'?' director-publishing-body':'')}>
        {(tab==='SHOT'||tab==='FULL')&&<nav className="film-strip" aria-label="Choose SHOT">
          <div className="film-strip-track">
            {progress.map((shot,index)=>{
              // While Render all is open, the strip shows the run and chooses what the player shows.
              const made=tab==='FULL'&&renderAll?.run?renderAll.shots.find(item=>item.shotKey===shot.shotKey):undefined;
              // While voices are missing or unheard, it shows them and chooses what is heard.
              const spoken=voicing?voiceAll?.shots.find(item=>item.shotKey===shot.shotKey&&item.state!=='LOCKED'):undefined;
              const audible=!!spoken?.takes.length;
              const seconds=spoken&&audible?shown(spoken,{}).seconds:shot.seconds;
              const watching=!!made?.videoUrl&&(reviewShot??renderAll?.shots.find(item=>item.videoUrl)?.shotKey)===shot.shotKey
                ||audible&&(reviewShot??voiceAll?.shots.find(item=>item.takes.length&&item.state!=='LOCKED')?.shotKey)===shot.shotKey;
              const rendering=made?.state==='RENDERING'||made?.state==='QUEUED';
              const state=spoken?spoken.state==='GENERATING'?'next':audible?shown(spoken,{}).warnings.length&&spoken.state!=='APPROVED'?'failed':spoken.state==='APPROVED'?'locked':'voiced':undefined:made?rendering?'next':made.state==='READY'||made.state==='LOCKED'?'locked':made.state==='FAILED'?'failed':'voiced':shot.stage==='LOCKED'?'locked':shot.shotKey===upcoming?.shotKey?'next':voices&&shot.stage==='VIDEO'?'voiced':undefined;
              const words=spoken?spoken.state==='GENERATING'?'generating voice':spoken.state==='APPROVED'?'voice approved':audible?'voice ready to hear':'no voice yet':made?rendering?'rendering':made.state==='READY'?'rendered':made.state.toLowerCase():state==='locked'?'locked':state==='next'?'next':state==='voiced'?'voice approved':'not started';
              return <button type="button" key={shot.shotKey} data-state={state}
                style={{flexGrow:seconds??30}} title={shot.title}
                aria-label={shot.shotKey+', '+shot.title+', '+words}
                aria-current={watching||activeShot===shot.shotKey&&tab==='SHOT'?'page':undefined}
                onClick={()=>made?.videoUrl||audible?setReviewShot(shot.shotKey):openShot(shot.shotKey)}>
                <b>{String(index+1).padStart(2,'0')}</b>
                <small>{seconds===null?'–':clock(seconds)}</small>
              </button>;
            })}
          </div>
          <p className="film-strip-total">{archived?'Finished':tab==='FULL'&&renderAll?.run?renderAll.shots.filter(item=>item.videoUrl).length+' of '+episode.shots.length+' rendered':lockedCount+' of '+episode.shots.length+' locked'}{runtime!==null&&<>, {clock(runtime)}</>}</p>
        </nav>}
        <div className="director-minimal-main">
          {(tab==='SHOT'||tab==='FULL')&&error&&<p className="director-minimal-error" role="alert">{error}</p>}
          {(tab==='SHOT'||tab==='FULL')&&notice&&<p className="director-minimal-success" role="status">{notice}</p>}
          {tab==='REVIEW'?<EpisodeReviewStudio key={packageId} packageId={packageId}/>:tab==='DISTRIBUTION'?<EpisodeDistributionStudio key={packageId} packageId={packageId}/>:tab==='REELS'?<EpisodeReelsStudio key={packageId} packageId={packageId}/>:tab==='PUBLISHING'?<EpisodePublishingStudio key={packageId} packageId={packageId}/>:tab==='FULL'?<section className="full-video">
            {filmError&&<p role="alert" className="director-minimal-error">Full Video could not be loaded: {filmError}</p>}
            {film?.preferOriginalPlayback&&<p role="status" className="director-minimal-muted">The combined MP4 is under repair. The original locked SHOTs play below.</p>}
            {fullUrl&&!fallbackClip&&<video key={fullUrl} controls playsInline preload="metadata"
              className="director-minimal-video" src={fullUrl}
              onError={event=>setFullPlaybackError('Playback error '+(event.currentTarget.error?.code??'unknown')+
                ': '+(event.currentTarget.error?.message||'Browser could not load the combined video.'))}
              onPlaying={()=>setFullPlaybackError('')}
              aria-label="Full Video assembled from consecutive locked SHOTs"/>}
            {fullPlaybackError&&<p className="director-minimal-error" role="alert">{fullPlaybackError}</p>}
            {canPlayOriginals&&!fallbackClip&&<button type="button" className="director-minimal-subtle"
                onClick={()=>{setFullPlaybackError('');setFallbackIndex(0);}}>
                <Play size={15}/> Play original SHOTs in sequence
              </button>}
            {fallbackClip&&<div className="director-minimal-render">
              <p className="director-minimal-muted">Original locked videos · {fallbackClip.shotKey} ·
                {' '+((fallbackIndex??0)+1)+' / '+fallbackClips.length}</p>
              <video key={fallbackClip.renderId} controls playsInline autoPlay preload="auto" className="director-minimal-video"
                src={lockedVideoUrl(fallbackClip.renderId)}
                aria-label="Sequential original SHOT playback"
                onEnded={()=>setFallbackIndex(index=>index!==null&&index+1<fallbackClips.length?index+1:index)}
                onError={event=>setFullPlaybackError('Original '+fallbackClip.shotKey+' playback error '+
                  (event.currentTarget.error?.code??'unknown'))}
                onPlaying={()=>setFullPlaybackError('')}/>
              <button type="button" className="director-minimal-subtle"
                disabled={(fallbackIndex??0)===0}
                onClick={()=>setFallbackIndex(index=>Math.max(0,(index??0)-1))}>Previous SHOT</button>
              <button type="button" className="director-minimal-subtle"
                disabled={(fallbackIndex??0)+1>=fallbackClips.length}
                onClick={()=>setFallbackIndex(index=>Math.min(fallbackClips.length-1,(index??0)+1))}>Next SHOT</button>
              {!film?.preferOriginalPlayback&&<button type="button" className="director-minimal-subtle"
                onClick={()=>{setFallbackIndex(null);setFullPlaybackError('');}}>Return to Full Video</button>}
            </div>}
            {renderAllPossible&&<VoiceAllPanel key={'voices:'+packageId} packageId={packageId} current={reviewShot} onCurrent={setReviewShot} onState={setVoiceAll}
              onApproved={()=>{setReviewShot(null);setVoicesVersion(value=>value+1);void refreshVoice().catch(e=>setError(errorText(e)));}}/>}
            {renderAllPossible&&<RenderAllPanel key={packageId+':'+voicesVersion} voicesOpen={voicesOpen(voiceAll)} packageId={packageId} current={reviewShot} onCurrent={setReviewShot} onState={setRenderAll}
              onLocked={()=>void refreshFilm().catch(e=>setFilmError(errorText(e)))}/>}
            {(!fullUrl||film?.assemblyAvailable)&&filmChecked&&!filmError&&!(renderAllPossible&&(renderAll?.available||voicesOpen(voiceAll)))&&<div className="director-minimal-empty">
              {film?.assemblyAvailable?<>
                <p>All {film.locks.length} SHOTs are locked.</p>
                <button type="button" className="director-minimal-primary" disabled={!!busy} onClick={()=>void assembleFirstPass()}>Assemble Full Video, {clock((film.assemblyFrames??0)/30)}</button>
              </>:film?.state==='ASSEMBLY_FAILED'?null:film?.state==='ASSEMBLING'?<p role="status">Joining the locked SHOTs. The video appears here by itself.</p>
                :voiceAll?.shots.length&&voiceAll.shots.every(item=>item.state==='APPROVED')?<p>Every voice is approved. The scenes are the next step.</p>
                :!film?<p>Full Video is not set up for this episode.</p>
                :<p>{lockedCount} of {episode.shots.length} SHOTs locked. Full Video appears when they are ready to join.</p>}
            </div>}
            {film?.state==='ASSEMBLY_FAILED'&&<div role="alert" className="director-minimal-error">
              <p>Joining failed. All locked SHOT MP4s are safe. {film.error}</p>
              {!film?.firstPassProduction&&<button type="button" className="director-minimal-subtle"
                disabled={!!busy} onClick={()=>void retryFilm()}>Retry joining Full Video</button>}
            </div>}
            {fullUrl&&(exportReady||archived||film?.firstPassProduction&&film.state==='READY'&&film.filmId&&!film.preferOriginalPlayback&&film.shotCount===episode.shots.length&&film.locks.length===episode.shots.length)&&
              <div role="group" aria-label="Full Video downloads" className="full-video-downloads">
                <a className="director-minimal-primary" href={archived?fullUrl:exportUrl('download')} download={episode.episodeKey+'_FULL_VIDEO.mp4'}>
                  <Download size={16}/> Download MP4</a>
                {exportReady&&<>
                  <button type="button" className="director-minimal-subtle" disabled={!!exporting} onClick={()=>void exportText('subtitles')}>
                    {exporting==='subtitles'?'Preparing…':'Subtitles (SRT)'}</button>
                  <button type="button" className="director-minimal-subtle" disabled={!!exporting} onClick={()=>void exportText('transcript')}>
                    {exporting==='transcript'?'Preparing…':'Transcript (TXT)'}</button>
                </>}
              </div>}
            {exportError&&<p role="alert" className="director-minimal-error">{exportError}</p>}
          </section>:<>
            <div className="shot-heading">
              <h2><span>{activeShot.replace('SHOT','')}</span> {active?.title}</h2>
              {locked&&<span className="shot-state" data-state="done"><Check size={16}/> Locked</span>}
              <div className="shot-steps">
                {locked&&upcoming&&upcoming.shotKey!==activeShot&&<button type="button" className="director-minimal-primary" onClick={()=>openShot(upcoming.shotKey)}>Continue with {upcoming.shotKey}</button>}
                {locked&&filmChecked&&voices&&!upcoming&&<button type="button" className="director-minimal-primary" onClick={()=>openTab('FULL')}>Open Full Video</button>}
                <button type="button" className="icon-button-quiet" aria-label="Previous SHOT" disabled={position<1}
                  onClick={()=>openShot(progress[position-1].shotKey)}><ChevronLeft size={20}/></button>
                <button type="button" className="icon-button-quiet" aria-label="Next SHOT" disabled={position<0||position>=progress.length-1}
                  onClick={()=>openShot(progress[position+1].shotKey)}><ChevronRight size={20}/></button>
              </div>
            </div>
            <div className="shot-workspace" data-now={now==='VOICE'||now==='SCRIPT'?'voice':undefined}>
            <section className="director-minimal-panel shot-video" aria-label="Video">
              <div className="director-minimal-section-head">
                <h3 data-step={step('VIDEO',sealed)}>Video</h3>
                {target&&<button type="button" className="icon-button-quiet" aria-label="Refresh videos"
                  disabled={!!busy||checkingSaved}
                  onClick={()=>{
                    if(episode?.episodeKey==='EP004'||episode?.episodeKey==='EP005')void refreshSavedRenders().catch(e=>setError(errorText(e)));
                    void refreshRender().catch(e=>setError(errorText(e)));
                  }}><RefreshCw size={16}/></button>}
              </div>
              {DIRECTOR_CHAT_VISIBLE&&<DirectorShotChat key={packageId+':'+activeShot} packageId={packageId} shotKey={activeShot}
                locked={!!locked} onLocked={()=>void refreshFilm().catch(e=>setFilmError(errorText(e)))} onSelection={(id,legacy,graph)=>setCodingSelection({scope:codingScope,id,legacy,graph})} onRevision={ep0072Shot04?id=>setShot04Selection({packageId,id}):undefined} disabled={editing||!!busy}/>}
              {!filmChecked?<p role="status" className="director-minimal-muted">Loading video…</p>:locked&&!target?<video key={locked.renderId} controls playsInline preload="metadata"
                className="director-minimal-video" src={lockedVideoUrl(locked.renderId)} aria-label={activeShot+' locked video'}/>:<>
              {!selectedUnadmitted&&ep007Shot06&&<PackageShotSceneHistory key={packageId+':'+activeShot} packageId={packageId} shotKey={activeShot} disabled={editing||!!busy}/>}
              {authoredShot&&<AuthoredSceneRenderPanel key={packageId+':'+activeShot} packageId={packageId} shotKey={activeShot} refreshVersion={(voice?.revision??0)+':'+(voice?.selectedTakeId??'')+':'+(locked?.renderId??'')} disabled={editing||!!busy} onLocked={()=>void refreshFilm().catch(e=>setFilmError(errorText(e)))}/>}
              {selectedUnadmitted||DIRECTOR_CHAT_VISIBLE&&ep0072Shot04&&codingSelection?.scope!==codingScope?null:ep006Shot01?<Ep006Shot01RenderPanel key={packageId+':'+activeShot} packageId={packageId} refreshVersion={voice?.revision??0}
                directorVoice={voice?.shotKey===activeShot?voice:null} disabled={editing||!!busy} quiet/>:ep0072Shot01?<Ep0072Shot01RenderPanel key={packageId+':'+activeShot} packageId={packageId} refreshVersion={voice?.revision??0} directorVoice={voice?.shotKey===activeShot?voice:null} disabled={editing||!!busy} onLocked={()=>void refreshFilm().catch(e=>setFilmError(errorText(e)))} quiet/>:ep0072Shot02?<Ep0072Shot02RenderPanel key={packageId+':'+activeShot} packageId={packageId} refreshVersion={voice?.revision??0} directorVoice={voice?.shotKey===activeShot?voice:null} disabled={editing||!!busy} onLocked={()=>void refreshFilm().catch(e=>setFilmError(errorText(e)))} quiet/>:ep0072Shot03?<Ep0072Shot03RenderPanel key={packageId+':'+activeShot} packageId={packageId} refreshVersion={voice?.revision??0} directorVoice={voice?.shotKey===activeShot?voice:null} disabled={editing||!!busy} onLocked={()=>void refreshFilm().catch(e=>setFilmError(errorText(e)))} quiet/>:ep0072Shot04?<Ep0072Shot04RenderPanel key={packageId+':'+activeShot+':'+(graphSelection?.versionId??sourceRevisionId??'original')} packageId={packageId} refreshVersion={voice?.revision??0} directorVoice={voice?.shotKey===activeShot?voice:null} lockedVideoUrl={locked?lockedVideoUrl(locked.renderId):undefined} sourceRevisionId={graphSelection?.versionId?null:sourceRevisionId} universalVersionId={graphSelection?.versionId} disabled={editing||!!busy||!!graphSelection?.busy} onLocked={()=>void refreshFilm().catch(e=>setFilmError(errorText(e)))} quiet/>:ep007Shot01?<Ep007Shot01RenderPanel key={packageId+':'+activeShot} packageId={packageId} refreshVersion={voice?.revision??0} directorVoice={voice?.shotKey===activeShot?voice:null} disabled={editing||!!busy} quiet/>:ep007Shot02?<Ep007Shot02RenderPanel key={packageId+':'+activeShot} packageId={packageId} refreshVersion={voice?.revision??0} directorVoice={voice?.shotKey===activeShot?voice:null} disabled={editing||!!busy} quiet/>:ep007Shot03?<Ep007Shot03RenderPanel key={packageId+':'+activeShot} packageId={packageId} refreshVersion={voice?.revision??0} directorVoice={voice?.shotKey===activeShot?voice:null} disabled={editing||!!busy} quiet/>:ep007Shot04?<Ep007Shot04RenderPanel key={packageId+':'+activeShot} packageId={packageId} refreshVersion={voice?.revision??0} directorVoice={voice?.shotKey===activeShot?voice:null} disabled={editing||!!busy} quiet/>:ep007Shot05?<Ep007Shot05RenderPanel key={packageId+':'+activeShot} packageId={packageId} refreshVersion={voice?.revision??0} directorVoice={voice?.shotKey===activeShot?voice:null} disabled={editing||!!busy} quiet/>:ep007Shot06?<Ep007Shot06RenderPanel key={packageId+':'+activeShot} packageId={packageId} refreshVersion={voice?.revision??0} directorVoice={voice?.shotKey===activeShot?voice:null} disabled={editing||!!busy} quiet/>:!target?null:<>
                {checkingSaved&&<p className="director-minimal-muted" role="status">Looking for saved videos…</p>}
                {shotVideoUrl&&<div className="director-minimal-render">
                  <video key={shotVideoUrl} controls playsInline preload="metadata"
                    src={shotVideoUrl} className="director-minimal-video"
                    aria-label={activeShot+' video preview'}/>
                  {locked?null:
                    selectedVideo?.canLock?<button type="button"
                      className="director-minimal-primary" disabled={!!busy}
                      onClick={()=>void lockShot(selectedVideo.renderId)}>
                      {episode.episodeKey==='EP005'?'Lock all 12 SHOTs & assemble Full Video':'Lock SHOT & add to Full Video'}
                    </button>:
                    <p className="director-minimal-muted">
                      {episode.episodeKey==='EP005'&&activeShot!=='SHOT12'?'Locked together with SHOT12.':'This video cannot be locked because its original voice approval could not be verified.'}
                    </p>}
                </div>}
                <details className="director-minimal-advanced"
                  open={!checkingSaved&&!shotVideoUrl}>
                  <summary>{shotVideoUrl
                    ?'Render a new video'
                    :'Render video'}</summary>
                  <div className="director-minimal-render director-minimal-new-render">
                    <p className="director-minimal-muted">
                      {readiness?.ready?'Ready to render'
                        :readiness?.blockers.length
                          ?'Not ready: '+readiness.blockers.join(' · ')
                          :'Approve a voice Take first.'}
                    </p>
                    <label className="director-minimal-confirm">
                      <input type="checkbox" checked={cpuConsent}
                        disabled={!renderMatches||!!busy||editing}
                        onChange={e=>setCpuConsent(e.target.checked)}/>
                      I approve one paid video render
                    </label>
                    <button type="button" className="director-minimal-primary"
                      disabled={!cpuConsent||!renderMatches||!!busy||editing}
                      onClick={()=>void startRender()}>
                      {busy==='render'?'Queuing…':'Render video'}</button>
                    {render&&<div className="director-minimal-render">
                      <p role="status">{render.status==='READY'?'New video':render.status.toLowerCase()}
                        {typeof render.progress==='number'?' · '+render.progress+'%':''}</p>
                      {render.videoUrl&&<video key={render.videoUrl} controls playsInline
                        preload="metadata" className="director-minimal-video"
                        src={render.videoUrl}
                        aria-label={'Newly rendered '+activeShot+' video'}/>}
                      {(episode.episodeKey==='EP004'||(episode.episodeKey==='EP005'&&activeShot==='SHOT12'))&&render.status==='READY'&&
                        <button type="button" className="director-minimal-primary"
                          disabled={!!busy||locked?.renderId===render.renderId}
                          onClick={()=>void lockShot(render.renderId)}>
                          <Check size={16}/>
                          {locked?.renderId===render.renderId
                            ?'SHOT locked':'Lock SHOT & add to Full Video'}
                        </button>}
                    </div>}
                  </div>
                </details>
              </>}</>}
            </section>
            <div className="shot-copy">
            <section className="director-minimal-panel" aria-label="Script">
              <div className="director-minimal-section-head">
                <h3 data-step={step('SCRIPT',!!voice&&!editing&&(voice.approvedCurrentRevision||sealed))}>Script</h3>
                {editing&&<button type="button" className="director-minimal-primary"
                  disabled={!!archived||!!busy||script.trim().length<20||direction.trim().length<8}
                  onClick={()=>void saveScript()}>{busy==='save'?'Saving…':'Save script'}</button>}
                {!editing&&voice&&<small className="director-minimal-muted">v{voice.revision}, {wordCount(script)} words</small>}
              </div>
              <textarea aria-label="SHOT narration" value={script}
                onChange={e=>setScript(e.target.value)} disabled={!!archived||!voice||!!busy}
                className="director-minimal-script" rows={9}/>
              <details className="director-minimal-advanced">
                <summary>Voice direction</summary>
                <textarea aria-label="Voice direction" value={direction}
                  onChange={e=>setDirection(e.target.value)} disabled={!!archived||!voice||!!busy} rows={3}/>
              </details>
            </section>
            <section className="director-minimal-panel" aria-label="Voice">
              <div className="director-minimal-section-head">
                <h3 data-step={step('VOICE',!!voice&&(voice.approvedCurrentRevision||sealed))}>Voice</h3>
                <button type="button" className="icon-button-quiet" aria-label="Refresh voice"
                  disabled={!!busy} onClick={()=>void refreshVoice().catch(e=>setError(errorText(e)))}>
                  <RefreshCw size={16}/></button>
              </div>
              {editing&&<p className="director-minimal-muted">Save the script first.</p>}
              {currentTakes.map(takeRow)}
              {currentTakes.length>0&&!archived&&!(voice?.approvedCurrentRevision&&(!chosen||chosenTake===voice.selectedTakeId))&&
                <button type="button" className="director-minimal-primary" disabled={!!busy||editing||!chosen}
                  onClick={()=>void approveVoice()}>{busy==='approve'?'Approving…':chosen?'Approve Take '+chosen.takeNumber:'Select a Take to approve'}</button>}
              {voice&&!archived&&(currentTakes.length===0?generate:<details className="director-minimal-advanced">
                <summary>New Take</summary>{generate}</details>)}
              {earlierTakes.length>0&&<details className="director-minimal-advanced">
                <summary>Takes from earlier scripts ({earlierTakes.length})</summary>
                <div className="director-minimal-sections">{earlierTakes.map(takeRow)}</div></details>}
            </section>
            </div>
            </div>
          </>}
        </div>
      </div>
    </>}
  </main>;
}
