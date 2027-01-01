import React, {useCallback, useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, Composition, continueRender, delayRender, random, registerRoot} from 'remotion';
import * as T from 'three';
import {ATPremiumTypographyGate} from '../../src/components/architectural-thinking/ATPremiumTypographyGate';
import {makeCafe} from '../../src/episodes/ep00722/shot01Cafe';
import {canvas, shatter, slab, studio} from '../../src/episodes/ep00722/shot01Kit';
import {Look, Post} from '../../src/episodes/ep00722/shot01Post';
import {chipArt, fit, mat, world} from '../../src/episodes/ep00722/shot04Kit';
/** EP00722 thumbnail directions, built from the film's own 3D models. Not part of the worker build. */
const F = '"Manrope Variable"';
type View = {scene: T.Scene; cam: number[]; focus: T.Vector3; look?: Partial<Look>};
const hot = (e: number) => new T.MeshStandardMaterial({color: '#2a0705', emissive: '#ff3a16', emissiveIntensity: e, roughness: .6});
type P = [number, number];
/** Plain typography, large enough to read at phone size. */
const visa = (g: CanvasRenderingContext2D) => {const q = g.createLinearGradient(0, 0, 2048, 1286); q.addColorStop(0, '#1f74a8'); q.addColorStop(1, '#082c52'); g.fillStyle = q; g.fillRect(0, 0, 2048, 1286); g.fillStyle = '#fff'; g.font = `italic 850 470px ${F}`; g.textAlign = 'right'; g.fillText('VISA', 1950, 1180);};
const cells = (key: string, w: number, h: number, n: number, hit: P, tight: number, loose: number) => {const out: P[] = []; for (let i = 0; out.length < n && i < 9000; i++) {const near = random(key + 'n' + i) < .5, a = random(key + 'a' + i) * 6.283, d = random(key + 'd' + i) * w * .22, p: P = near ? [hit[0] + Math.cos(a) * d, hit[1] + Math.sin(a) * d] : [(random(key + 'x' + i) - .5) * w, (random(key + 'y' + i) - .5) * h]; if (Math.abs(p[0]) < w / 2 && Math.abs(p[1]) < h / 2 && out.every(o => Math.hypot(o[0] - p[0], o[1] - p[1]) > (near ? tight : loose))) out.push(p);} return out;};
/** Push shards away from the hit: strong near it, almost whole at the rim. */
const burst = (list: ReturnType<typeof shatter>, hit: P, power: number, reach: number, depth: number) => list.forEach(({mesh, c, dist, k}) => {const g = power * Math.exp(-dist / reach), d = new T.Vector3(c.x - hit[0], c.y - hit[1], 0).normalize(); mesh.position.set(c.x + d.x * g, c.y + d.y * g, (k[3] * .5 + .8) * g * depth); mesh.rotation.set(k[4] * g * .3, k[5] * g * .3, k[0] * g * .16);});
const dust = (s: T.Object3D, n: number, hit: T.Vector3, spread: number, size: number) => {const m = new T.InstancedMesh(new T.TetrahedronGeometry(size), new T.MeshStandardMaterial({color: '#ff9a6a', emissive: '#ff4a1c', emissiveIntensity: .9, roughness: .6}), n), o = new T.Object3D(); for (let i = 0; i < n; i++) {const a = random('u' + i) * 6.283, d = (.15 + random('v' + i) ** .7) * spread; o.position.set(hit.x + Math.cos(a) * d, hit.y + Math.sin(a) * d * .8, hit.z + random('w' + i) * spread * .7); o.rotation.set(i, i * 2, i * 3); o.scale.setScalar(.3 + random('z' + i) * 1.3); o.updateMatrix(); m.setMatrixAt(i, o.matrix);} m.frustumCulled = false; s.add(m);};

/** A: the card has exploded, the terminal behind it still says APPROVED. */
const viewA = (r: T.WebGLRenderer): View => {
  const w = makeCafe(r); w.update(129); const s = w.scene, card = s.children.find(o => o instanceof T.Group && o.children.length > 4 && o.position.y > 13) as T.Group, term = s.children.find(o => o instanceof T.Group && o.position.y === 4.7) as T.Group;
  term.position.set(6.2, 8.9, -1); term.rotation.set(-.2, -.2, .03); term.scale.setScalar(1.12);
  term.children.forEach(o => {const m = (o as T.Mesh).material; if (m instanceof T.MeshBasicMaterial && m.map) {const yes = o.position.z > .945; m.opacity = yes ? 1 : 0; o.visible = yes; m.color.setScalar(1.25);} if (o instanceof T.PointLight) o.intensity = 210;});
  card.visible = false;
  const W = 8.6, H = 5.4, hit: P = [.9, .95], face = new T.MeshStandardMaterial({map: fit(canvas(2048, 1286, visa), W, H), roughness: .7, metalness: .1});
  const c = new T.Group(), list = shatter(W, H, .36, .2, cells('k', W, H, 46, hit, .36, .95), face, hot(2.4), hit); list.forEach(q => c.add(q.mesh)); burst(list, hit, 1.5, 1.35, 1.5); s.add(c); c.position.set(-4.2, 11.35, 9); c.rotation.set(-.04, .22, .07); c.scale.setScalar(1.22); dust(c, 200, new T.Vector3(hit[0], hit[1], .4), 4.6, .06);
  const chip = slab(1.5, 1.18, .1, .2, .012, new T.MeshStandardMaterial({map: fit(canvas(1024, 800, chipArt), 1.5, 1.18), roughness: .5, metalness: .3})); const near = list.reduce((a, b) => Math.hypot(b.c.x + 2.9, b.c.y - .9) < Math.hypot(a.c.x + 2.9, a.c.y - .9) ? b : a); chip.position.set(-2.9 - near.c.x, .9 - near.c.y, .14); near.mesh.add(chip);
  const fire = new T.PointLight('#ff4a1e', 160, 16, 1.7); fire.position.set(hit[0], hit[1], -.8); c.add(fire); const front = new T.PointLight('#e6f4ff', 90, 40, 1.6); front.position.set(-9, 15, 22); s.add(front);
  s.children.filter(o => o instanceof T.Group && o.position.x === -10.5).forEach(o => {o.visible = false;}); s.children.forEach(o => {if (o instanceof T.Sprite && o.position.z > -30) o.visible = false;});
  return {scene: s, cam: [-.2, 11.4, 29, .3, 10.2, 0, 35], focus: new T.Vector3(-4, 10, 9.6), look: {aperture: 5, bloom: .12, exposure: 1.3}};
};
/** B: a wall called RSA is blown open behind one untouched VISA card. */
const viewB = (r: T.WebGLRenderer): View => {
  const w = world(r, '#070f18', 90, 190), {s, sun, hemi, card, put, box, lamp} = w; sun.position.set(-30, 50, 60); sun.intensity = 2.6; hemi.intensity = .55;
  const W = 78, H = 34, hit: P = [25, 10.5], face = new T.MeshStandardMaterial({map: fit(canvas(3120, 1360, g => {g.fillStyle = '#2b5d7c'; g.fillRect(0, 0, 3120, 1360); for (let i = 0; i < 5000; i++) {g.fillStyle = `rgba(${random('q' + i) > .5 ? '255,255,255' : '0,0,0'},.035)`; g.fillRect(random('qx' + i) * 3120, random('qy' + i) * 1360, 6 + random('qw' + i) * 90, 3);} g.fillStyle = '#f2f7fa'; g.textAlign = 'center'; g.textBaseline = 'middle'; g.font = `850 1180px ${F}`; g.fillText('RSA', 1500, 740);}), W, H), roughness: .8});
  const wall = new T.Group(), list = shatter(W, H, 1, 3.4, cells('w', W, H, 74, hit, 2.6, 5.4), face, hot(1.5), hit); list.forEach(q => {q.mesh.receiveShadow = true; wall.add(q.mesh);}); burst(list, hit, 6.5, 9, 1.5); wall.position.set(0, 21, -12); s.add(wall); dust(wall, 260, new T.Vector3(hit[0], hit[1], 4), 30, .42);
  const fire = lamp('#ff5a24', 5200, 25, 32, -18, 90); fire.decay = 1.5; lamp('#ff7a3c', 500, 27, 34, 6, 46);
  box(260, 2, 160, mat('#0e1b27', 0, .9), 0, -1, 0);
  const c = card('#2a7fb4', .68), front = slab(34, 21.4, .1, 1.3, .02, new T.MeshStandardMaterial({map: fit(canvas(2048, 1286, visa), 34, 21.4), roughness: .66})); front.position.z = .46; c.add(front); put(c, -14, 7.4, 21); c.rotation.set(-.08, .26, .05); lamp('#dff2ff', 420, -24, 20, 42, 60);
  return {scene: s, cam: [1, 15, 74, .5, 18.2, 0, 36], focus: new T.Vector3(-14, 9, 20), look: {aperture: 2.4, bloom: .12, exposure: 1.25}};
};
/** C: macro of the card's gold chip with RSA inside, cracked open. */
const viewC = (r: T.WebGLRenderer): View => {
  const s = new T.Scene(); s.background = new T.Color('#050b12'); s.environment = studio(r, .7); s.environmentIntensity = .55;
  const art = canvas(3072, 1920, g => {const q = g.createLinearGradient(0, 0, 3072, 1920); q.addColorStop(0, '#2b7fae'); q.addColorStop(1, '#0b2b49'); g.fillStyle = q; g.fillRect(0, 0, 3072, 1920); g.strokeStyle = 'rgba(160,225,245,.13)'; g.lineWidth = 3; for (let i = 0; i < 60; i++) {g.beginPath(); for (let x = 0; x <= 3072; x += 24) g.lineTo(x, i * 40 - 200 + Math.sin(x / 390 + i * .13) * 120); g.stroke();} g.fillStyle = '#f1f8fc'; g.font = `italic 850 470px ${F}`; g.textAlign = 'right'; g.fillText('VISA', 2800, 1640);});
  const plate = slab(48, 30, .9, 2, .1, [new T.MeshStandardMaterial({map: fit(art, 48, 30), roughness: .7, metalness: .1}), mat('#2a6a98')]); plate.receiveShadow = true; s.add(plate);
  const W = 21, H = 16.4, hit: P = [6.6, 5.2], gold = new T.MeshStandardMaterial({map: fit(canvas(2048, 1600, g => {g.save(); g.scale(2, 2); chipArt(g); g.restore(); g.fillStyle = '#c99a45'; g.beginPath(); g.roundRect(330, 430, 1388, 740, 120); g.fill(); g.strokeStyle = '#4a300c'; g.lineWidth = 40; g.stroke(); g.fillStyle = '#2a1905'; g.textAlign = 'center'; g.textBaseline = 'middle'; g.font = `850 640px ${F}`; g.fillText('RSA', 1024, 830);}), W, H), roughness: .5, metalness: .35});
  const chip = new T.Group(), list = shatter(W, H, 2.2, 1.1, cells('c', W, H, 44, hit, 1.2, 2.7), gold, hot(2.1), hit); list.forEach(q => chip.add(q.mesh)); burst(list, hit, 2.3, 3.7, 1.4); chip.position.set(-7.5, 3.2, 1.35); s.add(chip); dust(chip, 220, new T.Vector3(hit[0], hit[1], 1.5), 13, .15);
  const sun = new T.DirectionalLight('#fff0dc', 2.8); sun.position.set(-20, 26, 40); sun.castShadow = true; sun.shadow.mapSize.set(2048, 2048); sun.shadow.normalBias = .05; Object.assign(sun.shadow.camera, {left: -30, right: 30, top: 24, bottom: -24, near: 1, far: 110}); s.add(sun);
  const fire = new T.PointLight('#ff4a1e', 900, 30, 1.6); fire.position.set(-.9, 8.4, 1.2); s.add(fire);
  return {scene: s, cam: [7, -11, 43, 1.2, -.3, 0, 36], focus: new T.Vector3(-4, 4, 2), look: {aperture: 5, bloom: .12, exposure: 1.2}};
};
const Brand = () => <div style={{position: 'absolute', left: 54, top: 46, display: 'flex', alignItems: 'center', gap: 18, fontSize: 34, fontWeight: 800, letterSpacing: '.06em', textShadow: '0 2px 14px #000'}}><div style={{width: 8, height: 44, background: '#3fd0ee'}}/>ARCHITECTURAL THINKING</div>;
const big: React.CSSProperties = {position: 'absolute', fontWeight: 850, lineHeight: .92, letterSpacing: '-.04em', textShadow: '0 6px 0 #0006,0 10px 50px #000,0 0 90px #000'};
const views = {A: viewA, B: viewB, C: viewC};
const Thumb: React.FC<{id: 'A' | 'B' | 'C'}> = ({id}) => {
  const ref = useRef<HTMLCanvasElement>(null), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('thumbnail')), go = useCallback(() => setReady(true), []);
  useLayoutEffect(() => {if (!ready || !ref.current) return; const r = new T.WebGLRenderer({canvas: ref.current, preserveDrawingBuffer: true}); r.setPixelRatio(1); r.setSize(1920, 1080, false); r.shadowMap.enabled = true; r.shadowMap.type = T.PCFSoftShadowMap;
    const v = views[id](r), c = v.cam, cam = new T.PerspectiveCamera(c[6], 16 / 9, .5, 400); cam.position.set(c[0], c[1], c[2]); cam.lookAt(c[3], c[4], c[5]); cam.updateMatrixWorld();
    new Post(r, 1920, 1080).render(v.scene, cam, {focus: -v.focus.clone().applyMatrix4(cam.matrixWorldInverse).z, aperture: 6, bloom: .12, exposure: 1.2, flash: 0, flashColor: '#fff', fringe: .004, fade: 1, ...v.look}, 1); continueRender(hold);
  }, [ready, id, hold]);
  return <AbsoluteFill style={{background: '#000', color: '#fff', fontFamily: F}}><ATPremiumTypographyGate onReady={go}/><canvas ref={ref} width={1920} height={1080}/>
    {id === 'A' && <><div style={{position: 'absolute', inset: 0, background: 'linear-gradient(0deg,#000d 0%,#0000 42%)'}}/><div style={{...big, left: 54, bottom: 58, fontSize: 236}}>RSA <span style={{color: '#ff5a36'}}>BREAKS</span></div></>}
    {id === 'B' && <div style={{...big, right: 64, bottom: 96, fontSize: 170, textAlign: 'right', color: '#ffd34d'}}>STILL<br/>SAFE?</div>}
    {id === 'C' && <div style={{...big, right: 64, top: 150, fontSize: 176, textAlign: 'right'}}>1 WEAK<br/><span style={{color: '#ffd34d'}}>SPOT</span></div>}
    <div style={{position: 'absolute', inset: 0, background: 'radial-gradient(ellipse 800px 190px at 260px 50px,#000c,#0000)'}}/><Brand/></AbsoluteFill>;
};
registerRoot(() => <>{(['A', 'B', 'C'] as const).map(id => <Composition key={id} id={`THUMB-${id}`} component={Thumb} defaultProps={{id}} width={1920} height={1080} fps={30} durationInFrames={1}/>)}</>);
