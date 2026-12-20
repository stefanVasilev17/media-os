import {describe,it,expect} from 'vitest';
import {preparationLocked,nextProductionShot} from './videoProductionPhase';
import type {EpisodeDirectorOverview} from '../api/episodeDirectorApi';
const stage=(stageKey:string,status='LOCKED',revision=1)=>({stageKey,status,revision,displayName:stageKey});
function overview(stages= ['RESEARCH','SCRIPT','SCENE'].map(x=>stage(x)), states=[['LOCKED','LOCKED'],['LOCKED','PENDING'],['PENDING','PENDING']]):EpisodeDirectorOverview {
 return {stages,shots:states.map(([voiceStatus,videoStatus],i)=>({shotKey:'SHOT0'+(i+1),voiceStatus,videoStatus}))} as EpisodeDirectorOverview;
}
describe('video production phases',()=>{
 it('requires all three actual native stage locks with a positive revision',()=>{
  for(const key of ['RESEARCH','SCRIPT','SCENE']){const o=overview(['RESEARCH','SCRIPT','SCENE'].map(x=>stage(x,x===key?'READY_FOR_REVIEW':'LOCKED')));expect(preparationLocked(o)).toBe(false);expect(nextProductionShot(o)).toBeUndefined();}
  expect(preparationLocked(overview([stage('RESEARCH'),stage('SCRIPT'),stage('SCENE','LOCKED',0)]))).toBe(false);
 });
 it('does not skip an incomplete earlier shot',()=>expect(nextProductionShot(overview())).toBe('SHOT02'));
 it('returns no next shot if all are locked',()=>expect(nextProductionShot(overview(undefined,[['LOCKED','LOCKED']]))).toBeUndefined());
});
