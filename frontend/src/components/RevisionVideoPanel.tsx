import { useEffect, useRef, useState, type FormEvent } from 'react';
import { getEpisodeDirectorOverview, type EpisodeDirectorOverview } from '../api/episodeDirectorApi';
import { shotRevisionApi, type ShotRevisionState } from '../api/shotRevisionApi';
import { shotRevisionVideoApi, type RevisionVideoHistory, type RevisionVideoRun } from '../api/shotRevisionVideoApi';
import { nextProductionShot } from '../lib/videoProductionPhase';
import {graphRenderBlocker,type GraphRenderSelection} from './universalSceneChatMode.mjs';
import '../styles/revisionVideoPanel.css';

type Scope = { shotRevision: number; scriptRevision: number; visualPlanRevision: number; universalVersionId?: string };
type Inputs = { scope: Scope | null; blocker: string };
const pollMs = 4000;
const isActive = (run: RevisionVideoRun) => run.status === 'QUEUED' || run.status === 'RUNNING';
export const matchesRevisionVideoScope = (a: Scope, b: Scope) => a.shotRevision === b.shotRevision
  && a.scriptRevision === b.scriptRevision && a.visualPlanRevision === b.visualPlanRevision
  && a.universalVersionId === b.universalVersionId;
const matches=matchesRevisionVideoScope;
const message = (error: unknown) => error instanceof Error ? error.message : String(error);

export function renderInputs(overview: EpisodeDirectorOverview, state: ShotRevisionState, shotKey: string): Inputs {
  const shot = overview.shots.find(row => row.shotKey === shotKey);
  const scene = overview.stages.find(stage => stage.stageKey === 'SCENE' && stage.status === 'LOCKED');
  const approved = state.approved;
  if (!approved || approved.status !== 'LOCKED' || approved.revision < 1) {
    return { scope: null, blocker: 'Approve a SHOT revision in Revision chat first.' };
  }
  if (!scene || !shot || shot.shotRevision !== approved.revision || overview.scriptRevision !== approved.scriptRevision) {
    return { scope: null, blocker: 'The approved revision and production overview do not match. Refresh before rendering.' };
  }
  const scope = { shotRevision: approved.revision, scriptRevision: approved.scriptRevision, visualPlanRevision: scene.revision };
  if (state.draft) return { scope, blocker: 'Resolve the newer draft in Revision chat before rendering.' };
  if (nextProductionShot(overview) !== shotKey) return { scope, blocker: 'This is no longer the current production SHOT.' };
  if (shot.voiceStatus !== 'LOCKED') return { scope, blocker: 'Lock Voice for this approved revision first.' };
  return { scope, blocker: '' };
}

async function loadInputs(episodeId: string, shotKey: string): Promise<Inputs> {
  const [overview, state] = await Promise.all([
    getEpisodeDirectorOverview(episodeId), shotRevisionApi.state(episodeId, shotKey),
  ]);
  return renderInputs(overview, state, shotKey);
}

export function RevisionVideoPanel({ episodeId, shotKey, onLocked, onFeedback,codingRevisionId,graphSelection }: { episodeId: string; shotKey: string; onLocked?: () => void; onFeedback?: () => void; codingRevisionId?: string|null; graphSelection?:GraphRenderSelection }) {
  const [inputs, setInputs] = useState<Inputs>();
  const [history, setHistory] = useState<RevisionVideoHistory>();
  const [refresh, setRefresh] = useState(0);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [loadError, setLoadError] = useState('');
  const [pollError, setPollError] = useState('');
  const [submitError, setSubmitError] = useState('');
  const pending = useRef<AbortController | null>(null);
  const active = history?.runs.some(isActive) ?? false;

  useEffect(() => {
    const controller = new AbortController();
    const { signal } = controller;
    void Promise.allSettled([loadInputs(episodeId, shotKey), shotRevisionVideoApi.history(episodeId, shotKey, signal)])
      .then(([current, saved]) => {
        if (signal.aborted) return;
        setInputs(current.status === 'fulfilled' ? current.value : undefined);
        if (saved.status === 'fulfilled') setHistory(saved.value);
        setLoadError([current, saved].flatMap(result => result.status === 'rejected' ? [message(result.reason)] : []).join(' '));
        setLoading(false);
      });
    return () => controller.abort();
  }, [episodeId, shotKey, refresh]);

  useEffect(() => {
    if (!active || loading || busy) return;
    const controller = new AbortController();
    const { signal } = controller;
    let timer: number;
    const schedule = () => { timer = window.setTimeout(poll, pollMs); };
    async function poll() {
      try {
        const updated = await shotRevisionVideoApi.history(episodeId, shotKey, signal);
        if (signal.aborted) return;
        setHistory(updated);
        setPollError('');
        if (updated.runs.some(isActive)) schedule();
      } catch (error) {
        if (signal.aborted) return;
        setPollError(`Could not update render progress: ${message(error)}. Checking again shortly.`);
        schedule();
      }
    }
    schedule();
    return () => { controller.abort(); window.clearTimeout(timer); };
  }, [episodeId, shotKey, active, loading, busy]);

  useEffect(() => () => pending.current?.abort(), []);

  function reload() {
    setLoading(true);
    setPollError('');
    setRefresh(value => value + 1);
  }

  const graphVersion=history?.universalVersionId;
  const scope = inputs?.scope ? {...inputs.scope,universalVersionId:graphVersion} : null;
  const legacyCoding=!!codingRevisionId&&!graphVersion&&!graphSelection?.versionId;
  const graphBlocker=graphRenderBlocker(graphSelection,history);
  const blocker = legacyCoding ? 'Use the exact-release Render SHOT controls in Director Chat for the selected coding revision.' : loadError ? 'Refresh render status and revision before submitting.'
    : graphBlocker ? graphBlocker
    : history?.enabled === false ? 'Video rendering is not enabled for this SHOT.'
    : inputs?.blocker || (active ? 'A render is already queued or running for this SHOT.' : '');
  const currentRun = scope && history?.runs.find(run => matches(scope, run));
  const retryOf = currentRun?.status === 'FAILED' ? currentRun.renderId : undefined;
  const canRender = !!scope && history?.enabled === true && !loading && !busy && !blocker;

  async function submit(target: Scope, directorNote: string, failedRender?: string) {
    if (!canRender || pending.current || !directorNote) return;
    const controller = new AbortController();
    const { signal } = controller;
    pending.current = controller;
    setBusy(true);
    setSubmitError('');
    try {
      // Recheck the exact approved snapshot and current queue after consent and before the paid POST.
      const [current, latest] = await Promise.all([
        loadInputs(episodeId, shotKey), shotRevisionVideoApi.history(episodeId, shotKey, signal),
      ]);
      if (signal.aborted) return;
      setInputs(current);
      setHistory(latest);
      if (!current.scope || !matches(target,{...current.scope,universalVersionId:latest.universalVersionId}) || current.blocker || !latest.enabled
        || graphRenderBlocker(graphSelection,latest) || latest.runs.some(isActive)) {
        throw new Error('Render prerequisites changed. Review the updated status before authorizing another run.');
      }
      if (failedRender && !latest.runs.some(run => run.renderId === failedRender && run.status === 'FAILED' && matches(target, run))) {
        throw new Error('The selected failed render changed. Refresh and review render history.');
      }
      const run = await shotRevisionVideoApi.render(episodeId, shotKey, target.shotRevision, directorNote, signal, failedRender,target.universalVersionId);
      if (!signal.aborted) setHistory({ ...latest, runs: [run, ...latest.runs.filter(row => row.renderId !== run.renderId)] });
    } catch (error) {
      if (signal.aborted) return;
      setSubmitError(`Render request not confirmed: ${message(error)} No automatic retry; check render history before submitting again.`);
      reload();
    } finally {
      if (!signal.aborted) { pending.current = null; setBusy(false); }
    }
  }

  async function lock(run: RevisionVideoRun, event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const note = String(new FormData(event.currentTarget).get('reviewNote') ?? '').trim();
    if (legacyCoding || graphBlocker || !scope || !matches(scope,run) || busy || pending.current || note.length < 10 || !window.confirm(`Permanently Video LOCK ${shotKey}, revision ${run.shotRevision}, to this exact MP4?`)) return;
    setBusy(true);
    setSubmitError('');
    try { await shotRevisionVideoApi.lock(episodeId, shotKey, run, note); reload(); onLocked?.(); }
    catch (e) { setSubmitError(message(e)); }
    finally { setBusy(false); }
  }

  return <section className="revision-video-panel" aria-label={`${shotKey} revision video`}>
    <h3>Revision video</h3>
    <p>Renders are previews for Director review. A successful render does not set Video LOCK.</p>
    <div className="production-director-actions">
      <button type="button" disabled={loading || busy} onClick={() => { setSubmitError(''); reload(); }}>Refresh render status</button>
    </div>
    {loading && <p role="status">Checking revision and render history…</p>}
    {busy && <p role="status">Submitting Director authorization…</p>}
    {loadError && <p role="alert" className="cc-error">Could not refresh revision video: {loadError}</p>}
    {pollError && <p role="status">{pollError}</p>}
    {submitError && <p role="alert" className="cc-error">{submitError}</p>}
    {!loading && blocker && <p>{blocker}</p>}
    {scope && <p>Approved SHOT revision {scope.shotRevision} · Script {scope.scriptRevision} · Visual Plan {scope.visualPlanRevision}{graphVersion&&` · Scene ${graphVersion.slice(0,8)}`}</p>}
    {retryOf && <p>The most recent attempt failed. A fresh approval queues a retry without replacing the failed attempt.</p>}
    {scope && !blocker && currentRun?.status !== 'SUCCEEDED' && history?.enabled === true && <RenderConsent key={`${scope.shotRevision}:${scope.scriptRevision}:${scope.visualPlanRevision}:${scope.universalVersionId??'native'}:${refresh}:${retryOf ?? ''}`}
      scope={scope} shotKey={shotKey} disabled={!canRender} onSubmit={note => void submit(scope, note, retryOf)} />}
    {history && <>
      <h4>Render history</h4>
      {history.runs.length === 0 && <p>No video renders yet.</p>}
      <ul>{history.runs.map(run => <li key={run.renderId}>
        <p><strong>SHOT revision {run.shotRevision}</strong> · Script {run.scriptRevision} · Visual Plan {run.visualPlanRevision}{run.universalVersionId&&` · Scene ${run.universalVersionId.slice(0,8)}`}
          {scope && !matches(scope, run) ? ' · Earlier revision' : ''}</p>
        <p>{run.status} · {run.progress}%</p>
        {run.error && <p className="cc-error">{run.error}</p>}
        {run.status === 'SUCCEEDED' && (run.videoUrl
          ? <video controls playsInline preload="none" src={run.videoUrl} aria-label={`${shotKey} revision ${run.shotRevision} preview`} />
          : <p>Playback URL unavailable.</p>)}
        {run.videoLocked && <p><strong>Video LOCK</strong> · SHA-256 <code>{run.artifactSha256}</code></p>}
        {run.status === 'SUCCEEDED' && run.videoUrl && run.artifactSha256 && scope && matches(scope,run) && !run.videoLocked && canRender &&
          <form onSubmit={event => void lock(run,event)}>
            <label>Director review note<textarea required minLength={10} maxLength={1200} name="reviewNote" /></label>
            <button type="submit" disabled={busy||legacyCoding}>Video LOCK this MP4</button>
            {onFeedback && <button type="button" disabled={busy} onClick={onFeedback}>Request changes in Revision chat</button>}
          </form>}
      </li>)}</ul>
    </>}
  </section>;
}

function RenderConsent({ scope, shotKey, disabled, onSubmit }: {
  scope: Scope; shotKey: string; disabled: boolean; onSubmit: (note: string) => void;
}) {
  const [note, setNote] = useState('');
  function confirm(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const directorNote = note.trim();
    if (disabled || !directorNote) return;
    if (!window.confirm(`Authorize one video render for ${shotKey}, SHOT revision ${scope.shotRevision} (Script ${scope.scriptRevision}, Visual Plan ${scope.visualPlanRevision}${scope.universalVersionId?`, Scene ${scope.universalVersionId.slice(0,8)}`:''})? This may incur compute charges and does not lock the video.`)) return;
    setNote('');
    onSubmit(directorNote);
  }
  return <form onSubmit={confirm}>
    <label>Director note for this render
      <textarea required rows={3} disabled={disabled} value={note} onChange={event => setNote(event.target.value)} />
    </label>
    <button type="submit" disabled={disabled || !note.trim()}>Authorize video render</button>
  </form>;
}
