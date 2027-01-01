import type {ShotCue} from './shot01Timing';
/** Spoken anchor -> story moment. */
export const SHOT11_BEATS: readonly {anchor: string; story: number}[] = [
  {anchor: 'Changing one system is not enough if its partner cannot understand the replacement.', story: 54},
  {anchor: 'across cards, terminals, certificates and software interfaces', story: 369},
  {anchor: 'Some devices may need updates or replacement.', story: 503},
  {anchor: 'Each new mechanism must be tested with its counterpart.', story: 600},
  {anchor: 'without allowing the vulnerable ones back in', story: 829},
];
export const SHOT11_VOICE = 54, SHOT11_STORY_END = 924;
/** Voice-driven story clock. Missing or disordered cues stop the render. */
export function shot11Clock(cues: readonly ShotCue[] | undefined, durationInFrames: number) {
  if (!cues || cues.length !== SHOT11_BEATS.length) throw Error('EP00722_SHOT11_CUES_MISSING');
  const at = [0], story = [0]; // The first anchor is the first spoken word.
  cues.forEach((c, i) => {if (c.beatId !== `beat-${i + 1}`) throw Error('EP00722_SHOT11_CUE_ORDER'); at.push(c.startFrame); story.push(SHOT11_BEATS[i].story);});
  at.push(durationInFrames - 1); story.push(SHOT11_STORY_END);
  if (at.some((a, i) => !Number.isFinite(a) || (i > 0 && a <= at[i - 1]))) throw Error('EP00722_SHOT11_CUE_ORDER');
  return (frame: number) => {let i = 0; while (i < at.length - 2 && frame >= at[i + 1]) i++;
    return story[i] + (story[i + 1] - story[i]) * Math.min(1, Math.max(0, (frame - at[i]) / (at[i + 1] - at[i])));};
}
