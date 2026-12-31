import type {ShotCue} from './shot01Timing';
/** Spoken anchor -> story moment. */
export const SHOT07_BEATS: readonly {anchor: string; story: number}[] = [
  {anchor: 'Affected local verification cannot simply be treated as trustworthy.', story: 146},
  {anchor: 'Where the rules and capabilities allow', story: 299},
  {anchor: 'another path might need to be suspended', story: 510},
  {anchor: 'A shop with poor connectivity', story: 598},
  {anchor: 'reduced availability', story: 869},
];
export const SHOT07_VOICE = 54, SHOT07_STORY_END = 1010;
/** Voice-driven story clock. Missing or disordered cues stop the render. */
export function shot07Clock(cues: readonly ShotCue[] | undefined, durationInFrames: number) {
  if (!cues || cues.length !== SHOT07_BEATS.length) throw Error('EP00722_SHOT07_CUES_MISSING');
  const at = [0, SHOT07_VOICE], story = [0, SHOT07_VOICE];
  cues.forEach((c, i) => {if (c.beatId !== `beat-${i + 1}`) throw Error('EP00722_SHOT07_CUE_ORDER'); at.push(c.startFrame); story.push(SHOT07_BEATS[i].story);});
  at.push(durationInFrames - 1); story.push(SHOT07_STORY_END);
  if (at.some((a, i) => !Number.isFinite(a) || (i > 0 && a <= at[i - 1]))) throw Error('EP00722_SHOT07_CUE_ORDER');
  return (frame: number) => {let i = 0; while (i < at.length - 2 && frame >= at[i + 1]) i++;
    return story[i] + (story[i + 1] - story[i]) * Math.min(1, Math.max(0, (frame - at[i]) / (at[i + 1] - at[i])));};
}
