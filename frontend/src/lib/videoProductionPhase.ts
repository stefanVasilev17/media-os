import type {EpisodeDirectorOverview} from '../api/episodeDirectorApi';

export function supportsRevisionVideo(overview: EpisodeDirectorOverview): boolean {
  const { episodeNumber } = overview.episode;
  return !overview.legacyEpisode && /^EP\d{3}$/.test(episodeNumber) && Number(episodeNumber.slice(2)) >= 9;
}

export function canReviewFinalVideo(overview: EpisodeDirectorOverview): boolean {
  return supportsRevisionVideo(overview) && preparationLocked(overview)
    && overview.shots.length > 0 && nextProductionShot(overview) === undefined;
}

export function preparationLocked(overview:EpisodeDirectorOverview):boolean {
  return ['RESEARCH','SCRIPT','SCENE'].every(key=>overview.stages.some(s=>s.stageKey===key&&s.status==='LOCKED'&&s.revision>0));
}
export function nextProductionShot(overview:EpisodeDirectorOverview):string|undefined {
  if(!preparationLocked(overview))return undefined;
  return overview.shots.find(shot=>shot.voiceStatus!=='LOCKED'||shot.videoStatus!=='LOCKED')?.shotKey;
}
