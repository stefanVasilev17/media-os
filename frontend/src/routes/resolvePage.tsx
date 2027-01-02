import type { ReactNode } from 'react';
import { EpisodeSelectorPage } from '../pages/EpisodeSelectorPage';
import * as Page from './lazyPages';

const EP001_ID = '22222222-2222-2222-2222-222222222222';
const UUID_PATTERN = /^[0-9a-fA-F-]{36}$/;
const LIBRARY = /^#\/library\/(EP00[1-3])$/;
const EPISODE = /^#\/episodes\/([0-9a-fA-F-]{36})\/(prepare|control|director|voice|video|revision)(?:\?|$)/;

/** Old bookmarks that now open another screen. */
export function normalizeLegacyRoute(hash: string) {
  if (/^#\/ep003\/shot\d{2}(?:\/|$)/.test(hash) || hash.startsWith('#/ep003/corrected/full')) return '#/ep003/full';
  const replaced = ['#/spline-agent', '#/diagnostics', '#/browser-clone-proof'];
  return replaced.some(prefix => hash.startsWith(prefix)) ? '#/agents/spline' : hash;
}

/** Studio and agent screens were built for EP001 only. */
const LEGACY_PREFIXES: [string, (hash: string) => ReactNode][] = [
  ['#/studio', hash => <Page.ShotStudioPage key={hash} />],
  ['#/agents/script', () => <Page.ScriptAgentPage />],
  ['#/agents/voice', hash => <Page.VoiceAgentPage key={hash} />],
  ['#/agents/visual', hash => <Page.VisualAgentPage key={hash} />],
  ['#/agents/scene', () => <Page.SceneAgentPage />],
  ['#/agents/spline', () => <Page.SplineWorkspacePage />]
];

export function resolvePage(hash: string): ReactNode {
  const params = new URLSearchParams(hash.split('?', 2)[1] || '');
  return fixedPage(hash, params) ?? episodePage(hash, params) ?? legacyPage(hash, params) ?? <EpisodeSelectorPage />;
}

function fixedPage(hash: string, params: URLSearchParams): ReactNode {
  const path = hash.split('?', 1)[0];
  const library = LIBRARY.exec(hash)?.[1] as 'EP001' | 'EP002' | 'EP003' | undefined;
  if (library) return <Page.ThreeFinishedEpisodes episode={library} />;
  if (hash === '#/settings') return <Page.SettingsPage />;
  if (path === '#/calendar') return <Page.PublishingCalendarPage connection={params.get('youtube')} />;
  if (hash === '#/control') return <Page.ControlCenterHome />;
  if (hash.startsWith('#/control/development')) return controlPage(hash, params, null);
  if (path === '#/episode-packages/import') return packagePage(params);
  if (path === '#/episodes/new') return <Page.EpisodeNewPage />;
  if (hash.startsWith('#/rule-studio')) return <Page.DirectorRuleStudioPage />;
  if (hash.startsWith('#/memory-import')) return <Page.ProductionMemoryImportPage />;
  if (hash.startsWith('#/workspace-inspector')) return <Page.EpisodeWorkspacesPage />;
  return null;
}

function packagePage(params: URLSearchParams): ReactNode {
  const packageId = params.get('packageId');
  if (!packageId || !UUID_PATTERN.test(packageId)) return <Page.EpisodePackageImportPage />;
  const shot = params.get('shot');
  return <Page.DirectorQuietEpisodePage key={packageId + ':' + (shot ?? 'default')} packageId={packageId}
    requestedShot={shot} requestedTab={params.get('view')} />;
}

function controlPage(hash: string, params: URLSearchParams, episodeId: string | null): ReactNode {
  const agent = params.get('agent');
  const task = params.get('task');
  const autonomous = !episodeId && (!agent || agent === 'development') && !task && params.get('manual') !== '1';
  if (autonomous) return <Page.AutonomousDevelopmentPage />;
  return <Page.ControlCenterPage key={hash} episodeId={episodeId}
    agent={agent || (episodeId ? 'director' : 'development')} taskId={task || undefined} />;
}

function episodePage(hash: string, params: URLSearchParams): ReactNode {
  const [, episodeId, section] = EPISODE.exec(hash) ?? [];
  const shotKey = params.get('shot') || '';
  switch (section) {
    case 'prepare': return <Page.EpisodePreparationPage episodeId={episodeId} />;
    case 'control': return controlPage(hash, params, episodeId);
    case 'director': return <Page.EpisodeDirectorPage episodeId={episodeId} />;
    case 'voice': return <Page.EpisodeRevisionVoicePage key={hash} episodeId={episodeId} shotKey={shotKey} />;
    case 'video': return <Page.EpisodeShotWorkspacePage episodeId={episodeId} kind={section} shotKey={shotKey} />;
    case 'revision': return <Page.ShotRevisionAgentPage key={hash} episodeId={episodeId} shotKey={shotKey} />;
    default: return null;
  }
}

function legacyPage(hash: string, params: URLSearchParams): ReactNode {
  const episodeId = params.get('episodeId');
  if (episodeId && episodeId !== EP001_ID) return null;
  return LEGACY_PREFIXES.find(([prefix]) => hash.startsWith(prefix))?.[1](hash) ?? null;
}
