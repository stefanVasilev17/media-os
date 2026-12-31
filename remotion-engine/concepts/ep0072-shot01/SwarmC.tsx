import React, {useLayoutEffect, useMemo, useRef} from 'react';
import {AbsoluteFill, Easing, random, useCurrentFrame} from 'remotion';
import {Bg, k, N, pop, Text} from '../ep0072-shot05/v2/neon';
import {LAND} from './land';
/** C · A Visa card made of payments breaks apart and becomes the whole world, still approving. */
const COUNT = 9000;
/** Points sampled from a drawn card so the outline, chip and wordmark stay readable. */
const cardPoints = () => {
  const c = document.createElement('canvas'); c.width = 860; c.height = 542; const g = c.getContext('2d')!;
  g.strokeStyle = g.fillStyle = '#fff'; g.lineWidth = 9; g.beginPath(); g.roundRect(6, 6, 848, 530, 44); g.stroke();
  g.font = 'italic 800 190px "Manrope Variable",sans-serif'; g.textAlign = 'right'; g.fillText('VISA', 806, 486);
  g.fillRect(64, 150, 150, 116); g.save(); g.globalCompositeOperation = 'destination-out'; g.lineWidth = 7; g.stroke(new Path2D('M64 190h46v36H64M214 190h-46v36h46M110 150v116M168 150v116')); g.restore(); g.lineWidth = 11; g.lineCap = 'round';
  [0, 1, 2].forEach(i => {g.beginPath(); g.arc(222 + i * 6, 208, 40 + i * 30, -.62, .62); g.stroke();});
  const d = g.getImageData(0, 0, 860, 542).data, hits: number[][] = [];
  for (let y = 0; y < 542; y += 3) for (let x = 0; x < 860; x += 3) if (d[(y * 860 + x) * 4 + 3] > 120) hits.push([x - 430, y - 271, x > 60 && x < 218 && y > 146 && y < 270 ? 1 : 0]);
  return Array.from({length: COUNT}, (_, i) => i < COUNT * .84 ? hits[Math.floor(random('h' + i) * hits.length)] : [(random('u' + i) - .5) * 840, (random('n' + i) - .5) * 522, 2]);
};
export const SwarmC: React.FC = () => {
  const f = useCurrentFrame(), ref = useRef<HTMLCanvasElement>(null);
  const pts = useMemo(cardPoints, []), rnd = useMemo(() => Array.from({length: COUNT}, (_, i) => [random('a' + i) * 6.283, random('b' + i), random('c' + i), random('d' + i)]), []);
  const hit = f - 108, wave = f - 206;
  useLayoutEffect(() => {
    const g = ref.current!.getContext('2d')!; g.clearRect(0, 0, 1920, 1080); g.globalCompositeOperation = 'lighter';
    const ry = Math.sin(f / 34 - .7) * .5, cs = k(f, [0, 104], [1.75, 1.5]), rot = -.35 + (f - 130) * .0065, R = 455 + k(f, [180, 300], [0, 26]), tilt = .42;
    for (let i = 0; i < COUNT; i++) {
      const p = pts[i], r = rnd[i], sh = Math.sin(f / 9 + r[0]) * 2.2;
      const X = p[0] * cs, zc = X * Math.sin(ry), pc = 1700 / (1700 + zc);
      let x = 960 + X * Math.cos(ry) * pc + sh, y = 540 + p[1] * cs * pc + Math.cos(f / 11 + r[0]) * 2.2, a = p[2] === 2 ? .35 : .85, col = p[2] === 1 ? N.amber : p[2] === 2 ? '#2E9DB5' : N.cyan, z = p[2] === 2 ? 1.8 : 2.7;
      const early = k(f, [20 + r[1] * 80, 34 + r[1] * 80], [0, 1]); if (p[0] > 380 && hit < 0) {x += early * r[2] * 90; y -= early * r[3] * 60; a *= 1 - early * .5;}
      if (hit > 0) {
        const b = 1 - Math.exp(-hit / 11), ex = x + Math.cos(r[0]) * b * (180 + r[1] * 900), ey = y + Math.sin(r[0]) * b * (120 + r[2] * 620);
        const m = k(f, [126 + r[3] * 22, 160 + r[3] * 26], [0, 1]), land = i * 2 % LAND.length, sea = i >= LAND.length / 2;
        const lon = (sea ? r[1] * 360 - 180 : LAND[land] / 10) * Math.PI / 180 + rot, lat = (sea ? Math.asin(r[2] * 2 - 1) * 180 / Math.PI : LAND[land + 1] / 10) * Math.PI / 180;
        const gx = Math.cos(lat) * Math.sin(lon), gy0 = Math.sin(lat), gz0 = Math.cos(lat) * Math.cos(lon), gy = gy0 * Math.cos(tilt) - gz0 * Math.sin(tilt), gz = gy0 * Math.sin(tilt) + gz0 * Math.cos(tilt);
        x = ex + (960 + gx * R - ex) * m; y = ey + (560 - gy * R - ey) * m;
        const front = gz > 0 ? .35 + gz * .65 : .06, dist = Math.acos(Math.max(-1, Math.min(1, gz))), lit = wave > 0 && dist < wave * .075, edge = wave > 0 ? Math.exp(-Math.pow((dist - wave * .075) * 7, 2)) : 0;
        const blink = !sea && (Math.floor(f / 5) * 37 + i * 101) % 97 < 3 ? 1 : 0;
        a = a + ((sea ? .13 : .95) * front - a) * m; col = m < .5 ? (r[2] > .45 ? N.red : N.amber) : lit ? N.green : N.cyan; z = 2.4 + m * (sea ? -1.3 : .2) + edge * 3 + (gz > 0 ? blink * 3.4 : 0); if (edge > .4) col = '#EFFFF6';
      }
      g.globalAlpha = a; g.fillStyle = col; if (z < 3.2) g.fillRect(x - z, y - z, z * 2, z * 2); else {g.beginPath(); g.arc(x, y, z, 0, 6.284); g.fill();}
      if (z > 3.2) {g.globalAlpha = a * .16; g.beginPath(); g.arc(x, y, z * 3, 0, 6.284); g.fill();}
    }
    g.globalCompositeOperation = 'source-over'; g.globalAlpha = 1;
  }, [f]);
  const ok = pop(f, 206), boom = hit > 0 ? Math.exp(-hit / 7) : 0;
  return <AbsoluteFill><Bg dx={f} tint={wave > 0 ? '#0F4A3C' : '#12394A'}/>
    <AbsoluteFill style={{background: `radial-gradient(circle at 50% 52%,rgba(60,210,235,${.2 * k(f, [140, 175], [0, 1])}) 0%,transparent 34%)`}}/>
    <canvas ref={ref} width={1920} height={1080} style={{transform: `translate(${Math.sin(f * 2.3) * 22 * boom}px,${Math.cos(f * 2.9) * 18 * boom}px)`}}/>
    {hit >= 0 && hit < 7 && <AbsoluteFill style={{background: '#FFE3D2', opacity: .5 * (1 - hit / 7)}}/>}
    {wave >= 0 && <><AbsoluteFill style={{background: 'radial-gradient(ellipse 46% 17% at 50% 52%,rgba(1,14,14,.84) 0%,rgba(1,14,14,.6) 55%,transparent 100%)', opacity: Math.min(1, ok)}}/><Text x={960} y={560} size={210} color={N.green} scale={ok}>APPROVED</Text></>}
  </AbsoluteFill>;
};
