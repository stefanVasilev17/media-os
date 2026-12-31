import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, Composition, continueRender, delayRender, registerRoot, useCurrentFrame} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../src/components/architectural-thinking/ATPremiumTypographyGate';
import {Post} from '../../src/episodes/ep00722/shot01Post';
import {makeView} from './worlds';
/** Nine still key frames: 0-2 concept A, 3-5 concept B, 6-8 concept C. */
const Still: React.FC = () => {
  const f = useCurrentFrame(), ref = useRef<HTMLCanvasElement>(null), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('world')), on = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {if (!ready || !ref.current) return; const r = new T.WebGLRenderer({canvas: ref.current, preserveDrawingBuffer: true}); r.setPixelRatio(1); r.setSize(1920, 1080, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap;
    const v = makeView(r, f), c = new T.PerspectiveCamera(v.fov, 16 / 9, .5, 400); c.position.set(...v.cam); c.lookAt(...v.at); c.updateMatrixWorld(); v.scene.traverse(o => {if (o.userData.face) {const d = c.position.clone().sub(o.position).normalize(); o.position.addScaledVector(d, o.userData.face); o.quaternion.copy(c.quaternion);}}); const p = new Post(r, 1920, 1080); p.render(v.scene, c, {focus: c.position.distanceTo(new T.Vector3(...v.focus)), aperture: v.ap, bloom: .12, exposure: 1.15, flash: 0, flashColor: '#fff', fringe: .01, fade: 1}, f); continueRender(hold);}, [ready, f, hold]);
  return <AbsoluteFill><ATPremiumTypographyGate onReady={on}/><canvas ref={ref} width={1920} height={1080}/></AbsoluteFill>;
};
registerRoot(() => <Composition id="Shot01Film" component={Still} width={1920} height={1080} fps={30} durationInFrames={9}/>);
