import type {ShotCue} from './shot01Timing';
/** Spoken anchor -> story moment. */
export const SHOT08_BEATS: readonly {anchor: string; story: number}[] = [
  {anchor: 'a transaction specific cryptogram for the issuer', story: 228},
  {anchor: 'a symmetric secret, separate from the RSA signing key', story: 362},
  {anchor: 'The proof travels through the payment network with the transaction data.', story: 485},
  {anchor: 'the issuer can verify it using its own corresponding secret information', story: 688},
  {anchor: 'A valid looking RSA signature cannot substitute for a valid issuer cryptogram.', story: 904},
  {anchor: 'not proof that you personally agreed to a purchase', story: 1321},
  {anchor: 'Cardholder verification and risk controls', story: 1438},
];
export const SHOT08_VOICE = 54, SHOT08_STORY_END = 1770;
/** Voice-driven story clock. Missing or disordered cues stop the render. */
export function shot08Clock(cues: readonly ShotCue[] | undefined, durationInFrames: number) {
  if (!cues || cues.length !== SHOT08_BEATS.length) throw Error('EP00722_SHOT08_CUES_MISSING');
  const at = [0, SHOT08_VOICE], story = [0, SHOT08_VOICE];
  cues.forEach((c, i) => {if (c.beatId !== `beat-${i + 1}`) throw Error('EP00722_SHOT08_CUE_ORDER'); at.push(c.startFrame); story.push(SHOT08_BEATS[i].story);});
  at.push(durationInFrames - 1); story.push(SHOT08_STORY_END);
  if (at.some((a, i) => !Number.isFinite(a) || (i > 0 && a <= at[i - 1]))) throw Error('EP00722_SHOT08_CUE_ORDER');
  return (frame: number) => {let i = 0; while (i < at.length - 2 && frame >= at[i + 1]) i++;
    return story[i] + (story[i + 1] - story[i]) * Math.min(1, Math.max(0, (frame - at[i]) / (at[i + 1] - at[i])));};
}
