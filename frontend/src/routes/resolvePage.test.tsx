import { describe, expect, it } from 'vitest';
import type { ReactElement } from 'react';
import { EpisodeSelectorPage } from '../pages/EpisodeSelectorPage';
import * as Page from './lazyPages';
import { normalizeLegacyRoute, resolvePage } from './resolvePage';

const ID = '9dac04aa-6177-4a24-8f82-3b76d9242c68';
const EP001 = '22222222-2222-2222-2222-222222222222';
const open = (hash: string) => resolvePage(hash) as ReactElement<Record<string, unknown>>;

describe('hash routes', () => {
  it.each([
    ['#/', EpisodeSelectorPage],
    ['#/unknown', EpisodeSelectorPage],
    ['#/episodes', EpisodeSelectorPage],
    ['#/settings', Page.SettingsPage],
    ['#/calendar?youtube=connected', Page.PublishingCalendarPage],
    ['#/control', Page.ControlCenterHome],
    ['#/control/development', Page.AutonomousDevelopmentPage],
    ['#/control/development?manual=1', Page.ControlCenterPage],
    ['#/library/EP002', Page.ThreeFinishedEpisodes],
    ['#/library/EP004', EpisodeSelectorPage],
    ['#/episode-packages/import', Page.EpisodePackageImportPage],
    ['#/episode-packages/import?packageId=bad', Page.EpisodePackageImportPage],
    ['#/episodes/new', Page.EpisodeNewPage],
    [`#/episodes/${ID}/prepare`, Page.EpisodePreparationPage],
    [`#/episodes/${ID}/control`, Page.ControlCenterPage],
    [`#/episodes/${ID}/director`, Page.EpisodeDirectorPage],
    [`#/episodes/${ID}/voice?shot=SHOT01`, Page.EpisodeRevisionVoicePage],
    [`#/episodes/${ID}/video?shot=SHOT01`, Page.EpisodeShotWorkspacePage],
    [`#/episodes/${ID}/revision?shot=SHOT01`, Page.ShotRevisionAgentPage],
    ['#/rule-studio', Page.DirectorRuleStudioPage],
    ['#/memory-import', Page.ProductionMemoryImportPage],
    ['#/workspace-inspector', Page.EpisodeWorkspacesPage],
    ['#/agents/script', Page.ScriptAgentPage],
    [`#/agents/spline?episodeId=${EP001}`, Page.SplineWorkspacePage],
    [`#/agents/spline?episodeId=${ID}`, EpisodeSelectorPage]
  ])('%s', (hash, page) => expect(open(hash).type).toBe(page));

  it('passes the package, SHOT and tab to the Director screen', () => {
    const page = open(`#/episode-packages/import?packageId=${ID}&shot=SHOT03&view=FULL`);
    expect(page.type).toBe(Page.DirectorQuietEpisodePage);
    expect(page.key).toBe(`${ID}:SHOT03`);
    expect(page.props).toMatchObject({packageId: ID, requestedShot: 'SHOT03', requestedTab: 'FULL'});
  });

  it('redirects old bookmarks', () => {
    expect(normalizeLegacyRoute('#/ep003/shot08/v4')).toBe('#/ep003/full');
    expect(normalizeLegacyRoute('#/diagnostics')).toBe('#/agents/spline');
    expect(normalizeLegacyRoute('#/settings')).toBe('#/settings');
  });
});
