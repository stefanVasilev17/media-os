import { describe, expect, it } from 'vitest';
import { counted, episodeTotals, megabytes, type RetiredItem } from './retiredMedia';

const item = (episodeKey: string, kind: RetiredItem['kind'], bytes: number, locked = false): RetiredItem =>
  ({ episodeKey, shot: 'SHOT01', kind, bytes, createdAt: '2026-12-01', locked });

describe('removed episode files', () => {
  it('adds up every episode separately', () => {
    expect(episodeTotals([item('EP006', 'VIDEO', 10), item('EP007', 'VOICE', 5), item('EP007', 'VIDEO', 7, true)])).toEqual([
      { episodeKey: 'EP006', videos: 1, voices: 0, bytes: 10, locked: 0 },
      { episodeKey: 'EP007', videos: 1, voices: 1, bytes: 12, locked: 1 },
    ]);
    expect(episodeTotals([])).toEqual([]);
  });
  it('shows sizes in megabytes', () => expect(megabytes(3_836_303)).toBe('3.8 MB'));
  it('counts in plain English', () => expect([counted(1, 'video'), counted(2, 'video')]).toEqual(['1 video', '2 videos']));
});
