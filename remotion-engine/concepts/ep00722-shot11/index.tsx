import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, Composition, continueRender, delayRender, registerRoot, useCurrentFrame} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../src/components/architectural-thinking/ATPremiumTypographyGate';
import {ss} from '../../src/episodes/ep00722/shot01Kit';
import {Post} from '../../src/episodes/ep00722/shot01Post';
import {AMB, BAD, Clip, LEN, makePlug, makeTable, makeTalk, OK, TXT} from './worlds';
const W = 1280, H = 720;
/** Frames 0-239 concept A, 240-479 concept B, 480-719 concept C. */
const Film: React.FC = () => {
  const frame = useCurrentFrame(), i = Math.floor(frame / LEN), f = frame % LEN, a = useRef<HTMLCanvasElement>(null), eng = useRef<Record<number, {p: Post; c: T.PerspectiveCamera; r: T.WebGLRenderer; w: Record<number, Clip>}>>({}), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('w')), on = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {if (!ready) return; [a].forEach((ref, k) => {if (!ref.current) return; if (!eng.current[k]) {const r = new T.WebGLRenderer({canvas: ref.current, preserveDrawingBuffer: true}); r.setPixelRatio(1); r.setSize(W, H, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap; eng.current[k] = {r, p: new Post(r, W, H), c: new T.PerspectiveCamera(42, W / H, .5, 400), w: {}};}
    const e = eng.current[k], w = e.w[i] ??= i === 0 ? makePlug(e.r) : i === 1 ? makeTable(e.r) : makeTalk(e.r), q = w.cam(f); e.c.position.set(q[0], q[1], q[2]); e.c.fov = q[6]; e.c.updateProjectionMatrix(); e.c.lookAt(q[3], q[4], q[5]); e.c.updateMatrixWorld(); w.update(f); e.p.render(w.scene, e.c, {focus: Math.hypot(q[0] - q[3], q[1] - q[4], q[2] - q[5]), aperture: w.ap, bloom: .1, exposure: 1.3, flash: 0, flashColor: '#fff', fringe: .006, fade: 1}, f);}); continueRender(hold);}, [ready, f, i, hold]);
  const cap = (t: string, x: number, z: number, c: string, size: number, st: React.CSSProperties) => f < x || f >= z ? null : <div style={{position: 'absolute', fontFamily: 'Manrope Variable', fontWeight: 700, fontSize: size, color: c, opacity: ss(f, x, x + 9) * (1 - ss(f, z - 7, z)), textAlign: 'center', whiteSpace: 'nowrap', textShadow: '0 0 16px #02060b', left: 0, width: W, ...st}}>{t}</div>;
  return <AbsoluteFill style={{background: '#02060b'}}><ATPremiumTypographyGate onReady={on}/>
    <canvas ref={a} width={W} height={H} style={{position: 'absolute'}}/>
    {i === 0 && <>{cap('New plug. Old socket.', 10, 44, TXT, 38, {top: 26})}{cap('It does not fit', 48, 88, BAD, 38, {top: 26})}{cap('Both sides must change', 98, 148, TXT, 38, {top: 26})}{cap('Connected', 153, 196, OK, 38, {top: 26})}{cap('The old plug stays out', 204, 999, AMB, 38, {top: 26})}</>}
    {i === 1 && <>{cap('Find the old RSA', 10, 84, AMB, 38, {top: 26})}{cap('Update it, or replace it', 92, 148, TXT, 38, {top: 26})}{cap('Test every pair', 154, 190, OK, 38, {top: 26})}{cap('Keep the old one out', 200, 999, BAD, 38, {top: 26})}</>}
    {i === 2 && <>{cap('One side changed', 8, 52, TXT, 38, {top: 26})}{cap('The other side can’t read it', 60, 88, BAD, 38, {top: 26})}{cap('Update both', 94, 134, TXT, 38, {top: 26})}{cap('Now they understand each other', 160, 196, OK, 38, {top: 26})}{cap('The old way stays closed', 206, 999, AMB, 38, {top: 26})}</>}
  </AbsoluteFill>;
};
registerRoot(() => <Composition id="Shot01Film" component={Film} width={W} height={H} fps={30} durationInFrames={LEN * 3}/>);
