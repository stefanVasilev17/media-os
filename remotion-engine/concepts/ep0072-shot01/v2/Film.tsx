import React, {useCallback, useEffect, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, continueRender, delayRender, useCurrentFrame, useVideoConfig} from 'remotion';
import * as T from 'three';
import '@fontsource-variable/manrope';
import {makeCafe} from './cafe';
import {ss} from './kit';
import {Look, Post} from './post';
import {makeCity, makeGlobe, makeKeys, makeTunnel} from './worlds';
const FONT = '"Manrope Variable"', cache = <X,>(make: () => X) => {let v: X | undefined; return () => v ??= make();};
/** Full SHOT01 in one 3D world. Timing is estimated until the real voice Take exists. */
export const Film: React.FC = () => {
  const f = useCurrentFrame(), {width, height} = useVideoConfig(), ref = useRef<HTMLCanvasElement>(null), eng = useRef<ReturnType<typeof build> | null>(null), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('fonts'));
  const build = useCallback((c: HTMLCanvasElement) => {
    const r = new T.WebGLRenderer({canvas: c, preserveDrawingBuffer: true, antialias: false, powerPreference: 'high-performance'}); r.setPixelRatio(1); r.setSize(width, height, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap; r.setClearColor('#000');
    return {r, post: new Post(r, width, height), cam: new T.PerspectiveCamera(35, width / height, .1, 400), cafe: cache(() => makeCafe(r)), city: cache(() => makeCity(r)), globe: cache(() => makeGlobe(r)), keys: cache(() => makeKeys(r)), tunnel: cache(makeTunnel)};
  }, [width, height]);
  useEffect(() => {Promise.all(['850', 'italic 850', '700', '800', '600'].map(w => document.fonts.load(`${w} 60px ${FONT}`, 'VISA0123'))).then(() => {setReady(true); continueRender(hold);});}, [hold]);
  useLayoutEffect(() => {
    if (!ready || !ref.current) return; const e = eng.current ??= build(ref.current), look: Look = {focus: 14, aperture: 14, bloom: .13, exposure: 1.12, flash: 0, flashColor: '#fff', fringe: .012, fade: 1};
    let scene: T.Scene, p: number[], tgt: T.Vector3 | null = null, shake = 0;
    if (f < 288 || (f >= 688 && f < 768)) {
      const w = e.cafe(); w.update(f); scene = w.scene; p = w.cam(f); look.aperture = 24;
      const card = w.chip(0); look.focus = Math.hypot(p[0] - card.x, p[1] - card.y, p[2] - card.z) + 1;
      const t = f - 118; if (t >= 0 && t < 40) {shake = Math.exp(-t / 7) * .5; look.flash = 1.1 * Math.exp(-t / 1.8); look.flashColor = '#ffb48c'; look.fringe += .11 * Math.exp(-t / 9);}
      if (f >= 254 && f < 288) {const k = Math.pow(ss(f, 254, 290), 1.5), near = w.chip(.5), dir = w.chip(1).sub(w.chip(0)).normalize(); const a = near.clone().addScaledVector(dir, .1); p = [p[0] + (a.x - p[0]) * k, p[1] + (a.y - p[1]) * k, p[2] + (a.z - p[2]) * k, p[3], p[4], p[5], p[6]]; const l = new T.Vector3(p[3], p[4], p[5]).lerp(card, ss(f, 252, 268)); tgt = l; look.focus = Math.max(.6, new T.Vector3(p[0], p[1], p[2]).distanceTo(card)); look.aperture = 24 - k * 16; look.flash += ss(f, 278, 288) * 1.6; look.flashColor = '#ffc765';}
      if (f >= 688) {look.aperture = 20; look.fade = ss(f, 688, 696) ; look.flash = ss(f, 758, 768) * 1.4; look.flashColor = '#7fe6ff';}
    } else if (f < 422) {const w = e.city(); w.update(f); scene = w.scene; p = w.cam(f); look.focus = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]) * (f < 320 ? .72 : 1); look.aperture = 11 - ss(f, 318, 345) * 6; look.bloom = .16; look.flash = 1.8 * Math.exp(-(f - 288) / 2.4) + ss(f, 412, 422) * .9; look.flashColor = f < 350 ? '#ffc765' : '#9affd0';}
    else if (f < 552) {const w = e.globe(); w.update(f); scene = w.scene; p = w.cam(f); look.focus = Math.hypot(p[0], p[1], p[2]) - 8; look.aperture = 7; look.bloom = .17; look.flash = .9 * Math.exp(-(f - 422) / 2.4); look.flashColor = '#9affd0'; look.fade = 1 - ss(f, 543, 552);}
    else if (f < 688) {const w = e.keys(); const q = w.update(f); scene = w.scene; p = w.cam(f); const o = f < 624 ? q.pub : q.prv; look.focus = f < 620 ? Math.hypot(p[0] - o.x, p[1] - o.y, p[2] - o.z) : Math.hypot(p[0] - q.prv.x, p[1] - q.prv.y, p[2] - q.prv.z) + (1 - ss(f, 620, 640)) * -5; look.aperture = 17; look.fade = ss(f, 552, 562) * (1 - ss(f, 680, 688)); const t = f - 622; if (t >= 0) {shake = Math.exp(-t / 7) * .32; look.flash = 1 * Math.exp(-t / 2.2); look.flashColor = '#ffcf85'; look.fringe += .08 * Math.exp(-t / 9);}}
    else {const w = e.tunnel(); w.update(f); scene = w.scene; p = w.cam(f); look.focus = 17; look.aperture = 9; look.bloom = .2; look.fringe = .05; look.flash = 1.4 * Math.exp(-(f - 768) / 2.4); look.flashColor = '#7fe6ff';}
    const n = (a: number, b: number) => Math.sin(f / a + b) * .5 + Math.sin(f / (a * .43) + b * 2) * .25, d = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]) * .004;
    e.cam.position.set(p[0] + n(23, 1) * d + Math.sin(f * 2.4) * shake, p[1] + n(29, 2) * d + Math.cos(f * 3.1) * shake, p[2]); e.cam.fov = p[6]; e.cam.updateProjectionMatrix();
    if (tgt) e.cam.lookAt(tgt); else e.cam.lookAt(p[3], p[4], p[5]); e.cam.rotateZ(n(37, 4) * .006 + Math.sin(f * 1.9) * shake * .03);
    e.post.render(scene, e.cam, look, f);
  }, [f, ready, build]);
  const count = Math.round(901e6 * Math.pow(ss(f, 448, 524), 1.4)).toLocaleString('en-US'), num = ss(f, 446, 456) * (1 - ss(f, 541, 550)), q = ss(f, 706, 722) * (1 - ss(f, 756, 764));
  const tag = (x: number, a: number, col: string, txt: string) => <div style={{position: 'absolute', left: 0, right: 0, bottom: 96, textAlign: 'center', opacity: a, fontSize: 64, fontWeight: 750, color: col, textShadow: `0 0 34px ${col}66,0 3px 24px #000`, transform: `translateY(${(1 - a) * 18 + x}px)`}}>{txt}</div>;
  return <AbsoluteFill style={{background: '#000', fontFamily: FONT, color: '#fff', letterSpacing: '-.025em'}}>
    <canvas ref={ref} width={width} height={height} style={{width: 1920, height: 1080}}/>
    {num > 0 && <div style={{position: 'absolute', left: 0, right: 0, bottom: 76, textAlign: 'center', opacity: num, textShadow: '0 4px 40px #000,0 0 60px #000'}}><div style={{fontSize: 158, fontWeight: 800, lineHeight: 1, fontVariantNumeric: 'tabular-nums'}}>{count}</div><div style={{fontSize: 44, fontWeight: 600, color: '#BCE9F6', marginTop: 14, letterSpacing: 0}}>Visa payments. Every day.</div></div>}
    {f > 560 && f < 620 && tag(0, ss(f, 578, 590) * (1 - ss(f, 612, 619)), '#7FEAFF', 'Public key')}
    {f > 630 && f < 688 && tag(0, ss(f, 642, 654) * (1 - ss(f, 678, 687)), '#FFD078', 'Private key')}
    {q > 0 && <div style={{position: 'absolute', inset: 0, display: 'flex', alignItems: 'flex-end', justifyContent: 'center', paddingBottom: 92, fontSize: 104, fontWeight: 800, opacity: q, textShadow: '0 0 60px #000,0 4px 30px #000'}}>Is your money still safe?</div>}
  </AbsoluteFill>;
};
