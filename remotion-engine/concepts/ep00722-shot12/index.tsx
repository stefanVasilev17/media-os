import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, Composition, continueRender, delayRender, registerRoot, useCurrentFrame} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../src/components/architectural-thinking/ATPremiumTypographyGate';
import {ss} from '../../src/episodes/ep00722/shot01Kit';
import {Post} from '../../src/episodes/ep00722/shot01Post';
import {AMB, BAD, Clip, LEN, makeCoffee, makeMachine, makeShops, OK, TXT} from './worlds';
const W = 1280, H = 720;
/** Frames 0-239 concept A, 240-479 concept B, 480-719 concept C. */
const Film: React.FC = () => {
  const frame = useCurrentFrame(), i = Math.floor(frame / LEN), f = frame % LEN, a = useRef<HTMLCanvasElement>(null), eng = useRef<Record<number, {p: Post; c: T.PerspectiveCamera; r: T.WebGLRenderer; w: Record<number, Clip>}>>({}), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('w')), on = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {if (!ready) return; [a].forEach((ref, k) => {if (!ref.current) return; if (!eng.current[k]) {const r = new T.WebGLRenderer({canvas: ref.current, preserveDrawingBuffer: true}); r.setPixelRatio(1); r.setSize(W, H, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap; eng.current[k] = {r, p: new Post(r, W, H), c: new T.PerspectiveCamera(42, W / H, .5, 400), w: {}};}
    const e = eng.current[k], w = e.w[i] ??= i === 0 ? makeCoffee(e.r) : i === 1 ? makeMachine(e.r) : makeShops(e.r), q = w.cam(f); e.c.position.set(q[0], q[1], q[2]); e.c.fov = q[6]; e.c.updateProjectionMatrix(); e.c.lookAt(q[3], q[4], q[5]); e.c.updateMatrixWorld(); w.update(f); e.p.render(w.scene, e.c, {focus: Math.hypot(q[0] - q[3], q[1] - q[4], q[2] - q[5]), aperture: w.ap, bloom: .1, exposure: 1.3, flash: 0, flashColor: '#fff', fringe: .006, fade: 1}, f);}); continueRender(hold);}, [ready, f, i, hold]);
  const cap = (t: string, x: number, z: number, c: string, size: number, st: React.CSSProperties) => f < x || f >= z ? null : <div style={{position: 'absolute', fontFamily: 'Manrope Variable', fontWeight: 700, fontSize: size, color: c, opacity: ss(f, x, x + 9) * (1 - ss(f, z - 7, z)), textAlign: 'center', whiteSpace: 'nowrap', textShadow: '0 0 16px #02060b', left: 0, width: W, ...st}}>{t}</div>;
  return <AbsoluteFill style={{background: '#02060b'}}><ATPremiumTypographyGate onReady={on}/>
    <canvas ref={a} width={W} height={H} style={{position: 'absolute'}}/>
    {i === 0 && <>{cap('Could Visa survive?', 6, 42, TXT, 38, {top: 26})}{cap('Trusted path intact: approved', 50, 104, OK, 38, {top: 26})}{cap('Another payment has to wait', 146, 196, BAD, 38, {top: 26})}{cap('Your coffee? Potentially, yes.', 203, 999, TXT, 38, {top: 26})}</>}
    {i === 1 && <>{cap('Payments keep running', 4, 24, OK, 38, {top: 26})}{cap('Take the old part out', 28, 48, AMB, 38, {top: 26})}{cap('Put the new one in', 52, 80, TXT, 38, {top: 26})}{cap('Each job gets its own part', 92, 150, TXT, 38, {top: 26})}{cap('This one is not quantum-safe either', 190, 999, AMB, 38, {top: 26})}</>}
    {i === 2 && <>{cap('Before the crisis', 4, 38, TXT, 38, {top: 26})}{cap('One shop changes early', 42, 92, OK, 38, {top: 26})}{cap('The day RSA breaks', 100, 132, BAD, 38, {top: 26})}{cap('Prepared: still open. Not prepared: closed.', 166, 999, TXT, 38, {top: 26})}</>}
  </AbsoluteFill>;
};
registerRoot(() => <Composition id="Shot01Film" component={Film} width={W} height={H} fps={30} durationInFrames={LEN * 3}/>);
