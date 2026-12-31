import type {ShotCue} from './shot01Timing';
/** Spoken anchor -> story moment. The first anchor is the first word, so it alone marks where the voice starts. */
export const SHOT06_BEATS: readonly {anchor: string; story: number}[] = [
  {anchor: 'Stealing one private key compromises that key.', story: 54},
  {anchor: 'A practical general break of RSA', story: 154},
  {anchor: 'replacing affected keys with more keys of the same vulnerable kind', story: 486},
  {anchor: 'might still pass its mathematical check', story: 1067},
  {anchor: 'a compromised certificate signing key', story: 1245},
  {anchor: 'That is a trust failure.', story: 1712},
];
export const SHOT06_STORY_END = 1810;
/** Voice-driven story clock. Missing or disordered cues stop the render. */
export function shot06Clock(cues: readonly ShotCue[] | undefined, durationInFrames: number) {
  if (!cues || cues.length !== SHOT06_BEATS.length) throw Error('EP00722_SHOT06_CUES_MISSING');
  const at = [0], story = [0];
  cues.forEach((c, i) => {if (c.beatId !== `beat-${i + 1}`) throw Error('EP00722_SHOT06_CUE_ORDER'); at.push(c.startFrame); story.push(SHOT06_BEATS[i].story);});
  at.push(durationInFrames - 1); story.push(SHOT06_STORY_END);
  if (at.some((a, i) => !Number.isFinite(a) || (i > 0 && a <= at[i - 1])) || at[1] < 40) throw Error('EP00722_SHOT06_CUE_ORDER');
  return (frame: number) => {let i = 0; while (i < at.length - 2 && frame >= at[i + 1]) i++;
    return story[i] + (story[i + 1] - story[i]) * Math.min(1, Math.max(0, (frame - at[i]) / (at[i + 1] - at[i])));};
}
