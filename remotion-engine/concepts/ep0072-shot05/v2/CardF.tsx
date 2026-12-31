import React from 'react';
import {AbsoluteFill, Easing, useCurrentFrame} from 'remotion';
import {DIGITS} from '../kit';
import {Beam, Bg, Cam, FONT, k, Lock, N, pop, Ring, Svg, Text} from './neon';
/** F · Everyone gets the number. Nobody gets the factors. */
const glass = 'linear-gradient(155deg,#17506B 0%,#0B2A40 55%,#071C2C 100%)';
const Shell: React.FC<{x: number; y: number; w: number; h: number; s: number; r: number; on: number; children?: React.ReactNode}> = ({x, y, w, h, s, r, on, children}) =>
  <div style={{position: 'absolute', left: x - w / 2, top: y - h / 2, width: w, height: h, borderRadius: r, transform: `scale(${s})`, background: glass, border: '3px solid #7FE9F2', boxSizing: 'border-box', overflow: 'hidden',
    boxShadow: `0 0 ${22 + on * 46}px rgba(80,235,245,${.2 + on * .45}),0 30px 60px rgba(0,0,0,.5)`}}>{children}</div>;
const Feed: React.FC<{w: number; rows: number; per: number; size: number; f: number; on: number; top: number}> = ({w, rows, per, size, f, on, top}) =>
  <div style={{position: 'absolute', top, left: 0, width: w - 6, fontFamily: FONT, fontWeight: 750, fontSize: size, lineHeight: 1.45, color: N.cyan, textAlign: 'center', letterSpacing: '.09em', opacity: on, fontVariantNumeric: 'tabular-nums'}}>
    {Array.from({length: rows}, (_, r) => {const i = (Math.floor(f / 3) + r) * per % 600; return <div key={r} style={{opacity: .55 + .45 * (r / rows)}}>{DIGITS.slice(i, i + per)}</div>;})}</div>;
const LINES = ['M770 470C640 400 560 330 442 330', 'M1150 470C1290 400 1370 330 1470 330', 'M960 640C960 720 960 740 960 800'];
export const CardF: React.FC = () => {
  const f = useCurrentFrame();
  const join = k(f, [30, 48], [0, 1], Easing.in(Easing.cubic)), gone = k(f, [80, 92], [1, 0]);
  const card = pop(f, 86), send = (i: number) => k(f, [116 + i * 9, 140 + i * 9], [0, 1]), on = (i: number) => k(f, [138 + i * 9, 150 + i * 9], [0, 1]);
  const zoom = k(f, [206, 236], [0, 1]), attack = k(f, [240, 254], [0, 1], Easing.in(Easing.quad)), hit = f - 254, s = 1 + zoom * .85;
  const dim = 1 - zoom * .75, tilt = Math.sin(f / 28) * 5;
  return <AbsoluteFill><Bg dx={zoom * 60 + f}/>
    {f < 94 && <div style={{opacity: gone}}>
      <Svg>{f >= 48 && <circle cx={960} cy={540} r={(f - 48) * 38} fill="none" stroke={N.cyan} strokeWidth={6} opacity={Math.max(0, .8 - (f - 48) / 24)}/>}</Svg>
      {f < 48 ? <><Text x={660 + join * 260} y={540} size={220} color={N.amber} scale={pop(f, 0)}>17</Text><Text x={960} y={540} size={120} scale={pop(f, 7)} opacity={1 - join}>×</Text><Text x={1260 - join * 260} y={540} size={220} color={N.amber} scale={pop(f, 10)}>23</Text></>
        : <><Text x={960} y={540} size={300} color={N.cyan} scale={.6 + .4 * pop(f, 48)}>391</Text><Text x={960} y={760} size={50} color={N.cyan} opacity={k(f, [56, 66], [0, 1])}>3 digits</Text></>}
    </div>}
    {f >= 84 && <Cam s={s} x={0} y={zoom * 30}>
      <Svg><g opacity={dim}>{LINES.map((d, i) => <Beam key={i} d={d} opacity={i === 2 ? 1 - zoom : 1} color={N.cyan} p={send(i)} pulse={f > 140 + i * 9 ? ((f - 140 - i * 9) % 30) / 30 : undefined}/>)}</g></Svg>
      <div style={{opacity: dim}}>
        <Shell x={350} y={400} w={180} h={350} r={30} s={pop(f, 104)} on={on(0)}><div style={{width: 54, height: 13, borderRadius: 9, background: '#031019', margin: '14px auto'}}/><Feed w={180} rows={8} per={7} size={21} f={f} on={on(0)} top={52}/></Shell>
        <Shell x={1585} y={385} w={230} h={320} r={26} s={pop(f, 109)} on={on(1)}><div style={{margin: 16, height: 128, borderRadius: 12, background: '#04141F'}}/><Feed w={230} rows={3} per={9} size={21} f={f + 9} on={on(1)} top={34}/>
          <div style={{display: 'grid', gridTemplateColumns: 'repeat(3,1fr)', gap: 10, padding: '4px 22px'}}>{Array.from({length: 9}, (_, i) => <div key={i} style={{height: 28, borderRadius: 7, background: i === 8 ? N.green : '#2B6880'}}/>)}</div></Shell>
        <Shell x={960} y={890} w={560} h={150} r={22} s={pop(f, 114)} on={on(2)}><Feed w={560} rows={3} per={24} size={24} f={f + 17} on={on(2)} top={20}/>{[0, 1, 2].map(i => <div key={i} style={{position: 'absolute', right: 20, top: 34 + i * 34, width: 11, height: 11, borderRadius: 9, background: N.green, boxShadow: `0 0 12px ${N.green}`, opacity: (Math.floor(f / 5) + i) % 3 ? 1 : .35}}/>)}</Shell>
      </div>
      <div style={{position: 'absolute', left: 740, top: 332, width: 440, height: 278, borderRadius: 26, transform: `perspective(1200px) rotateY(${tilt * (1 - zoom)}deg) rotateX(${(1 - card) * 50 + 4}deg) scale(${card})`, background: 'linear-gradient(125deg,#1D7A97 0%,#0F3F63 48%,#0A2747 100%)', border: '2px solid #8CF3FA', boxShadow: '0 0 60px rgba(70,225,240,.35),0 40px 80px rgba(0,0,0,.55)', opacity: 1}}>
        <svg width={440} height={278}><path d="M250 278C290 150 360 90 440 70V278Z" fill="#fff" opacity={.05}/>
          <g stroke="#DDF9FC" strokeWidth={5} fill="none" strokeLinecap="round" opacity={(1 - zoom)}>{[0, 1, 2].map(i => <path key={i} d={`M${362 + i * 13} ${50 - i * 6}q${11 + i * 4} ${16 + i * 6} 0 ${32 + i * 12}`}/>)}</g>
          <g opacity={1 - zoom}><rect x={42} y={92} width={82} height={62} rx={11} fill="#F0CE86"/><path d="M42 112h26v22H42M124 112H98v22h26M68 92v62M98 92v62" stroke="#8E6A2B" strokeWidth={2.5} fill="none"/></g></svg>
      </div>
      <Svg>
        <Ring x={960} y={470} r={98} color={N.amber} s={zoom * (1 + (hit > 0 ? .07 * Math.exp(-hit / 6) * Math.cos(hit * .9) : 0))} fill="#0A1822" w={4}/>
        <Lock x={960} y={456} s={.62 * zoom} o={zoom}/>
        {attack > 0 && <Beam d="M560 330C680 330 760 410 858 452" color={N.red} p={attack} w={3.5} opacity={k(hit, [6, 26], [1, .25])}/>}
        {hit > 0 && hit < 26 && Array.from({length: 13}, (_, i) => {const a = Math.PI + .4 + (i / 12 - .5) * 2.5, r = 14 + hit * (4 + i % 4 * 1.7); return <line key={i} x1={862 + Math.cos(a) * r} y1={452 + Math.sin(a) * r} x2={862 + Math.cos(a) * (r + 13)} y2={452 + Math.sin(a) * (r + 13)} stroke={i % 3 ? N.red : '#fff'} strokeWidth={3.5} strokeLinecap="round" opacity={1 - hit / 26}/>;})}
      </Svg>
    </Cam>}
    <Text x={960} y={120} size={92} opacity={k(f, [150, 162], [0, 1]) * k(f, [204, 214], [1, 0])}><span style={{color: N.cyan}}>617 digits.</span> Public.</Text>
    <Text x={960} y={910} size={76} color={N.amber} opacity={k(f, [258, 270], [0, 1])}>The factors stay secret</Text>
  </AbsoluteFill>;
};
