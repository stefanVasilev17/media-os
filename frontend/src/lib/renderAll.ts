/** "Render all": what one approval covers and how each SHOT stands. The server decides; this only words it. */
export type RunShot = {shotKey: string; title: string; state: 'LOCKED' | 'READY' | 'QUEUED' | 'RENDERING' | 'FAILED' | 'WAITING';
  pending: boolean; fixable: boolean; blocker: string | null; durationInFrames: number; progress: number; error: string | null;
  renderId: string | null; videoUrl: string | null};
export type RenderAllState = {available: boolean; ready: boolean; sourceCommit: string | null; shots: RunShot[]; blockers: string[];
  run: {id: string; state: 'RUNNING' | 'STOPPED' | 'REVIEW'; issue: string | null; maximumFrames: number} | null};

/** SHOTs this approval renders, SHOTs it may render, and the most it can cost in frames. Mirrors RenderAllService.start. */
export function approval(shots: readonly RunShot[], fixes: readonly string[]) {
  const render = shots.filter(shot => shot.pending || fixes.includes(shot.shotKey));
  const keys = new Set(render.map(shot => shot.shotKey));
  // The finished SHOT after a corrected one is rendered again only if its opening no longer matches.
  const maybe = shots.filter((shot, index) => index > 0 && keys.has(shots[index - 1].shotKey) && !keys.has(shot.shotKey)
    && !shot.blocker && shot.state !== 'LOCKED');
  return {render, maybe, frames: [...render, ...maybe].reduce((sum, shot) => sum + shot.durationInFrames, 0)};
}

export const names = (keys: readonly string[]) => keys.length < 2 ? keys.join('')
  : keys.slice(0, -1).join(', ') + ' and ' + keys[keys.length - 1];

const WHY: Record<string, (shots: string, many: boolean) => string> = {
  VOICE_NOT_APPROVED: (shots, many) => shots + (many ? ' need an approved voice.' : ' needs an approved voice.'),
  SCENE_NOT_ON_WORKER: (shots, many) => (many ? 'The scenes of ' : 'The scene of ') + shots + (many ? ' are' : ' is') + ' not on the render worker yet.',
  VOICE_CUES_NOT_VERIFIED: shots => 'The voice of ' + shots + ' does not match its visual beats.',
  SHOT_TOO_LONG: (shots, many) => shots + (many ? ' are' : ' is') + ' too long to render.',
};

/** One short sentence per reason, naming the SHOTs. */
export function missing(state: RenderAllState): string[] {
  const lines = state.blockers.flatMap(code => {
    const shots = state.shots.filter(shot => shot.state !== 'LOCKED' && shot.blocker === code).map(shot => shot.shotKey);
    return shots.length && WHY[code] ? [WHY[code](shots.length > 4 ? shots.length + ' SHOTs' : names(shots), shots.length > 1)] : [];
  });
  return state.blockers.includes('PRIVATE_VIDEO_STORAGE_NOT_WRITABLE') ? [...lines, 'Private video storage is unavailable.'] : lines;
}

/** Share of the film that is finished, by length, including the part of the current SHOT. */
export function finished(shots: readonly RunShot[]): number {
  const total = shots.reduce((sum, shot) => sum + shot.durationInFrames, 0);
  const done = shots.reduce((sum, shot) => sum + shot.durationInFrames * shot.progress / 100, 0);
  return total ? Math.round(done / total * 100) : 0;
}
