import React, {useLayoutEffect, useRef, useState} from 'react';
import {AbsoluteFill, Composition, continueRender, delayRender, random, registerRoot} from 'remotion';
import * as T from 'three';
// @ts-ignore bundled by webpack as a URL
import face from './open-sans-latin-800-italic.woff2';
import {canvas, roundRect, shatter, slab, softDot, studio} from '../../src/episodes/ep00722/shot01Kit';
import {Post} from '../../src/episodes/ep00722/shot01Post';
import {fit} from '../../src/episodes/ep00722/shot04Kit';
/** EP009 thumbnails after the Director's reference EP00722: what breaks on the left, what survives on the right. Not part of the worker build. */
const F = 'ThumbSans', LIME = '#b6ff00', GREEN = '#35ff5a', CY = '#35f0e0', RED = '#ff2418', VIO = '#c04dff';
type P = [number, number]; type G = CanvasRenderingContext2D; type Id = 'A' | 'B';
const v = (x: number, y: number, z: number) => new T.Vector3(x, y, z), rn = (k: string) => random(k) * 2 - 1;
const neon = (g: G, c: string, b: number, draw: () => void) => {g.shadowColor = c; g.shadowBlur = b; draw(); draw(); g.shadowBlur = 0;};
const glow = (w: number, h: number, draw: (g: G) => void, k = 1.2, add = false) => new T.MeshBasicMaterial({map: canvas(w, h, draw), color: new T.Color(k, k, k), transparent: true, depthWrite: false, side: T.DoubleSide, blending: add ? T.AdditiveBlending : T.NormalBlending});
const tube = (p: T.Vector3[], r: number, c: string, k: number, closed = false, soft = true) => new T.Mesh(new T.TubeGeometry(new T.CatmullRomCurve3(p, closed, soft ? 'centripetal' : 'catmullrom', soft ? .5 : 0), 260, r, 12, closed), new T.MeshBasicMaterial({color: new T.Color(c).multiplyScalar(k)}));
const stone = (g: G, w: number, h: number, a: string, b: string, key: string) => {const q = g.createLinearGradient(0, 0, w, h); q.addColorStop(0, a); q.addColorStop(1, b); g.fillStyle = q; g.fillRect(0, 0, w, h); for (let i = 0; i < 1500; i++) {g.fillStyle = `rgba(${random(key + 'c' + i) > .5 ? '255,200,255' : '0,0,0'},${random(key + 'o' + i) * .1})`; const s = 3 + random(key + 's' + i) * 26; g.fillRect(random(key + 'x' + i) * w, random(key + 'y' + i) * h, s, s * .4);}};

const stage = (r: T.WebGLRenderer) => {
  const s = new T.Scene(); s.environment = studio(r, .3); s.environmentIntensity = .55; s.backgroundIntensity = 1.5;
  s.background = canvas(1920, 1080, g => {g.fillStyle = '#04040c'; g.fillRect(0, 0, 1920, 1080); const q = (x: number, y: number, d: number, c: string) => {const o = g.createRadialGradient(x, y, 0, x, y, d); o.addColorStop(0, c); o.addColorStop(1, 'rgba(0,0,0,0)'); g.fillStyle = o; g.fillRect(0, 0, 1920, 1080);};
    q(180, 660, 760, 'rgba(120,20,170,.8)'); q(640, 800, 520, 'rgba(160,14,90,.55)'); q(1480, 700, 700, 'rgba(6,96,70,.55)'); q(1800, 300, 560, 'rgba(20,50,150,.5)');});
  const light = (c: string, i: number, x: number, y: number, z: number, d = 70) => {const l = new T.PointLight(c, i, d, 1.5); l.position.set(x, y, z); s.add(l);};
  const dot = softDot();
  const spr = (c: string, k: number, o: number, x: number, y: number, z: number, sx: number, sy = sx, add = true) => {const m = new T.Sprite(new T.SpriteMaterial({map: dot, color: new T.Color(c).multiplyScalar(k), transparent: true, opacity: o, depthWrite: false, blending: add ? T.AdditiveBlending : T.NormalBlending})); m.position.set(x, y, z); m.scale.set(sx, sy, 1); s.add(m);};
  /* smoke on the left */
  for (let i = 0; i < 70; i++) spr(i % 3 ? '#7a22b8' : '#b81f86', .55, .11, -30 + rn('px' + i) * 13, -9 + random('py' + i) * 20, -14 + rn('pz' + i) * 4, 9 + random('ps' + i) * 9);
  /* globe with a network, top right */
  const earth = new T.Mesh(new T.SphereGeometry(15, 64, 48), new T.MeshBasicMaterial({color: new T.Color('#0b2468').multiplyScalar(.9)})); earth.position.set(38, 6, -22); s.add(earth);
  for (let i = 0; i < 2200; i++) {const a = random('ga' + i) * 6.283, b = Math.acos(rn('gb' + i)), n = v(Math.sin(b) * Math.cos(a), Math.cos(b), Math.abs(Math.sin(b) * Math.sin(a))); if (Math.sin(n.x * 7 + 1) + Math.cos(n.y * 6) + Math.sin(n.z * 5 + n.x * 3) < .5) continue; spr(i % 9 ? '#4f8dff' : '#9dff5a', 2.2, .95, 38 + n.x * 15.1, 6 + n.y * 15.1, -22 + n.z * 15.1, .42);}
  const rim = new T.Mesh(new T.RingGeometry(14.9, 15.4, 128), new T.MeshBasicMaterial({color: new T.Color('#5aa2ff').multiplyScalar(2.2)})); rim.position.set(38, 6, -21.9); s.add(rim);
  const arc = (a: P, b: P, c: P) => {s.add(tube([v(a[0], a[1], -7), v(b[0], b[1], -6), v(c[0], c[1], -7)], .05, '#6fa8ff', 1.2)); [a, c].forEach(p => {spr('#a8ff3a', 2, .9, p[0], p[1], -6.5, 1.9); spr('#ffffff', 2, 1, p[0], p[1], -6.3, .8);});}; arc([27.5, 15.6], [34, 15.5], [36.4, 9]); arc([28.6, 9.4], [33, 4.5], [35.6, -1.6]);
  return {s, light, spr};
};
type Stage = ReturnType<typeof stage>;
const at = (st: Stage, o: T.Object3D, x: number, y: number, z: number, rx = 0, ry = 0, rz = 0) => {o.position.set(x, y, z); o.rotation.set(rx, ry, rz); st.s.add(o); return o;};
const PW = 12, PH = 23.5;
const screen = (g: G, w: number, h: number, top: string, big: string, c: string, lit: boolean) => {
  g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillStyle = lit ? '#fff' : '#ffd9d4'; neon(g, c, lit ? 40 : 30, () => {g.font = `italic 800 ${w * .2}px ${F}`; g.fillText(top, w / 2, h * .55); g.font = `italic 800 ${w * .285}px ${F}`; g.fillText(big, w / 2, h * .66);});};
/** The phone that misses the update: a heavy slab, cracked and hot inside. */
const broken = (st: Stage, x: number, y: number, z: number, hit: P, label: [string, string] = ['iOS', '27.2.1']) => {
  const g = new T.Group(), w = PW, h = PH, k = 90, pts: P[] = [];
  for (let i = 0; pts.length < 74 && i < 9000; i++) {const near = i % 5 < 3, a = random('pa' + i) * 6.283, q = random('pd' + i) * 5.2, p: P = near ? [hit[0] + Math.cos(a) * q, hit[1] + Math.sin(a) * q] : [rn('qx' + i) * w / 2, rn('qy' + i) * h / 2]; if (Math.abs(p[0]) < w / 2 && Math.abs(p[1]) < h / 2 && pts.every(o => Math.hypot(o[0] - p[0], o[1] - p[1]) > (near ? .62 : 1.9))) pts.push(p);}
  const art = (c: G, e: boolean) => {const W = w * k, H = h * k; if (e) {c.fillStyle = '#000'; c.fillRect(0, 0, W, H);} else stone(c, W, H, '#3a2746', '#15101d', 'st'); const cx = W / 2 + hit[0] * k, cy = H / 2 - hit[1] * k, q = c.createRadialGradient(cx, cy, 0, cx, cy, 760); q.addColorStop(0, e ? 'rgba(255,60,10,.9)' : 'rgba(255,60,20,.7)'); q.addColorStop(.45, 'rgba(190,10,30,.34)'); q.addColorStop(1, 'rgba(0,0,0,0)'); c.fillStyle = q; c.fillRect(0, 0, W, H);
    c.strokeStyle = e ? '#4a1030' : '#8a6aa0'; c.lineWidth = 26; c.beginPath(); c.roundRect(28, 28, W - 56, H - 56, 150); c.stroke(); c.fillStyle = e ? '#000' : '#09060d'; c.beginPath(); c.roundRect(W / 2 - 130, 84, 260, 60, 30); c.fill(); screen(c, W, H, label[0], label[1], RED, false);};
  const map = fit(canvas(w * k, h * k, c => art(c, false)), w, h), em = fit(canvas(w * k, h * k, c => art(c, true)), w, h);
  shatter(w, h, 1.7, 1.9, pts, new T.MeshStandardMaterial({map, roughness: .32, metalness: .5, emissive: '#fff', emissiveMap: em, emissiveIntensity: 1.25}), new T.MeshStandardMaterial({color: '#2a0805', emissive: '#ff3208', emissiveIntensity: 3.4}), hit)
    .forEach(({mesh, c, dist, k: q}) => {const o = .07 + 1.9 * Math.exp(-dist / 2.1), e = v(c.x - hit[0], c.y - hit[1], 0).normalize(); mesh.position.set(c.x + e.x * o, c.y + e.y * o, (q[3] * .5 + .7) * o * 1.5); mesh.rotation.set(q[4] * o * .3, q[5] * o * .3, q[0] * o * .14); g.add(mesh);});
  const edge = new T.MeshStandardMaterial({color: '#8d7fa0', roughness: .25, metalness: .95}), ring = roundRect(w + 1.1, h + 1.1, 2.2); ring.holes.push(roundRect(w + .1, h + .1, 1.75)); const fr = new T.Mesh(new T.ExtrudeGeometry(ring, {depth: 1.5, bevelEnabled: true, bevelSize: .12, bevelThickness: .12, bevelSegments: 3, curveSegments: 14}), edge); fr.position.z = -1.3; g.add(fr);
  const core = new T.Mesh(new T.PlaneGeometry(w - .5, h - .5), new T.MeshBasicMaterial({color: new T.Color('#ff3a0a').multiplyScalar(1.5)})); core.position.z = -.9; g.add(core);
  g.scale.setScalar(.84); at(st, g, x, y, z, -.04, .3, .13); return g;
};
/** The updated phone. */
const whole = (st: Stage, x: number, y: number, z: number, s = 1) => {
  const g = new T.Group(); g.add(slab(PW + 1, PH + 1, 1.9, 2.2, .3, new T.MeshStandardMaterial({color: '#9fc4ff', roughness: .18, metalness: 1})));
  const k = 90, W = PW * k, H = PH * k, m = new T.Mesh(new T.ShapeGeometry(roundRect(PW, PH, 1.8), 16), new T.MeshBasicMaterial({color: new T.Color(1.06, 1.06, 1.06), map: fit(canvas(W, H, c => {const q = c.createLinearGradient(0, 0, W, H); q.addColorStop(0, '#1b5cff'); q.addColorStop(.55, '#0a2a9a'); q.addColorStop(1, '#06104a'); c.fillStyle = q; c.fillRect(0, 0, W, H);
    c.strokeStyle = 'rgba(120,190,255,.28)'; c.lineWidth = 5; for (let i = 0; i < 9; i++) {c.beginPath(); c.arc(W * .5, H * .3, 120 + i * 110, 0, 7); c.stroke();} c.fillStyle = '#030616'; c.beginPath(); c.roundRect(W / 2 - 130, 84, 260, 60, 30); c.fill();
    c.strokeStyle = '#eaffea'; c.lineWidth = 74; c.lineCap = c.lineJoin = 'round'; neon(c, GREEN, 70, () => {c.beginPath(); c.moveTo(W * .27, H * .3); c.lineTo(W * .44, H * .375); c.lineTo(W * .75, H * .2); c.stroke();}); screen(c, W, H, 'iOS', '27.3.1', '#58a8ff', true);}), PW, PH)})); m.position.z = 1; g.add(m); g.scale.setScalar(s); at(st, g, x, y, z, -.02, -.26, -.08); return g;
};
const shield = (st: Stage, x: number, y: number, z: number, k: number) => {
  const side: P[] = [[0, 13.2], [3.6, 11], [8.2, 9.9], [13.2, 9.6], [13, 2], [11.4, -4.6], [7, -10.6], [0, -15.6]], all = [...side, ...side.slice(1, -1).reverse().map(([a, b]): P => [-a, b])], ring = (q: number, r: number, c: string, e: number, dz: number) => {const p = new T.CurvePath<T.Vector3>(), w = all.map(([a, b]) => v(a * q, b * q, dz)); w.forEach((a, i) => p.add(new T.LineCurve3(a, w[(i + 1) % w.length]))); return new T.Mesh(new T.TubeGeometry(p as unknown as T.Curve<T.Vector3>, 420, r, 10, true), new T.MeshBasicMaterial({color: new T.Color(c).multiplyScalar(e)}));};
  const g = new T.Group(); g.add(ring(1, .34, '#7dff3a', 2, 0), ring(.94, .12, '#d8ffc0', 1.6, .1), ring(1.05, .1, GREEN, 1.2, -.1));
  const sh = new T.Shape(all.map(p => new T.Vector2(p[0] * .95, p[1] * .95))); g.add(new T.Mesh(new T.ShapeGeometry(sh), new T.MeshBasicMaterial({map: fit(canvas(1400, 1500, c => {c.fillStyle = '#021d18'; c.fillRect(0, 0, 1400, 1500); c.strokeStyle = 'rgba(40,255,190,.42)'; c.lineWidth = 5; for (let i = 0; i < 16; i++) for (let j = 0; j < 20; j++) {const X = i * 104 + (j % 2) * 52, Y = j * 90; c.beginPath(); for (let a = 0; a < 7; a++) c.lineTo(X + Math.sin(a * Math.PI / 3) * 58, Y + Math.cos(a * Math.PI / 3) * 58); c.stroke();}}), 27, 30), transparent: true, opacity: .9})));
  g.scale.setScalar(k); at(st, g, x, y, z, 0, -.12, 0);
};
const orbit = (st: Stage, x: number, y: number, z: number, rx: number, rz: number, c: string, t: number) => {const g = new T.Group(); g.add(tube(Array.from({length: 48}, (_, i) => v(Math.cos(i / 48 * 6.2832) * rx, 0, Math.sin(i / 48 * 6.2832) * rz)), .17, c, 1.9, true)); at(st, g, x, y, z, .28, 0, t);};
/** Small glowing plate. */
const plate = (st: Stage, w: number, h: number, c: string, draw: (g: G, W: number, H: number) => void, x: number, y: number, z: number, ry: number, rz: number, fill = 'rgba(22,6,40,.94)') => {const W = w * 90, H = h * 90, m = new T.Mesh(new T.PlaneGeometry(w, h), glow(W, H, g => {g.fillStyle = fill; g.beginPath(); g.roundRect(26, 26, W - 52, H - 52, 46); g.fill(); g.strokeStyle = c; g.lineWidth = 13; neon(g, c, 26, () => g.stroke()); g.fillStyle = g.strokeStyle = '#fff'; draw(g, W, H);}, 1.15)); at(st, m, x, y, z, 0, ry, rz); return m;};
const word = (t: string, s: number) => (g: G, W: number, H: number) => {g.font = `italic 800 ${s}px ${F}`; g.textAlign = 'center'; g.textBaseline = 'middle'; neon(g, '#e7b8ff', 12, () => g.fillText(t, W / 2, H / 2 + s * .04));};
const rocks = (st: Stage, list: [number, number, number, number][]) => list.forEach(([x, y, z, s], i) => {const geo = new T.IcosahedronGeometry(s, 0), p = geo.attributes.position; for (let j = 0; j < p.count; j++) {const k = p.getX(j).toFixed(2) + p.getY(j).toFixed(2) + p.getZ(j).toFixed(2); p.setXYZ(j, p.getX(j) * (.7 + random(i + k) * .7), p.getY(j) * (.6 + random(i + 'y' + k) * .6), p.getZ(j) * (.7 + random(i + 'z' + k) * .6));} geo.computeVertexNormals(); const m = new T.Mesh(geo, new T.MeshStandardMaterial({color: '#39323f', roughness: .6, metalness: .3, flatShading: true})); at(st, m, x, y < -12 ? y + 1.9 : y, z, rn('ra' + i) * 3, rn('rb' + i) * 3, 0);});
const middle = (st: Stage, x: number, y: number) => {
  const t = new T.Mesh(new T.PlaneGeometry(7.4, 6.8), glow(740, 680, g => {g.lineJoin = 'round'; g.lineWidth = 30; g.strokeStyle = '#ff5a4c'; neon(g, RED, 30, () => {g.beginPath(); g.moveTo(370, 96); g.lineTo(650, 580); g.lineTo(90, 580); g.closePath(); g.stroke();}); g.fillStyle = '#fff'; neon(g, RED, 24, () => {g.beginPath(); g.roundRect(344, 232, 52, 196, 24); g.fill(); g.beginPath(); g.arc(370, 494, 32, 0, 7); g.fill();});}, 1.35)); at(st, t, x, y, 5);
  const c = new T.Mesh(new T.PlaneGeometry(8, 5.6), glow(800, 560, g => {g.fillStyle = LIME; neon(g, LIME, 12, () => [90, 360].forEach(a => {g.beginPath(); g.moveTo(a, 70); g.lineTo(a + 130, 70); g.lineTo(a + 300, 280); g.lineTo(a + 130, 490); g.lineTo(a, 490); g.lineTo(a + 160, 280); g.closePath(); g.fill();}));}, 1.1)); at(st, c, x + .6, y - 7.8, 5);
};
const icon = (k: number) => (g: G, W: number, H: number) => {const c = W / 2, d = H / 2; g.lineWidth = 20; g.lineJoin = g.lineCap = 'round';
  if (k === 0) {g.beginPath(); g.roundRect(c - 74, d - 14, 148, 112, 18); g.fill(); g.beginPath(); g.arc(c, d - 20, 48, Math.PI, 0); g.stroke();}
  if (k === 1) [-62, -8, 46].forEach((o, i) => {g.beginPath(); g.moveTo(c, d + o - 34); g.lineTo(c + 92, d + o + 8); g.lineTo(c, d + o + 50); g.lineTo(c - 92, d + o + 8); g.closePath(); if (i) {g.save(); g.fillStyle = '#062018'; g.fill(); g.restore();} g.lineWidth = 13; i ? g.stroke() : g.fill();});
  if (k === 2) {g.beginPath(); g.arc(c, d, 74, -.5, 4.6); g.stroke(); g.beginPath(); g.moveTo(c + 24, d - 112); g.lineTo(c - 34, d - 74); g.lineTo(c + 24, d - 30); g.closePath(); g.fill(); g.beginPath(); g.moveTo(c - 34, d + 2); g.lineTo(c - 8, d + 28); g.lineTo(c + 38, d - 20); g.stroke();}};
const right = (st: Stage) => {shield(st, 16.4, -3.2, -3, .86); whole(st, 16.2, -3.6, 2.6, .7); orbit(st, 16.2, -6.3, 2.6, 13.4, 6, CY, .04); orbit(st, 16.2, -8.3, 2.6, 13.4, 6, GREEN, -.05);
  ([[7.6, -10, 0], [15.6, -11.6, 1], [23.6, -9.4, 2]] as const).forEach(([x, y, k]) => plate(st, 4.4, 4.4, GREEN, icon(k), x, y, 10, 0, 0, 'rgba(3,26,22,.97)')); st.light('#3dff7a', 420, 16, -2, -8, 50); st.light('#7fb4ff', 500, 10, 8, 20, 60); st.light('#39ff7a', 300, 18, -12, 12, 30);};
const leftLight = (st: Stage, x: number, y: number) => {st.light('#ff3410', 900, x, y, 7, 26); st.light('#d060ff', 900, x - 14, y + 8, 14, 50); st.light('#ff4a80', 110, x + 9, -12, 14, 34); st.light('#ffffff', 260, x - 4, 12, 26, 60);};
const embers = (st: Stage, x: number, y: number, d: number, n: number) => {for (let i = 0; i < n; i++) {const a = random('ea' + i) * 6.283, q = random('eq' + i) ** .6 * d; st.spr('#ff7a2a', 2.4, .9, x + Math.cos(a) * q, y + Math.sin(a) * q * .8, 4 + random('ez' + i) * 2, .14 + random('es' + i) * .5);}};
/** One web page sends a beam through the glass of the phone that misses the update. */
const viewA = (r: T.WebGLRenderer) => {
  const st = stage(r), hit = v(-12.9, -1.9, 3); broken(st, -14.4, -5.6, 0, [1.3, 4.4]); leftLight(st, -12.8, -1.9);
  plate(st, 11, 8.2, VIO, (g, W, H) => {g.fillStyle = '#c04dff'; g.fillRect(40, 138, W - 80, 9); ['#ff5a5a', '#ffd35a', '#5aff8a'].forEach((c, i) => {g.fillStyle = c; g.beginPath(); g.arc(98 + i * 54, 92, 17, 0, 7); g.fill();}); g.fillStyle = 'rgba(255,255,255,.18)'; g.beginPath(); g.roundRect(290, 66, W - 380, 52, 26); g.fill(); g.fillStyle = '#fff'; g.font = `italic 800 270px ${F}`; g.textAlign = 'center'; g.textBaseline = 'middle'; neon(g, '#ff4ad0', 30, () => g.fillText('</>', W / 2, H * .6));}, -25.6, 1.2, 4, .3, .05);
  for (let i = 0; i < 13; i++) {const a = v(-21.2, .4 + rn('by' + i) * 2.2, 5), m = a.clone().lerp(hit, .5).add(v(0, rn('bm' + i) * .8 + .5, .8)); st.s.add(tube([a, m, hit], i ? .06 : .3, i % 2 ? '#ff2a5a' : '#ff6a28', i ? 1.8 : 3));}
  st.spr('#ff5a2a', 1.6, .8, hit.x, hit.y, 5, 6.5); st.spr('#fff2d8', 2.6, 1, hit.x, hit.y, 5.4, 2); embers(st, -11.6, -2, 9, 90);
  plate(st, 9.4, 3.9, VIO, word('WebKit', 150), -26.2, -6.3, 4, .3, -.03); plate(st, 9.4, 3.9, VIO, word('cookie', 150), -25.6, -11.6, 5, .3, .04);
  rocks(st, [[-5.8, 4.2, 4, .8], [-4.6, 1.4, 5, 1], [-6.2, -7.6, 5, .6], [-21, -15.4, 6, 1.6], [-17, -15.8, 8, 1.2], [-8.6, -15.2, 6, 1.8], [-4.4, -15.9, 7, 1], [-26, -15.9, 7, 1.1], [-12.6, -16, 9, .9], [-1.6, -16.1, 6, .6]]);
  middle(st, -1.7, -2.6); right(st); return st.s;
};
/** The same hole, seen from the thief's side: the logged-in session leaves the phone. */
const viewB = (r: T.WebGLRenderer) => {
  const st = stage(r), hit = v(-21.7, -1.7, 3); broken(st, -23.2, -5.4, 0, [1.3, 4.4]); leftLight(st, -21.6, -1.7);
  for (let i = 0; i < 13; i++) st.s.add(tube([hit, v(-16.5, rn('cm' + i) * 1.6, 5.4), v(-11.4, -2.4 + rn('ce' + i) * 2.4, 6)], i ? .06 : .24, i % 2 ? '#ffb02a' : '#ff3a28', i ? 1.8 : 2.8));
  plate(st, 13.6, 8, '#ffb02a', (g, W, H) => {g.fillStyle = '#ffcf6a'; neon(g, '#ff9a1a', 24, () => {g.beginPath(); g.arc(210, 250, 74, 0, 7); g.fill(); g.beginPath(); g.ellipse(210, 470, 128, 110, 0, Math.PI, 0); g.fill();}); g.fillStyle = '#fff'; g.font = `italic 800 190px ${F}`; g.textAlign = 'left'; g.textBaseline = 'middle'; neon(g, '#ff9a1a', 20, () => {g.fillText('Logged', 372, 268); g.fillText('in', 372, 460);}); g.strokeStyle = '#5dff6a'; g.lineWidth = 44; g.lineCap = g.lineJoin = 'round'; neon(g, GREEN, 26, () => {g.beginPath(); g.moveTo(650, 470); g.lineTo(716, 530); g.lineTo(850, 400); g.stroke();});}, -6.8, -2.6, 7, -.12, -.07, 'rgba(58,24,4,.96)');
  st.spr('#ff5a2a', 1.6, .8, hit.x, hit.y, 5, 6.5); st.spr('#fff2d8', 2.6, 1, hit.x, hit.y, 5.4, 2); embers(st, -17, -2, 10, 100);
  rocks(st, [[-13.4, 4, 4, .8], [-14.6, -8.6, 5, .7], [-29, -15.4, 6, 1.5], [-25, -15.8, 8, 1.2], [-17, -15.2, 6, 1.8], [-12, -15.9, 7, 1], [-20.6, -16, 9, .9], [-8, -16.1, 6, .7]]);
  const x = new T.Mesh(new T.PlaneGeometry(7, 4.9), glow(800, 560, g => {g.fillStyle = LIME; neon(g, LIME, 12, () => [90, 360].forEach(a => {g.beginPath(); g.moveTo(a, 70); g.lineTo(a + 130, 70); g.lineTo(a + 300, 280); g.lineTo(a + 130, 490); g.lineTo(a, 490); g.lineTo(a + 160, 280); g.closePath(); g.fill();}));}, 1.1)); at(st, x, -3, -11, 7); right(st); return st.s;
};
const views = {A: viewA, B: viewB};
const Line: React.FC<{x: number; y: number; children: React.ReactNode}> = ({x, y, children}) => <div style={{position: 'absolute', left: x, top: y, whiteSpace: 'nowrap', display: 'flex', alignItems: 'center', transform: 'rotate(-3deg)', transformOrigin: '0 50%'}}>{children}</div>;
const Thumb: React.FC<{id: Id}> = ({id}) => {
  const ref = useRef<HTMLCanvasElement>(null), fl = useRef<HTMLCanvasElement>(null), [ready, setReady] = useState(false), [hold] = useState(() => delayRender('thumbnail'));
  useLayoutEffect(() => {const f = new FontFace(F, `url(${face})`, {style: 'italic', weight: '800'}); f.load().then(() => {document.fonts.add(f); setReady(true);});}, []);
  useLayoutEffect(() => {if (!ready || !ref.current) return; const r = new T.WebGLRenderer({canvas: ref.current, preserveDrawingBuffer: true}); r.setPixelRatio(1); r.setSize(1920, 1080, false); const s = views[id](r), cam = new T.PerspectiveCamera(35, 16 / 9, .5, 400); cam.position.set(0, 0, 62); cam.lookAt(0, 0, 0); cam.updateMatrixWorld();
    new Post(r, 1920, 1080).render(s, cam, {focus: 58, aperture: .15, bloom: .2, exposure: 1.3, flash: 0, flashColor: '#fff', fringe: .001, fade: 1}, 1); wet(ref.current); continueRender(hold);}, [ready, id, hold]);
  const wet = (c: HTMLCanvasElement) => {const g = fl.current!.getContext('2d')!, Y = 985, H = 95; g.fillStyle = '#05050d'; g.fillRect(0, 0, 1920, H); g.save(); g.filter = 'blur(7px) saturate(1.5)'; g.globalAlpha = .85; g.translate(0, H * 2.4); g.scale(1, -1); g.drawImage(c, 0, Y - H * 3, 1920, H * 3, -20, H * 2.4 - H * 1.6, 1960, H * 1.6); g.restore();
    for (let i = 0; i < 120; i++) {const x = random('fx' + i) * 1920, y = 2 + random('fy' + i) ** 2 * H, w = 30 + random('fw' + i) * 170, c2 = x < 900 ? (i % 2 ? '255,60,120' : '190,70,255') : (i % 2 ? '70,255,110' : '70,220,255'), q = g.createLinearGradient(x - w, 0, x + w, 0); q.addColorStop(0, `rgba(${c2},0)`); q.addColorStop(.5, `rgba(${c2},${.15 + random('fo' + i) * .5})`); q.addColorStop(1, `rgba(${c2},0)`); g.fillStyle = q; g.fillRect(x - w, y, w * 2, 1.5 + random('fh' + i) * 2.5);}
    const q = g.createLinearGradient(0, 0, 0, H); q.addColorStop(0, 'rgba(4,4,12,.05)'); q.addColorStop(1, 'rgba(4,4,12,.6)'); g.fillStyle = q; g.fillRect(0, 0, 1920, H);};
  const white: React.CSSProperties = {WebkitTextStroke: '22px #05050c', paintOrder: 'stroke fill', textShadow: '0 12px 26px #000'};
  return <AbsoluteFill style={{background: '#000', color: '#fff', fontFamily: F, fontStyle: 'italic', fontWeight: 800}}><canvas ref={ref} width={1920} height={1080}/><canvas ref={fl} width={1920} height={95} style={{position: 'absolute', left: 0, top: 985, WebkitMaskImage: 'linear-gradient(transparent,#000 16%)'}}/>
    {ready && <>
      <Line x={160} y={96}><span style={{...white, fontSize: 142, lineHeight: 1, letterSpacing: '-.025em'}}>How One Website Visit</span></Line>
      <Line x={250} y={232}><span style={{background: LIME, color: '#050a02', fontSize: 136, lineHeight: 1, letterSpacing: '-.025em', padding: '10px 46px 24px 42px', borderRadius: 38, boxShadow: `0 0 34px ${LIME}88, 0 14px 30px #000`}}>Can Hack an</span>
        <span style={{...white, WebkitTextStroke: undefined, background: 'linear-gradient(180deg,#1c6bff,#0a2fb0)', border: '7px solid #7fc4ff', fontSize: 146, lineHeight: 1, letterSpacing: '-.025em', padding: '4px 44px 20px 38px', marginLeft: 20, borderRadius: 38, boxShadow: '0 0 40px #2f86ff, 0 14px 30px #000'}}>iPhone</span></Line></>}
    <div style={{position: 'absolute', left: 50, top: 18, display: 'flex', alignItems: 'center', gap: 22, fontFamily: 'Inter, sans-serif', fontStyle: 'normal', fontWeight: 600, fontSize: 32, letterSpacing: '.13em', textShadow: '0 0 12px #000'}}><div style={{width: 13, height: 52, borderRadius: 4, background: LIME, boxShadow: `0 0 16px ${LIME}`}}/>ARCHITECTURAL THINKING</div>
  </AbsoluteFill>;
};
registerRoot(() => <>{(['A', 'B'] as const).map(id => <Composition key={id} id={`THUMB-${id}`} component={Thumb} defaultProps={{id}} width={1920} height={1080} fps={30} durationInFrames={1}/>)}</>);
