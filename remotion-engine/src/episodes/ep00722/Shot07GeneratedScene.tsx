import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, continueRender, delayRender, Img, useCurrentFrame, useVideoConfig} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {keys, ss} from './shot01Kit';
import {Look, Post} from './shot01Post';
import type {ShotCue} from './shot01Timing';
import {SHOT03_STORY_END} from './shot03Timing';
import {cover, lens} from './shot04Kit';
import {SHOT04_STORY_END} from './shot04Timing';
import {SHOT05_STORY_END} from './shot05Timing';
import {makeTrust} from './shot06Cafe';
import {SHOT06_STORY_END} from './shot06Timing';
import {ENTER, INSIDE, JOIN, makeShop, SCREEN, SPLIT} from './shot07Shop';
import {shot07Clock} from './shot07Timing';

type Props = {verifiedCues: readonly ShotCue[]; durationInFrames: number; previousLastFrameDataUri?: string};
type World = {scene: T.Scene; cam: (f: number) => number[]; update: (f: number, c: T.PerspectiveCamera) => void};
const W = 1920, H = 1080, HALF = W / 2, OK = '#6fd3a4', BAD = '#ee8570', TXT = '#e8f2f6';
/** The last image of SHOT06; the lens moves into the terminal screen. */
const makeReturn = (r: T.WebGLRenderer): World => {
  const g = makeTrust(r), end = g.cam(SHOT06_STORY_END), lid = cover(g.scene, 3, 2, null, SCREEN);
  return {scene: g.scene, cam: f => keys(Math.max(f, 10), [[10, ...end], [32, .4, 14.2, 15, 0, 8.6, -1.4, 41], [ENTER, ...INSIDE]]), update: (f, c) => {g.update(SHOT06_STORY_END + f, c); const k = ss(f, 36, ENTER - 1); lid.visible = k > 0; lid.position.copy(lens(c, 0, 0, -1)); lid.quaternion.copy(c.quaternion); lid.material.opacity = k;}};
};
/** Same card, same coffee, same terminal. Only one of the two shops can ask the bank. */
export const Shot07GeneratedScene: React.FC<Props> = ({verifiedCues, durationInFrames, previousLastFrameDataUri}) => {
  const frame = useCurrentFrame(), f = shot07Clock(verifiedCues, durationInFrames)(frame), {width, height} = useVideoConfig(), left = useRef<HTMLCanvasElement>(null), right = useRef<HTMLCanvasElement>(null), eng = useRef<(ReturnType<typeof build> | undefined)[]>([]), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('SHOT07 3D world'));
  const split = ss(f, SPLIT, SPLIT + 28), join = ss(f, JOIN, JOIN + 30), edge = W - HALF * split - HALF * join, showL = join < 1, showR = split > 0;
  const build = useCallback((c: HTMLCanvasElement) => {
    const r = new T.WebGLRenderer({canvas: c, preserveDrawingBuffer: true, antialias: false, powerPreference: 'high-performance'}); r.setPixelRatio(1); r.setSize(width, height, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap;
    const once = (make: (q: T.WebGLRenderer) => World) => {let x: World | undefined; return () => x ??= make(r);};
    return {post: new Post(r, width, height), cam: new T.PerspectiveCamera(40, width / height, .1, 400), back: once(makeReturn), city: once(q => makeShop(q, true)), remote: once(q => makeShop(q, false))};
  }, [width, height]);
  const fontsReady = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {
    if (!ready || !left.current || !right.current) return; const n = SHOT03_STORY_END + SHOT04_STORY_END + SHOT05_STORY_END + SHOT06_STORY_END + f, cv = [left.current, right.current];
    [showL, showR].forEach((on, i) => {
      if (!on) return; const e = eng.current[i] ??= build(cv[i]), first = f < ENTER, w = i ? e.remote() : first ? e.back() : e.city(), p = w.cam(f), focus = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]), N = (a: number, b: number) => Math.sin(n / a + b) * .5 + Math.sin(n / (a * .43) + b * 2) * .25, d = focus * .0025;
      const look: Look = {focus, aperture: first ? 4 : 1.6, bloom: .1, exposure: first ? 1.12 : 1.26, flash: 0, flashColor: '#1f5f78', fringe: first ? .012 : .006, fade: 1};
      e.cam.position.set(p[0] + N(23, 1) * d, p[1] + N(29, 2) * d, p[2]); e.cam.fov = p[6]; e.cam.updateProjectionMatrix(); e.cam.lookAt(p[3], p[4], p[5]); e.cam.rotateZ(N(37, 4) * .004); e.cam.updateMatrixWorld(); w.update(f, e.cam); e.post.render(w.scene, e.cam, look, n);
    }); continueRender(hold);
  }, [f, ready, build, hold, showL, showR]);
  const cap = (t: string, a: number, z: number, color: string, size: number, st: React.CSSProperties) => f < a || f >= z ? null : <div style={{position: 'absolute', fontFamily: 'Manrope Variable', fontWeight: 700, fontSize: size, color, opacity: ss(f, a, a + 9) * (1 - ss(f, z - 8, z)), textAlign: 'center', whiteSpace: 'nowrap', textShadow: '0 0 22px #02060b, 0 0 8px #02060b', ...st}}>{t}</div>, L = {left: 0, width: HALF}, R = {left: HALF, width: HALF}, full = {left: 0, width: W};
  return <AbsoluteFill style={{background: '#02060b'}}>
    <ATPremiumTypographyGate onReady={fontsReady}/>
    <div style={{position: 'absolute', left: 0, top: 0, width: edge, height: H, overflow: 'hidden'}}><canvas ref={left} width={width} height={height} style={{position: 'absolute', left: -HALF / 2 * split, width: W, height: H}}/></div>
    <div style={{position: 'absolute', left: edge, top: 0, width: W - edge, height: H, overflow: 'hidden', visibility: showR ? 'visible' : 'hidden'}}><canvas ref={right} width={width} height={height} style={{position: 'absolute', left: -HALF / 2 * (1 - join), width: W, height: H}}/>{join < 1 && <div style={{position: 'absolute', left: 0, top: 0, width: 4, height: H, background: '#5d7886'}}/>}</div>
    {cap('If the rules allow, ask the bank', 304, 452, TXT, 54, {...full, top: 60})}
    {cap('CITY SHOP', 530, JOIN, TXT, 46, {...L, top: 44})}{cap('REMOTE SHOP', 530, JOIN, TXT, 46, {...R, top: 44})}
    {cap('Online', 540, 722, OK, 38, {...L, top: 104})}{cap('Poor connection', 598, 712, BAD, 38, {...R, top: 104})}
    {cap('Paid', 724, JOIN, OK, 46, {...L, top: 100})}{cap('Payment lost', 714, JOIN, BAD, 46, {...R, top: 100})}
    {cap('Safer checks.', 890, 9999, OK, 88, {left: 150, top: 560, textAlign: 'left'})}{cap('Fewer payments.', 908, 9999, BAD, 88, {left: 150, top: 672, textAlign: 'left'})}
    {previousLastFrameDataUri && frame < 12 && <Img src={previousLastFrameDataUri} style={{position: 'absolute', inset: 0, width: '100%', height: '100%', opacity: 1 - ss(frame, 0, 12)}}/>}
  </AbsoluteFill>;
};
