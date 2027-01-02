/** "Generate all voices": what one approval covers and what the Director still has to hear. The server decides; this only words it. */
import {names} from './renderAll';

export type VoiceTake = {id: string; number: number; seconds: number | null; warnings: string[]; usable: boolean};
export type VoiceShot = {shotKey: string; title: string; state: 'LOCKED' | 'APPROVED' | 'READY' | 'GENERATING' | 'WAITING' | 'MISSING';
  narration: string; characters: number; blocker: string | null; takes: VoiceTake[]; takeId: string | null};
export type VoiceAllState = {run: {id: string; state: 'RUNNING' | 'STOPPED' | 'FINISHED'; issue: string | null; maximumCharacters: number} | null;
  shots: VoiceShot[]};

export const running = (state: VoiceAllState) => state.run?.state === 'RUNNING' || state.shots.some(shot => shot.state === 'GENERATING');
/** True while a voice is missing, being generated or waiting for the Director. */
export const voicesOpen = (state: VoiceAllState | null) => !!state
  && (running(state) || state.shots.some(shot => shot.state !== 'LOCKED' && shot.state !== 'APPROVED'));

/** SHOTs this approval pays for and the most it can send. Mirrors VoiceAllService.start. */
export function voiceApproval(shots: readonly VoiceShot[], fixes: readonly string[]) {
  const generate = shots.filter(shot => shot.characters > 0 && (shot.state === 'MISSING' || fixes.includes(shot.shotKey)));
  return {generate, characters: generate.reduce((sum, shot) => sum + shot.characters, 0)};
}

export const playable = (shot: VoiceShot) => shot.state !== 'LOCKED' && shot.takes.length > 0;
/** The Take on the screen: the Director's pick, otherwise the newest one or the approved one. */
export const shown = (shot: VoiceShot, picks: Readonly<Record<string, string>>) =>
  shot.takes.find(take => take.id === picks[shot.shotKey]) ?? shot.takes.find(take => take.id === shot.takeId) ?? shot.takes[shot.takes.length - 1];

/** What one approval accepts, or the reason why it cannot be given yet. */
export function hearing(shots: readonly VoiceShot[], picks: Readonly<Record<string, string>>) {
  const open = shots.filter(shot => shot.state !== 'LOCKED');
  const missing = open.filter(shot => !shot.takes.length).map(shot => shot.shotKey);
  const broken = open.filter(shot => shot.takes.length && !shown(shot, picks).usable).map(shot => shot.shotKey);
  const changed = open.filter(shot => shot.takes.length && (shot.state !== 'APPROVED' || shown(shot, picks).id !== shot.takeId)).map(shot => shot.shotKey);
  const problem = broken.length ? names(broken) + (broken.length > 1 ? ' need new voices.' : ' needs a new voice.')
    : missing.length ? names(missing) + (missing.length > 1 ? ' have no voice yet.' : ' has no voice yet.') : null;
  return {changed, problem, voices: open.filter(shot => shot.takes.length).map(shot => ({shotKey: shot.shotKey, takeId: shown(shot, picks).id}))};
}

const WARNING: Record<string, string> = {
  CUES_NOT_FOUND: 'The phrases that start the animations were not found in this voice.',
  DAMAGED: 'The sound file is damaged.',
  SILENT: 'There is almost no sound.',
  LONG_PAUSE: 'There is a pause longer than 4 seconds.',
  ABRUPT_END: 'The end may be cut off.',
  FAST: 'The voice is faster than usual.',
  SLOW: 'The voice is slower than usual.',
};
export const warnings = (take: VoiceTake) => take.warnings.map(code => WARNING[code] ?? code);
