import { useEffect, useState } from 'react';
import {DirectorShotChat} from '../components/DirectorShotChat';
import {DIRECTOR_CHAT_VISIBLE} from '../lib/directorChat';
import type {GraphRenderSelection} from '../components/universalSceneChatMode.mjs';
import { ArrowLeft } from 'lucide-react';
import { episodeDirectorRoute, shotRevisionRoute, getEpisodeDirectorOverview, type EpisodeDirectorOverview } from '../api/episodeDirectorApi';
import { ActiveRuleStudioRules } from '../components/ActiveRuleStudioRules';
import { RevisionVideoPanel } from '../components/RevisionVideoPanel';
import { supportsRevisionVideo } from '../lib/videoProductionPhase';
import '../styles/episodeDirectorHub.css';
import '../styles/episodeVoiceQuiet.css';

export function EpisodeShotWorkspacePage({
  episodeId, kind, shotKey
}: {
  episodeId: string;
  kind: 'voice' | 'video';
  shotKey: string;
}) {
  const [overview, setOverview] = useState<EpisodeDirectorOverview | null>(null);
  const [error, setError] = useState('');
  const [revisionRefresh] = useState(0);
  const [codingSelection,setCodingSelection]=useState<{scope:string;id:string|null;graph?:GraphRenderSelection}>();
  const codingScope=episodeId+':'+shotKey;
  const codingRevisionId=codingSelection?.scope===codingScope?codingSelection.id:null;
  const graphSelection=codingSelection?.scope===codingScope?codingSelection.graph:undefined;

  useEffect(() => {
    let active = true;
    setError('');
    getEpisodeDirectorOverview(episodeId)
      .then(data => { if (active) setOverview(data); })
      .catch(cause => { if (active) setError(cause instanceof Error ? cause.message : String(cause)); });
    return () => { active = false; };
  }, [episodeId, revisionRefresh]);

  const shot = overview?.episode.id === episodeId ? overview.shots.find(item => item.shotKey === shotKey) : undefined;
  const revisionVideo = kind === 'video' && overview?.episode.id === episodeId && supportsRevisionVideo(overview);
  const visualPlanRevision = overview?.stages.find(stage => stage.stageKey === 'SCENE')?.revision;
  const name = kind === 'voice' ? 'Voice' : 'Video';
  const status = kind === 'voice' ? shot?.voiceStatus : shot?.videoStatus;

  return (
    <main className="media-os-page episode-hub voice-quiet">
      <nav className="voice-quiet-nav" aria-label="Shot navigation">
        <button type="button" onClick={() => { window.location.hash = episodeDirectorRoute(episodeId); }}>
          <ArrowLeft size={18} /> Director
        </button>
        <button type="button" onClick={() => {
          window.location.hash = shotRevisionRoute(episodeId, shotKey);
        }}>Manual revision & history</button>
      </nav>
      {error && <p role="alert" className="episode-hub-error">{error}</p>}
      {overview && !shot && <p role="status" className="voice-quiet-notice">
        This shot does not exist in {overview.episode.episodeNumber}.
      </p>}
      {shot && <>
        <header className="voice-quiet-header">
          <h1>{overview?.episode.episodeNumber} / {shotKey} / {name}</h1>
          <p className={status === 'LOCKED' ? 'voice-quiet-locked' : 'voice-quiet-pending'}>
            {status === 'LOCKED' ? 'Locked' : 'Pending'}
          </p>
        </header>
        <section className="voice-quiet-narration">
          <h2>{shot.title}</h2>
          {kind === 'video' && shot.visualDirection && <p>{shot.visualDirection}</p>}
          {kind === 'voice' && shot.narration && <p>{shot.narration}</p>}
          {kind === 'voice' && shot.voiceDirection && <>
            <h2>Voice direction</h2>
            <p>{shot.voiceDirection}</p>
          </>}
          {!revisionVideo && <p role="status" className="voice-quiet-notice">
            {name} generation is not available in this episode workspace yet.
          </p>}
        </section>
        {revisionVideo && <RevisionVideoPanel
          key={JSON.stringify([episodeId, shotKey, shot.shotRevision, shot.voiceStatus, overview?.scriptRevision, visualPlanRevision, revisionRefresh,codingRevisionId,graphSelection?.versionId])}
          episodeId={episodeId} shotKey={shotKey} codingRevisionId={codingRevisionId} graphSelection={graphSelection}
          onFeedback={DIRECTOR_CHAT_VISIBLE ? () => { document.getElementById('native-director-shot-chat')?.focus(); } : undefined}
          onLocked={() => { window.location.hash = episodeDirectorRoute(episodeId); }}
        />}
        {revisionVideo && status !== 'LOCKED' &&
          <button type="button" onClick={()=>{window.location.hash='#/episodes/'+episodeId+'/voice?shot='+encodeURIComponent(shotKey);}}>Approved voice / Voice Studio</button>}
        {DIRECTOR_CHAT_VISIBLE && <div id="native-director-shot-chat" tabIndex={-1}>
          <DirectorShotChat key={episodeId+':'+shotKey} episodeId={episodeId} shotKey={shotKey} locked={shot.videoStatus==='LOCKED'} disabled={false} onSelection={(id,_legacy,graph)=>setCodingSelection({scope:codingScope,id,graph})}/>
        </div>}
        <ActiveRuleStudioRules episodeId={episodeId} scope={kind === 'voice' ? 'VOICE' : 'VISUAL'} />
      </>}
    </main>
  );
}
