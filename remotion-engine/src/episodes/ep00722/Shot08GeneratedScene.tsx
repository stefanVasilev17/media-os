import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, continueRender, delayRender, Img, useCurrentFrame, useVideoConfig} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {ss} from './shot01Kit';
import {Look, Post} from './shot01Post';
import type {ShotCue} from './shot01Timing';
import {SHOT03_STORY_END} from './shot03Timing';
import {cover, lens, world} from './shot04Kit';
import {SHOT04_STORY_END} from './shot04Timing';
import {SHOT05_STORY_END} from './shot05Timing';
import {SHOT06_STORY_END} from './shot06Timing';
import {makeShop} from './shot07Shop';
import {SHOT07_STORY_END} from './shot07Timing';
import {makePay} from './shot08Pay';
import {shot08Clock} from './shot08Timing';
import {GOLD, makeWheels, OPEN, SPLIT} from './shot08Wheels';

type Props = {verifiedCues: readonly ShotCue[]; durationInFrames: number; previousLastFrameDataUri?: string};
type World = {scene: T.Scene; cam: (f: number) => number[]; update: (f: number, c: T.PerspectiveCamera) => void; focus?: (f: number) => number};
const W = 1920, H = 1080, HALF = W / 2, JOIN = 1246, OK = '#6fd3a4', BAD = '#ee8570', TXT = '#e8f2f6', AMB = '#f0b95c';
/** The last image of SHOT07; a card comes up to the lens and the lens goes into its chip. */
const makeReturn = (r: T.WebGLRenderer): World => {
  const g = makeShop(r, false), end = g.cam(SHOT07_STORY_END), w = world(r, '#02060b', 60, 130), card = w.card('#1c5c83', .25), gold = cover(g.scene, 1, 1, null, GOLD), near = (f: number) => 13 - 12.1 * ss(f, 34, 62); g.scene.add(card); gold.geometry = new T.CircleGeometry(1, 64);
  return {scene: g.scene, cam: () => end, focus: f => {const d = Math.hypot(end[0] - end[3], end[1] - end[4], end[2] - end[5]); return d + (near(f) - d) * ss(f, 14, 32);}, update: (f, c) => {g.update(SHOT07_STORY_END + f, c); const a = ss(f, 10, 34), k = ss(f, 34, 58); card.visible = a > 0; card.position.copy(lens(c, 2.725 * k + (1 - a) * 15, -.55 * k - (1 - a) * 5, -near(f))); card.quaternion.copy(c.quaternion).multiply(new T.Quaternion().setFromEuler(new T.Euler(0, -.9 * (1 - a), .3 * (1 - a)))); const n = ss(f, 55, OPEN - 1); gold.visible = n > 0; gold.position.copy(lens(c, 0, 0, -.5)); gold.quaternion.copy(c.quaternion); gold.scale.setScalar(.7); gold.material.opacity = n;}};
};
/** A second proof: made in the card for one payment, checked at the bank, out of reach of a stolen RSA key. */
export const Shot08GeneratedScene: React.FC<Props> = ({verifiedCues, durationInFrames, previousLastFrameDataUri}) => {
  const frame = useCurrentFrame(), f = shot08Clock(verifiedCues, durationInFrames)(frame), {width, height} = useVideoConfig(), full = useRef<HTMLCanvasElement>(null), left = useRef<HTMLCanvasElement>(null), right = useRef<HTMLCanvasElement>(null), eng = useRef<(ReturnType<typeof build> | undefined)[]>([]), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('SHOT08 3D world'));
  const enter = ss(f, SPLIT, SPLIT + 26), join = ss(f, JOIN, JOIN + 30), show = [enter < 1, enter > 0, enter > 0 && join < 1], [showF, showL, showR] = show;
  const build = useCallback((c: HTMLCanvasElement) => {
    const r = new T.WebGLRenderer({canvas: c, preserveDrawingBuffer: true, antialias: false, powerPreference: 'high-performance'}); r.setPixelRatio(1); r.setSize(width, height, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap;
    const once = (make: (q: T.WebGLRenderer) => World) => {let x: World | undefined; return () => x ??= make(r);};
    return {post: new Post(r, width, height), cam: new T.PerspectiveCamera(40, width / height, .1, 400), back: once(makeReturn), wheels: once(makeWheels), real: once(q => makePay(q, true)), fake: once(q => makePay(q, false))};
  }, [width, height]);
  const fontsReady = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {
    if (!ready || !full.current || !left.current || !right.current) return; const n = SHOT03_STORY_END + SHOT04_STORY_END + SHOT05_STORY_END + SHOT06_STORY_END + SHOT07_STORY_END + f, cv = [full.current, left.current, right.current];
    [showF, showL, showR].forEach((on, i) => {
      if (!on) return; const e = eng.current[i] ??= build(cv[i]), first = f < OPEN, w = i === 1 ? e.real() : i === 2 ? e.fake() : first ? e.back() : e.wheels(), p = w.cam(f), focus = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]), N = (a: number, b: number) => Math.sin(n / a + b) * .5 + Math.sin(n / (a * .43) + b * 2) * .25, d = focus * .0025;
      const look: Look = {focus: w.focus?.(f) ?? focus, aperture: 1.6, bloom: .1, exposure: 1.26, flash: 0, flashColor: '#1f5f78', fringe: .006, fade: 1};
      e.cam.position.set(p[0] + N(23, 1) * d, p[1] + N(29, 2) * d, p[2]); e.cam.fov = p[6]; e.cam.updateProjectionMatrix(); e.cam.lookAt(p[3], p[4], p[5]); e.cam.rotateZ(N(37, 4) * .004); e.cam.updateMatrixWorld(); w.update(f, e.cam); e.post.render(w.scene, e.cam, look, n);
    }); continueRender(hold);
  }, [f, ready, build, hold, showF, showL, showR]);
  const cap = (t: React.ReactNode, a: number, z: number, color: string, size: number, st: React.CSSProperties) => f < a || f >= z ? null : <div style={{position: 'absolute', left: 0, width: W, fontFamily: 'Manrope Variable', fontWeight: 700, fontSize: size, color, opacity: ss(f, a, a + 9) * (1 - ss(f, z - 8, z)), textAlign: 'center', whiteSpace: 'nowrap', textShadow: '0 0 22px #02060b, 0 0 8px #02060b', ...st}}>{t}</div>, L = {left: 0, width: HALF}, R = {left: HALF, width: HALF};
  const row = (name: string, state: string, a: number, y: number, color: string) => cap(<span style={{display: 'flex', justifyContent: 'space-between'}}><span style={{color: TXT}}>{name}</span><span>{state}</span></span>, a, 9999, color, 54, {left: 120, width: 800, top: y});
  return <AbsoluteFill style={{background: '#02060b'}}>
    <ATPremiumTypographyGate onReady={fontsReady}/>
    <canvas ref={full} width={width} height={height} style={{position: 'absolute', width: W, height: H, visibility: showF ? 'visible' : 'hidden'}}/>
    <div style={{position: 'absolute', left: 0, top: H * (1 - enter), width: HALF + HALF * join, height: H, overflow: 'hidden', visibility: showL ? 'visible' : 'hidden'}}><canvas ref={left} width={width} height={height} style={{position: 'absolute', left: -HALF / 2 * (1 - join), width: W, height: H}}/></div>
    <div style={{position: 'absolute', left: HALF + HALF * join, top: -H * (1 - enter), width: HALF, height: H, overflow: 'hidden', visibility: showR ? 'visible' : 'hidden'}}><canvas ref={right} width={width} height={height} style={{position: 'absolute', left: -HALF / 2, width: W, height: H}}/><div style={{position: 'absolute', left: 0, top: 0, width: 4, height: H, background: '#5d7886'}}/></div>
    {cap('A second check', 164, 228, TXT, 58, {top: 56})}{cap('One payment. One code.', 236, 338, TXT, 58, {top: 56})}{cap('The card holds a secret shared with the bank', 354, 478, TXT, 54, {top: 56})}
    {cap('The secret stays. Only the code and the payment travel.', 500, 640, TXT, 54, {top: 56})}{cap('The bank makes its own code', 690, 802, TXT, 54, {top: 56})}{cap('Match', 808, SPLIT, OK, 72, {top: 48})}{cap('This check is not RSA', 850, SPLIT, TXT, 46, {top: 140})}
    {cap('REAL CARD', 916, JOIN, TXT, 48, {...L, top: 44})}{cap('FAKE CARD', 916, JOIN, TXT, 48, {...R, top: 44})}{cap('Has the bank secret', 922, JOIN, OK, 38, {...L, top: 108})}{cap('Has a stolen RSA key', 922, 1100, AMB, 38, {...R, top: 108})}{cap('RSA key: yes. Bank secret: no.', 1102, JOIN, BAD, 38, {...R, top: 108})}
    {cap('Same real card. Someone else’s hands.', 1278, 1432, AMB, 54, {top: 56})}
    {cap('If the RSA signature breaks', 1606, 9999, BAD, 54, {left: 120, width: 800, top: 360, textAlign: 'left'})}{row('Bank code', 'separate check', 1628, 470, OK)}{row('PIN', 'separate check', 1642, 560, OK)}{row('Risk checks', 'separate check', 1656, 650, OK)}{cap('Not open access to everyone’s money.', 1690, 9999, TXT, 44, {left: 120, width: 800, top: 780, textAlign: 'left'})}
    {previousLastFrameDataUri && frame < 12 && <Img src={previousLastFrameDataUri} style={{position: 'absolute', inset: 0, width: '100%', height: '100%', opacity: 1 - ss(frame, 0, 12)}}/>}
  </AbsoluteFill>;
};
