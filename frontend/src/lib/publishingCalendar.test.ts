import {describe, expect, it} from 'vitest';
import {dayKey, inputTime, monthDays, needsDirector, postStatus, splitTags, suggestTime} from './publishingCalendar';

const at = (d: Date) => ({platform: 'YOUTUBE_SHORT' as const, state: 'SCHEDULED' as const, publishAt: d.toISOString()});

describe('Publishing calendar', () => {
  it('shows whole weeks from Monday', () => {
    for (const [year, month, count] of [[2027, 0, 35], [2027, 1, 28], [2026, 7, 42]]) {
      const days = monthDays(year, month);
      expect(days.length).toBe(count);
      expect(days[0].getDay()).toBe(1);
      expect(days.at(-1)!.getDay()).toBe(0);
      expect(new Set(days.map(dayKey)).size).toBe(count);
    }
  });
  it('suggests the next free day of the rhythm', () => {
    const friday = new Date(2027, 0, 1, 12);
    const first = suggestTime('YOUTUBE_SHORT', [], friday);
    expect(inputTime(first)).toBe('2027-01-02T18:00');
    const second = suggestTime('YOUTUBE_SHORT', [at(first)], friday);
    expect(inputTime(second)).toBe('2027-01-05T18:00');
    expect(inputTime(suggestTime('YOUTUBE_SHORT', [at(first), at(second)], friday))).toBe('2027-01-07T18:00');
    expect(inputTime(suggestTime('DEV_ARTICLE', [at(first)], friday))).toBe('2027-01-06T15:00');
  });
  it('never claims a post is live before it is', () => {
    expect(postStatus({state: 'UPLOADED', issue: null}, false)).toContain('private');
    expect(postStatus({state: 'SCHEDULED', issue: null}, true)).toContain('paused');
    expect(postStatus({state: 'CHECK', issue: 'DEV stopped answering.'}, false)).toBe('DEV stopped answering.');
    expect((['CHECK', 'FAILED', 'PUBLISHED', 'SCHEDULED'] as const).map(state => needsDirector({state}))).toEqual([true, true, false, false]);
  });
  it('reads tags however they are typed', () => expect(splitTags('#backend, architecture  systemdesign,')).toEqual(['backend', 'architecture', 'systemdesign']));
});
