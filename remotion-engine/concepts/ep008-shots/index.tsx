import React, {useEffect, useLayoutEffect, useRef, useState} from 'react';
import {Composition, continueRender, delayRender, registerRoot, useCurrentFrame} from 'remotion';
import '@fontsource-variable/manrope';
import {backdrop, bloom, Concept, G, H, kinetic, W} from './lib';
import {c1} from './c1';
import {c2} from './c2';
import {layers} from '../ep008-style/layers';
import {map} from '../ep008-style/map';
const D: Record<string, Concept> = {...c1, ...c2}, LEN = 150;
const OLD: Record<string, (g: G, f: number, t: HTMLCanvasElement) => void> = {'01A': layers, '01B': map};
/** One film with every concept, 150 frames each; split into clips afterwards. */
export const KEYS = [...Object.keys(OLD), ...Object.keys(D)].sort();
const Film: React.FC = () => {
  const frame = useCurrentFrame(), k = KEYS[Math.floor(frame / LEN)], f = frame % LEN, c = useRef<HTMLCanvasElement>(null), t = useRef<HTMLCanvasElement | null>(null), [ok, set] = useState(false), [h] = useState(() => delayRender('font'));
  useEffect(() => {void Promise.all([650, 700, 800].map(w => document.fonts.load(`${w} 48px "Manrope Variable"`))).then(() => {set(true); requestAnimationFrame(() => continueRender(h));});}, [h]);
  useLayoutEffect(() => {if (!ok || !c.current) return; const g = c.current.getContext('2d')!; t.current ??= document.createElement('canvas'); g.shadowBlur = 0; if (OLD[k]) return OLD[k](g, f * 2, t.current); backdrop(g, f, -f * 1.4, -f * .5); D[k].draw(g, f); g.globalAlpha = 1; bloom(g, t.current, .3); D[k].cap.forEach(([s, a, z, hot]) => kinetic(g, s, W / 2, 1000, 68, f, a, z, hot ?? {}));}, [ok, f, k]);
  return <canvas ref={c} width={W} height={H} style={{width: '100%', height: '100%'}}/>;
};
registerRoot(() => <Composition id="Shots" component={Film} width={W} height={H} fps={30} durationInFrames={KEYS.length * LEN}/>);
