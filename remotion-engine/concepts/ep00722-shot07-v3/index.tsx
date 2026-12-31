import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, Composition, continueRender, delayRender, registerRoot, useCurrentFrame} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../src/components/architectural-thinking/ATPremiumTypographyGate';
import {ss} from '../../src/episodes/ep00722/shot01Kit';
import {Post} from '../../src/episodes/ep00722/shot01Post';
import {makeShop} from './shop';
const W = 1280, H = 720;
type Eng = {r: T.WebGLRenderer; p: Post; c: T.PerspectiveCamera; s: ReturnType<typeof makeShop>};
/** One cafe becomes two: the same payment with and without a connection. */
const Film: React.FC = () => {
  const f = useCurrentFrame(), refs = [useRef<HTMLCanvasElement>(null), useRef<HTMLCanvasElement>(null)], eng = useRef<Eng[]>([]), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('shops')), on = useCallback(() => setReady(true), []), k = ss(f, 44, 74);
  useLayoutEffect(() => {if (!ready) return; [0, 1].forEach(i => {const cv = refs[i].current; if (!cv) return; if (!eng.current[i]) {const r = new T.WebGLRenderer({canvas: cv, preserveDrawingBuffer: true}); r.setPixelRatio(1); r.setSize(W, H, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap; eng.current[i] = {r, p: new Post(r, W, H), c: new T.PerspectiveCamera(42, W / H, .5, 300), s: makeShop(r, i === 0)};}
    const e = eng.current[i], q = e.s.cam(f); e.c.position.set(q[0], q[1], q[2]); e.c.fov = q[6]; e.c.updateProjectionMatrix(); e.c.lookAt(q[3], q[4], q[5]); e.c.updateMatrixWorld(); e.s.update(f); e.p.render(e.s.scene, e.c, {focus: Math.hypot(q[0] - q[3], q[1] - q[4], q[2] - q[5]), aperture: 3, bloom: .1, exposure: i ? 1.25 : 1.3, flash: 0, flashColor: '#fff', fringe: .006, fade: 1}, f);}); continueRender(hold);}, [ready, f, hold]);
  const cap = (t: string, a: number, z: number, c: string, st: React.CSSProperties) => <div style={{position: 'absolute', fontFamily: 'Manrope Variable', fontWeight: 700, color: c, opacity: ss(f, a, a + 10) * (1 - ss(f, z - 8, z)), whiteSpace: 'nowrap', ...st}}>{t}</div>, half = W / 2;
  return <AbsoluteFill style={{background: '#02060b'}}><ATPremiumTypographyGate onReady={on}/>
    <div style={{position: 'absolute', left: 0, top: 0, width: W - half * k, height: H, overflow: 'hidden'}}><canvas ref={refs[0]} width={W} height={H} style={{position: 'absolute', left: -half / 2 * k}}/></div>
    <div style={{position: 'absolute', left: W - half * k, top: 0, width: half, height: H, overflow: 'hidden'}}><canvas ref={refs[1]} width={W} height={H} style={{position: 'absolute', left: -half / 2}}/><div style={{position: 'absolute', left: 0, top: 0, width: 3, height: H, background: '#5d7886'}}/></div>
    {cap('CITY SHOP', 70, 999, '#e8f2f6', {left: 0, width: half, textAlign: 'center', top: 40, fontSize: 34})}{cap('Internet works', 74, 999, '#6fd3a4', {left: 0, width: half, textAlign: 'center', top: 84, fontSize: 25})}
    {cap('REMOTE SHOP', 70, 999, '#e8f2f6', {left: half, width: half, textAlign: 'center', top: 40, fontSize: 34})}{cap('No internet', 74, 999, '#ee8570', {left: half, width: half, textAlign: 'center', top: 84, fontSize: 25})}
    {cap('Paid', 192, 999, '#6fd3a4', {left: 0, width: half, textAlign: 'center', bottom: 44, fontSize: 40})}{cap('Terminal works. Payment lost.', 192, 999, '#ee8570', {left: half, width: half, textAlign: 'center', bottom: 44, fontSize: 32})}
  </AbsoluteFill>;
};
registerRoot(() => <Composition id="Shot01Film" component={Film} width={W} height={H} fps={30} durationInFrames={240}/>);
