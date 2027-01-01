import React, {useEffect, useLayoutEffect, useRef, useState} from 'react';
import {Composition, continueRender, delayRender, registerRoot, useCurrentFrame} from 'remotion';
import '@fontsource-variable/manrope';
import {G, H, W} from './kit';
import {layers} from './layers';
import {map} from './map';
import {storm} from './storm';
const D: Record<string, (g: G, f: number, t: HTMLCanvasElement) => void> = {A: layers, B: map, C: storm};
const Clip: React.FC<{k: string}> = ({k}) => {
  const f = useCurrentFrame(), c = useRef<HTMLCanvasElement>(null), t = useRef<HTMLCanvasElement | null>(null), [ok, set] = useState(false), [h] = useState(() => delayRender('font'));
  useEffect(() => {void Promise.all([650, 700, 800].map(w => document.fonts.load(`${w} 48px "Manrope Variable"`))).then(() => {set(true); requestAnimationFrame(() => continueRender(h));});}, [h]);
  useLayoutEffect(() => {if (!ok || !c.current) return; t.current ??= document.createElement('canvas'); D[k](c.current.getContext('2d')!, f, t.current);}, [ok, f, k]);
  return <canvas ref={c} width={W} height={H} style={{width: '100%', height: '100%'}}/>;
};
registerRoot(() => <>{Object.keys(D).map(k => <Composition key={k} id={k} component={Clip} defaultProps={{k}} width={W} height={H} fps={30} durationInFrames={300}/>)}</>);
