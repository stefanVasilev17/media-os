import {describe, expect, it} from 'vitest';
import {hearing, shown, voiceApproval, voicesOpen, warnings, type VoiceShot, type VoiceTake} from './voiceAll';

const take = (id: string, over: Partial<VoiceTake> = {}): VoiceTake => ({id, number: 1, seconds: 50, warnings: [], usable: true, ...over});
const shot = (n: number, over: Partial<VoiceShot> = {}): VoiceShot => ({shotKey: 'SHOT0' + n, title: 'T', state: 'READY', narration: 'text',
  characters: 700, blocker: null, takes: [take('t' + n)], takeId: 't' + n, ...over});
const missing = (n: number, over: Partial<VoiceShot> = {}) => shot(n, {state: 'MISSING', takes: [], takeId: null, ...over});

describe('All voices', () => {
  it('pays only for missing voices that can be generated, and for chosen corrections', () => {
    const shots = [shot(1, {state: 'LOCKED', characters: 0}), shot(2), missing(3), missing(4, {characters: 0, blocker: 'x'})];
    expect(voiceApproval(shots, []).generate.map(s => s.shotKey)).toEqual(['SHOT03']);
    expect(voiceApproval(shots, ['SHOT02'])).toMatchObject({characters: 1400});
  });
  it('approves the voices on the screen and nothing else', () => {
    const twice = shot(2, {state: 'APPROVED', takes: [take('old'), take('new')], takeId: 'old'});
    expect(hearing([shot(1), twice], {})).toEqual({changed: ['SHOT01'], problem: null,
      voices: [{shotKey: 'SHOT01', takeId: 't1'}, {shotKey: 'SHOT02', takeId: 'old'}]});
    expect(hearing([shot(1), twice], {SHOT02: 'new'}).changed).toEqual(['SHOT01', 'SHOT02']);
    expect(shown(twice, {SHOT02: 'gone'}).id).toBe('old');
  });
  it('says plainly why an approval is not possible yet', () => {
    expect(hearing([shot(1), missing(2)], {}).problem).toBe('SHOT02 has no voice yet.');
    expect(hearing([shot(1, {takes: [take('t1', {usable: false, warnings: ['DAMAGED']})]}), missing(2)], {}).problem).toBe('SHOT01 needs a new voice.');
    expect(warnings(take('a', {warnings: ['ABRUPT_END']}))).toEqual(['The end may be cut off.']);
  });
  it('closes only when every voice is approved', () => {
    expect(voicesOpen(null)).toBe(false);
    expect(voicesOpen({run: null, shots: [shot(1, {state: 'APPROVED'}), shot(2, {state: 'LOCKED'})]})).toBe(false);
    expect(voicesOpen({run: null, shots: [shot(1, {state: 'APPROVED'}), missing(2)]})).toBe(true);
  });
});
