import {useCallback, useEffect, useRef, useState} from 'react';
import {directorMutation} from '../auth/localSession';

/** One render panel for hand-written scenes of every episode and SHOT. Do not clone it per SHOT. */
type Render = {renderId: string; status: 'QUEUED' | 'RUNNING' | 'SUCCEEDED' | 'FAILED'; progress: number; error?: string;
  sourceCommit: string; durationInFrames: number; locked: boolean; videoUrl?: string};
type State = {available: boolean; ready: boolean; locked: boolean; shotKey: string; sourceCommit: string | null;
  voiceTakeId: string | null; durationInFrames: number; cues: unknown[]; blockers: string[]; render: Render | null};
type Props = {packageId: string; shotKey: string; refreshVersion: string; disabled?: boolean; onLocked?: () => void};

const REASONS: Record<string, string> = {
  SCENE_NOT_IN_LIVE_WORKER: 'the scene is not on the render worker yet',
  APPROVED_VOICE_AND_LOCKED_PREDECESSORS_REQUIRED: 'approve the voice and lock the previous SHOTs first, or use Render all in Full Video',
  RENDER_ALL_OPEN: 'this SHOT is part of Render all, open Full Video',
  PRIVATE_VIDEO_STORAGE_NOT_WRITABLE: 'private video storage is unavailable',
};
const reason = (code: string) => REASONS[code] ?? code;
const sentence = (text: string) => text ? text[0].toUpperCase() + text.slice(1) + '.' : 'Not ready to render yet.';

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

  // Render all owns the unlocked SHOTs until it is locked or closed.
  const inRun = !!state?.blockers.includes('RENDER_ALL_OPEN');
  const seconds = state ? (state.durationInFrames / 30).toFixed(1) + ' s' : '';
  const stale = !!render?.videoUrl && !state?.locked && !current && !!state?.sourceCommit;
  return <div className="director-minimal-render authored-render">
    {render?.videoUrl && <video key={render.videoUrl} controls playsInline preload="metadata" className="director-minimal-video"
      src={render.videoUrl} aria-label={shotKey + ' review video'}/>}
    {stale && <p role="status">This video is from an earlier version of the scene.</p>}
    {render?.videoUrl && !state?.locked && !inRun && <button type="button" className={stale ? 'director-minimal-subtle' : 'director-minimal-primary'}
      disabled={busy || disabled} onClick={() => void lock()}>Lock {shotKey}</button>}
    {running && <><p role="status">{render?.status === 'QUEUED' ? 'Waiting for the render worker…' : 'Rendering, ' + render?.progress + '%'}</p>
      <progress max={100} value={render?.progress ?? 0} aria-label={shotKey + ' render progress'}/></>}
    {state && !running && !state.locked && !current && !state.ready &&
      <><p role="status">{sentence(state.blockers.map(reason).join('. '))}</p>
        {!state.blockers.includes('APPROVED_VOICE_AND_LOCKED_PREDECESSORS_REQUIRED') &&
          <button type="button" className="director-minimal-subtle" disabled={busy} onClick={() => void refresh()}>Check again</button>}</>}
    {render?.status === 'FAILED' && <p role="alert">Last render failed: {render.error ?? 'unknown reason'}</p>}
    {canRender && <>
      <label className="director-minimal-confirm">
        <input type="checkbox" checked={consent} onChange={e => setConsent(e.target.checked)}/>
        I approve one paid render, {seconds}</label>
      <button type="button" className={render?.videoUrl && !stale ? 'director-minimal-subtle' : 'director-minimal-primary'} disabled={!consent} onClick={() => void start()}>
        Render {shotKey}</button></>}
    {!state && !error && <p role="status">Checking the scene…</p>}
    {error && <><p role="alert">{error}</p>
      <button type="button" className="director-minimal-subtle" disabled={busy} onClick={() => void refresh()}>Try again</button></>}
  </div>;
}
