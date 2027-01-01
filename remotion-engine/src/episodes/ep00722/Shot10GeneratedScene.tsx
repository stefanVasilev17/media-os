import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, continueRender, delayRender, Img, useCurrentFrame, useVideoConfig} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../components/architectural-thinking/ATPremiumTypographyGate';
import {ss} from './shot01Kit';
import {Look, Post} from './shot01Post';
import type {ShotCue} from './shot01Timing';
import {AMB, BAD, OK, SOFT, TXT} from './shot09Kit';
import {SHOT09_STORY_END} from './shot09Timing';
import {makeHouse} from './shot10House';
import {CRACK, EXPOSE, FAKE, HOUSE, RECOVER, SPLIT, THIEF, World} from './shot10Kit';
import {makeLaptops} from './shot10Laptops';
import {makeBadge, makeCase} from './shot10Roles';
import {shot10Clock} from './shot10Timing';

type Props = {verifiedCues: readonly ShotCue[]; durationInFrames: number; previousLastFrameDataUri?: string};
const W = 1920, H = 1080, HALF = W / 2, CLOSE = 62;
/** CSS matrix that lays the W x H image on four projected corners (top left, top right, bottom right, bottom left). */
const onto = (q: {x: number; y: number}[]) => {
  const [a, b, c, d] = q, dx1 = b.x - c.x, dx2 = d.x - c.x, dy1 = b.y - c.y, dy2 = d.y - c.y, sx = a.x - b.x + c.x - d.x, sy = a.y - b.y + c.y - d.y, k = dx1 * dy2 - dx2 * dy1, g = (sx * dy2 - dx2 * sy) / k, h = (dx1 * sy - sx * dy1) / k;
  return `matrix3d(${[(b.x - a.x + g * b.x) / W, (b.y - a.y + g * b.y) / W, 0, g / W, (d.x - a.x + h * d.x) / H, (d.y - a.y + h * d.y) / H, 0, h / H, 0, 0, 1, 0, a.x, a.y, 0, 1].map(v => v.toFixed(9)).join(',')})`;
};
/** Another job of RSA: it hides the key of a message. One broken algorithm, two kinds of damage. */
export const Shot10GeneratedScene: React.FC<Props> = ({verifiedCues, durationInFrames, previousLastFrameDataUri}) => {
  const frame = useCurrentFrame(), f = shot10Clock(verifiedCues, durationInFrames)(frame), {width, height} = useVideoConfig(), full = useRef<HTMLCanvasElement>(null), left = useRef<HTMLCanvasElement>(null), right = useRef<HTMLCanvasElement>(null), old = useRef<HTMLDivElement>(null), eng = useRef<(ReturnType<typeof build> | undefined)[]>([]), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('SHOT10 3D world'));
  const enter = ss(f, SPLIT, SPLIT + 26), showF = enter < 1, showS = enter > 0;
  const build = useCallback((c: HTMLCanvasElement) => {
    const r = new T.WebGLRenderer({canvas: c, preserveDrawingBuffer: true, antialias: false, powerPreference: 'high-performance'}); r.setPixelRatio(1); r.setSize(width, height, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap;
    const once = <X extends World>(make: (q: T.WebGLRenderer) => X) => {let x: X | undefined; return () => x ??= make(r);};
    return {post: new Post(r, width, height), cam: new T.PerspectiveCamera(40, width / height, .1, 400), laptops: once(makeLaptops), house: once(makeHouse), safe: once(makeCase), badge: once(makeBadge)};
  }, [width, height]);
  const fontsReady = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {
    if (!ready || !full.current || !left.current || !right.current) return; const n = SHOT09_STORY_END + f, cv = [full.current, left.current, right.current];
    [showF, showS, showS].forEach((on, i) => {
      if (!on) return; const e = eng.current[i] ??= build(cv[i]), w = i === 1 ? e.safe() : i === 2 ? e.badge() : f >= HOUSE && f < THIEF ? e.house() : e.laptops(), p = w.cam(f), focus = Math.hypot(p[0] - p[3], p[1] - p[4], p[2] - p[5]), N = (a: number, b: number) => Math.sin(n / a + b) * .5 + Math.sin(n / (a * .43) + b * 2) * .25, d = focus * .0025 * ss(f, 0, 50);
      const look: Look = {focus, aperture: 1.6, bloom: .1, exposure: 1.26, flash: 0, flashColor: '#1f5f78', fringe: .006, fade: 1};
      e.cam.position.set(p[0] + N(23, 1) * d, p[1] + N(29, 2) * d, p[2]); e.cam.fov = p[6]; e.cam.updateProjectionMatrix(); e.cam.lookAt(p[3], p[4], p[5]); e.cam.rotateZ(N(37, 4) * .004 * ss(f, 0, 50)); e.cam.updateMatrixWorld(); w.update(f, e.cam); e.post.render(w.scene, e.cam, look, n);
      if (i === 0 && old.current && f < CLOSE + 20) {const q = e.laptops().quad(e.cam).map(v => ({x: (v.x + 1) * HALF, y: (1 - v.y) * H / 2})), m = {x: (q[0].x + q[2].x) / 2, y: (q[0].y + q[2].y) / 2}, k = 1 - ss(f, CLOSE, CLOSE + 18); old.current.style.transform = f <= 0 ? 'none' : onto(q.map(v => ({x: m.x + (v.x - m.x) * Math.max(.02, k), y: m.y + (v.y - m.y) * Math.max(.02, k)})));}
    }); continueRender(hold);
  }, [f, ready, build, hold, showF, showS]);
  const cap = (t: React.ReactNode, a: number, z: number, color: string, st: React.CSSProperties = {}) => f < a || f >= z ? null : <div style={{position: 'absolute', left: 0, top: 46, width: W, fontFamily: 'Manrope Variable', fontWeight: 700, fontSize: 56, color, opacity: ss(f, a, a + 9) * (1 - ss(f, z - 8, z)), textAlign: 'center', whiteSpace: 'nowrap', textShadow: '0 0 22px #02060b, 0 0 8px #02060b', ...st}}>{t}</div>;
  const L = {left: 0, width: HALF}, R = {left: HALF, width: HALF}, low = {top: 964}, inHouse = f >= HOUSE && f < THIEF;
  return <AbsoluteFill style={{background: '#02060b'}}>
    <ATPremiumTypographyGate onReady={fontsReady}/>
    <canvas ref={full} width={width} height={height} style={{position: 'absolute', width: W, height: H, visibility: showF ? 'visible' : 'hidden'}}/>
    {previousLastFrameDataUri && f < CLOSE + 18 && <div ref={old} style={{position: 'absolute', left: 0, top: 0, width: W, height: H, transformOrigin: '0 0', overflow: 'hidden'}}><Img src={previousLastFrameDataUri} style={{position: 'absolute', width: '100%', height: '100%'}}/><div style={{position: 'absolute', left: 0, top: 0, width: W, height: 150, background: '#2b4352', opacity: ss(f, 12, 34), fontFamily: 'Manrope Variable', fontWeight: 800, fontSize: 84, lineHeight: '146px', color: TXT, paddingLeft: 60}}>COFFEE PAYMENT<span style={{position: 'absolute', right: 130}}>×</span></div></div>}
    {[left, right].map((ref, i) => <div key={i} style={{position: 'absolute', left: i * HALF, top: (i ? -H : H) * (1 - enter), width: HALF, height: H, overflow: 'hidden', visibility: showS ? 'visible' : 'hidden'}}><canvas ref={ref} width={width} height={height} style={{position: 'absolute', left: -HALF / 2, width: W, height: H}}/>{i === 1 && <div style={{position: 'absolute', left: 0, top: 0, width: 4, height: H, background: '#5d7886'}}/>}</div>)}
    {inHouse && <div style={{position: 'absolute', left: 0, top: H - 300, width: W, height: 300, background: 'linear-gradient(transparent, rgba(2,6,11,.88))', opacity: ss(f, HOUSE + 14, HOUSE + 26) * (1 - ss(f, THIEF - 20, THIEF - 8))}}/>}
    {f > 1364 && <div style={{position: 'absolute', left: 0, top: H - 260, width: W, height: 260, background: 'linear-gradient(transparent, rgba(2,6,11,.92) 70%)', opacity: ss(f, 1364, 1380)}}/>}
    {cap('RSA has another job', 88, 156, TXT)}{cap('RSA locks the AES key', 172, 268, AMB)}{cap('AES locks the message', 280, 356, OK)}{cap('Separate from the coffee payment', 364, 440, TXT)}{cap('The key: RSA with OAEP', 458, 564, AMB, low)}{cap('The message: AES-GCM', 586, 642, OK)}{cap('Here, RSA hides a secret', 650, 706, TXT)}
    {cap('Strong door. The key is in a small box.', 774, CRACK - 4, TXT, low)}{cap('If RSA breaks, the box opens', CRACK, CRACK + 46, BAD, low)}{cap('The door was never broken', CRACK + 52, THIEF - 8, AMB, low)}
    {cap('A thief has the locked message', 952, RECOVER - 4, AMB)}{cap('If RSA breaks, the AES key comes out', RECOVER, EXPOSE - 4, BAD)}{cap('The message can be read', EXPOSE, 1128, BAD)}{cap('AES itself was never broken', 1132, SPLIT + 4, OK)}
    {cap('RSA HIDES A SECRET', SPLIT + 24, 9999, TXT, {...L, top: 44, fontSize: 48})}{cap('RSA PROVES IDENTITY', SPLIT + 24, 9999, TXT, {...R, top: 44, fontSize: 48})}{cap('If RSA breaks: secret exposed', SPLIT + 44, 9999, BAD, {...L, top: 110, fontSize: 38})}{cap('Secure connections', SPLIT + 24, FAKE, SOFT, {...R, top: 110, fontSize: 38})}{cap('If RSA breaks: fake accepted', FAKE + 8, 9999, BAD, {...R, top: 110, fontSize: 38})}
    {cap('Same broken RSA. Different damage.', 1372, 9999, AMB, {top: 958})}
  </AbsoluteFill>;
};
