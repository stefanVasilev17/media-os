import {useEffect, useState} from 'react';
import {listEpisodeWorkspaces, type EpisodeSummary} from '../api/episodeWorkspaceApi';
import {episodeDirectorRoute} from '../api/episodeDirectorApi';
import {importedEpisodeRoute, listImportedEpisodePackages, type ImportedEpisodeSummary} from '../api/episodePackageApi';
import {episodeHomeFeed} from '../lib/episodeHomeFeed';
import {nextShotKey} from '../lib/shotProgress';
import {ep001, ep002} from '../lib/episodeProductionLibrary';
import {needsDirector, type CalendarView} from '../lib/publishingCalendar';
import '../styles/home.css';

type Film = {locks: {shotKey: string; renderId: string}[]; state: string; videoUrl: string | null};
type Card = {key: string; number: string; title: string; href: string; status: string; done: boolean;
  poster?: string; locked?: number; total?: number; action?: string};

const FINISHED: Card[] = [
  {number: 'EP003', title: 'What Happens When One Database Is No Longer Enough?', time: '21:26', href: '#/library/EP003'},
  {number: 'EP002', title: ep002.title, time: '13:02', href: '#/library/EP002'},
  {number: 'EP001', title: ep001.title, time: '20:57', href: '#/library/EP001'},
].map(({time, ...film}) => ({...film, key: film.number, status: 'Finished, ' + time, done: true}));

// Posters come only from short locked SHOT videos. The three oldest masters are large, so they are never preloaded.
const posterUrl = (renderId: string) => '/api/v1/remotion/renders/' + encodeURIComponent(renderId) + '/video#t=4';

function importedCard(episode: ImportedEpisodeSummary, film: Film | null | undefined): Card {
  const card = {key: episode.packageId, number: episode.episodeKey, title: episode.title, total: episode.shotCount};
  if (!film) return {...card, done: false, status: film === null ? episode.shotCount + ' SHOTs' : ' ',
    action: 'Open', href: importedEpisodeRoute(episode.packageId, 'SHOT01')};
  const keys = film.locks.map(lock => lock.shotKey);
  const next = nextShotKey(episode.shotCount, keys);
  const last = [...film.locks].sort((a, b) => a.shotKey.localeCompare(b.shotKey)).at(-1);
  const progress = {...card, locked: keys.length, poster: last && posterUrl(last.renderId)};
  if (next) return {...progress, done: false, status: keys.length + ' of ' + episode.shotCount + ' locked',
    action: 'Continue with ' + next, href: importedEpisodeRoute(episode.packageId, next)};
  return {...progress, done: true, status: film.videoUrl ? 'Full Video ready' : 'All SHOTs locked',
    action: film.videoUrl ? 'Watch Full Video' : 'Open Full Video', href: importedEpisodeRoute(episode.packageId) + '&view=full'};
}

function workspaceCard(episode: EpisodeSummary): Card {
  const preparing = episode.hasBrief === true && ['RESEARCH', 'SCRIPT', 'SCENE'].includes(episode.currentStage);
  return {key: episode.id, number: episode.episodeNumber, title: episode.title, done: !!episode.fullyLocked,
    status: episode.fullyLocked ? 'Finished' : 'In ' + episode.currentStage.toLowerCase(), action: 'Open',
    href: preparing ? '#/episodes/' + episode.id + '/prepare' : episodeDirectorRoute(episode.id)};
}

function Art({card}: {card: Card}) {
  const [failed, setFailed] = useState(false);
  return <div className="episode-art">
    {card.poster && !failed
      ? <video src={card.poster} muted playsInline preload="metadata" tabIndex={-1} aria-hidden="true" onError={() => setFailed(true)}/>
      : <span aria-hidden="true">{card.number.replace(/^EP0*/, '')}</span>}
  </div>;
}

function Progress({card}: {card: Card}) {
  if (card.locked === undefined || !card.total) return null;
  return <div className="episode-progress" aria-hidden="true">
    {Array.from({length: card.total}, (_, index) =>
      <i key={index} data-state={index < card.locked! ? 'locked' : index === card.locked ? 'next' : undefined}/>)}
  </div>;
}

export function EpisodeSelectorPage() {
  const [episodes, setEpisodes] = useState<EpisodeSummary[]>([]);
  const [imported, setImported] = useState<ImportedEpisodeSummary[]>([]);
  // undefined: still loading, null: this episode has no film route.
  const [films, setFilms] = useState<Record<string, Film | null>>({});
  const [busy, setBusy] = useState(true);
  const [error, setError] = useState('');
  const [stuckPosts, setStuckPosts] = useState(0);

  useEffect(() => {
    let active = true;
    void Promise.allSettled([listEpisodeWorkspaces(), listImportedEpisodePackages()]).then(([native, packages]) => {
      if (!active) return;
      setEpisodes(native.status === 'fulfilled' ? native.value : []);
      setImported(packages.status === 'fulfilled' ? packages.value : []);
      if (native.status === 'rejected' || packages.status === 'rejected')
        setError('Some episodes could not load. Reload the page or sign in again.');
      setBusy(false);
      if (packages.status === 'fulfilled') packages.value.forEach(episode =>
        void fetch('/api/v1/episode-packages/' + encodeURIComponent(episode.packageId) + '/film', {cache: 'no-store'})
          .then(response => response.ok ? response.json() as Promise<Film> : null).catch(() => null)
          .then(film => {if (active) setFilms(old => ({...old, [episode.packageId]: film}));}));
    });
    // Only a post that waits for the Director is worth a line here.
    void fetch('/api/v1/publishing/calendar', {cache: 'no-store'})
      .then(response => response.ok ? response.json() as Promise<CalendarView> : null).catch(() => null)
      .then(calendar => {if (active && calendar) setStuckPosts(calendar.posts.filter(needsDirector).length);});
    return () => {active = false;};
  }, []);

  const feed = episodeHomeFeed(episodes, imported);
  const newest = feed.flatMap(item => item.kind === 'imported' ? [item.episode] : [])
    .sort((a, b) => b.importedAt.localeCompare(a.importedAt))[0];
  const hero = newest && importedCard(newest, films[newest.packageId]);
  const cards = [...feed.map(item => item.kind === 'imported'
    ? importedCard(item.episode, films[item.episode.packageId]) : workspaceCard(item.episode)), ...FINISHED]
    .filter(card => card.key !== hero?.key);

  return <main className="home">
    {error && <p role="alert" className="home-error">{error}</p>}
    {stuckPosts > 0 && <p className="home-error"><a href="#/calendar">{stuckPosts === 1 ? 'One scheduled post needs you' : stuckPosts + ' scheduled posts need you'}. Open the calendar.</a></p>}
    {busy && <p className="home-loading" role="status">Loading episodes…</p>}
    {hero && <a className="home-now" href={hero.href}>
      <Art key={hero.poster ?? hero.key} card={hero}/>
      <div className="home-now-copy">
        <p className="episode-number">{hero.number}</p>
        <h1>{hero.title}</h1>
        <Progress card={hero}/>
        <p className="episode-status">{hero.status}</p>
        <span className="home-action">{hero.action}</span>
      </div>
    </a>}
    {!busy && <section aria-label="Episodes" className="home-section">
      <div className="home-section-head"><h2>Episodes</h2><a href="#/episodes/new">New episode</a></div>
      <div className="episode-grid">
        {cards.map(card => <a key={card.key} className="episode-card" href={card.href} data-done={card.done || undefined}>
          <Art key={card.poster ?? card.key} card={card}/>
          <strong>{card.title}</strong>
          <Progress card={card}/>
          <span className="episode-card-foot"><b>{card.number}</b><span>{card.status}</span></span>
        </a>)}
      </div>
    </section>}
  </main>;
}
