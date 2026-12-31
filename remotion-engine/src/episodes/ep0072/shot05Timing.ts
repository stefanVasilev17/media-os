type Cue = {beatId: string; startFrame: number; endFrame: number};
/** Frames measured from the approved Take: 54 predecessor frames + the exact provider alignment. */
export const SHOT05_PREVIEW_CUES: Cue[] = [98, 199, 359, 455, 822].map((startFrame, i, a) =>
  ({beatId: `beat-${i + 1}`, startFrame, endFrame: a[i + 1] ?? 918}));
/** Beat starts come from the verified cues. Sentences without a cue of their own sit at a fixed share of their beat. */
export function shot05Timing(cues: readonly Cue[] | undefined) {
  const at = (n: number) => {const c = cues?.find(x => x.beatId === `beat-${n}`); if (!c) throw Error(`EP0072_SHOT05_CUE_MISSING_B0${n}`); return c.startFrame;};
  const primes = at(1), product = at(2), modulus = at(3), digits = at(4), protect = at(5);
  if (!(primes < product && product < modulus && modulus < digits && digits < protect)) throw Error('EP0072_SHOT05_CUE_ORDER');
  const share = (a: number, b: number, p: number) => Math.round(a + (b - a) * p);
  return {primes, product, reverse: share(product, modulus, .42), modulus, digits, open: share(digits, protect, .28), search: share(digits, protect, .54), protect};
}
