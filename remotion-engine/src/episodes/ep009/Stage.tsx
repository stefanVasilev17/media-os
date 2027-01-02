import React, {useLayoutEffect, useMemo, useRef, useState} from 'react';
import {AbsoluteFill, continueRender, delayRender, Img, interpolate, useCurrentFrame} from 'remotion';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {backdrop, bloom, cam, G, H, io, kinetic, mix, outer, ss, W} from './kit';
import {Cue, T, timeline} from './timeline';

/** One picture inside a SHOT. `at` is the point the previous picture is entered through. */
export type View = {from: number; at?: [number, number]; draw: (g: G, f: number) => void};
/** [text, first frame, last frame, coloured words by index] */
export type Cap = [string, number, number, Record<number, string>?];
export type Film = {enter?: [number, number]; views: View[]; caps: Cap[]};
export type SceneProps = {verifiedCues?: readonly Cue[]; durationInFrames: number; previousLastFrameDataUri?: string};

const OUT = 9, IN = 7;
const clear = (g: G) => {g.setTransform(1, 0, 0, 1, 0, 0); g.globalAlpha = 1; g.globalCompositeOperation = 'source-over'; g.shadowBlur = 0; g.clearRect(0, 0, W, H);};

/** Draws a whole frame: backdrop, the active view (two during a cut), bloom and the caption. */
function paint(g: G, f: number, film: Film, layer: HTMLCanvasElement, tmp: HTMLCanvasElement) {
  clear(g); backdrop(g, f, -f * 1.4, -f * .5);
  film.views.forEach((v, i) => {
    const next = film.views[i + 1], first = i === 0;
    if (f < v.from - (first ? 1e9 : 6) || (next && f >= next.from + 4)) return;
    const inn = first ? 1 : ss(f, v.from - 6, v.from + IN), out = next ? ss(f, next.from - OUT, next.from + 4) : 0, a = inn * (1 - out);
    const s = mix(.8, 1, 1 - (1 - inn) ** 2) * (1 + 1.1 * out * out), [x, y] = out > 0 ? next!.at ?? [W / 2, 470] : [W / 2, 470];
    if (a >= .999) {outer(g, x, y, s); v.draw(g, f); return;}
    layer.width = W; layer.height = H; const q = layer.getContext('2d')!; outer(q, x, y, s); v.draw(q, f);
    g.setTransform(1, 0, 0, 1, 0, 0); g.globalAlpha = a; g.drawImage(layer, 0, 0);
  });
  outer(g, 0, 0, 1); cam(g); g.setTransform(1, 0, 0, 1, 0, 0); g.globalAlpha = 1; g.shadowBlur = 0; bloom(g, tmp, .28);
  if (film.caps.some(([, a, z]) => f >= a && f <= z)) {const q = g.createLinearGradient(0, 900, 0, H); q.addColorStop(0, 'rgba(3,4,16,0)'); q.addColorStop(1, 'rgba(3,4,16,.72)'); g.fillStyle = q; g.fillRect(0, 900, W, 180);}
  film.caps.forEach(([s, a, z, hot]) => kinetic(g, s, W / 2, 1000, 64, f, a, z, hot ?? {}));
}

/** The exact last frame of the SHOT before, entered like a door: it grows towards `enter` and the new world is behind it. */
const Enter: React.FC<{uri?: string; at: [number, number]}> = ({uri, at}) => {
  const f = useCurrentFrame(); if (!uri || f >= 22) return null;
  const s = 1 + 1.5 * io(f, 0, 30), o = interpolate(f, [5, 21], [1, 0], {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'});
  return <AbsoluteFill style={{opacity: o, transform: `scale(${f ? s : 1})`, transformOrigin: `${at[0]}px ${at[1]}px`}}><Img src={uri} style={{width: '100%', height: '100%'}}/></AbsoluteFill>;
};

/** Turns the description of a SHOT into the component the render worker looks for. */
export const scene = (shot: string, build: (t: T) => Film): React.FC<SceneProps> => ({verifiedCues, durationInFrames, previousLastFrameDataUri}) => {
  const f = useCurrentFrame(), c = useRef<HTMLCanvasElement>(null), layer = useRef<HTMLCanvasElement>(null), small = useRef<HTMLCanvasElement>(null), [font, ready] = useState(false), [hold] = useState(() => delayRender('EP009 first paint'));
  const film = useMemo(() => build(timeline(shot, verifiedCues, durationInFrames)), [verifiedCues, durationInFrames]);
  useLayoutEffect(() => {
    if (!font || !c.current || !layer.current || !small.current) return;
    paint(c.current.getContext('2d')!, f, film, layer.current, small.current); continueRender(hold);
  }, [f, film, font, hold]);
  return <AbsoluteFill style={{backgroundColor: '#05071A', overflow: 'hidden'}}>
    <ATPremiumTypographyGate onReady={() => ready(true)}/>
    <canvas ref={c} width={W} height={H} style={{width: '100%', height: '100%'}}/>
    <canvas ref={layer} style={{display: 'none'}}/><canvas ref={small} style={{display: 'none'}}/>
    <Enter uri={previousLastFrameDataUri} at={film.enter ?? [W / 2, 470]}/>
  </AbsoluteFill>;
};
