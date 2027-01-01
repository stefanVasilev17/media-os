import type {ShotCue} from './shot01Timing';
/** Spoken anchor -> story moment. */
export const SHOT10_BEATS: readonly {anchor: string; story: number}[] = [
  {anchor: 'Visa’s developer guide describes a different use of RSA.', story: 54},
  {anchor: 'Its public key encrypts a randomly generated AES key', story: 160},
  {anchor: 'AES protects the sensitive API message itself', story: 272},
  {anchor: 'This is separate from our coffee payment.', story: 359},
  {anchor: 'RSA with OAEP', story: 536},
  {anchor: 'can recover the AES key through the hypothetical RSA break', story: 966},
  {anchor: 'without breaking AES itself', story: 1130},
  {anchor: 'where the direct problem is identity', story: 1290},
];
export const SHOT10_VOICE = 54, SHOT10_STORY_END = 1500;
/** Voice-driven story clock. Missing or disordered cues stop the render. */
export function shot10Clock(cues: readonly ShotCue[] | undefined, durationInFrames: number) {
  if (!cues || cues.length !== SHOT10_BEATS.length) throw Error('EP00722_SHOT10_CUES_MISSING');
  const at = [0], story = [0]; // The first anchor is the first spoken word.
  cues.forEach((c, i) => {if (c.beatId !== `beat-${i + 1}`) throw Error('EP00722_SHOT10_CUE_ORDER'); at.push(c.startFrame); story.push(SHOT10_BEATS[i].story);});
  at.push(durationInFrames - 1); story.push(SHOT10_STORY_END);
  if (at.some((a, i) => !Number.isFinite(a) || (i > 0 && a <= at[i - 1]))) throw Error('EP00722_SHOT10_CUE_ORDER');
  return (frame: number) => {let i = 0; while (i < at.length - 2 && frame >= at[i + 1]) i++;
    return story[i] + (story[i + 1] - story[i]) * Math.min(1, Math.max(0, (frame - at[i]) / (at[i + 1] - at[i])));};
}
