import React from 'react';
import {AbsoluteFill, Easing, random, useCurrentFrame} from 'remotion';
import {Bg, FONT, k, N, pop, Svg, Text} from '../ep0072-shot05/v2/neon';
import {Card, CH, CW, Terminal} from './props';
/** B · One continuous dive into the chip, where the maths breaks, then back out to the terminal. */
const CHIP = {x: 133 - CW / 2, y: 229 - CH / 2};
const Tunnel: React.FC<{f: number; bad: number}> = ({f, bad}) => <Svg>{Array.from({length: 24}, (_, r) => {
  const z = ((r / 24 - f / 74) % 1 + 1) % 1, s = .1 / (z + .035), rad = 330 * s, o = Math.min(1, (1 - z) * 1.3) * Math.min(1, z * 9);
  return <g key={r} opacity={o} transform={`translate(960 540) rotate(${r * 13 + f * (r % 2 ? .35 : -.35)})`}>
    <circle r={rad} fill="none" stroke={bad > random('b' + r) ? N.red : N.cyan} strokeWidth={Math.max(1, 3 * s)} strokeOpacity={.3}/>
    {Array.from({length: 16}, (_, i) => <text key={i} transform={`rotate(${i * 22.5}) translate(0 ${-rad})`} textAnchor="middle" fontFamily={FONT} fontWeight={750} fontSize={Math.max(3, 62 * s)} fill={bad > random('c' + r + '-' + i) ? N.red : i % 5 ? N.cyan : '#fff'}>{Math.floor(random(`${r}-${i}-${Math.floor(f / 9)}`) * 10)}</text>)}
  </g>;})}</Svg>;
const HEX = 'M0 -190L165 -95V95L0 190L-165 95V-95Z';
export const DiveB: React.FC = () => {
  const f = useCurrentFrame(), hit = f - 108, ok = pop(f, 206), out = f >= 132;
  const boom = hit > 0 ? Math.exp(-hit / 7) : 0, tap = f - 178, nudge = tap > 0 ? Math.exp(-tap / 6) * Math.sin(tap * .9) : 0;
  const s = out ? .85 + 27 * Math.pow(1 - k(f, [132, 172], [0, 1], Easing.out(Easing.quad)), 4) : 1.4 * Math.pow(20, k(f, [0, 34], [0, 1], Easing.in(Easing.cubic)));
  const aim = out ? 1 : k(f, [2, 24], [0, 1]);
  const settle = out ? k(f, [146, 174], [0, 1]) : 0, inside = Math.min(k(f, [25, 34], [0, 1]), k(f, [131, 138], [1, 0]));
  const seal = pop(f, 34) * k(f, [34, 106], [.42, 1.12]), bad = k(f, [108, 118], [0, 1]), wave = f - 206;
  return <AbsoluteFill><Bg dx={f} tint={f >= 206 ? '#0F4A3C' : '#12394A'}/>
    {out && <Terminal x={1330 + (1 - settle) * 800} y={550} s={.98} ry={-13} ok={f >= 206 ? ok : 0} f={f}/>}
    {(f < 35 || out) && <Card x={960 - CHIP.x * s * aim * (1 - settle) - settle * 335 + nudge * 14} y={540 - CHIP.y * s * aim * (1 - settle) + settle * 50} s={s} ry={settle * 15} rz={settle * -7} sheen={(f % 80) / 62} glow={s > 4 ? 0 : 1}/>}
    {out && settle > .9 && <Svg><g opacity={.55 + .45 * Math.sin(f / 5)}><circle cx={352} cy={600} r={120} fill={N.red} opacity={.16}/><circle cx={352} cy={600} r={70} fill={N.red} opacity={.3}/></g>
      {tap > 0 && f < 206 && [0, 1, 2].map(i => {const p = (tap - i * 7) / 24; return p > 0 && p < 1 ? <circle key={i} cx={1045} cy={560} r={p * 330} stroke={N.cyan} strokeWidth={7} fill="none" opacity={1 - p}/> : null;})}
      {wave > 0 && <circle cx={1330} cy={420} r={wave * 46} fill="none" stroke={N.green} strokeWidth={9} opacity={Math.max(0, .75 - wave / 34)}/>}</Svg>}
    {inside > 0 && <AbsoluteFill style={{opacity: inside, background: `radial-gradient(circle at 50% 50%,${bad > .5 ? '#5B1C28' : '#12506A'} 0%,#061722 46%,#01060C 100%)`, transform: `translate(${Math.sin(f * 2.3) * 24 * boom}px,${Math.cos(f * 2.9) * 20 * boom}px) scale(${1 + boom * .08})`}}>
      <Tunnel f={f * (1 + bad * .02)} bad={bad}/>
      <Svg>{hit <= 0 ? <g transform={`translate(960 540) scale(${seal})`}><path d={HEX} fill={N.amber} opacity={.1} transform="scale(1.35)"/><path d={HEX} fill="#0A1C28" stroke={N.amber} strokeWidth={11} strokeLinejoin="round"/>
          <g fill="none" stroke={N.amber} strokeWidth={5} strokeDasharray="40 26" strokeDashoffset={-f * 3} opacity={.6}><path d={HEX} transform="scale(1.18)"/></g>
          <path d="M-72 4l48 50l98 -108" fill="none" stroke={N.amber} strokeWidth={30} strokeLinecap="round" strokeLinejoin="round"/></g>
        : Array.from({length: 60}, (_, i) => {const a = random('p' + i) * 6.283, d = random('q' + i) * 150 + hit * (8 + random('w' + i) * 34), z = 14 + random('e' + i) * 40; return <path key={i} d={`M0 ${-z}L${z * .8} ${z * .5}L${-z * .6} ${z * .7}Z`} transform={`translate(${960 + Math.cos(a) * d} ${540 + Math.sin(a) * d}) rotate(${hit * (random('t' + i) - .5) * 34}) scale(${1 + hit / 22})`} fill={i % 3 ? N.amber : N.red} opacity={Math.max(0, 1 - hit / 30)}/>;})}</Svg>
    </AbsoluteFill>}
    {hit >= 0 && hit < 7 && <AbsoluteFill style={{background: '#FFE3D2', opacity: .55 * (1 - hit / 7)}}/>}
    <Text x={630} y={972} size={74} opacity={k(f, [240, 252], [0, 1])}><span style={{color: N.red}}>Broken inside.</span> Approved.</Text>
  </AbsoluteFill>;
};
