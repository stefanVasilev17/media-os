import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, Composition, continueRender, delayRender, registerRoot, useCurrentFrame} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../src/components/architectural-thinking/ATPremiumTypographyGate';
import {ss} from '../../src/episodes/ep00722/shot01Kit';
import {Post} from '../../src/episodes/ep00722/shot01Post';
import {AMB, BAD, Clip, LEN, makeBadge, makeCase, makeHouse, makeLaptops, OK, TXT} from './worlds';
const W = 1280, H = 720, half = W / 2;
/** Frames 0-239 concept A, 240-479 concept B, 480-719 concept C. */
const Film: React.FC = () => {
  const frame = useCurrentFrame(), i = Math.floor(frame / LEN), f = frame % LEN, a = useRef<HTMLCanvasElement>(null), b = useRef<HTMLCanvasElement>(null), eng = useRef<Record<number, {p: Post; c: T.PerspectiveCamera; r: T.WebGLRenderer; w: Record<number, Clip>}>>({}), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('w')), on = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {if (!ready) return; [a, b].forEach((ref, k) => {if (!ref.current || (k && i !== 2)) return; if (!eng.current[k]) {const r = new T.WebGLRenderer({canvas: ref.current, preserveDrawingBuffer: true}); r.setPixelRatio(1); r.setSize(W, H, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap; eng.current[k] = {r, p: new Post(r, W, H), c: new T.PerspectiveCamera(42, W / H, .5, 400), w: {}};}
    const e = eng.current[k], w = e.w[i] ??= i === 0 ? makeHouse(e.r) : i === 1 ? makeLaptops(e.r) : k ? makeBadge(e.r) : makeCase(e.r), q = w.cam(f); e.c.position.set(q[0], q[1], q[2]); e.c.fov = q[6]; e.c.updateProjectionMatrix(); e.c.lookAt(q[3], q[4], q[5]); e.c.updateMatrixWorld(); w.update(f); e.p.render(w.scene, e.c, {focus: Math.hypot(q[0] - q[3], q[1] - q[4], q[2] - q[5]), aperture: w.ap, bloom: .1, exposure: 1.3, flash: 0, flashColor: '#fff', fringe: .006, fade: 1}, f);}); continueRender(hold);}, [ready, f, i, hold]);
  const cap = (t: string, x: number, z: number, c: string, size: number, st: React.CSSProperties) => f < x || f >= z ? null : <div style={{position: 'absolute', fontFamily: 'Manrope Variable', fontWeight: 700, fontSize: size, color: c, opacity: ss(f, x, x + 9) * (1 - ss(f, z - 7, z)), textAlign: 'center', whiteSpace: 'nowrap', textShadow: '0 0 16px #02060b', left: 0, width: W, ...st}}>{t}</div>, L = {left: 0, width: half}, R = {left: half, width: half};
  return <AbsoluteFill style={{background: '#02060b'}}><ATPremiumTypographyGate onReady={on}/>
    <div style={{position: 'absolute', left: 0, top: 0, width: i !== 2 ? W : half, height: H, overflow: 'hidden'}}><canvas ref={a} width={W} height={H} style={{position: 'absolute', left: i !== 2 ? 0 : -half / 2}}/></div>
    <div style={{position: 'absolute', left: half, top: 0, width: half, height: H, overflow: 'hidden', visibility: i !== 2 ? 'hidden' : 'visible'}}><canvas ref={b} width={W} height={H} style={{position: 'absolute', left: -half / 2}}/><div style={{position: 'absolute', width: 3, height: H, background: '#5d7886'}}/></div>
    {i === 0 && <>{cap('Strong door. The key is in the small box.', 20, 72, TXT, 36, {top: 644})}{cap('If RSA breaks, the box opens', 82, 150, BAD, 36, {top: 644})}{cap('The door was never broken', 176, 999, AMB, 36, {top: 644})}</>}
    {i === 1 && <>{cap('AES locks the message', 32, 70, OK, 36, {top: 24})}{cap('RSA locks the AES key', 74, 124, TXT, 36, {top: 24})}{cap('If RSA breaks, the key comes out', 140, 178, BAD, 36, {top: 24})}{cap('AES was never broken', 188, 999, AMB, 36, {top: 24})}</>}
    {i === 2 && <>{cap('RSA HIDES A SECRET', 0, 999, TXT, 30, {...L, top: 34})}{cap('RSA PROVES WHO YOU ARE', 0, 999, TXT, 30, {...R, top: 34})}{cap('Safe', 14, 112, OK, 28, {...L, top: 78})}{cap('Fake badge refused', 46, 112, OK, 28, {...R, top: 78})}{cap('RSA breaks: secret exposed', 120, 999, BAD, 28, {...L, top: 78})}{cap('RSA breaks: fake accepted', 120, 999, BAD, 28, {...R, top: 78})}</>}
  </AbsoluteFill>;
};
registerRoot(() => <Composition id="Shot01Film" component={Film} width={W} height={H} fps={30} durationInFrames={LEN * 3}/>);
