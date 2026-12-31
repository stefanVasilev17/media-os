import React from 'react';
import {AbsoluteFill, Easing, random, useCurrentFrame} from 'remotion';
import {Bg, Cam, k, N, pop, Svg, Text} from '../ep0072-shot05/v2/neon';
import {Card, Terminal} from './props';
/** A · The card breaks in your face, and still gets approved. */
export const CrackA: React.FC = () => {
  const f = useCurrentFrame(), hit = f - 108, tap = f - 176, ok = pop(f, 204);
  const boom = hit > 0 ? Math.exp(-hit / 7) : 0, go = k(f, [134, 174], [0, 1]), nudge = tap > 0 ? Math.exp(-tap / 6) * Math.sin(tap * .9) : 0;
  const crack = Math.max(k(f, [22, 30], [0, .1]), k(f, [58, 64], [0, .22]), k(f, [106, 116], [0, 1], Easing.out(Easing.quad)));
  const gap = hit < 0 ? 0 : 26 * k(f, [108, 122], [0, 1], Easing.out(Easing.back(2.2))) * (1 - go * .45);
  const breathe = Math.sin(f / 17), wave = f - 204;
  return <AbsoluteFill><Bg dx={f * 1.4} tint={hit > 0 && f < 200 ? '#3A2436' : f >= 204 ? '#0F4A3C' : '#12394A'}/>
    <Cam x={Math.sin(f * 2.3) * 26 * boom} y={Math.cos(f * 2.9) * 20 * boom} s={1 + boom * .05 + k(f, [235, 300], [0, .06])}>
      {f > 128 && <Terminal x={1325 + (1 - go) * 900} y={550} s={.98} ry={-13 + nudge * 3} ok={f >= 204 ? ok : 0} f={f}/>}
      <Svg>{tap > 0 && f < 204 && [0, 1, 2].map(i => {const p = (tap - i * 7) / 24; return p > 0 && p < 1 ? <circle key={i} cx={1040} cy={560} r={p * 330} stroke={N.cyan} strokeWidth={7} fill="none" opacity={1 - p}/> : null;})}
        {wave > 0 && [0, 9].map(d => wave > d && <circle key={d} cx={1325} cy={420} r={(wave - d) * 46} fill="none" stroke={N.green} strokeWidth={9} opacity={Math.max(0, .75 - (wave - d) / 34)}/>)}</Svg>
      <Card x={960 - go * 330 + nudge * 14} y={540 + go * 50} s={k(f, [0, 104], [1.72, 1.5], Easing.out(Easing.quad)) - go * .72} ry={k(f, [0, 104], [-24, 6]) * (1 - go) + go * (15 + breathe * 2)} rx={k(f, [0, 104], [14, 2])} rz={k(f, [0, 104], [-7, 0]) - go * 7}
        crack={crack} gap={gap + (f > 180 ? breathe * 2.4 : 0)} sheen={(f % 80) / 62}/>
      <Svg>{hit > 0 && hit < 48 && Array.from({length: 74}, (_, i) => {const a = random('a' + i) * 6.283, v = 9 + random('v' + i) * 30, d = v * hit * (1 - hit / 120), x = 960 + (random('x' + i) - .5) * 160 + Math.cos(a) * d, y = 540 + (random('y' + i) - .5) * 720 + Math.sin(a) * d * .7 + hit * hit * .16, z = 7 + random('s' + i) * 22;
        return <path key={i} d={`M0 ${-z}L${z * .8} ${z * .5}L${-z * .6} ${z * .7}Z`} transform={`translate(${x} ${y}) rotate(${hit * (random('r' + i) - .5) * 40})`} fill={i % 4 ? '#4BC6DD' : N.red} opacity={Math.max(0, 1 - hit / 48)}/>;})}</Svg>
    </Cam>
    {hit >= 0 && hit < 7 && <AbsoluteFill style={{background: '#FFE3D2', opacity: .55 * (1 - hit / 7)}}/>}
    <Text x={630} y={972} size={74} opacity={k(f, [238, 250], [0, 1])}><span style={{color: N.red}}>Broken.</span> Still approved.</Text>
  </AbsoluteFill>;
};
