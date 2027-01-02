import {useCallback, useEffect, useRef, useState} from 'react';
import {ChevronLeft, ChevronRight} from 'lucide-react';
import {directorMutation} from '../auth/localSession';
import {approval, finished, missing, names, type RenderAllState} from '../lib/renderAll';
import {clock} from '../lib/shotProgress';

/** One approval renders every remaining SHOT in order. The Director watches the whole film and gives one LOCK. */
type Props = {packageId: string; current: string | null; onCurrent: (shotKey: string) => void;
  onState: (state: RenderAllState | null) => void; onLocked: () => void;
  /** Voices come first: nothing is offered here until every voice is approved. */
  voicesOpen?: boolean};

async function checked(response: Response): Promise<RenderAllState> {
  if (response.ok) return response.json() as Promise<RenderAllState>;
  const text = await response.text();
  let message = text.slice(0, 300);
  try {const body = JSON.parse(text) as {detail?: string; message?: string}; message = body.detail ?? body.message ?? message;} catch { /* plain text */ }
  throw Error(message || 'MediaOS ' + response.status);
}

export function RenderAllPanel({packageId, current, onCurrent, onState, onLocked, voicesOpen}: Props) {
  const url = '/api/v1/episode-packages/' + encodeURIComponent(packageId) + '/render-all';
  const [state, setState] = useState<RenderAllState | null>(null);
  const [fixes, setFixes] = useState<string[]>([]);
  const [consent, setConsent] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const version = useRef(0);
  // Kept until the server answers, so a lost response cannot open a second paid approval.
  const request = useRef<{id: string; about: string} | null>(null);
  const players = useRef(new Map<string, HTMLVideoElement>());

  const accept = useCallback((next: RenderAllState | null) => {setState(next); onState(next);}, [onState]);
  const refresh = useCallback(async () => {
    const mine = ++version.current;
    try {
      const response = await fetch(url, {cache: 'no-store'});
      const next = response.status === 404 ? null : await checked(response);
      if (mine === version.current) {accept(next); setError('');}
    } catch (e) {if (mine === version.current) setError(e instanceof Error ? e.message : String(e));}
  }, [url, accept]);
  useEffect(() => {void refresh(); return () => {version.current++; onState(null);};}, [refresh, onState]);

  const working = state?.shots.find(shot => shot.state === 'RENDERING' || shot.state === 'QUEUED');
  const active = state?.run?.state === 'RUNNING' || !!working;
  useEffect(() => {
    if (!active) return;
    const timer = window.setInterval(() => void refresh(), 5000);
    return () => window.clearInterval(timer);
  }, [active, refresh]);

  const run = state?.run;
  const playable = (run ? state?.shots : [])?.filter(shot => shot.videoUrl) ?? [];
  const index = Math.max(0, playable.findIndex(shot => shot.shotKey === current));
  const playing = playable[index], upcoming = playable[index + 1];

  async function send(path: string, body: object, after?: () => void) {
    if (busy) return;
    version.current++; setBusy(true);
    try {
      const next = await checked(await directorMutation(url + path, {method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(body)}));
      accept(next); setError(''); setConsent(false); after?.();
    } catch (e) {await refresh(); setError(e instanceof Error ? e.message : String(e));}
    finally {setBusy(false);}
  }

  if (!state) return error ? <div role="alert" className="director-minimal-error"><p>Render all could not be loaded: {error}</p>
    <button type="button" className="director-minimal-subtle" onClick={() => void refresh()}>Try again</button></div> : null;
  if (!state.available || voicesOpen && !state.run) return null;

  const plan = approval(state.shots, fixes);
  const time = clock(plan.frames / 30);
  const count = (n: number) => n + (n === 1 ? ' SHOT' : ' SHOTs');
  const openShots = state.shots.filter(shot => shot.state !== 'LOCKED');
  const words = fixes.length ? 'Render ' + (plan.render.length > 3 ? count(plan.render.length) : names(plan.render.map(s => s.shotKey))) + ' again'
    : run?.state === 'STOPPED' ? 'Continue with ' + count(plan.render.length)
    : plan.render.length === state.shots.length ? 'Render all ' + count(plan.render.length) : 'Render all, ' + count(plan.render.length) + ' left';

  function start() {
    if (!state?.ready || !consent || !plan.render.length) return;
    const about = [state.sourceCommit, plan.frames, ...fixes].join();
    if (request.current?.about !== about) request.current = {id: window.crypto.randomUUID(), about};
    void send('', {requestId: request.current.id, expectedSourceCommit: state.sourceCommit, fixes, maximumFrames: plan.frames, confirmCpuRender: true},
      () => {request.current = null; setFixes([]);});
  }
  function lock() {
    if (run?.state !== 'REVIEW' || fixes.length) return;
    if (!window.confirm('LOCK all ' + openShots.length + ' SHOTs exactly as you watched them and join the Full Video? This cannot be undone.')) return;
    void send('/lock', {runId: run.id, renderIds: state?.shots.map(shot => shot.renderId), confirmLock: true}, onLocked);
  }
  const approve = plan.render.length > 0 && run?.state !== 'RUNNING' && !working && (state.ready ? <div className="render-all-approve">
    <label className="director-minimal-confirm">
      <input type="checkbox" checked={consent} disabled={busy} onChange={e => setConsent(e.target.checked)}/>
      I approve the paid render of {plan.maybe.length ? 'up to ' : ''}{time}</label>
    <button type="button" className="director-minimal-primary" disabled={!consent || busy} onClick={start}>{busy ? 'Starting…' : words}</button>
    {plan.maybe.length > 0 && <p className="director-minimal-muted">{names(plan.maybe.map(s => s.shotKey))} {plan.maybe.length > 1 ? 'are' : 'is'} included only if the transition changes.</p>}
  </div> : <div className="render-all-approve">
    {(missing(state).length ? missing(state) : ['The render worker is not connected.']).map(line => <p role="status" key={line}>{line}</p>)}
    <button type="button" className="director-minimal-subtle" disabled={busy} onClick={() => void refresh()}>Check again</button></div>);

  return <section className={run ? 'render-all' : 'render-all director-minimal-empty'} aria-label="Render all">
    {error && <p role="alert" className="director-minimal-error">{error}</p>}
    {!run && <>
      {state.ready && <p>{openShots.length === state.shots.length ? 'Every voice and scene is ready.' : count(openShots.length) + ' left, every voice and scene is ready.'}</p>}
      {approve}</>}
    {run && <>
      {run.state === 'STOPPED' && !working && <p role="alert" className="director-minimal-error">{run.issue ?? 'Render all stopped.'} Finished SHOTs are saved.</p>}
      {run.state === 'STOPPED' && !fixes.length && approve}
      {(run.state === 'RUNNING' || working) && <div className="render-all-progress">
        <p role="status"><b>{working ? working.state === 'QUEUED' ? working.shotKey + ' is waiting for the render worker' : 'Rendering ' + working.shotKey + ', ' + working.progress + '%'
          : state.sourceCommit ? 'Checking the next SHOT' : 'Waiting for the render worker'}</b>
          {' '}{run.state === 'STOPPED' ? 'Render all stops after it.' : finished(state.shots) + '% of the film is ready. You can close this page.'}</p>
        <progress max={100} value={finished(state.shots)} aria-label="Film progress"/>
        {run.state === 'RUNNING' && <button type="button" className="director-minimal-subtle" disabled={busy}
          onClick={() => void send('/stop', {runId: run.id})}>{working ? 'Stop after ' + working.shotKey : 'Stop'}</button>}
      </div>}
      {playing && <>
        <div className="render-all-player">
          {/* The next SHOT is already loaded, so the cut plays like in the finished film. */}
          {[playing, upcoming].filter(shot => !!shot).map(shot => <video key={shot.renderId} hidden={shot !== playing} controls playsInline preload="auto"
            ref={element => {if (element) players.current.set(shot.shotKey, element); else players.current.delete(shot.shotKey);}}
            src={shot.videoUrl ?? undefined} aria-label={shot.shotKey + ' review video'}
            onEnded={() => {if (!upcoming) return; const next = players.current.get(upcoming.shotKey); onCurrent(upcoming.shotKey);
              if (next) {next.currentTime = 0; void next.play().catch(() => undefined);}}}/>)}
        </div>
        <div className="shot-heading">
          <h2><span>{playing.shotKey.replace('SHOT', '')}</span> {playing.title}</h2>
          <div className="shot-steps">
            {run.state !== 'RUNNING' && !working && playing.state === 'READY' && (fixes.includes(playing.shotKey)
              ? <button type="button" className="director-minimal-subtle" onClick={() => {setConsent(false); setFixes(fixes.filter(key => key !== playing.shotKey));}}>Keep {playing.shotKey}</button>
              : playing.fixable ? <button type="button" className="director-minimal-subtle" onClick={() => {setConsent(false); setFixes([...fixes, playing.shotKey].sort());}}>Render {playing.shotKey} again</button>
              : null)}
            <button type="button" className="icon-button-quiet" aria-label="Previous SHOT" disabled={index === 0} onClick={() => onCurrent(playable[index - 1].shotKey)}><ChevronLeft size={20}/></button>
            <button type="button" className="icon-button-quiet" aria-label="Next SHOT" disabled={!upcoming} onClick={() => onCurrent(upcoming.shotKey)}><ChevronRight size={20}/></button>
          </div>
        </div></>}
      {(run.state !== 'STOPPED' || fixes.length > 0) && approve}
      {run.state === 'REVIEW' && !plan.render.length && <div className="render-all-approve">
        <button type="button" className="director-minimal-primary" disabled={busy} onClick={lock}>{busy ? 'Locking…' : 'LOCK the whole film'}</button>
        {!state.shots.some(shot => shot.fixable) && <p className="director-minimal-muted">To correct a SHOT, name it in the chat. Its new scene then appears here.</p>}
      </div>}
      {run.state !== 'RUNNING' && !working && <button type="button" className="render-all-leave" disabled={busy}
        onClick={() => {if (window.confirm('Leave Render all? Nothing is locked. You continue SHOT by SHOT.')) void send('/close', {runId: run.id}, () => setFixes([]));}}>Continue SHOT by SHOT instead</button>}
    </>}
  </section>;
}
