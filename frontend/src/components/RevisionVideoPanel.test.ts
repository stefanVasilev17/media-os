import { describe, expect, it } from 'vitest';
import type { EpisodeDirectorOverview } from '../api/episodeDirectorApi';
import type { ShotRevisionState } from '../api/shotRevisionApi';
import { canReviewFinalVideo, supportsRevisionVideo } from '../lib/videoProductionPhase';
import { renderInputs,matchesRevisionVideoScope } from './RevisionVideoPanel';

const shotKey = 'SHOT 01';
const locked = { status: 'LOCKED', revision: 7, scriptRevision: 2 } as const;
function fixtures() {
  const overview = {
    episode: { id: 'episode', episodeNumber: 'EP009', title: 'Episode', currentStage: 'SCENE', status: 'ACTIVE' },
    legacyEpisode: false,
    scriptRevision: 2,
    stages: ['RESEARCH', 'SCRIPT', 'SCENE'].map(stageKey => ({ stageKey, status: 'LOCKED', revision: 2 })),
    shots: [{ shotKey, shotRevision: 7, voiceStatus: 'LOCKED', videoStatus: 'PENDING' }],
  } as EpisodeDirectorOverview;
  const state = { approved: locked, draft: null } as ShotRevisionState;
  return { overview, state };
}

describe('revision video eligibility', () => {
  it('does not reuse or lock a render from an earlier universal graph',()=>{
    const base={shotRevision:7,scriptRevision:2,visualPlanRevision:2};
    expect(matchesRevisionVideoScope({...base,universalVersionId:'a'},{...base,universalVersionId:'b'})).toBe(false);
    expect(matchesRevisionVideoScope({...base,universalVersionId:'a'},base)).toBe(false);
    expect(matchesRevisionVideoScope({...base,universalVersionId:'a'},{...base,universalVersionId:'a'})).toBe(true);
    expect(matchesRevisionVideoScope(base,base)).toBe(true);
  });
  it('limits the Director integration to eligible episodes and final review to fully locked production', () => {
    const { overview } = fixtures();
    expect(supportsRevisionVideo(overview)).toBe(true);
    expect(canReviewFinalVideo(overview)).toBe(false);
    overview.shots[0].videoStatus = 'LOCKED';
    expect(canReviewFinalVideo(overview)).toBe(true);
    overview.stages[2].status = 'PENDING';
    expect(canReviewFinalVideo(overview)).toBe(false);
    overview.stages[2].status = 'LOCKED';
    expect(canReviewFinalVideo({ ...overview, shots: [] })).toBe(false);
    expect(canReviewFinalVideo({ ...overview, legacyEpisode: true })).toBe(false);
    expect(supportsRevisionVideo({ ...overview, episode: { ...overview.episode, episodeNumber: 'EP008' } })).toBe(false);
  });

  it('targets the exact approved snapshot with matching Voice LOCK', () => {
    const { overview, state } = fixtures();
    expect(renderInputs(overview, state, shotKey)).toEqual({
      scope: { shotRevision: 7, scriptRevision: 2, visualPlanRevision: 2 }, blocker: '',
    });
  });

  it('blocks a newer draft, missing Voice LOCK, a stale overview, and no approved revision', () => {
    const { overview, state } = fixtures();
    state.draft = { ...state.approved!, revision: 8, status: 'DRAFT' };
    expect(renderInputs(overview, state, shotKey).blocker).toMatch(/newer draft/);
    state.draft = null;
    overview.shots[0].voiceStatus = 'PENDING';
    expect(renderInputs(overview, state, shotKey).blocker).toMatch(/Lock Voice/);
    overview.shots[0].voiceStatus = 'LOCKED';
    overview.shots[0].shotRevision = 6;
    expect(renderInputs(overview, state, shotKey)).toMatchObject({ scope: null, blocker: expect.stringMatching(/do not match/) });
    state.approved = null;
    expect(renderInputs(overview, state, shotKey).blocker).toMatch(/Approve a SHOT revision/);
  });
});
