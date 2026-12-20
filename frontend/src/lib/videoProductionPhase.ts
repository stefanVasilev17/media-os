import type {EpisodeDirectorOverview} from '../api/episodeDirectorApi';

export function preparationLocked(overview:EpisodeDirectorOverview):boolean {
  return ['RESEARCH','SCRIPT','SCENE'].every(key=>overview.stages.some(s=>s.stageKey===key&&s.status==='LOCKED'&&s.revision>0));
}
export function nextProductionShot(overview:EpisodeDirectorOverview):string|undefined {
  if(!preparationLocked(overview))return undefined;
  return overview.shots.find(shot=>shot.voiceStatus!=='LOCKED'||shot.videoStatus!=='LOCKED')?.shotKey;
}
