import {describe, expect, it} from 'vitest';
import {approval, finished, missing, names, type RenderAllState, type RunShot} from './renderAll';

const shot = (n: number, over: Partial<RunShot> = {}): RunShot => ({shotKey: 'SHOT0' + n, title: 'T', state: 'READY', pending: false,
  fixable: true, blocker: null, durationInFrames: 300, progress: 100, error: null, renderId: 'r' + n, videoUrl: '/v' + n, ...over});
const waiting = (n: number, over: Partial<RunShot> = {}) => shot(n, {state: 'WAITING', pending: true, fixable: false, progress: 0, renderId: null, videoUrl: null, ...over});

describe('Render all approval', () => {
  it('covers exactly the SHOTs that are not finished', () => {
    const plan = approval([shot(1, {state: 'LOCKED'}), waiting(2), waiting(3)], []);
    expect(plan.render.map(s => s.shotKey)).toEqual(['SHOT02', 'SHOT03']);
    expect(plan.maybe).toEqual([]);
    expect(plan.frames).toBe(600);
  });
  it('adds only the next SHOT as a possible second render after a correction', () => {
    const plan = approval([shot(1), shot(2), shot(3), shot(4)], ['SHOT02']);
    expect(plan.render.map(s => s.shotKey)).toEqual(['SHOT02']);
    expect(plan.maybe.map(s => s.shotKey)).toEqual(['SHOT03']);
    expect(plan.frames).toBe(600);
  });
  it('has no follower after the last SHOT or when the next one is corrected too', () => {
    expect(approval([shot(1), shot(2)], ['SHOT02']).maybe).toEqual([]);
    expect(approval([shot(1), shot(2), shot(3)], ['SHOT01', 'SHOT02']).maybe.map(s => s.shotKey)).toEqual(['SHOT03']);
  });
  it('names what is missing in plain words', () => {
    const state: RenderAllState = {available: true, ready: false, sourceCommit: 'a', run: null, blockers: ['VOICE_NOT_APPROVED', 'SCENE_NOT_ON_WORKER'],
      shots: [waiting(1, {blocker: 'VOICE_NOT_APPROVED'}), waiting(2, {blocker: 'VOICE_NOT_APPROVED'}), waiting(3, {blocker: 'SCENE_NOT_ON_WORKER'})]};
    expect(missing(state)).toEqual(['SHOT01 and SHOT02 need an approved voice.', 'The scene of SHOT03 is not on the render worker yet.']);
    expect(names(['A', 'B', 'C'])).toBe('A, B and C');
  });
  it('measures progress by film length', () => {
    expect(finished([shot(1), waiting(2, {state: 'RENDERING', progress: 50}), waiting(3), waiting(4)])).toBe(38);
    expect(finished([])).toBe(0);
  });
});
