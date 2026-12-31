import type {ShotCue} from './shot01Timing';
/** Spoken anchor -> story moment. The first 54 frames continue the flight of SHOT01 before the voice starts. */
export const SHOT02_BEATS: readonly {anchor: string; story: number}[] = [
  {anchor: 'Your money is not inside Visa', story: 100},
  {anchor: 'the terminal sends out a question', story: 212},
  {anchor: 'payment provider picks it up', story: 282},
  {anchor: 'Visa carries it to your bank', story: 345},
  {anchor: 'your bank decides', story: 432},
  {anchor: 'Is this card real', story: 565},
  {anchor: 'is this purchase allowed', story: 620},
  {anchor: 'A real card can still be declined', story: 676},
  {anchor: 'the money has moved', story: 800},
  {anchor: 'this tiny chip', story: 985},
];
export const SHOT02_STORY_END = 1090;
/** Voice-driven story clock. Missing or disordered cues stop the render. */
export function shot02Clock(cues: readonly ShotCue[] | undefined, durationInFrames: number) {
  if (!cues || cues.length !== SHOT02_BEATS.length) throw Error('EP00722_SHOT02_CUES_MISSING');
  const at = [0, 54], story = [0, 54];
  cues.forEach((c, i) => {if (c.beatId !== `beat-${i + 1}`) throw Error('EP00722_SHOT02_CUE_ORDER'); at.push(c.startFrame); story.push(SHOT02_BEATS[i].story);});
  at.push(durationInFrames - 1); story.push(SHOT02_STORY_END);
  if (at.some((a, i) => !Number.isFinite(a) || (i > 0 && a <= at[i - 1]))) throw Error('EP00722_SHOT02_CUE_ORDER');
  return (frame: number) => {let i = 0; while (i < at.length - 2 && frame >= at[i + 1]) i++;
    return story[i] + (story[i + 1] - story[i]) * Math.min(1, Math.max(0, (frame - at[i]) / (at[i + 1] - at[i])));};
}
