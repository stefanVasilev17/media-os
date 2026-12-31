export type ShotCue = {beatId: string; startFrame: number; endFrame: number};
/** Spoken anchor -> the moment of the story that must be on screen when the word starts. Order is the approved narration. */
export const SHOT01_BEATS: readonly {anchor: string; story: number}[] = [
  {anchor: 'Imagine the math', story: 0},
  {anchor: 'just broke', story: 112},
  {anchor: 'You tap for coffee', story: 160},
  {anchor: 'approved', story: 243},
  {anchor: 'That math is called RSA', story: 288},
  {anchor: 'prove they are genuine', story: 384},
  {anchor: 'payments happen about', story: 430},
  {anchor: 'nine hundred million', story: 486},
  {anchor: 'If RSA falls', story: 554},
  {anchor: 'reveal the private key', story: 616},
  {anchor: 'is your money still safe', story: 700},
  {anchor: 'The answer may surprise you', story: 768},
  {anchor: 'follow your payment', story: 836},
];
export const SHOT01_STORY_END = 899;
/** Maps a video frame to story time, linearly between verified cues. Missing or disordered cues stop the render. */
export function shot01Clock(cues: readonly ShotCue[] | undefined, durationInFrames: number) {
  if (!cues || cues.length !== SHOT01_BEATS.length) throw Error('EP00722_SHOT01_CUES_MISSING');
  const at = cues.map((c, i) => {if (c.beatId !== `beat-${i + 1}`) throw Error('EP00722_SHOT01_CUE_ORDER'); return i ? c.startFrame : 0;});
  at.push(durationInFrames - 1);
  if (at.some((a, i) => !Number.isFinite(a) || (i > 0 && a <= at[i - 1]))) throw Error('EP00722_SHOT01_CUE_ORDER');
  const story = [...SHOT01_BEATS.map(b => b.story), SHOT01_STORY_END];
  return (frame: number) => {let i = 0; while (i < at.length - 2 && frame >= at[i + 1]) i++;
    return story[i] + (story[i + 1] - story[i]) * Math.min(1, Math.max(0, (frame - at[i]) / (at[i + 1] - at[i])));};
}
