import {useEffect, useRef, useState, type ReactNode} from 'react';
import {ChevronLeft, ChevronRight, ExternalLink, FileText, Play, X} from 'lucide-react';
import {directorMutation} from '../auth/localSession';
import {importedEpisodeRoute} from '../api/episodePackageApi';
import {publicationColumns, publicationPage} from '../lib/distributionPublication';
import {clock, dayKey, inputTime, monthDays, needsDirector, platformName, postStatus, splitTags, suggestTime,
  type CalendarView, type Payload, type Platform, type Post, type Ready} from '../lib/publishingCalendar';
import '../styles/directorQuietEpisode.css';
import '../styles/episodePublishingStudio.css';
import '../styles/episodeDistributionStudio.css';
import '../styles/publishingCalendar.css';

const ROOT = '/api/v1/publishing';
const zone = Intl.DateTimeFormat().resolvedOptions().timeZone;
const longDate = (iso: string) => new Date(iso).toLocaleString('en-GB', {weekday: 'long', day: 'numeric', month: 'long', hour: '2-digit', minute: '2-digit'});
const errorText = (e: unknown) => e instanceof Error ? e.message : String(e);

async function read<T>(response: Response): Promise<T> {
  const json = (response.headers.get('content-type') || '').includes('application/json');
  if (!response.ok) throw Error(json ? (await response.json() as {message?: string}).message || 'The request was not accepted.' : 'The request failed (' + response.status + ').');
  if (!json) throw Error('Sign in again to continue.');
  return response.json() as Promise<T>;
}

function PlatformIcon({platform}: {platform: Platform}) {
  return platform === 'YOUTUBE_SHORT' ? <Play size={13} aria-hidden="true"/> : <FileText size={13} aria-hidden="true"/>;
}

/** Everything that will be public, word for word. */
function Content({payload, videoUrl}: {payload: Payload; videoUrl: string | null}) {
  return <div className={videoUrl ? 'calendar-content with-video' : 'calendar-content'}>
    {videoUrl && <video src={videoUrl} controls playsInline preload="metadata" aria-label="Short"/>}
    <div>
      <h2>{payload.title}</h2>
      {payload.description && <p className="calendar-description">{payload.description}</p>}
      {payload.body && payload.tags.length > 0 && <p className="calendar-tags">{payload.tags.map(tag => '#' + tag).join(' ')}</p>}
      {payload.body && <div className="distribution-publication-text">{payload.body}</div>}
    </div>
  </div>;
}

function Reader({platform, episodeKey, children, footer, onClose}: {platform: Platform; episodeKey: string; children: ReactNode; footer: ReactNode; onClose: () => void}) {
  const dialog = useRef<HTMLDialogElement>(null);
  useEffect(() => {dialog.current?.showModal();}, []);
  return <dialog ref={dialog} className="calendar-reader" aria-label={platformName[platform]} onCancel={e => {e.preventDefault(); onClose();}}>
    <header><span><PlatformIcon platform={platform}/>{platformName[platform]}<b>{episodeKey}</b></span>
      <button type="button" className="publishing-icon-button" onClick={onClose} aria-label="Close"><X size={20}/></button></header>
    <div className="calendar-reader-body">{children}</div>
    <footer>{footer}</footer>
  </dialog>;
}

function TimeField({value, onChange}: {value: string; onChange: (value: string) => void}) {
  return <label className="calendar-field">Publish at<input type="datetime-local" value={value} onChange={e => onChange(e.target.value)}/><small>{zone}</small></label>;
}

export function PublishingCalendarPage({connection}: {connection: string | null}) {
  const [data, setData] = useState<CalendarView | null>(null), [error, setError] = useState(''), [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');
  const [month, setMonth] = useState(() => {const now = new Date(); return new Date(now.getFullYear(), now.getMonth(), 1);});
  const [postId, setPostId] = useState<string | null>(null), [draft, setDraft] = useState<Ready | null>(null);
  const [when, setWhen] = useState(''), [tags, setTags] = useState(''), [checked, setChecked] = useState(false), [synthetic, setSynthetic] = useState(false);
  const [withoutAi, setWithoutAi] = useState(false), [liveUrl, setLiveUrl] = useState('');
  const [columns, setColumns] = useState(4), [page, setPage] = useState(0);
  const catalog = useRef<HTMLElement>(null);

  useEffect(() => {
    let active = true;
    const load = () => void fetch(ROOT + '/calendar', {cache: 'no-store'}).then(r => read<CalendarView>(r))
      .then(view => {if (active) setData(view);}).catch(e => {if (active) setError(errorText(e));});
    load();
    const timer = window.setInterval(() => {if (!document.hidden) load();}, 30000);
    return () => {active = false; window.clearInterval(timer);};
  }, []);
  useEffect(() => {
    if (connection === 'connected') setNotice('YouTube is connected.');
    if (connection === 'failed') setError('YouTube was not connected. Try again and allow both permissions.');
  }, [connection]);
  useEffect(() => {
    const node = catalog.current;
    if (!node) return;
    const observer = new ResizeObserver(() => setColumns(publicationColumns(node.clientWidth)));
    observer.observe(node);
    return () => observer.disconnect();
  }, [!!data]);

  async function act<T = CalendarView>(path: string, body?: unknown): Promise<T | null> {
    setBusy(true); setError(''); setNotice('');
    try {
      return await read<T>(await directorMutation(ROOT + path, {method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(body ?? {})}));
    } catch (e) {setError(errorText(e)); return null;}
    finally {setBusy(false);}
  }
  async function update(path: string, body: unknown, done: string) {
    const view = await act(path, body);
    if (view) {setData(view); close(); setNotice(done);}
  }
  async function connect() {
    const next = await act<{url: string}>('/youtube/connect');
    if (next) window.location.assign(next.url);
  }
  function close() {setPostId(null); setDraft(null); setError('');}
  function openReady(item: Ready) {
    setDraft(item); setWhen(inputTime(suggestTime(item.platform, data?.posts ?? []))); setTags('architecture, systemdesign, backend');
    setChecked(false); setSynthetic(false); setWithoutAi(false); setError(''); setNotice('');
  }
  function openPost(item: Post) {setPostId(item.id); setWhen(inputTime(item.state === 'FAILED' ? suggestTime(item.platform, data?.posts ?? []) : new Date(item.publishAt))); setLiveUrl(item.url ?? ''); setError(''); setNotice('');}
  function schedule() {
    if (!draft) return;
    void update('/posts', {platform: draft.platform, packageId: draft.packageId, sourceId: draft.sourceId, expectedRevision: draft.revision,
      publishAt: new Date(when).toISOString(), tags: splitTags(tags), synthetic, writtenWithoutAi: withoutAi, confirm: checked},
      'Scheduled for ' + longDate(new Date(when).toISOString()) + '.');
  }

  if (!data) return <main className="calendar"><h1>Calendar</h1>{error ? <p role="alert" className="director-minimal-error">{error}</p> : <p role="status">Loading…</p>}</main>;

  const post = data.posts.find(p => p.id === postId);
  const waiting = data.posts.filter(needsDirector);
  const days = monthDays(month.getFullYear(), month.getMonth()), today = dayKey(new Date());
  const byDay = new Map<string, Post[]>();
  for (const p of data.posts) {const key = dayKey(new Date(p.publishAt)); byDay.set(key, [...byDay.get(key) ?? [], p]);}
  const visible = publicationPage(data.ready, page, columns);
  const shift = (by: number) => setMonth(new Date(month.getFullYear(), month.getMonth() + by, 1));
  const connectable = !data.youtube.channel || !!data.youtube.issue;
  const blocked = draft && (draft.platform === 'YOUTUBE_SHORT' ? connectable && (data.youtube.configured ? 'Connect YouTube first.' : 'YouTube is not set up on the server yet.')
    : !data.devConfigured && 'The DEV key is not set up on the server yet.');
  const alert = error && <p role="alert" className="director-minimal-error">{error}</p>;

  return <main className="calendar">
    <div className="calendar-head">
      <h1>{month.toLocaleDateString('en-GB', {month: 'long', year: 'numeric'})}</h1>
      <button type="button" className="publishing-icon-button" onClick={() => shift(-1)} aria-label="Previous month"><ChevronLeft size={20}/></button>
      <button type="button" className="publishing-icon-button" onClick={() => shift(1)} aria-label="Next month"><ChevronRight size={20}/></button>
      {(data.paused || data.posts.some(p => p.state !== 'PUBLISHED')) && <button type="button" className="director-minimal-subtle calendar-pause" disabled={busy}
        onClick={() => void update('/pause', {paused: !data.paused}, data.paused ? 'Publishing is on.' : 'Publishing is paused.')}>{data.paused ? 'Resume publishing' : 'Pause publishing'}</button>}
    </div>
    {!draft && !post && alert}
    {notice && <p role="status" className="director-minimal-success">{notice}</p>}
    {data.paused && <p className="calendar-note">Publishing is paused. Nothing new will be sent.{data.posts.some(p => p.state === 'UPLOADED') && ' Shorts that are already on YouTube will still open at their time.'}</p>}
    {waiting.map(p => <button key={p.id} type="button" className="calendar-attention" onClick={() => openPost(p)}><strong>{p.payload.title}</strong><span>{postStatus(p, data.paused)}</span></button>)}

    <div className="calendar-grid" role="list" aria-label="Posts this month">
      {['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'].map(name => <span key={name} className="calendar-weekday" aria-hidden="true">{name}</span>)}
      {days.map(day => {
        const key = dayKey(day), posts = byDay.get(key) ?? [];
        return <div key={key} role="listitem" className="calendar-day" data-outside={day.getMonth() !== month.getMonth() || undefined} data-today={key === today || undefined} data-empty={!posts.length || undefined}>
          <time dateTime={key}><span>{day.toLocaleDateString('en-GB', {weekday: 'short'})} </span>{day.getDate()}</time>
          {posts.map(p => <button type="button" key={p.id} className="calendar-post" data-state={p.state} onClick={() => openPost(p)}>
            <span><PlatformIcon platform={p.platform}/>{clock(p.publishAt)}</span><strong>{p.payload.title}</strong></button>)}
        </div>;
      })}
    </div>
    {!data.posts.length && <p className="calendar-none">Nothing is scheduled yet.</p>}

    <section ref={catalog} className="calendar-ready" aria-labelledby="calendar-ready">
      <div className="calendar-ready-head"><h2 id="calendar-ready">Ready to schedule</h2>
        {visible.count > 1 && <div className="distribution-pagination">
          <button type="button" className="director-minimal-subtle" disabled={visible.index === 0} onClick={() => setPage(visible.index - 1)}>Previous</button>
          <span>{visible.index + 1} of {visible.count}</span>
          <button type="button" className="director-minimal-subtle" disabled={visible.index + 1 === visible.count} onClick={() => setPage(visible.index + 1)}>Next</button>
        </div>}</div>
      {data.ready.length ? <div className="distribution-publications" style={{gridTemplateColumns: 'repeat(' + columns + ',minmax(0,1fr))'}}>
        {visible.items.map(item => <button type="button" key={item.sourceId} className="distribution-publication" onClick={() => openReady(item)}>
          <span className="distribution-publication-platform">{platformName[item.platform]} <span className="calendar-episode">{item.episodeKey}</span></span>
          <span className="distribution-catalog-title">{item.payload.title}</span>
          <span className="distribution-catalog-description">{item.payload.description || item.payload.body}</span>
          {item.problem && <span className="calendar-problem">{item.problem}</span>}
        </button>)}
      </div> : <p className="calendar-none">Lock a vertical Short in Reels, or save a DEV article in Distribution, and it appears here.</p>}
    </section>

    <section className="calendar-accounts" aria-label="Accounts">
      <div><strong>YouTube</strong><span data-issue={!!data.youtube.issue || undefined}>{data.youtube.issue ?? data.youtube.channel ?? (data.youtube.configured ? 'Not connected' : 'Not set up on the server')}</span>
        {data.youtube.configured && connectable && <button type="button" className="director-minimal-primary" disabled={busy} onClick={() => void connect()}>Connect YouTube</button>}
        {data.youtube.channel && !data.youtube.issue && <button type="button" className="publishing-text-button" disabled={busy}
          onClick={() => {if (window.confirm('Disconnect YouTube? Scheduled Shorts will not go out until you connect again.')) void update('/youtube/disconnect', {}, 'YouTube is disconnected.');}}>Disconnect</button>}</div>
      <div><strong>DEV</strong><span>{data.devConfigured ? 'Key is set' : 'Not set up on the server'}</span></div>
    </section>

    {draft && <Reader platform={draft.platform} episodeKey={draft.episodeKey} onClose={close} footer={<>
      {alert}
      {draft.problem ? <div className="calendar-actions"><p>{draft.problem}</p><a className="director-minimal-primary" href={importedEpisodeRoute(draft.packageId) + '&view=' + (draft.fixView ?? 'distribution')}>Open {draft.fixView ?? 'distribution'}</a></div>
        : blocked ? <div className="calendar-actions"><p>{blocked}</p>{draft.platform === 'YOUTUBE_SHORT' && data.youtube.configured && <button type="button" className="director-minimal-primary" disabled={busy} onClick={() => void connect()}>Connect YouTube</button>}</div>
        : <><div className="calendar-fields"><TimeField value={when} onChange={setWhen}/>
            {draft.platform === 'DEV_ARTICLE' && <label className="calendar-field">DEV tags, up to 4<input value={tags} onChange={e => setTags(e.target.value)}/></label>}</div>
          {draft.platform === 'YOUTUBE_SHORT' && <label className="director-minimal-confirm"><input type="checkbox" checked={synthetic} onChange={e => setSynthetic(e.target.checked)}/>Shows realistic AI-made people, places or events</label>}
          {draft.platform === 'DEV_ARTICLE' && draft.aiNoteMissing && <label className="director-minimal-confirm"><input type="checkbox" checked={withoutAi} onChange={e => setWithoutAi(e.target.checked)}/>I wrote this without AI. The text has no note about AI help.</label>}
          <label className="director-minimal-confirm"><input type="checkbox" checked={checked} onChange={e => setChecked(e.target.checked)}/>
            {draft.platform === 'YOUTUBE_SHORT' ? 'I watched it and checked the text, the facts and the rights' : 'I read all of it and checked the facts, the rights and the DEV rules'}</label>
          <div className="calendar-actions"><button type="button" className="director-minimal-primary"
            disabled={busy || !checked || !when || (draft.aiNoteMissing && !withoutAi && draft.platform === 'DEV_ARTICLE')} onClick={schedule}>{busy ? 'Scheduling…' : 'Approve & schedule'}</button></div></>}
    </>}><Content payload={draft.payload} videoUrl={draft.videoUrl}/></Reader>}

    {post && <Reader platform={post.platform} episodeKey={post.episodeKey} onClose={close} footer={<>
      {alert}
      <p className="calendar-status" data-state={post.state}><strong>{longDate(post.publishAt)}</strong>{postStatus(post, data.paused)}</p>
      {post.state === 'CHECK' && <><label className="calendar-field">If it is live, paste its address<input type="url" value={liveUrl} onChange={e => setLiveUrl(e.target.value)}/></label>
        <div className="calendar-actions"><button type="button" className="director-minimal-primary" disabled={busy || !liveUrl.trim()}
            onClick={() => void update('/posts/' + post.id + '/resolve', {outcome: 'LIVE', url: liveUrl.trim()}, 'Saved as published.')}>It is live</button>
          <button type="button" className="director-minimal-subtle" disabled={busy} onClick={() => {if (window.confirm('Did you check ' + (post.platform === 'YOUTUBE_SHORT' ? 'YouTube Studio' : 'your DEV dashboard') + ' and it is not there, not even as a draft or private?'))
            void update('/posts/' + post.id + '/resolve', {outcome: 'NOT_PUBLISHED'}, 'Choose a new time when you are ready.');}}>It is not there</button></div></>}
      {post.movable && <div className="calendar-fields"><TimeField value={when} onChange={setWhen}/></div>}
      <div className="calendar-actions">
        {post.movable && <><button type="button" className={post.state === 'FAILED' ? 'director-minimal-primary' : 'director-minimal-subtle'} disabled={busy || !when}
            onClick={() => void update('/posts/' + post.id + '/move', {publishAt: new Date(when).toISOString()}, 'Moved to ' + longDate(new Date(when).toISOString()) + '.')}>{post.state === 'FAILED' ? 'Schedule again' : 'Move'}</button>
          <button type="button" className="publishing-text-button" disabled={busy} onClick={() => {if (window.confirm('Remove this post from the calendar?')) void update('/posts/' + post.id + '/cancel', {}, 'Removed from the calendar.');}}>Remove</button></>}
        {post.state === 'PUBLISHED' && post.url && <a className="director-minimal-subtle" href={post.url} target="_blank" rel="noreferrer">Open post <ExternalLink size={14}/></a>}
        {post.platform === 'YOUTUBE_SHORT' && ['UPLOADED', 'CHECK'].includes(post.state) && <a className="publishing-text-button" href="https://studio.youtube.com" target="_blank" rel="noreferrer">Open YouTube Studio <ExternalLink size={14}/></a>}
      </div>
    </>}><Content payload={post.payload} videoUrl={post.videoUrl}/></Reader>}
  </main>;
}
