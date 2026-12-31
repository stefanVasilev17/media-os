import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, Composition, continueRender, delayRender, registerRoot, useCurrentFrame} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../src/components/architectural-thinking/ATPremiumTypographyGate';
import {Post} from '../../src/episodes/ep00722/shot01Post';
import {Clip, LEN, makeClip} from './worlds';
/** Frames 0-209 concept A, 210-419 concept B, 420-629 concept C: three short moving sketches. */
const Film: React.FC = () => {
  const frame = useCurrentFrame(), i = Math.floor(frame / LEN), f = frame % LEN, ref = useRef<HTMLCanvasElement>(null), eng = useRef<{r: T.WebGLRenderer; p: Post; c: T.PerspectiveCamera; w: Record<number, Clip>} | null>(null), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('world')), on = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {if (!ready || !ref.current) return; if (!eng.current) {const r = new T.WebGLRenderer({canvas: ref.current, preserveDrawingBuffer: true}); r.setPixelRatio(1); r.setSize(1280, 720, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap; eng.current = {r, p: new Post(r, 1280, 720), c: new T.PerspectiveCamera(45, 16 / 9, .5, 400), w: {}};}
    const e = eng.current, w = e.w[i] ??= makeClip(e.r, i), q = w.cam(f); e.c.position.set(q[0], q[1], q[2]); e.c.fov = q[6]; e.c.updateProjectionMatrix(); e.c.lookAt(q[3], q[4], q[5]); e.c.updateMatrixWorld(); w.update(f, e.c); e.p.render(w.scene, e.c, {focus: Math.hypot(q[0] - q[3], q[1] - q[4], q[2] - q[5]), aperture: w.ap ?? 5, bloom: .16, exposure: 1.62, flash: 0, flashColor: '#fff', fringe: .01, fade: 1}, f); continueRender(hold);}, [ready, f, i, hold]);
  return <AbsoluteFill><ATPremiumTypographyGate onReady={on}/><canvas ref={ref} width={1280} height={720}/></AbsoluteFill>;
};
registerRoot(() => <Composition id="Shot01Film" component={Film} width={1280} height={720} fps={30} durationInFrames={LEN * 3}/>);
