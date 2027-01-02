import {useCallback, useEffect, useRef, useState} from 'react';
import {ChevronLeft, ChevronRight} from 'lucide-react';
import {directorMutation} from '../auth/localSession';
import {names} from '../lib/renderAll';
import {clock} from '../lib/shotProgress';
import {hearing, playable, running, shown, voiceApproval, voicesOpen, warnings, type VoiceAllState} from '../lib/voiceAll';

/** One approval generates every missing voice. The Director hears them in a row and approves them together. */
type Props = {packageId: string; current: string | null; onCurrent: (shotKey: string) => void;
  onState: (state: VoiceAllState | null) => void; onApproved: () => void};

async function checked(response: Response): Promise<VoiceAllState> {
  if (response.ok) return response.json() as Promise<VoiceAllState>;
  const text = await response.text();
  let message = text.slice(0, 300);
  try {const body = JSON.parse(text) as {detail?: string; message?: string}; message = body.detail ?? body.message ?? message;} catch { /* plain text */ }
  throw Error(message || 'MediaOS ' + response.status);
}

export function VoiceAllPanel({packageId, current, onCurrent, onState, onApproved}: Props) {
  const root = '/api/v1/episode-packages/' + encodeURIComponent(packageId), url = root + '/voice-all';
  const [state, setState] = useState<VoiceAllState | null>(null);
  const [fixes, setFixes] = useState<string[]>([]);
  const [picks, setPicks] = useState<Record<string, string>>({});
  const [consent, setConsent] = useState(false);
  const [heard, setHeard] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const version = useRef(0);
  // Kept until the server answers, so a lost response cannot open a second paid approval.
  const request = useRef<{id: string; about: string} | null>(null);
  const audio = useRef<HTMLAudioElement>(null);
  const continues = useRef(false);

  const accept = useCallback((next: VoiceAllState | null) => {setState(next); onState(next);}, [onState]);
  const refresh = useCallback(async () => {
    const mine = ++version.current;
    try {
      const response = await fetch(url, {cache: 'no-store'});
      const next = response.status === 404 ? null : await checked(response);
      if (mine === version.current) {accept(next); setError('');}
    } catch (e) {if (mine === version.current) setError(e instanceof Error ? e.message : String(e));}
  }, [url, accept]);
  useEffect(() => {void refresh(); return () => {version.current++; onState(null);};}, [refresh, onState]);

  const active = !!state && running(state);
  useEffect(() => {
    if (!active) return;
    const timer = window.setInterval(() => void refresh(), 4000);
    return () => window.clearInterval(timer);
  }, [active, refresh]);

  const list = state?.shots.filter(playable) ?? [];
  const index = Math.max(0, list.findIndex(shot => shot.shotKey === current));
  const shot = list[index], next = list[index + 1];
  const take = shot && shown(shot, picks);
  // The same player continues with the next SHOT, so a phone keeps playing without another tap.
  useEffect(() => {
    if (!continues.current) return;
    continues.current = false;
    void audio.current?.play().catch(() => undefined);
  }, [take?.id]);

  async function send(path: string, body: object, after?: (state: VoiceAllState) => void) {
    if (busy) return;
    version.current++; setBusy(true);
    try {
      const answer = await checked(await directorMutation(url + path, {method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(body)}));
      accept(answer); setError(''); setConsent(false); setHeard(false); after?.(answer);
    } catch (e) {await refresh(); setError(e instanceof Error ? e.message : String(e));}
    finally {setBusy(false);}
  }

  if (!state) return error ? <div role="alert" className="director-minimal-error"><p>The voices could not be loaded: {error}</p>
    <button type="button" className="director-minimal-subtle" onClick={() => void refresh()}>Try again</button></div> : null;
  if (!voicesOpen(state) && !fixes.length) return null;

  const plan = voiceApproval(state.shots, fixes);
  const open = state.shots.filter(item => item.state !== 'LOCKED');
  const hear = hearing(state.shots, picks);
  const count = (n: number) => n + (n === 1 ? ' voice' : ' voices');
  const some = (keys: string[]) => keys.length === open.length && keys.length > 1 ? 'all ' + count(keys.length) : keys.length > 3 ? count(keys.length) : names(keys);
  const paid = some(plan.generate.map(item => item.shotKey));
  const generating = state.shots.find(item => item.state === 'GENERATING');
  const made = open.filter(item => item.state === 'READY' || item.state === 'APPROVED').length;
  const stuck = state.shots.filter(item => item.state === 'MISSING' && item.blocker);
  const reasons = [...new Set(stuck.map(item => item.blocker ?? ''))].map(reason =>
    (stuck.length === open.length ? '' : names(stuck.filter(item => item.blocker === reason).map(item => item.shotKey)) + ': ') + reason);
  const doubtful = list.filter(item => shown(item, picks).warnings.length && item.state !== 'APPROVED').map(item => item.shotKey);

  function start() {
    if (!consent || !plan.generate.length) return;
    const about = [plan.characters, ...plan.generate.map(item => item.shotKey)].join();
    if (request.current?.about !== about) request.current = {id: window.crypto.randomUUID(), about};
    void send('', {requestId: request.current.id, fixes, maximumCharacters: plan.characters, confirmPaidElevenLabs: true},
      () => {request.current = null; setPicks(old => Object.fromEntries(Object.entries(old).filter(([key]) => !fixes.includes(key)))); setFixes([]);});
  }
  function approve() {
    if (!heard || hear.problem || !hear.changed.length) return;
    void send('/approve', {voices: hear.voices, confirmApproval: true}, () => {setPicks({}); onApproved();});
  }
  const pay = !active && plan.generate.length > 0 && <div className="render-all-approve">
    <label className="director-minimal-confirm">
      <input type="checkbox" checked={consent} disabled={busy} onChange={e => setConsent(e.target.checked)}/>
      I approve up to {plan.characters.toLocaleString('en-US')} characters of paid ElevenLabs voice</label>
    <button type="button" className="director-minimal-primary" disabled={!consent || busy} onClick={start}>
      {busy ? 'Starting…' : 'Generate ' + paid + (fixes.length ? ' again' : '')}</button>
  </div>;

  return <section className={list.length || active ? 'render-all' : 'render-all director-minimal-empty'} aria-label="All voices">
    {error && <p role="alert" className="director-minimal-error">{error}</p>}
    {!active && state.run?.state === 'STOPPED' && state.run.issue && plan.generate.length + stuck.length > 0 && !fixes.length
      && <p role="alert" className="director-minimal-error">{state.run.issue} Finished voices are saved.</p>}
    {!list.length && !active && plan.generate.length > 0 && <p>{open.length === plan.generate.length ? 'Every SHOT needs a voice.' : count(plan.generate.length) + ' left to generate.'}</p>}
    {!active && reasons.map(reason => <p role="status" className="director-minimal-muted" key={reason}>{reason}</p>)}
    {active && <div className="render-all-progress">
      <p role="status"><b>{generating ? 'Generating ' + generating.shotKey : 'Preparing the next voice'}</b>
        {' '}{state.run?.state === 'RUNNING' ? made + ' of ' + open.length + ' voices are ready. You can close this page.' : 'The voices stop after it.'}</p>
      <progress max={open.length} value={made} aria-label="Voices ready"/>
      {state.run?.state === 'RUNNING' && <button type="button" className="director-minimal-subtle" disabled={busy}
        onClick={() => void send('/stop', {runId: state.run?.id})}>{generating ? 'Stop after ' + generating.shotKey : 'Stop'}</button>}
    </div>}
    {(!list.length || fixes.length === 0 && hear.problem) && pay}
    {shot && take && <div className="voice-all-player">
      <div className="shot-heading">
        <h2><span>{shot.shotKey.replace('SHOT', '')}</span> {shot.title}</h2>
        <div className="shot-steps">
          {!active && shot.characters > 0 && <button type="button" className="director-minimal-subtle" disabled={busy}
            onClick={() => {setConsent(false); setHeard(false); setFixes(fixes.includes(shot.shotKey) ? fixes.filter(key => key !== shot.shotKey) : [...fixes, shot.shotKey].sort());}}>
            {fixes.includes(shot.shotKey) ? 'Keep ' + shot.shotKey : 'Generate ' + shot.shotKey + ' again'}</button>}
          <button type="button" className="icon-button-quiet" aria-label="Previous voice" disabled={index === 0} onClick={() => onCurrent(list[index - 1].shotKey)}><ChevronLeft size={20}/></button>
          <button type="button" className="icon-button-quiet" aria-label="Next voice" disabled={!next} onClick={() => onCurrent(next.shotKey)}><ChevronRight size={20}/></button>
        </div>
      </div>
      <audio ref={audio} controls preload="auto" aria-label={shot.shotKey + ' voice'}
        src={root + '/shots/' + encodeURIComponent(shot.shotKey) + '/voice/takes/' + encodeURIComponent(take.id) + '/audio'}
        onEnded={() => {if (next) {continues.current = true; onCurrent(next.shotKey);}}}/>
      {shot.takes.length > 1 && <div className="voice-all-takes" role="group" aria-label={shot.shotKey + ' Takes'}>
        {shot.takes.map(item => <button type="button" key={item.id} className="director-minimal-subtle" aria-pressed={item.id === take.id} disabled={busy}
          onClick={() => {setHeard(false); setPicks({...picks, [shot.shotKey]: item.id});}}>Take {item.number}{item.seconds !== null && ', ' + clock(item.seconds)}</button>)}
      </div>}
      {warnings(take).map(text => <p role="status" className="voice-all-warning" key={text}>{text}</p>)}
      <p className="voice-all-text">{shot.narration}</p>
    </div>}
    {list.length > 0 && fixes.length > 0 && pay}
    {list.length > 0 && !active && !fixes.length && !hear.problem && hear.changed.length > 0 && <div className="render-all-approve">
      <label className="director-minimal-confirm">
        <input type="checkbox" checked={heard} disabled={busy} onChange={e => setHeard(e.target.checked)}/>
        I listened to {some(hear.changed)}</label>
      <button type="button" className="director-minimal-primary" disabled={!heard || busy} onClick={approve}>{busy ? 'Approving…' : 'Approve ' + some(hear.changed)}</button>
      {doubtful.length > 0 && <p className="director-minimal-muted">Listen carefully to {names(doubtful)}.</p>}
    </div>}
    {list.length > 0 && !active && !fixes.length && hear.problem && !plan.generate.length && <p className="director-minimal-muted">{hear.problem}</p>}
  </section>;
}
