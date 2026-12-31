import React from 'react';
import {AbsoluteFill, Easing, useCurrentFrame} from 'remotion';
import {Bg, Cam, k, N, pop, Svg, Text} from './neon';
/** E · Off the chart. Relative effort uses the published GNFS growth formula; the axis is linear and deliberately unitless. */
const gnfs = (d: number) => {const ln = d * Math.LN10; return Math.exp(1.923 * Math.cbrt(ln) * Math.cbrt(Math.log(ln)) ** 2);};
const X0 = 400, W = 1090, Y0 = 800, H = 3300;
const px = (d: number) => X0 + W * d / 640, py = (d: number) => Y0 - 14 - H * gnfs(Math.max(3, d)) / gnfs(617);
export const CurveE: React.FC = () => {
  const f = useCurrentFrame();
  const d = f < 130 ? k(f, [78, 130], [3, 440], Easing.inOut(Easing.quad)) : k(f, [130, 215], [440, 617], Easing.bezier(.25, .35, .3, 1));
  const n = 260, pts = Array.from({length: n + 1}, (_, i) => 3 + (d - 3) * i / n), path = 'M' + pts.map(q => px(q).toFixed(1) + ' ' + py(q).toFixed(1)).join('L');
  const hx = px(d), hy = py(d), follow = Math.max(0, 430 - hy);
  const out = k(f, [226, 262], [0, 1]), s = 1 + k(f, [0, 60, 78], [.0, .05, 0]) - out * .745;
  const camY = follow * (1 - out) + out * 372, camX = out * 130;
  const panel = pop(f, 0), hot = k(d, [440, 560], [0, 1]), col = hot > .5 ? N.red : N.green;
  return <AbsoluteFill><Bg dy={follow * (1 - out)} tint={hot > .5 ? '#2A2A3C' : '#12394A'}/>
    {/* Light streaks sell the climb while the panel is out of view. */}
    <Svg>{Array.from({length: 26}, (_, i) => {const v = Math.min(1, k(f, [160, 172], [0, 1]) * k(f, [205, 222], [1, 0])); const len = 60 + (i * 37) % 170;
      return <line key={i} x1={(i * 173 + 60) % 1920} x2={(i * 173 + 60) % 1920} y1={((i * 271 + follow * 1.1) % 1400) - 200} y2={((i * 271 + follow * 1.1) % 1400) - 200 + len} stroke={i % 3 ? '#8FE7F2' : N.red} strokeWidth={3} strokeLinecap="round" opacity={v * .3}/>;})}</Svg>
    <Cam x={camX} y={camY} s={s}>
      <div style={{position: 'absolute', left: 290, top: 270, width: 1330, height: 640, borderRadius: 34, border: '2px solid rgba(130,220,235,.32)', background: 'linear-gradient(160deg,rgba(14,46,62,.78),rgba(4,16,26,.88))', boxShadow: '0 40px 120px rgba(0,0,0,.55),0 0 60px rgba(60,200,220,.09)', opacity: Math.min(1, panel), transform: `perspective(1800px) rotateX(${(1 - panel) * 24}deg)`}}/>
      <Svg>
        {Array.from({length: 5}, (_, r) => Array.from({length: 19}, (_, c) => <circle key={r + '-' + c} cx={X0 + c * 60} cy={Y0 - 80 - r * 84} r={2.2} fill="#8ADDEB" opacity={.22}/>))}
        <line x1={X0} x2={X0 + W + 70} y1={Y0} y2={Y0} stroke="#A9CFDA" strokeWidth={3} opacity={k(f, [8, 22], [0, 1])}/>
        {[[24, .1], [12, .22], [6, 1]].map(([w, o]) => <path key={w} d={path} fill="none" stroke={w === 6 && hot > .5 ? '#FF9A8F' : col} strokeWidth={w / Math.max(.4, s)} strokeOpacity={o} strokeLinecap="round" strokeLinejoin="round"/>)}
        {f > 26 && f < 78 && <circle cx={px(3)} cy={py(3)} r={14 + ((f - 26) % 26) * 2.6} fill="none" stroke={N.green} strokeWidth={4} opacity={1 - ((f - 26) % 26) / 26}/>}
        {f > 20 && <><circle cx={hx} cy={hy} r={34 / s} fill={col} opacity={.18}/><circle cx={hx} cy={hy} r={13 / s} fill="#fff"/></>}
      </Svg>
      <Text x={530} y={340} size={38} color={N.muted} glow={0} weight={700} opacity={k(f, [10, 24], [0, 1])}>Effort to find the factors</Text>
      <Text x={1490} y={852} size={34} color={N.muted} glow={0} weight={700} opacity={k(f, [10, 24], [0, 1]) * k(f, [138, 150], [1, 0])}>digits</Text>
      <Text x={px(3) + 14} y={852} size={40} color={N.green} opacity={k(f, [24, 34], [0, 1])}>3</Text>
      <Text x={px(617)} y={852} size={48} color={N.red} opacity={k(f, [150, 170], [0, 1])}>617</Text>
      <Text x={690} y={600} size={84} color={N.cyan} scale={pop(f, 28)} opacity={k(f, [76, 88], [1, 0])}>391 <span style={{color: N.muted}}>=</span> <span style={{color: N.amber}}>17 × 23</span></Text>
      <Text x={650} y={690} size={40} color={N.green} opacity={k(f, [44, 54], [0, 1]) * k(f, [76, 88], [1, 0])}>Easy</Text>
    </Cam>
    {f > 90 && <Text x={960 - out * 440} y={150 + out * 250} size={132} scale={1 + out * .25} opacity={k(f, [92, 104], [0, 1])} color={hot > .5 ? N.white : N.cyan}>{Math.round(d)}<span style={{fontSize: 56, marginLeft: 18, color: N.cyan, letterSpacing: 0}}>digits</span></Text>}
    <Text x={520} y={545} size={76} color={N.red} opacity={k(f, [250, 268], [0, 1])}>Off the chart</Text>
  </AbsoluteFill>;
};
