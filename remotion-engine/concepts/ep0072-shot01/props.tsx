import React from 'react';
import {FONT, N} from '../ep0072-shot05/v2/neon';
/** Illustrative card and terminal. VISA is plain typography, not imported brand art. */
export const CW = 860, CH = 542;
const Face: React.FC<{sheen: number}> = ({sheen}) => <div style={{position: 'absolute', inset: 0, borderRadius: 44, overflow: 'hidden', background: 'linear-gradient(128deg,#2590B4 0%,#134C78 44%,#0A2549 100%)', border: '3px solid #9AF3FB', boxSizing: 'border-box'}}>
  <svg width={CW} height={CH} style={{position: 'absolute', inset: -3}}>
    <g fill="none" stroke="#8FF0FA" strokeOpacity={.13} strokeWidth={2}>{Array.from({length: 13}, (_, i) => <circle key={i} cx={760} cy={560} r={90 + i * 58}/>)}</g>
    <rect x={64} y={176} width={138} height={106} rx={20} fill="#F2CF86"/>
    <path d="M64 212h42v34H64M202 212h-42v34h42M106 176v106M160 176v106M106 229h54" stroke="#8A6526" strokeWidth={4} fill="none"/>
    <g stroke="#E4FBFE" strokeWidth={9} fill="none" strokeLinecap="round">{[0, 1, 2].map(i => <path key={i} d={`M${236 + i * 24} ${206 - i * 11}q${17 + i * 6} ${23 + i * 11} 0 ${46 + i * 22}`}/>)}</g>
    <g fill="#D9F6FB">{Array.from({length: 12}, (_, i) => <circle key={i} cx={76 + i * 25 + Math.floor(i / 4) * 26} cy={366} r={7}/>)}</g>
    <text x={440} y={379} fontFamily={FONT} fontWeight={700} fontSize={40} fill="#E8FBFE" letterSpacing={3}>8241</text>
    <text x={796} y={494} textAnchor="end" fontFamily={FONT} fontWeight={850} fontStyle="italic" fontSize={112} fill="#fff" letterSpacing={-3}>VISA</text>
  </svg>
  <div style={{position: 'absolute', top: -200, left: -400 + sheen * 1700, width: 190, height: 1000, transform: 'rotate(24deg)', background: 'linear-gradient(90deg,transparent,rgba(255,255,255,.26),transparent)'}}/>
</div>;
const CRACK = [[500, 0], [462, 84], [520, 150], [446, 236], [498, 306], [420, 384], [462, 452], [404, 542]];
const line = CRACK.map(p => p.join(' ')).join('L');
const BR = ['M520 150L640 118L706 160', 'M446 236L330 250L262 214', 'M498 306L618 344L690 318L760 362', 'M420 384L306 420L250 494', 'M640 118L664 44'];
const poly = (side: number) => `polygon(${[[side ? 860 : 0, 0], ...CRACK, [side ? 860 : 0, 542]].map(p => `${p[0]}px ${p[1]}px`).join(',')})`;
/** crack 0..1 draws the fracture, gap in px separates the halves. */
export const Card: React.FC<{x: number; y: number; s: number; rx?: number; ry?: number; rz?: number; crack?: number; gap?: number; sheen?: number; hot?: string; glow?: number}> =
  ({x, y, s, rx = 0, ry = 0, rz = 0, crack = 0, gap = 0, sheen = -1, hot = N.red, glow = 1}) =>
    <div style={{position: 'absolute', left: x - CW / 2, top: y - CH / 2, width: CW, height: CH, transform: `perspective(1900px) scale(${s}) rotateX(${rx}deg) rotateY(${ry}deg) rotateZ(${rz}deg)`, filter: glow <= 0 ? undefined : `drop-shadow(0 0 34px rgba(70,225,240,${.35 * glow})) drop-shadow(0 46px 50px rgba(0,0,0,.55))`}}>
      {gap <= 0 ? <Face sheen={sheen}/> : [0, 1].map(i => <div key={i} style={{position: 'absolute', inset: 0, clipPath: poly(i), transform: `translate(${(i ? 1 : -1) * gap}px,${(i ? -.35 : .35) * gap}px) rotate(${(i ? 1 : -1) * gap * .05}deg)`}}><Face sheen={sheen}/></div>)}
      {crack > 0 && <svg width={CW} height={CH} style={{position: 'absolute', inset: 0, overflow: 'visible'}}><g fill="none" strokeLinejoin="round" strokeLinecap="round">
        {[[46, .1], [22, .24], [9, .9]].map(([w, o]) => <path key={w} d={'M' + line} pathLength={1} stroke={hot} strokeWidth={w + gap * .7} strokeOpacity={o} strokeDasharray="1 2" strokeDashoffset={1 - Math.min(1, crack * 1.6)}/>)}
        <path d={'M' + line} pathLength={1} stroke="#FFF1DF" strokeWidth={3 + gap * .22} strokeDasharray="1 2" strokeDashoffset={1 - Math.min(1, crack * 1.6)}/>
        {BR.map((d, i) => <g key={i}>{[[14, .22], [4, 1]].map(([w, o]) => <path key={w} d={d} pathLength={1} stroke={hot} strokeWidth={w} strokeOpacity={o} strokeDasharray="1 2" strokeDashoffset={1 - Math.max(0, Math.min(1, crack * 2 - .7 - i * .06))}/>)}</g>)}
      </g></svg>}
    </div>;
export const Terminal: React.FC<{x: number; y: number; s: number; ry?: number; ok: number; f: number; wait?: number}> = ({x, y, s, ry = 0, ok, f, wait = 1}) =>
  <div style={{position: 'absolute', left: x - 235, top: y - 400, width: 470, height: 800, borderRadius: 64, boxSizing: 'border-box', padding: 34, background: 'linear-gradient(150deg,#24617C 0%,#0E3048 48%,#07192A 100%)', border: `3px solid ${ok > .3 ? N.green : '#7FE9F2'}`,
    transform: `perspective(1900px) scale(${s}) rotateY(${ry}deg)`, boxShadow: `0 0 ${50 + ok * 90}px ${ok > .3 ? 'rgba(92,242,160,.5)' : 'rgba(80,235,245,.28)'},0 50px 80px rgba(0,0,0,.55)`}}>
    <div style={{height: 330, borderRadius: 34, background: ok > 0 ? `radial-gradient(circle at 50% 45%,#0E7A4C,#053322 80%)` : '#04131E', border: '2px solid #2F7690', position: 'relative', overflow: 'hidden', fontFamily: FONT, color: '#fff', textAlign: 'center'}}>
      {ok <= 0 ? <svg width={396} height={326}><g transform="translate(168 163)" stroke={N.cyan} strokeWidth={14} fill="none" strokeLinecap="round">{[0, 1, 2].map(i => <path key={i} opacity={wait * (.35 + .65 * Math.max(0, Math.sin(f / 5 - i)))} d={`M${i * 34 - 10} ${-30 - i * 22}q${26 + i * 10} ${30 + i * 22} 0 ${60 + i * 44}`}/>)}</g></svg>
        : <><svg width={396} height={210}><circle cx={198} cy={118} r={74 * ok} fill={N.green}/><path d="M162 120l26 27l48-54" pathLength={1} fill="none" stroke="#04351F" strokeWidth={17} strokeLinecap="round" strokeLinejoin="round" strokeDasharray="1 2" strokeDashoffset={1 - Math.min(1, ok)}/></svg>
          <div style={{fontWeight: 850, fontSize: 57, letterSpacing: '-.01em', transform: `scale(${ok})`}}>APPROVED</div></>}
    </div>
    <div style={{display: 'grid', gridTemplateColumns: 'repeat(3,1fr)', gap: 20, marginTop: 34}}>{Array.from({length: 12}, (_, i) => <div key={i} style={{height: 66, borderRadius: 18, background: i === 9 ? '#B4514D' : i === 11 ? '#2FA872' : '#2C6C87', boxShadow: 'inset 0 3px 0 rgba(255,255,255,.14)'}}/>)}</div>
  </div>;
