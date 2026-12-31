import type {ShotCue} from './shot01Timing';
/** Spoken anchor -> story moment. The first 54 frames continue the last frame of SHOT04 before the voice starts. */
export const SHOT05_BEATS: readonly {anchor: string; story: number}[] = [
  {anchor: 'seventeen and twenty three', story: 98},
  {anchor: 'three hundred and ninety one', story: 199},
  {anchor: 'a two thousand and forty eight bit RSA modulus', story: 359},
  {anchor: 'six hundred and seventeen decimal digits', story: 455},
  {anchor: 'Recovering them would undermine the private key’s protection.', story: 822},
];
export const SHOT05_STORY_END = 970;
/** Voice-driven story clock. Missing or disordered cues stop the render. */
export function shot05Clock(cues: readonly ShotCue[] | undefined, durationInFrames: number) {
  if (!cues || cues.length !== SHOT05_BEATS.length) throw Error('EP00722_SHOT05_CUES_MISSING');
  const at = [0, 54], story = [0, 54];
  cues.forEach((c, i) => {if (c.beatId !== `beat-${i + 1}`) throw Error('EP00722_SHOT05_CUE_ORDER'); at.push(c.startFrame); story.push(SHOT05_BEATS[i].story);});
  at.push(durationInFrames - 1); story.push(SHOT05_STORY_END);
  if (at.some((a, i) => !Number.isFinite(a) || (i > 0 && a <= at[i - 1]))) throw Error('EP00722_SHOT05_CUE_ORDER');
  return (frame: number) => {let i = 0; while (i < at.length - 2 && frame >= at[i + 1]) i++;
    return story[i] + (story[i + 1] - story[i]) * Math.min(1, Math.max(0, (frame - at[i]) / (at[i + 1] - at[i])));};
}
