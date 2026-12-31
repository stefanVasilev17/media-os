import React from 'react';
import {AbsoluteFill, Easing, Img, useCurrentFrame} from 'remotion';
import {Beam, Bg, Cam, DIGITS, FONT, k, Lock, N, pop, Ring, Svg, Text} from './shot05Neon';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {shot05Timing} from './shot05Timing';

type Props = {verifiedCues: readonly {beatId: string; startFrame: number; endFrame: number}[]; durationInFrames: number; previousLastFrameDataUri?: string};

/** 17 × 23 = 391 stays on screen as the ruler; one long number winds into a spiral of exactly 617 digits. */
const CX = 1300, CY = 540, R0 = 212, R1 = 490, GOLD = Math.PI * (3 - Math.sqrt(5));
const SEEDS = Array.from({length: 617}, (_, i) => ({r: Math.sqrt(R0 * R0 + (R1 * R1 - R0 * R0) * i / 616), a: i * GOLD, d: DIGITS[i]}));
const out = Easing.out(Easing.cubic);

const Eye: React.FC<{x: number; y: number; s: number; o: number}> = ({x, y, s, o}) => <g transform={`translate(${x} ${y}) scale(${s})`} opacity={o}>
  <path d="M-52 0C-28 -36 28 -36 52 0C28 36 -28 36 -52 0Z" fill="none" stroke={N.cyan} strokeWidth={8} strokeLinejoin="round"/><circle r={14} fill={N.cyan}/></g>;
const Key: React.FC<{x: number; y: number; s: number; o: number; color: string}> = ({x, y, s, o, color}) => <g transform={`translate(${x} ${y}) scale(${s}) rotate(-35)`} opacity={o} fill="none" stroke={color} strokeWidth={13} strokeLinecap="round" strokeLinejoin="round">
  <circle cx={-34} r={25}/><path d="M-8 0H62V22M36 0V17"/></g>;

const Equation: React.FC<{f: number; t: ReturnType<typeof shot05Timing>}> = ({f, t}) => {
  const slots = k(f, [48, 76], [0, 1]), rev = k(f, [t.reverse, t.reverse + 24], [0, 1]) * k(f, [t.modulus - 14, t.modulus], [1, 0]);
  const p17 = pop(f, t.primes), p23 = pop(f, t.primes + 20), eq = k(f, [t.product - 36, t.product - 22], [0, 1]), res = pop(f, t.product);
  const wave = f - t.product;
  return <>
    <Svg>
      <Ring x={430} y={540} r={128} color={N.amber} p={slots} o={Math.min(1, slots * 3)} s={1 + .05 * Math.max(0, 1 - Math.abs(f - t.primes - 4) / 8)}/>
      <Ring x={850} y={540} r={128} color={N.amber} p={slots} o={Math.min(1, slots * 3)} s={1 + .05 * Math.max(0, 1 - Math.abs(f - t.primes - 24) / 8)}/>
      <Ring x={1400} y={540} r={176} color={N.cyan} p={eq} o={eq}/>
      {wave > 0 && wave < 26 && <circle cx={1400} cy={540} r={176 + wave * 17} fill="none" stroke={N.cyan} strokeWidth={6} opacity={.8 * (1 - wave / 26)}/>}
      <Beam d="M1400 738C1400 880 850 900 850 694" color={N.green} p={rev} w={5} pulse={((f - t.reverse) % 34) / 34} opacity={Math.min(1, rev * 3)}/>
      <Beam d="M1400 738C1400 960 430 980 430 694" color={N.green} p={rev} w={5} pulse={((f - t.reverse) % 34) / 34} opacity={Math.min(1, rev * 3)}/>
    </Svg>
    <Text x={640} y={262} size={62} opacity={k(f, [54, 70], [0, 1]) * k(f, [t.product - 40, t.product - 28], [1, 0])} color={N.amber}>Two prime numbers</Text>
    <Text x={430} y={540} size={126} color={N.amber} scale={p17}>17</Text><Text x={850} y={540} size={126} color={N.amber} scale={p23}>23</Text>
    <Text x={640} y={540} size={96} opacity={eq}>×</Text><Text x={1100} y={540} size={96} opacity={eq}>=</Text>
    <Text x={1400} y={540} size={158} color={N.cyan} scale={res}>391</Text>
    <Text x={960} y={262} size={68} color={N.green} opacity={rev}>Small number: easy to reverse</Text>
  </>;
};

export const Shot05GeneratedScene: React.FC<Props> = ({verifiedCues, previousLastFrameDataUri}) => {
  const f = useCurrentFrame(), t = shot05Timing(verifiedCues);
  const shrink = k(f, [t.modulus - 10, t.modulus + 14], [0, 1]), side = k(f, [t.digits - 6, t.digits + 26], [0, 1]);
  const wound = t.digits + 62, count = Math.round(k(f, [t.digits, wound], [1, 617], Easing.inOut(Easing.quad)));
  const search = k(f, [t.search, t.search + 14], [0, 1]), protect = k(f, [t.protect - 8, t.protect + 8], [0, 1]);
  const found = k(f, [t.protect + 34, t.protect + 48], [0, 1]), sweep = (f - t.search) * .058;
  const label = (from: number, to: number) => k(f, [from, from + 12], [0, 1]) * k(f, [to - 12, to], [1, 0]);
  // Equation: full screen, then a small ruler above the tape, then the left column.
  const eqS = 1 - shrink * .55 - side * .06, eqX = side * -640 + 320 * k(f, [t.product - 40, t.product - 18], [1, 0]), eqY = shrink * -330 + side * 20;
  const guess = Math.floor((f - t.search) / 5) % 2;
  return <AbsoluteFill style={{overflow: 'hidden', backgroundColor: '#02080F'}}>
    <ATPremiumTypographyGate/>
    <Bg dx={f * 1.3} dy={side * 90} />
    <AbsoluteFill style={{opacity: found * .5, background: `radial-gradient(ellipse 50% 60% at 40% 42%,${N.red}55 0%,transparent 100%)`}}/>
    <Cam s={k(f, [0, t.modulus], [1.03, 1])}>
      <div style={{opacity: 1 - protect}}><Cam x={eqX} y={eqY} s={eqS}><Equation f={f} t={t}/></Cam></div>
      <Text x={492} y={334} size={40} color={N.cyan} opacity={label(t.digits + 16, t.protect)}>3 digits</Text>

      {f >= t.modulus && <Svg>
        <g opacity={k(f, [t.digits + 4, t.digits + 24], [0, 1])}>
          <circle cx={CX} cy={CY} r={420} fill={N.cyan} opacity={.03}/>
        </g>
        {f > t.search && f < t.protect + 4 && <g opacity={search * (1 - protect)}>{Array.from({length: 16}, (_, i) => {const a = sweep - i * .028; return <line key={i} x1={CX + Math.cos(a) * 200} y1={CY + Math.sin(a) * 200} x2={CX + Math.cos(a) * 505} y2={CY + Math.sin(a) * 505} stroke={N.red} strokeWidth={i ? 13 : 4} opacity={i ? .1 * (1 - i / 16) : .95}/>;})}</g>}
        <g fontFamily={FONT} fontWeight={750} textAnchor="middle" dominantBaseline="central">{SEEDS.map((s, i) => {
          const typed = k(f, [t.modulus + 6 + Math.min(i, 40) * 1.15, t.modulus + 12 + Math.min(i, 40) * 1.15], [0, 1]);
          if (typed <= 0) return null;
          const at = t.digits + i / 617 * 46, p = k(f, [at, at + 16], [0, 1], Easing.inOut(Easing.cubic));
          const tapeX = 170 + i * 62; if (p <= 0 && tapeX > 2000) return null;
          const sx = Math.min(tapeX, 2040), spin = (f - t.digits) * .0017 + (1 - p) * -1.2;
          const x = sx + (CX + Math.cos(s.a + spin) * s.r - sx) * p, y = 540 + (CY + Math.sin(s.a + spin) * s.r - 540) * p;
          // Public: light keeps leaving the centre. Search: only the scanned digits react.
          const open = k(f, [t.open - 10, t.open], [0, 1]) * (1 - search), wave = open * Math.max(0, 1 - Math.abs(s.r - (180 + ((f - t.open + 10) * 8) % 400)) / 60);
          const ang = (((sweep - s.a - spin) % (2 * Math.PI)) + 2 * Math.PI) % (2 * Math.PI), scan = search * (1 - protect) * Math.max(0, 1 - ang / .5);
          const hot = Math.max(wave, scan, 1 - p), size = 78 + (24 - 78) * p + 7 * Math.max(wave, scan) * p;
          return <text key={i} x={x} y={y} fontSize={size} fill={scan > .35 ? '#FFB9B3' : wave > .5 ? '#F4FFFF' : i % 5 === 0 && p > .9 ? N.blue : N.cyan} opacity={typed * (.74 + .26 * hot) * (1 - protect * .35)}>{s.d}</text>;})}</g>
        {/* Drawn over the incoming digits so the counter always stays readable. */}
        <g opacity={k(f, [t.digits + 2, t.digits + 12], [0, 1])}><Ring x={CX} y={CY} r={184} color={search > .5 ? (found > .5 ? N.red : N.amber) : N.cyan} p={search > .5 ? k(f, [t.search + 7, t.search + 26], [0, 1]) : count / 617} w={6}/></g>
        <Eye x={150} y={545} s={1.05} o={label(t.open, t.search)}/>
        <Lock x={CX} y={CY - 26} s={1.02 * pop(f, t.protect - 4)} o={protect} color={found > .5 ? N.red : N.amber} open={found}/>
        <Beam d={`M${CX - 196} ${CY}H512`} color={found > .5 ? N.red : N.amber} p={k(f, [t.protect + 4, t.protect + 26], [0, 1])} w={5} pulse={f > t.protect + 30 ? ((f - t.protect - 30) % 26) / 26 : undefined}/>
        <Ring x={350} y={CY} r={140} color={found > .5 ? N.red : N.amber} s={pop(f, t.protect + 14)}/>
        <Key x={350} y={CY} s={1.15 * pop(f, t.protect + 16)} o={1} color={found > .5 ? N.red : N.amber}/>
      </Svg>}

      <Text x={960} y={395} size={64} opacity={label(t.modulus + 8, t.digits + 10)}>One <span style={{color: N.cyan}}>RSA-2048</span> public number</Text>
      <Text x={CX} y={CY - 20} size={150} opacity={k(f, [t.digits + 6, t.digits + 18], [0, 1]) * (1 - search)}>{count}</Text>
      <Text x={CX} y={CY + 78} size={40} color={N.cyan} opacity={k(f, [t.digits + 14, t.digits + 26], [0, 1]) * (1 - search)}>digits</Text>
      <div style={{opacity: search * k(f, [t.protect - 12, t.protect - 4], [1, 0])}}>
        <Text x={CX} y={CY - 14} size={104} color={N.amber}><span style={{opacity: guess ? 1 : .55}}>?</span><span style={{color: N.white, fontSize: 60, margin: '0 18px'}}>×</span><span style={{opacity: guess ? .55 : 1}}>?</span></Text>
        <Text x={CX} y={CY + 74} size={34} color={N.amber}>prime factors</Text>
      </div>
      <Text x={CX} y={CY + 102} size={34} color={found > .5 ? N.red : N.amber} opacity={protect}>prime factors</Text>

      <div style={{position: 'absolute', left: 92, top: 610, fontFamily: FONT, fontWeight: 800, fontSize: 68, lineHeight: 1.12, letterSpacing: '-.025em', color: N.white, opacity: label(t.open, t.search)}}>Public.<br/><span style={{color: N.cyan}}>Anyone can see it.</span></div>
      <div style={{position: 'absolute', left: 92, top: 500, fontFamily: FONT, fontWeight: 800, fontSize: 68, lineHeight: 1.12, letterSpacing: '-.025em', color: N.white, opacity: label(t.search + 4, t.protect - 2)}}>Which two primes<br/>made it?
        <div style={{color: N.red, fontSize: 46, marginTop: 26, letterSpacing: '-.01em', opacity: k(f, [t.search + 70, t.search + 84], [0, 1], out)}}>Intended to be<br/>extremely difficult</div></div>
      <Text x={350} y={752} size={50} color={found > .5 ? N.red : N.amber} opacity={k(f, [t.protect + 16, t.protect + 28], [0, 1])}>Private key</Text>
      <Text x={350} y={240} size={54} color={N.red} opacity={found}>Factors found?</Text>
      <Text x={350} y={306} size={54} opacity={found}>Key at risk.</Text>
    </Cam>
    {previousLastFrameDataUri && f < 34 && <AbsoluteFill style={{opacity: k(f, [8, 34], [1, 0]), transform: `scale(${k(f, [1, 34], [1, 1.16], Easing.in(Easing.quad))})`}}><Img src={previousLastFrameDataUri} style={{width: '100%', height: '100%'}}/></AbsoluteFill>}
  </AbsoluteFill>;
};
