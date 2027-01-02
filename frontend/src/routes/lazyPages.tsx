import { lazy, type ComponentType } from 'react';

/** Loads a named page export on first use, so the home screen does not download every workspace. */
function page<M, K extends keyof M>(load: () => Promise<M>, name: K) {
  return lazy(async () => ({default: (await load())[name] as M[K] & ComponentType<any>}));
}

export const AutonomousDevelopmentPage = page(() => import('../pages/AutonomousDevelopmentPage'), 'AutonomousDevelopmentPage');
export const ControlCenterHome = page(() => import('../pages/ControlCenterPage'), 'ControlCenterHome');
export const ControlCenterPage = page(() => import('../pages/ControlCenterPage'), 'ControlCenterPage');
export const DirectorQuietEpisodePage = page(() => import('../pages/DirectorQuietEpisodePage'), 'DirectorQuietEpisodePage');
export const DirectorRuleStudioPage = page(() => import('../pages/DirectorRuleStudioPage'), 'DirectorRuleStudioPage');
export const EpisodeDirectorPage = page(() => import('../pages/EpisodeDirectorPage'), 'EpisodeDirectorPage');
export const EpisodeNewPage = page(() => import('../pages/EpisodeNewPage'), 'EpisodeNewPage');
export const EpisodePackageImportPage = page(() => import('../pages/EpisodePackageImportPage'), 'EpisodePackageImportPage');
export const EpisodePreparationPage = page(() => import('../pages/EpisodePreparationPage'), 'EpisodePreparationPage');
export const EpisodeRevisionVoicePage = page(() => import('../pages/EpisodeRevisionVoicePage'), 'EpisodeRevisionVoicePage');
export const EpisodeShotWorkspacePage = page(() => import('../pages/EpisodeShotWorkspacePage'), 'EpisodeShotWorkspacePage');
export const EpisodeWorkspacesPage = page(() => import('../pages/EpisodeWorkspacesPage'), 'EpisodeWorkspacesPage');
export const ProductionMemoryImportPage = page(() => import('../pages/ProductionMemoryImportPage'), 'ProductionMemoryImportPage');
export const PublishingCalendarPage = page(() => import('../pages/PublishingCalendarPage'), 'PublishingCalendarPage');
export const SceneAgentPage = page(() => import('../pages/SceneAgentPage'), 'SceneAgentPage');
export const ScriptAgentPage = page(() => import('../pages/ScriptAgentPage'), 'ScriptAgentPage');
export const SettingsPage = page(() => import('../pages/SettingsPage'), 'SettingsPage');
export const ShotRevisionAgentPage = page(() => import('../pages/ShotRevisionAgentPage'), 'ShotRevisionAgentPage');
export const ShotStudioPage = page(() => import('../pages/ShotStudioPage'), 'ShotStudioPage');
export const ThreeFinishedEpisodes = page(() => import('../pages/ThreeFinishedEpisodes'), 'ThreeFinishedEpisodes');
export const VisualAgentPage = page(() => import('../pages/VisualAgentPage'), 'VisualAgentPage');
export const VoiceAgentPage = page(() => import('../pages/VoiceAgentPage'), 'VoiceAgentPage');

export const SplineWorkspacePage = page(async () => {
  await import('../lib/runtimeCameraVariables');
  return import('../pages/SplineWorkspacePage');
}, 'SplineWorkspacePage');
export const ShotRenderPage = page(async () => {
  await import('../lib/runtimeCameraVariables');
  return import('../pages/ShotRenderPage');
}, 'ShotRenderPage');
