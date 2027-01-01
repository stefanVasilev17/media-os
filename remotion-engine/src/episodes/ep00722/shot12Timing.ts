import type {ShotCue} from './shot01Timing';
/** Spoken anchor -> story moment. */
export const SHOT12_BEATS: readonly {anchor: string; story: number}[] = [
  {anchor: 'is called crypto agility', story: 213},
  {anchor: 'ML-KEM for key establishment and ML-DSA for signatures', story: 377},
  {anchor: 'could also threaten elliptic curve cryptography', story: 651},
  {anchor: 'Migration needs preparation before a crisis.', story: 981},
  {anchor: 'Your coffee payment could still be approved if its remaining protections and trusted paths were intact.', story: 1178},
  {anchor: 'Other payments might have to stop.', story: 1412},
  {anchor: 'when its mathematics must be replaced', story: 1769},
];
export const SHOT12_VOICE = 54, SHOT12_STORY_END = 1854;
/** Cuts: machine, two shops, cafe, two machines, cafe. */
export const SHOPS = 962, CAFE = 1090, PAIR = 1506, HOME = 1782;
/** Events that must land on their words. */
export const KEM = 377, DSA = 451, RISK = 630, CURVE = 712, EARLY = 984, CRISIS = 1018, APPROVED = 1250, STOPPED = 1440, FAIL = 1644, RESTORED = 1740;
/** Voice-driven story clock. Missing or disordered cues stop the render. */
export function shot12Clock(cues: readonly ShotCue[] | undefined, durationInFrames: number) {
  if (!cues || cues.length !== SHOT12_BEATS.length) throw Error('EP00722_SHOT12_CUES_MISSING');
  const at = [0, SHOT12_VOICE], story = [0, SHOT12_VOICE];
  cues.forEach((c, i) => {if (c.beatId !== `beat-${i + 1}`) throw Error('EP00722_SHOT12_CUE_ORDER'); at.push(c.startFrame); story.push(SHOT12_BEATS[i].story);});
  at.push(durationInFrames - 1); story.push(SHOT12_STORY_END);
  if (at.some((a, i) => !Number.isFinite(a) || (i > 0 && a <= at[i - 1]))) throw Error('EP00722_SHOT12_CUE_ORDER');
  return (frame: number) => {let i = 0; while (i < at.length - 2 && frame >= at[i + 1]) i++;
    return story[i] + (story[i + 1] - story[i]) * Math.min(1, Math.max(0, (frame - at[i]) / (at[i + 1] - at[i])));};
}
