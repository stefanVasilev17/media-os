import {NARRATION} from './narration';

export type Cue = {beatId: string; startFrame: number; endFrame: number};
export type T = {
  /** Frame where the voice reaches this phrase. Anchored phrases are exact; others sit between their two cues. */
  say: (phrase: string, add?: number) => number;
  /** Frame where the voice finishes this phrase. */
  end: (phrase: string, add?: number) => number;
  start: number; total: number;
};

/** Speaking weight of a character: punctuation stands for the pause after it. */
const weight = (c: string) => c === '.' || c === '?' ? 9 : c === ',' || c === ':' ? 4.5 : c === '\n' ? 8 : 1;
const weights = (text: string) => {const w = [0]; for (const c of text) w.push(w[w.length - 1] + weight(c)); return w;};
const find = (text: string, phrase: string) => {
  const i = text.toLowerCase().indexOf(phrase.toLowerCase());
  if (i < 0) throw Error(`EP009_PHRASE_NOT_IN_NARRATION:${phrase}`);
  return i;
};

/** Real provider cues are the fixed knots; everything else is placed between them by the spoken text. */
export function timeline(shot: string, cues: readonly Cue[] | undefined, total: number): T {
  const n = NARRATION[shot], start = shot === 'SHOT01' ? 0 : 54;
  if (!n) throw Error(`EP009_UNKNOWN_SHOT:${shot}`);
  if (cues?.length !== n.anchors.length) throw Error(`EP009_${shot}_CUE_COUNT`);
  const w = weights(n.text), knots: [number, number][] = [];
  n.anchors.forEach((a, i) => knots.push([w[find(n.text, a)], cues[i].startFrame]));
  if (knots[0][0] > 0) knots.unshift([0, Math.min(start, knots[0][1])]);
  knots.push([w[n.text.length], total]);
  knots.forEach((k, i) => {if (i && !(k[0] > knots[i - 1][0] && k[1] >= knots[i - 1][1])) throw Error(`EP009_${shot}_CUE_ORDER`);});
  const at = (x: number) => {
    let i = 1; while (i < knots.length - 1 && x > knots[i][0]) i++;
    const [a, b] = [knots[i - 1], knots[i]];
    return Math.round(a[1] + (b[1] - a[1]) * (x - a[0]) / (b[0] - a[0]));
  };
  return {
    say: (p, add = 0) => at(w[find(n.text, p)]) + add,
    end: (p, add = 0) => at(w[find(n.text, p) + p.length]) + add,
    start, total,
  };
}

/** Synthetic cues for local stills and tests. Production always sends the cues of the approved voice. */
export function previewCues(shot: string, charsPerSecond = 16.5): {cues: Cue[]; total: number} {
  const n = NARRATION[shot], start = shot === 'SHOT01' ? 0 : 54, w = weights(n.text);
  const f = (i: number) => Math.round(start + w[i] / charsPerSecond * 30), total = f(n.text.length);
  const s = n.anchors.map(a => f(find(n.text, a)));
  return {total, cues: s.map((startFrame, i) => ({beatId: `beat-${i + 1}`, startFrame, endFrame: s[i + 1] ?? total}))};
}
