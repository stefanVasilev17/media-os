import {useCallback, useEffect, useRef, useState} from 'react';
import {directorMutation} from '../auth/localSession';

/** One render panel for hand-written scenes of every episode and SHOT. Do not clone it per SHOT. */
type Render = {renderId: string; status: 'QUEUED' | 'RUNNING' | 'SUCCEEDED' | 'FAILED'; progress: number; error?: string;
  sourceCommit: string; durationInFrames: number; locked: boolean; videoUrl?: string};
type State = {available: boolean; ready: boolean; locked: boolean; shotKey: string; sourceCommit: string | null;
  voiceTakeId: string | null; durationInFrames: number; cues: unknown[]; blockers: string[]; render: Render | null};
type Props = {packageId: string; shotKey: string; refreshVersion: string; disabled?: boolean; onLocked?: () => void};

const REASONS: Record<string, string> = {
  SCENE_NOT_IN_LIVE_WORKER: 'the scene is not in the running render worker yet',
  APPROVED_VOICE_AND_LOCKED_PREDECESSORS_REQUIRED: 'approve the current voice Take and lock the previous SHOTs first',
  PRIVATE_VIDEO_STORAGE_NOT_WRITABLE: 'private video storage is unavailable',
};
const reason = (code: string) => REASONS[code] ?? code;

async function checked<T>(response: Response): Promise<T> {
  if (!response.ok) throw Error('MediaOS ' + response.status + ': ' + (await response.text()).slice(0, 300));
  return response.json() as Promise<T>;
}

export function AuthoredSceneRenderPanel({packageId, shotKey, refreshVersion, disabled = false, onLocked}: Props) {
  const root = '/api/v1/episode-packages/' + encodeURIComponent(packageId);
  const url = root + '/shots/' + encodeURIComponent(shotKey) + '/scene-render';
  const [state, setState] = useState<State | null>(null);
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [consent, setConsent] = useState(false);
  const version = useRef(0);
  // Kept until the server answers, so a lost response cannot start a second paid render.
  const request = useRef<string | null>(null);

  const refresh = useCallback(async () => {
    const current = ++version.current;
    try {
      const next = await fetch(url, {cache: 'no-store'}).then(checked<State>);
      if (current === version.current) {setState(next); setError('');}
    } catch (e) {
      if (current === version.current) {setState(null); setError(String(e));}
    }
  }, [url]);
  useEffect(() => {void refresh(); return () => {version.current++;};}, [refresh, refreshVersion]);

  const render = state?.render;
  const running = render?.status === 'QUEUED' || render?.status === 'RUNNING';
  useEffect(() => {
    if (!running) return;
    const timer = window.setInterval(() => void refresh(), 5000);
    return () => window.clearInterval(timer);
  }, [running, refresh]);

  const current = render?.status === 'SUCCEEDED' && render.sourceCommit === state?.sourceCommit;
  const canRender = !!state?.ready && !running && !current && !disabled && !busy;

  async function start() {
    if (!canRender || !consent || !state) return;
    setBusy(true); setConsent(false);
    request.current ??= window.crypto.randomUUID();
    try {
      setState(await checked<State>(await directorMutation(url, {method: 'POST', headers: {'Content-Type': 'application/json'},
        body: JSON.stringify({requestId: request.current, expectedSourceCommit: state.sourceCommit,
          expectedVoiceTakeId: state.voiceTakeId, maximumFrames: state.durationInFrames, confirmCpuRender: true})})));
      request.current = null; setError('');
    } catch (e) {await refresh(); setError(String(e));}
    finally {setBusy(false);}
  }

  async function lock() {
    if (render?.status !== 'SUCCEEDED' || state?.locked || disabled || busy) return;
    if (!window.confirm('LOCK ' + shotKey + ' using exactly this MP4? The next SHOT will start from its last frame.')) return;
    setBusy(true);
    try {
      await checked(await directorMutation(root + '/film/locks/' + encodeURIComponent(shotKey), {method: 'POST',
        headers: {'Content-Type': 'application/json'}, body: JSON.stringify({renderId: render.renderId, confirmLock: true})}));
      onLocked?.(); await refresh();
    } catch (e) {setError(String(e));}
    finally {setBusy(false);}
  }

  return <div className="director-minimal-render director-minimal-new-render">
    {state && <p className="director-minimal-muted" role="status">
      {state.locked ? shotKey + ' is locked.'
        : running ? 'Rendering · ' + render?.progress + '%'
          : state.ready ? 'Ready to render · ' + (state.durationInFrames / 30).toFixed(1) + ' s'
            : 'Not ready: ' + state.blockers.map(reason).join(' · ')}</p>}
    {canRender && <>
      <label className="director-minimal-confirm">
        <input type="checkbox" checked={consent} onChange={e => setConsent(e.target.checked)}/>
        I approve one video render using Railway CPU and the approved voice.</label>
      <button type="button" className="director-minimal-primary" disabled={!consent} onClick={() => void start()}>
        Render {shotKey}</button></>}
    {render?.status === 'FAILED' && <p role="alert">Last render failed: {render.error ?? 'unknown reason'}</p>}
    {render?.videoUrl && <>
      <video key={render.videoUrl} controls playsInline preload="metadata" className="director-minimal-video"
        src={render.videoUrl} aria-label={shotKey + ' review video'}/>
      {!state?.locked && !current && state?.sourceCommit && <p className="director-minimal-muted">This video is from an earlier scene version.</p>}
      {!state?.locked && <button type="button" className="director-minimal-lock" disabled={busy || disabled} onClick={() => void lock()}>
        Lock {shotKey}</button>}</>}
    <button type="button" className="director-minimal-subtle" disabled={busy} onClick={() => void refresh()}>Refresh</button>
    {error && <p role="alert">{error}</p>}
  </div>;
}
