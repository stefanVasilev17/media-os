import React from 'react';
import {AbsoluteFill, Easing, interpolate, random, spring, useCurrentFrame} from 'remotion';
import '@fontsource-variable/manrope';

// Illustrative 2048-bit product made only for this drawing. Its factors were discarded; it is nobody's key.
export const DIGITS = '24507545868965311602594253462503305090425922631785474443311869697093775203576882370412826155100963593535988597374775548829185612768743267472624742259979966931408191499249532517466810886858726811115980214234503879342036095592667564631820366517374157859435161538603871049011062955456898674812953737475628244734843068957046164067767977259049872696949231801775882863639937395142549949010948389188892379227417233859745721566412429748239525249527517030192070962456252325614171774828451650272631930536195403152534091250669481720053774778159752459344559776798411786562819156014441695952344717491133472865755915435954378641879';
export const FONT = '"Manrope Variable"';
export const N = {cyan: '#5DF0F2', blue: '#5AA9FF', amber: '#FFC24D', green: '#5CF2A0', red: '#FF7A72', white: '#F6FBFF', muted: '#8FB0BF'};
/** Eased, clamped keyframes. */
export const k = (f: number, i: number[], o: number[], e = Easing.inOut(Easing.cubic)) =>
  interpolate(f, i, o, {extrapolateLeft: 'clamp', extrapolateRight: 'clamp', easing: e});
export const pop = (f: number, at: number) => spring({frame: f - at, fps: 30, config: {damping: 13, stiffness: 150, mass: .7}});

export const Bg: React.FC<{dx?: number; dy?: number; tint?: string}> = ({dx = 0, dy = 0, tint = '#12394A'}) => {
  const f = useCurrentFrame();
  return <AbsoluteFill style={{background: `radial-gradient(ellipse 62% 78% at 50% 26%,${tint} 0%,#0A2030 42%,#050F19 78%,#02080F 100%)`}}>
    <svg width={1920} height={1080}>
      {Array.from({length: 11}, (_, i) => <line key={'v' + i} x1={((i * 240 + dx * .3) % 2640 + 2640) % 2640 - 240} x2={((i * 240 + dx * .3) % 2640 + 2640) % 2640 - 240} y1={0} y2={1080} stroke="#7FD6E6" strokeOpacity={.075}/>)}
      {Array.from({length: 7}, (_, i) => <line key={'h' + i} y1={((i * 200 + dy * .3) % 1400 + 1400) % 1400 - 160} y2={((i * 200 + dy * .3) % 1400 + 1400) % 1400 - 160} x1={0} x2={1920} stroke="#7FD6E6" strokeOpacity={.075}/>)}
      {Array.from({length: 90}, (_, i) => {
        const z = .3 + random('z' + i) * .9;
        const y = ((random('y' + i) * 1120 - f * .35 * z + dy * .5 * z) % 1120 + 1120) % 1120 - 20;
        const x = ((random('x' + i) * 1960 + dx * .5 * z) % 1960 + 1960) % 1960 - 20;
        return <circle key={i} cx={x} cy={y} r={z * 1.7} fill="#BDEBF3" opacity={.1 + .22 * random('o' + i)}/>;})}
    </svg>
    <AbsoluteFill style={{background: 'radial-gradient(ellipse at 50% 50%,transparent 55%,rgba(0,4,9,.6) 100%)'}}/>
  </AbsoluteFill>;
};
export const Text: React.FC<{x: number; y: number; size: number; color?: string; weight?: number; opacity?: number; scale?: number; glow?: number; children: React.ReactNode}> =
  ({x, y, size, color = N.white, weight = 800, opacity = 1, scale = 1, glow = 1, children}) =>
    <div style={{position: 'absolute', left: x, top: y, transform: `translate(-50%,-50%) scale(${scale})`, fontFamily: FONT, fontSize: size, fontWeight: weight, color, opacity,
      whiteSpace: 'nowrap', letterSpacing: size > 60 ? '-.03em' : '-.01em', lineHeight: 1, fontVariantNumeric: 'tabular-nums',
      textShadow: `0 0 ${size * .16}px ${color}${glow > .5 ? '88' : '33'},0 0 ${size * .5}px ${color}44`}}>{children}</div>;
/** Neon stroke that draws itself, with an optional light travelling along it. */
export const Beam: React.FC<{d: string; color: string; p: number; w?: number; pulse?: number; opacity?: number; dash?: boolean}> = ({d, color, p, w = 4, pulse, opacity = 1}) =>
  p <= 0 ? null : <g fill="none" strokeLinecap="round" opacity={opacity}>
    {[[w * 7, .07], [w * 3.4, .16], [w, 1]].map(([sw, o]) => <path key={sw} d={d} pathLength={1} stroke={color} strokeWidth={sw} strokeOpacity={o} strokeDasharray="1 2" strokeDashoffset={1 - p}/>)}
    {pulse !== undefined && pulse > 0 && pulse < 1 && <>
      <path d={d} pathLength={1} stroke={color} strokeWidth={w * 5} strokeOpacity={.35} strokeDasharray=".09 3" strokeDashoffset={-pulse * .91}/>
      <path d={d} pathLength={1} stroke="#fff" strokeWidth={w * 1.8} strokeDasharray=".07 3" strokeDashoffset={-pulse * .92}/></>}
  </g>;
export const Ring: React.FC<{x: number; y: number; r: number; color: string; s?: number; o?: number; p?: number; w?: number; fill?: string}> = ({x, y, r, color, s = 1, o = 1, p = 1, w = 5, fill = '#061824'}) =>
  <g transform={`translate(${x} ${y}) scale(${s}) rotate(-90)`} opacity={o}>
    <circle r={r * 1.55} fill={color} opacity={.05}/><circle r={r * 1.25} fill={color} opacity={.07}/><circle r={r} fill={fill}/>
    {[[w * 5, .12], [w * 2.4, .22], [w, 1]].map(([sw, so]) => <circle key={sw} r={r} fill="none" stroke={color} strokeWidth={sw} strokeOpacity={so} strokeLinecap="round" pathLength={1} strokeDasharray="1 2" strokeDashoffset={1 - p}/>)}
  </g>;
export const Lock: React.FC<{x: number; y: number; s: number; o?: number; color?: string; open?: number}> = ({x, y, s, o = 1, color = N.amber, open = 0}) =>
  <g transform={`translate(${x} ${y}) scale(${s})`} opacity={o}>
    <circle r={120} fill={color} opacity={.07}/>
    <path d={`M-32 -8V${-42 - open * 16}a32 32 0 0 1 64 0V${-8 - open * 22}`} fill="none" stroke={color} strokeWidth={13} strokeLinecap="round"/>
    <rect x={-52} y={-10} width={104} height={82} rx={18} fill={color}/><circle cy={24} r={10} fill="#1C1202"/><rect x={-4.5} y={26} width={9} height={24} rx={4.5} fill="#1C1202"/>
  </g>;
export const Svg: React.FC<{children: React.ReactNode}> = ({children}) => <svg width={1920} height={1080} style={{position: 'absolute', inset: 0, overflow: 'visible'}}>{children}</svg>;
export const Cam: React.FC<{x?: number; y?: number; s?: number; children: React.ReactNode}> = ({x = 0, y = 0, s = 1, children}) =>
  <AbsoluteFill style={{transform: `translate(${x}px,${y}px) scale(${s})`}}>{children}</AbsoluteFill>;
