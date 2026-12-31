import type {ShotCue} from './shot01Timing';
/** Spoken anchor -> story moment. The first 54 frames continue the last frame of SHOT03 before the voice starts. */
export const SHOT04_BEATS: readonly {anchor: string; story: number}[] = [
  {anchor: 'papers can be copied', story: 62},
  {anchor: 'a fresh, unpredictable number', story: 209},
  {anchor: 'designed never to leave', story: 347},
  {anchor: 'The chip signs the number', story: 400},
  {anchor: 'checks it with the public key', story: 559},
  {anchor: 'The card is genuine', story: 650},
  {anchor: 'a thief recorded that answer', story: 720},
  {anchor: 'the old answer fails', story: 866},
  {anchor: 'card after card', story: 961},
  {anchor: 'it all rests on one promise', story: 1076},
  {anchor: 'what is stopping them', story: 1267},
];
export const SHOT04_STORY_END = 1314;
/** Voice-driven story clock. Missing or disordered cues stop the render. */
export function shot04Clock(cues: readonly ShotCue[] | undefined, durationInFrames: number) {
  if (!cues || cues.length !== SHOT04_BEATS.length) throw Error('EP00722_SHOT04_CUES_MISSING');
  const at = [0, 54], story = [0, 54];
  cues.forEach((c, i) => {if (c.beatId !== `beat-${i + 1}`) throw Error('EP00722_SHOT04_CUE_ORDER'); at.push(c.startFrame); story.push(SHOT04_BEATS[i].story);});
  at.push(durationInFrames - 1); story.push(SHOT04_STORY_END);
  if (at.some((a, i) => !Number.isFinite(a) || (i > 0 && a <= at[i - 1]))) throw Error('EP00722_SHOT04_CUE_ORDER');
  return (frame: number) => {let i = 0; while (i < at.length - 2 && frame >= at[i + 1]) i++;
    return story[i] + (story[i + 1] - story[i]) * Math.min(1, Math.max(0, (frame - at[i]) / (at[i + 1] - at[i])));};
}
