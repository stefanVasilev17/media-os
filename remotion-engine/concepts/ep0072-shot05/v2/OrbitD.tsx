import React from 'react';
import {AbsoluteFill, Easing, useCurrentFrame} from 'remotion';
import {DIGITS} from '../kit';
import {Beam, Bg, Cam, FONT, k, Lock, N, pop, Ring, Svg, Text} from './neon';
/** D · The number explodes: 3 digits, then a galaxy of exactly 617, with the secret at its core. */
const GOLD = Math.PI * (3 - Math.sqrt(5)), R0 = 205, R1 = 492;
const SEEDS = Array.from({length: 617}, (_, i) => ({r: Math.sqrt(R0 * R0 + (R1 * R1 - R0 * R0) * i / 616), a: i * GOLD, d: DIGITS[i]}));
export const OrbitD: React.FC = () => {
  const f = useCurrentFrame();
  const merge = k(f, [44, 66], [0, 1], Easing.in(Easing.cubic)), split = k(f, [92, 104], [0, 1], Easing.out(Easing.cubic)) * k(f, [122, 134], [1, 0], Easing.in(Easing.cubic));
  const away = merge * (1 - split), ax = 560 + 400 * away, bx = 1360 - 400 * away;
  const burst = f >= 136, count = Math.round(k(f, [140, 208], [3, 617], Easing.inOut(Easing.quad)));
  const show391 = pop(f, 64) * k(f, [134, 142], [1, 0]);
  const secret = k(f, [236, 250], [0, 1]);
  return <AbsoluteFill><Bg dx={f * 1.5} tint={f > 236 ? '#1C3540' : '#12394A'}/>
    <Cam s={k(f, [0, 60, 136, 150, 210, 300], [1.04, 1.12, 1.2, .96, 1, 1.05])} x={0} y={0}><div style={{transformOrigin: '960px 540px'}}>
      {f < 142 && <><Svg>
        <Beam d="M560 540C700 420 820 480 960 540" color={N.amber} p={k(f, [22, 44], [0, 1]) * (1 - merge)}/><Beam d="M1360 540C1220 660 1100 600 960 540" color={N.amber} p={k(f, [22, 44], [0, 1]) * (1 - merge)}/>
        <Beam d={`M960 540H${ax}`} color={N.green} p={split}/><Beam d={`M960 540H${bx}`} color={N.green} p={split}/>
        <Ring x={ax} y={540} r={122} color={N.amber} s={pop(f, 2) * (1 - away * .6)} o={1 - Math.max(0, away - .8) * 5}/>
        <Ring x={bx} y={540} r={122} color={N.amber} s={pop(f, 9) * (1 - away * .6)} o={1 - Math.max(0, away - .8) * 5}/>
        {f >= 64 && f < 100 && <circle cx={960} cy={540} r={120 + (f - 64) * 26} fill="none" stroke={N.cyan} strokeWidth={5} opacity={Math.max(0, .7 - (f - 64) / 26)}/>}
        <Ring x={960} y={540} r={150} color={N.cyan} s={show391}/>
      </Svg>
      <Text x={ax} y={540} size={118} color={N.amber} scale={pop(f, 2) * (1 - away * .6)} opacity={1 - Math.max(0, away - .8) * 5}>17</Text>
      <Text x={bx} y={540} size={118} color={N.amber} scale={pop(f, 9) * (1 - away * .6)} opacity={1 - Math.max(0, away - .8) * 5}>23</Text>
      {f < 60 && <Text x={960} y={540} size={90} scale={pop(f, 18)} opacity={1 - merge}>×</Text>}
      <Text x={960} y={540} size={132} color={N.cyan} scale={show391}>391</Text>
      <Text x={960} y={790} size={46} color={N.green} opacity={split}>Easy to reverse</Text></>}
      {burst && <>
        <Svg>
          {[0, 9].map(o => <circle key={o} cx={960} cy={540} r={Math.max(0, f - 138 - o) * 34} fill="none" stroke={N.cyan} strokeWidth={6} opacity={Math.max(0, .75 - (f - 138 - o) / 32)}/>)}
          <circle cx={960} cy={540} r={400} fill={N.cyan} opacity={.03}/>
          <g fontFamily={FONT} fontWeight={750} textAnchor="middle" dominantBaseline="central">{SEEDS.map((s, i) => {
            const at = 140 + i / 617 * 60, p = k(f, [at, at + 14], [0, 1], Easing.out(Easing.back(1.5))); if (p <= 0) return null;
            const spin = (f - 140) * .0021 + (1 - p) * -1.1, r = s.r * (.25 + .75 * p), x = 960 + Math.cos(s.a + spin) * r, y = 540 + Math.sin(s.a + spin) * r;
            const wave = Math.max(0, 1 - Math.abs(s.r - (190 + ((f - 205) * 9) % 430)) / 46) * (f > 205 ? 1 : 0), fresh = 1 - k(f, [at, at + 26], [0, 1]);
            const hot = Math.max(wave, fresh);
            return <text key={i} x={x} y={y} fontSize={(24 + 6 * hot) * Math.max(.2, p)} fill={hot > .55 ? '#F2FFFF' : i % 5 === 0 ? N.blue : N.cyan} opacity={(.8 + .2 * hot) * Math.min(1, p)}>{s.d}</text>;})}</g>
          <Ring x={960} y={540} r={178} color={secret > .5 ? N.amber : N.cyan} p={secret > .5 ? k(f, [243, 262], [0, 1]) : count / 617} w={6}/>
          <Lock x={960} y={512} s={1.02 * pop(f, 246)} o={secret}/>
        </Svg>
        <Text x={960} y={518} size={148} opacity={1 - secret} scale={k(f, [138, 150], [.5, 1])}>{count}</Text>
        <Text x={960} y={616} size={40} color={N.cyan} opacity={(1 - secret) * k(f, [150, 162], [0, 1])}>digits</Text>
        <Text x={960} y={638} size={34} color={N.amber} opacity={k(f, [250, 262], [0, 1])}>secret factors</Text>
      </>}
    </div></Cam></AbsoluteFill>;
};
