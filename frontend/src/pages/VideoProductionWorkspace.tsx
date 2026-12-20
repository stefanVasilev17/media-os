import {useEffect,useState} from 'react';
import {getEpisodeDirectorOverview,type EpisodeDirectorOverview} from '../api/episodeDirectorApi';
import {preparationLocked,nextProductionShot} from '../lib/videoProductionPhase';
import {EpisodePreparationPage} from './EpisodePreparationPage';
import {ShotRevisionAgentPage} from './ShotRevisionAgentPage';
import {EpisodeRevisionVoicePage} from './EpisodeRevisionVoicePage';
import {ProductionDirectorWorkspace} from './ProductionDirectorWorkspace';
import '../styles/controlCenter.css';

type Mode='prepare'|'shot'|'specialists';
export function VideoProductionWorkspace({episodeId,taskId}:{episodeId:string;taskId?:string}){
  const [overview,setOverview]=useState<EpisodeDirectorOverview>();
  const [error,setError]=useState('');
  const [mode,setMode]=useState<Mode>(taskId?'specialists':'prepare');
  const [shotTab,setShotTab]=useState<'revision'|'voice'|'video'>('revision');
  async function refresh(){
    try{setOverview(await getEpisodeDirectorOverview(episodeId));setError('');}
    catch(e){setOverview(undefined);setError(e instanceof Error?e.message:String(e));}
  }
  useEffect(()=>{void refresh();},[episodeId]);
  const locked=overview&&preparationLocked(overview);
  const shot=overview&&nextProductionShot(overview);
  return <main className="media-os-page control-center production-director-workspace">
    <header className="cc-heading"><a href="#/episodes">Episodes</a><h1>{overview?.episode.episodeNumber||'Video'} Director</h1><button onClick={()=>void refresh()}>Refresh progress</button></header>
    {overview&&<div className="production-director-progress"><strong>{overview.episode.title}</strong><span>Preparation: {locked?'LOCKED':'Review required'} · Video LOCKs: {overview.counts.videoLocked}/{overview.counts.total}</span></div>}
    {error&&<p role="alert" className="cc-error">{error}</p>}
    <nav className="production-director-actions" aria-label="Production phase">
      <button aria-pressed={mode==='prepare'} onClick={()=>setMode('prepare')}>Script & Visual Plan</button>
      <button aria-pressed={mode==='shot'} disabled={!locked||!overview?.shots.length} onClick={()=>{setMode('shot');setShotTab('revision');}}>Current SHOT{shot?' · '+shot:''}</button>
      <button aria-pressed={mode==='specialists'} onClick={()=>setMode('specialists')}>Director specialist chat</button>
    </nav>
    {mode==='prepare'&&<EpisodePreparationPage episodeId={episodeId} embedded onChanged={()=>void refresh()}/>}
    {mode==='specialists'&&<ProductionDirectorWorkspace episodeId={episodeId} taskId={taskId} embedded/>}
    {mode==='shot'&&locked&&overview&&<section className="cc-main">
      {!shot?<p>{overview.shots.length?'All listed SHOTs have both Voice and Video LOCKs. Review the final assembly separately.':'No SHOTs are registered in the locked script.'}</p>:<>
        <h2>{shot} · current production SHOT</h2><p>The next SHOT remains unavailable here until this SHOT's Voice and Video are locked. Review and approve each revision separately.</p>
        <nav className="production-director-actions" aria-label="Current SHOT actions">
          <button onClick={()=>setShotTab('revision')}>Revision chat</button><button onClick={()=>setShotTab('voice')}>Voice</button><button onClick={()=>setShotTab('video')}>Video</button>
        </nav>
        {shotTab==='revision'&&<ShotRevisionAgentPage key={shot} episodeId={episodeId} shotKey={shot} embedded onOpenVoice={()=>{setShotTab('voice');void refresh();}}/>}
        {shotTab==='voice'&&<EpisodeRevisionVoicePage key={shot} episodeId={episodeId} shotKey={shot} embedded onChanged={()=>void refresh()}/>}
        {shotTab==='video'&&<><p>Generic native video generation for new episodes is not yet available. No render or video LOCK can be initiated from this panel.</p><a href={'#/episodes/'+episodeId+'/video?shot='+encodeURIComponent(shot)}>Inspect saved video state</a></>}
      </>}
    </section>}
  </main>;
}
