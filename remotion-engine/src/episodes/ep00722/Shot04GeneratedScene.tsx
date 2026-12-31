import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, continueRender, delayRender, Img, useCurrentFrame, useVideoConfig} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {canvas, keys, slab, ss} from './shot01Kit';
import {Look, Post} from './shot01Post';
import type {ShotCue} from './shot01Timing';
import {makeBorder} from './shot03Border';
import {SHOT03_STORY_END} from './shot03Timing';
import {CUT, makeArena} from './shot04Arena';
import {IN, makeFortress, OUT} from './shot04Fortress';
import {cert, cover, fit, lens, mat} from './shot04Kit';
import {shot04Clock} from './shot04Timing';

type Props = {verifiedCues: readonly ShotCue[]; durationInFrames: number; previousLastFrameDataUri?: string};
/** The world SHOT03 ended in, where the forged paper keeps copying itself. */
const makeCopies = (r: T.WebGLRenderer) => {
  const b = makeBorder(r), art = canvas(1000, 1300, cert), geo = slab(11.85, 15.4, .4, .4, .05, mat('#989180')), face = [new T.MeshStandardMaterial({map: fit(art.clone(), 11.85, 15.4), roughness: .86}), mat('#989180')], wall = Array.from({length: 44}, (_, i) => {const m = new T.Mesh(geo.geometry, face), x = 90 + (i % 11 - 5) * 12.8, y = 9 + Math.floor(i / 11) * 16.4; m.castShadow = m.receiveShadow = true; b.scene.add(m); return {m, x, y, z: 14 - Math.floor(i / 11) * 2, a: 60 + Math.hypot(x - 100, y - 13) * .62};}), sheet = cover(b.scene, 11.85, 15.4, art, '#b9b9b9');
  return {scene: b.scene, light: b.light, cam: (f: number) => {const p = b.cam(SHOT03_STORY_END); return keys(Math.max(f, 6), [[6, ...p], [60, 90, 13.2, 62, 91, 13, 22, 43], [108, 92, 19, 84, 91, 20, 18, 47], [146, 91, 20, 88, 91, 20.5, 18, 47]]);}, update: (f: number, c: T.PerspectiveCamera) => {b.update(SHOT03_STORY_END + f);
    wall.forEach(({m, x, y, z, a}) => {const t = ss(f, a, a + 16); m.visible = t > 0; m.position.set(100 + (x - 100) * t, 13 + (y - 13) * t + Math.sin(t * Math.PI) * 3, 20 + (z - 20) * t + Math.sin(t * Math.PI) * 5); m.rotation.set(0, Math.sin(t * Math.PI) * .7, Math.sin(t * Math.PI) * .2);});
    const t = ss(f, 124, CUT - 1); sheet.visible = f > 124; sheet.position.set(100, 13, 23).lerp(lens(c, 0, -1.1, -5), t); sheet.quaternion.copy(c.quaternion); sheet.rotateZ(Math.sin(t * Math.PI) * .5);}};
};
/** A copied paper proves nothing; a fresh question does. One rally, with a look inside the chip. */
export const Shot04GeneratedScene: React.FC<Props> = ({verifiedCues, durationInFrames, previousLastFrameDataUri}) => {
  const frame = useCurrentFrame(), f = shot04Clock(verifiedCues, durationInFrames)(frame), {width, height} = useVideoConfig(), ref = useRef<HTMLCanvasElement>(null), eng = useRef<ReturnType<typeof build> | null>(null), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('SHOT04 3D world'));
  const build = useCallback((c: HTMLCanvasElement) => {
    const r = new T.WebGLRenderer({canvas: c, preserveDrawingBuffer: true, antialias: false, powerPreference: 'high-performance'}); r.setPixelRatio(1); r.setSize(width, height, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap;
    const once = <X,>(make: (q: T.WebGLRenderer) => X) => {let x: X | undefined; return () => x ??= make(r);};
    return {post: new Post(r, width, height), cam: new T.PerspectiveCamera(40, width / height, .1, 400), copies: once(makeCopies), arena: once(makeArena), fortress: once(makeFortress)};
  }, [width, height]);
  const fontsReady = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {
    if (!ready || !ref.current) return; const e = eng.current ??= build(ref.current), first = f < CUT, w = first ? e.copies() : f >= IN && f < OUT ? e.fortress() : e.arena(), p = w.cam(f), focus = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]); if (first) e.copies().light(p[3]);
    const look: Look = {focus, aperture: first ? 7 : 6, bloom: .1, exposure: 1.12, flash: 0, flashColor: '#1f5f78', fringe: .012, fade: 1}, hit = [214, 262, 802, 838, 867].reduce((a, h) => a + (f >= h ? Math.exp(-(f - h) / 5) : 0), 0) * (first || f >= IN && f < OUT ? 0 : .12), n = SHOT03_STORY_END + f;
    const N = (a: number, b: number) => Math.sin(n / a + b) * .5 + Math.sin(n / (a * .43) + b * 2) * .25, d = focus * .0025;
    e.cam.position.set(p[0] + N(23, 1) * d + Math.sin(f * 2.4) * hit, p[1] + N(29, 2) * d + Math.cos(f * 3.1) * hit, p[2]); e.cam.fov = p[6]; e.cam.updateProjectionMatrix(); e.cam.lookAt(p[3], p[4], p[5]); e.cam.rotateZ(N(37, 4) * .004); e.cam.updateMatrixWorld();
    w.update(f, e.cam); e.post.render(w.scene, e.cam, look, n); continueRender(hold);
  }, [f, ready, build, hold]);
  return <AbsoluteFill style={{background: '#000'}}>
    <ATPremiumTypographyGate onReady={fontsReady}/>
    <canvas ref={ref} width={width} height={height} style={{width: 1920, height: 1080}}/>
    {previousLastFrameDataUri && frame < 10 && <Img src={previousLastFrameDataUri} style={{position: 'absolute', inset: 0, width: '100%', height: '100%', opacity: 1 - ss(frame, 0, 10)}}/>}
  </AbsoluteFill>;
};
