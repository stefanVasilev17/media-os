import type {ShotCue} from './shot01Timing';
/** Spoken anchor -> story moment. */
export const SHOT09_BEATS: readonly {anchor: string; story: number}[] = [
  {anchor: 'a failed communication channel can stop the payment before the issuer receives it', story: 123},
  {anchor: 'The terminal, acquiring systems and network must all function.', story: 315},
  {anchor: 'the communication channel loses its trusted identity', story: 558},
  {anchor: 'It is the system around it.', story: 862},
];
export const SHOT09_VOICE = 54, SHOT09_STORY_END = 924;
/** Voice-driven story clock. Missing or disordered cues stop the render. */
export function shot09Clock(cues: readonly ShotCue[] | undefined, durationInFrames: number) {
  if (!cues || cues.length !== SHOT09_BEATS.length) throw Error('EP00722_SHOT09_CUES_MISSING');
  const at = [0, SHOT09_VOICE], story = [0, SHOT09_VOICE];
  cues.forEach((c, i) => {if (c.beatId !== `beat-${i + 1}`) throw Error('EP00722_SHOT09_CUE_ORDER'); at.push(c.startFrame); story.push(SHOT09_BEATS[i].story);});
  at.push(durationInFrames - 1); story.push(SHOT09_STORY_END);
  if (at.some((a, i) => !Number.isFinite(a) || (i > 0 && a <= at[i - 1]))) throw Error('EP00722_SHOT09_CUE_ORDER');
  return (frame: number) => {let i = 0; while (i < at.length - 2 && frame >= at[i + 1]) i++;
    return story[i] + (story[i + 1] - story[i]) * Math.min(1, Math.max(0, (frame - at[i]) / (at[i + 1] - at[i])));};
}
