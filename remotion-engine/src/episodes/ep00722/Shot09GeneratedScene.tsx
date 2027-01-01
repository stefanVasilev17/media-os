import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, continueRender, delayRender, Img, useCurrentFrame, useVideoConfig} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {ss} from './shot01Kit';
import {Look, Post} from './shot01Post';
import type {ShotCue} from './shot01Timing';
import {SHOT03_STORY_END} from './shot03Timing';
import {cover, lens} from './shot04Kit';
import {SHOT04_STORY_END} from './shot04Timing';
import {SHOT05_STORY_END} from './shot05Timing';
import {SHOT06_STORY_END} from './shot06Timing';
import {SHOT07_STORY_END} from './shot07Timing';
import {makePay} from './shot08Pay';
import {SHOT08_STORY_END} from './shot08Timing';
import {makeCall} from './shot09Call';
import {AMB, BACK, BAD, DESK, LOST, NAVY, OK, OPEN, REFUSE, TXT} from './shot09Kit';
import {makeRoad} from './shot09Road';
import {shot09Clock} from './shot09Timing';

type Props = {verifiedCues: readonly ShotCue[]; durationInFrames: number; previousLastFrameDataUri?: string};
type World = {scene: T.Scene; cam: (f: number) => number[]; update: (f: number, c: T.PerspectiveCamera) => void};
const W = 1920, H = 1080;
/** The last image of SHOT08; the lens goes into the screen of the terminal. */
const makeReturn = (r: T.WebGLRenderer): World => {
  const g = makePay(r, true), end = g.cam(SHOT08_STORY_END), sheet = cover(g.scene, 3, 2, null, NAVY); g.update(SHOT08_STORY_END); g.scene.updateMatrixWorld(true); let screen: T.Object3D | undefined;
  g.scene.traverse(o => {if (o instanceof T.Mesh && o.visible && o.geometry instanceof T.PlaneGeometry && o.geometry.parameters.width === 7.3) screen = o;}); if (!screen) throw Error('EP00722_SHOT09_TERMINAL_SCREEN_MISSING');
  const at = new T.Vector3().setFromMatrixPosition(screen.matrixWorld), out = at.clone().addScaledVector(new T.Vector3(0, 0, 1).transformDirection(screen.matrixWorld), 4), goal = [out.x, out.y, out.z, at.x, at.y, at.z, 42];
  return {scene: g.scene, cam: f => {const k = ss(f, 10, 50); return end.map((a, i) => a + (goal[i] - a) * k);}, update: (f, c) => {g.update(SHOT08_STORY_END + f); const n = ss(f, 41, OPEN - 2); sheet.visible = n > 0; sheet.material.opacity = n; sheet.position.copy(lens(c, 0, 0, -1)); sheet.quaternion.copy(c.quaternion);}};
};
/** The bank's check works, the code is right, and the payment still fails: the path between them is the problem. */
export const Shot09GeneratedScene: React.FC<Props> = ({verifiedCues, durationInFrames, previousLastFrameDataUri}) => {
  const frame = useCurrentFrame(), f = shot09Clock(verifiedCues, durationInFrames)(frame), {width, height} = useVideoConfig(), ref = useRef<HTMLCanvasElement>(null), eng = useRef<ReturnType<typeof build> | undefined>(undefined), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('SHOT09 3D world'));
  const build = useCallback((c: HTMLCanvasElement) => {
    const r = new T.WebGLRenderer({canvas: c, preserveDrawingBuffer: true, antialias: false, powerPreference: 'high-performance'}); r.setPixelRatio(1); r.setSize(width, height, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap;
    const once = (make: (q: T.WebGLRenderer) => World) => {let x: World | undefined; return () => x ??= make(r);};
    return {post: new Post(r, width, height), cam: new T.PerspectiveCamera(40, width / height, .1, 400), back: once(makeReturn), road: once(makeRoad), call: once(makeCall)};
  }, [width, height]);
  const fontsReady = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {
    if (!ready || !ref.current) return; const n = SHOT03_STORY_END + SHOT04_STORY_END + SHOT05_STORY_END + SHOT06_STORY_END + SHOT07_STORY_END + SHOT08_STORY_END + f, e = eng.current ??= build(ref.current), w = f < OPEN ? e.back() : f >= DESK && f < BACK ? e.call() : e.road(), p = w.cam(f), focus = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]), N = (a: number, b: number) => Math.sin(n / a + b) * .5 + Math.sin(n / (a * .43) + b * 2) * .25, d = focus * .0025;
    const look: Look = {focus, aperture: 1.6, bloom: .1, exposure: 1.26, flash: 0, flashColor: '#1f5f78', fringe: .006, fade: 1};
    e.cam.position.set(p[0] + N(23, 1) * d, p[1] + N(29, 2) * d, p[2]); e.cam.fov = p[6]; e.cam.updateProjectionMatrix(); e.cam.lookAt(p[3], p[4], p[5]); e.cam.rotateZ(N(37, 4) * .004); e.cam.updateMatrixWorld(); w.update(f, e.cam); e.post.render(w.scene, e.cam, look, n); continueRender(hold);
  }, [f, ready, build, hold]);
  const cap = (t: React.ReactNode, a: number, z: number, color: string, size = 56) => f < a || f >= z ? null : <div style={{position: 'absolute', left: 0, top: 46, width: W, fontFamily: 'Manrope Variable', fontWeight: 700, fontSize: size, color, opacity: ss(f, a, a + 9) * (1 - ss(f, z - 8, z)), textAlign: 'center', whiteSpace: 'nowrap', textShadow: '0 0 22px #02060b, 0 0 8px #02060b'}}>{t}</div>;
  const word = (t: string, a: number, c: string) => <span style={{opacity: .15 + .85 * ss(f, a, a + 8), color: c}}>{t}</span>;
  return <AbsoluteFill style={{background: '#02060b'}}>
    <ATPremiumTypographyGate onReady={fontsReady}/>
    <canvas ref={ref} width={width} height={height} style={{position: 'absolute', width: W, height: H}}/>
    {cap('The code is valid', 82, 158, OK)}{cap('The code never reaches the bank', 180, 306, BAD)}
    {cap(<>{word('Terminal.  ', 314, OK)} {word('Shop’s bank.  ', 346, OK)} {word('Network.  ', 392, f < 424 ? BAD : OK)} {word('All must work.', 424, TXT)}</>, 312, 468, TXT)}
    {cap('The bank’s check still works', 508, LOST - 4, OK)}{cap('The bank can’t tell who is calling', LOST + 4, REFUSE - 10, AMB)}{cap('The code never gets in', REFUSE + 4, 748, BAD)}
    {cap('The chip works. The bank’s check works.', 790, 856, OK)}{cap('The path between them is not trusted', 862, 9999, AMB)}
    {previousLastFrameDataUri && frame < 12 && <Img src={previousLastFrameDataUri} style={{position: 'absolute', inset: 0, width: '100%', height: '100%', opacity: 1 - ss(frame, 0, 12)}}/>}
  </AbsoluteFill>;
};
