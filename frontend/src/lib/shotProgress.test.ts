import {describe, expect, it} from 'vitest';
import {clock, nextShot, nextShotKey, shotProgress, wordCount} from './shotProgress';

const shots = [{shotKey: 'SHOT01', title: 'One'}, {shotKey: 'SHOT02', title: 'Two'}, {shotKey: 'SHOT03', title: 'Three'}];
const voice = (shotKey: string, approvedCurrentRevision: boolean, measuredDurationSeconds: number | null = 20) =>
  ({shotKey, approvedCurrentRevision, measuredDurationSeconds});

describe('SHOT progress', () => {
  it('reads the stage from LOCKs first, then from the approved voice', () => {
    const progress = shotProgress(shots, ['SHOT01'], [voice('SHOT01', true), voice('SHOT02', true), voice('SHOT03', false, null)]);
    expect(progress.map(shot => shot.stage)).toEqual(['LOCKED', 'VIDEO', 'VOICE']);
    expect(progress.map(shot => shot.seconds)).toEqual([20, 20, null]);
    expect(nextShot(progress)?.shotKey).toBe('SHOT02');
  });
  it('keeps a LOCK even when the script was edited after it', () => {
    expect(shotProgress(shots, ['SHOT01'], [voice('SHOT01', false)])[0].stage).toBe('LOCKED');
  });
  it('never claims an approved voice when readiness could not be loaded', () => {
    expect(shotProgress(shots, [], []).every(shot => shot.stage === 'VOICE' && shot.seconds === null)).toBe(true);
  });
  it('finds the next SHOT, including a gap between LOCKs, and nothing when all are locked', () => {
    expect(nextShotKey(12, ['SHOT01', 'SHOT02'])).toBe('SHOT03');
    expect(nextShotKey(3, ['SHOT01', 'SHOT03'])).toBe('SHOT02');
    expect(nextShotKey(2, ['SHOT01', 'SHOT02'])).toBeNull();
  });
  it('formats time and words', () => {
    expect(clock(494.2)).toBe('8:14');
    expect(clock(28.8)).toBe('0:29');
    expect(wordCount('  Take two primes. ')).toBe(3);
    expect(wordCount('')).toBe(0);
  });
});
