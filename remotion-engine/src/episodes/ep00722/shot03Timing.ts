import type {ShotCue} from './shot01Timing';
/** Spoken anchor -> story moment. The first 54 frames continue the last chip frame of SHOT02 before the voice starts. */
export const SHOT03_BEATS: readonly {anchor: string; story: number}[] = [
  {anchor: 'a card it has never seen', story: 111},
  {anchor: 'a list of every card', story: 254},
  {anchor: 'the card shows its papers', story: 330},
  {anchor: 'each one signed by someone more trusted', story: 450},
  {anchor: 'a key the terminal already knows', story: 570},
  {anchor: 'If every signature checks out', story: 642},
  {anchor: 'That proves the card, not the payment', story: 790},
  {anchor: 'the papers can be forged', story: 975},
];
export const SHOT03_STORY_END = 1050;
/** Voice-driven story clock. Missing or disordered cues stop the render. */
export function shot03Clock(cues: readonly ShotCue[] | undefined, durationInFrames: number) {
  if (!cues || cues.length !== SHOT03_BEATS.length) throw Error('EP00722_SHOT03_CUES_MISSING');
  const at = [0, 54], story = [0, 54];
  cues.forEach((c, i) => {if (c.beatId !== `beat-${i + 1}`) throw Error('EP00722_SHOT03_CUE_ORDER'); at.push(c.startFrame); story.push(SHOT03_BEATS[i].story);});
  at.push(durationInFrames - 1); story.push(SHOT03_STORY_END);
  if (at.some((a, i) => !Number.isFinite(a) || (i > 0 && a <= at[i - 1]))) throw Error('EP00722_SHOT03_CUE_ORDER');
  return (frame: number) => {let i = 0; while (i < at.length - 2 && frame >= at[i + 1]) i++;
    return story[i] + (story[i + 1] - story[i]) * Math.min(1, Math.max(0, (frame - at[i]) / (at[i + 1] - at[i])));};
}
