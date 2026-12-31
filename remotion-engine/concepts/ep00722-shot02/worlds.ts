import * as T from 'three';
import {random} from 'remotion';
import {canvas, slab, studio} from '../../src/episodes/ep00722/shot01Kit';
const F = '"Manrope Variable"', GOLD = '#d79a2b', CYAN = '#3fa9c9', GREEN = '#3fb884', RED = '#c2503f', NAVY = '#173350', STONE = '#7f93a3', DARK = '#0f2133';
export const mat = (color: string, e = 0, rough = .72) => new T.MeshStandardMaterial({color, roughness: rough, metalness: .05, emissive: color, emissiveIntensity: e});
type V = [number, number, number];
export type View = {scene: T.Scene; cam: V; at: V; fov: number; focus: V; ap: number};
/** Matte studio world: soft key with shadows, cool fill, warm rim. */
export const world = (r: T.WebGLRenderer, bg = '#0a1524', near = 60, far = 190) => {
  const s = new T.Scene(); s.background = new T.Color(bg); s.fog = new T.Fog(bg, near, far); s.environment = studio(r, .5); s.environmentIntensity = .35;
  s.add(new T.HemisphereLight('#bcd8f5', '#0c1828', .9)); const k = new T.DirectionalLight('#ffe9cf', 2.6); k.position.set(-26, 44, 30); k.castShadow = true; k.shadow.mapSize.set(4096, 4096); k.shadow.radius = 5; k.shadow.bias = -.0006; Object.assign(k.shadow.camera, {left: -70, right: 70, top: 50, bottom: -50, near: 1, far: 150}); s.add(k);
  const put = <O extends T.Object3D>(o: O, x: number, y: number, z: number, p: T.Object3D = s) => {o.position.set(x, y, z); o.traverse(m => {m.castShadow = true; m.receiveShadow = true;}); p.add(o); return o;};
  const box = (w: number, h: number, d: number, m: T.Material, x: number, y: number, z: number, p: T.Object3D = s) => put(new T.Mesh(new T.BoxGeometry(w, h, d), m), x, y, z, p);
  const cyl = (a: number, b: number, h: number, m: T.Material, x: number, y: number, z: number, p: T.Object3D = s) => put(new T.Mesh(new T.CylinderGeometry(a, b, h, 40), m), x, y, z, p);
  const text = (t: string, h: number, col: string, x: number, y: number, z: number, p: T.Object3D = s, style = '800', k2 = .95) => {const c = new OffscreenCanvas(8, 8).getContext('2d')!; c.font = `${style} 220px ${F}`; const w = Math.ceil(c.measureText(t).width) + 70;
    const map = canvas(w, 300, g => {g.font = `${style} 220px ${F}`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillStyle = '#fff'; g.fillText(t, w / 2, 158);});
    const m = new T.Mesh(new T.PlaneGeometry(h * w / 300, h), new T.MeshBasicMaterial({map, color: new T.Color(col).multiplyScalar(k2), alphaTest: .35, alphaToCoverage: true, fog: false})); m.position.set(x, y, z); p.add(m); return m;};
  const lamp = (c: string, i: number, x: number, y: number, z: number, d = 30) => {const l = new T.PointLight(c, i, d, 1.5); l.position.set(x, y, z); s.add(l); return l;};
  const coins = (x: number, y: number, z: number, n: number, sp: number, seed: string, p: T.Object3D = s, k = 1) => {const m = mat(GOLD, .06, .45); for (let i = 0; i < n; i++) {const a = random(seed + 'a' + i) * 6.28, d = Math.sqrt(random(seed + 'd' + i)) * sp, h = 2 + Math.floor(random(seed + 'h' + i) * 9 * (1 - d / sp * .6)); for (let j = 0; j < h; j++) cyl(.8 * k, .8 * k, .2 * k, m, x + Math.cos(a) * d + (random(seed + i + '-' + j) - .5) * .1, y + (.12 + j * .24) * k, z + Math.sin(a) * d * .6, p);}};
  const ask = (x: number, y: number, z: number, k = 1) => {const g = new T.Group(); g.add(new T.Mesh(new T.SphereGeometry(1.5 * k, 48, 32), mat('#eaf3f7', .18, .6))); s.add(g); g.position.set(x, y, z); const t = text('?', 2.3 * k, DARK, x, y, z); t.userData.face = 1.54 * k; lamp('#dff2ff', 60 * k, x, y + 1, z + 4, 20); return {g, t};};
  return {s, put, box, cyl, text, lamp, coins, ask};
};
const bank = (w: ReturnType<typeof world>, x: number, z: number, k = 1) => {const g = new T.Group(); w.s.add(g); g.position.set(x, 0, z); g.scale.setScalar(k); const st = mat('#8fa3b3'), {box, cyl, text, coins} = w;
  box(24, 1, 14, st, 0, .5, 0, g); box(22, 1, 12.4, st, 0, 1.5, 0, g); [-9, -5.4, 5.4, 9].forEach(q => cyl(.85, 1, 11, st, q, 7.5, 5, g)); box(21, 11, .8, mat('#20405c'), 0, 7.5, -5, g); box(.8, 11, 10, mat('#20405c'), -10, 7.5, 0, g); box(.8, 11, 10, mat('#20405c'), 10, 7.5, 0, g); box(23, 1.6, 13, st, 0, 13.8, 0, g);
  const roof = new T.Mesh(new T.ExtrudeGeometry(new T.Shape([new T.Vector2(-11.5, 0), new T.Vector2(11.5, 0), new T.Vector2(0, 5)]), {depth: 12.6, bevelEnabled: false}), st); w.put(roof, 0, 14.6, -6.3, g); text('YOUR BANK', 1.7, '#0e2236', 0, 13.8, 6.55, g); coins(0, 2, 0, 34, 7, 'bk', g); return g;};
export const cardArt = (g: CanvasRenderingContext2D) => {const q = g.createLinearGradient(0, 0, 2048, 1290); q.addColorStop(0, '#1c5c83'); q.addColorStop(.45, '#0c2c4c'); q.addColorStop(1, '#0a2444'); g.fillStyle = q; g.fillRect(0, 0, 2048, 1290); g.fillStyle = '#e4eef4'; g.font = `italic 850 268px ${F}`; g.textAlign = 'right'; g.fillText('VISA', 1890, 1160); g.textAlign = 'left'; g.font = `700 96px ${F}`; g.fillStyle = '#b7ccd8'; g.fillText('••••  ••••  ••••  8241', 170, 850); g.fillStyle = '#d9ab4e'; g.beginPath(); g.roundRect(190, 380, 330, 260, 40); g.fill(); g.strokeStyle = '#5a3a0c'; g.lineWidth = 8; g.stroke(new Path2D('M190 465H290V555H190M520 465H420V555H520M290 380V640M420 380V640M290 510H420'));};
export const makeView = (r: T.WebGLRenderer, i: number): View => {
  if (i < 3) { // A: fly after the question through a matte miniature city
    const w = world(r, '#0b1828', 70, 230), {s, box, text, lamp, ask, cyl, put} = w; box(420, 2, 260, mat('#122438'), 0, -1, 0);
    for (let n = 0; n < 330; n++) {const x = (random('cx' + n) - .5) * 270, z = -10 - random('cz' + n) * 110, h = 3 + random('ch' + n) ** 2 * 20; if (z > -20 && Math.abs(x) < 70) continue; const b = box(5 + random('cw' + n) * 5, h, 5 + random('cd' + n) * 5, mat(random('cc' + n) > .5 ? '#1b3752' : '#16304a'), x, h / 2, z); void b; for (let q = 0; q < 3; q++) if (random('cq' + n + q) > .45) box(.7, .7, .1, mat('#e0a552', .8), x - 2 + q * 1.8, h * (.3 + random('cy' + n + q) * .5), z + 5.1);}
    const curve = new T.CatmullRomCurve3([[-52, 2.2, 10], [-36, 5, 14], [-20, 7, 8], [0, 7.5, 0], [20, 7, 6], [40, 5, 12], [52, 4, 9]].map(p => new T.Vector3(...p as V)));
    put(new T.Mesh(new T.TubeGeometry(curve, 200, .34, 14), mat(CYAN, .15)), 0, 0, 0);
    // Cafe.
    box(15, 10, 10, mat('#8a5a3c'), -56, 5, 2); box(16, .8, 11, mat('#5e3b28'), -56, 10.4, 2); for (let q = 0; q < 8; q++) {const a = box(1.9, .3, 4.4, mat(q % 2 ? '#d8cfc0' : RED), -62.6 + q * 1.9, 7.6, 8.8); a.rotation.x = .35;} box(9, 4.6, .3, mat('#ffcf8a', .55), -57, 3.4, 7.1); text('COFFEE', 1.7, '#fff1dc', -56, 9.6, 7.6); lamp('#ffb765', 260, -56, 5, 13, 34);
    // Payment provider.
    box(11, 9, 9, mat('#33607c'), -24, 4.5, -4); cyl(3, 3, 3, mat('#3f7896'), -24, 10.5, -4); text('PROVIDER', 1.35, '#e6f4fa', -24, 6.4, .7);
    // Visa: an open gate, nothing stored inside.
    [-9, 9].forEach(x => box(4, 21, 7, mat('#1d4f86'), x, 10.5, 0)); box(26, 7, 8, mat('#1d4f86'), 0, 23, 0); text('VISA', 5.6, '#f1f7fb', 0, 23, 4.2, s, 'italic 850'); lamp('#8fd0ff', 420, 0, 14, 10, 44);
    bank(w, 58, 0, 1.12); lamp('#ffcf7d', 230, 58, 9, 7, 34);
    if (i === 0) {ask(-39, 6.6, 14.5, 1.15); return {scene: s, cam: [-72, 17, 44], at: [-14, 9, 0], fov: 37, focus: [-39, 6.6, 14], ap: 7};}
    if (i === 1) {ask(-3, 9.6, 5.5, 1.3); return {scene: s, cam: [-20, 7.5, 36], at: [5, 13.4, 0], fov: 44, focus: [0, 12, 3], ap: 7};}
    [['REAL?', GREEN, 47], ['ALLOWED?', GOLD, 62]].forEach(([t, c, x]) => {const X = x as number, g = new T.Mesh(new T.TorusGeometry(4.6, .55, 22, 80), mat(c as string, .1)); put(g, X, 7.4, 17); text(t as string, 2.5, c as string, X, 1.2, 20.5);}); ask(39.5, 7.4, 18, 1.1);
    return {scene: s, cam: [42, 10, 54], at: [54.5, 9.6, 6], fov: 42, focus: [54, 8, 17], ap: 8};
  }
  if (i < 6) { // B: one building sawn open, a ball rolls through it
    const w = world(r, '#1a2c3d', 90, 260), {s, box, text, lamp, coins, put, cyl} = w; box(300, 2, 140, mat('#24394b'), 0, -1, 0); box(300, 120, 2, mat('#1d3042'), 0, 60, -40);
    const room = (x: number, y: number, W: number, H: number, c: string, title: string, tc = '#eef6fa', it = false) => {const d = 15, sh = mat('#c3ced4'); box(W, .8, d, sh, x, y, 0); box(W, .8, d, sh, x, y + H, 0); box(.8, H, d, sh, x - W / 2, y + H / 2, 0); box(.8, H, d, sh, x + W / 2, y + H / 2, 0); box(W, H, .6, mat(c), x, y + H / 2, -d / 2); text(title, title === 'VISA' ? 4.4 : 2.1, tc, x, y + H - (title === 'VISA' ? 3.6 : 4), -d / 2 + .5, s, it ? 'italic 850' : '800'); lamp('#ffe6c2', 170, x, y + H - 2.5, 3, 26);};
    room(-25, .4, 24, 15, '#8c5a43', 'THE SHOP'); room(-25, 15.8, 24, 15, '#3f7790', 'PROVIDER'); room(2, 15.8, 30, 15, '#1f5490', 'VISA', '#f4f9fc', true); room(29, 15.8, 24, 15, '#4c7a68', 'YOUR BANK'); room(29, .4, 24, 15, '#5b4b34', 'YOUR MONEY'); room(2, .4, 30, 15, '#2a4155', '');
    // Shop: counter, terminal, cup.
    box(12, 4, 4, mat('#5e3b28'), -26, 2.8, 0); const tm = box(2.6, .5, 4, mat('#18242e'), -27, 5.7, .4); tm.rotation.x = .55; box(2, .1, 1.6, mat('#7fe0a8', .5), -27, 6.4, -.1).rotation.x = .55; cyl(.95, .7, 1.7, mat('#d9d4c8'), -22.6, 5.6, .6);
    coins(29, .9, 1, 46, 9, 'vb'); box(10, 8.6, .8, mat('#6e7f8a'), 29, 5.6, -6.6); const wh = new T.Mesh(new T.TorusGeometry(1.7, .28, 14, 40), mat('#c9d4da')); put(wh, 29, 6, -5.8);
    const pipe = new T.CatmullRomCurve3([[-27, 7, 2], [-31, 10, 2], [-31, 19, 2], [-24, 20.5, 2], [-13, 20.5, 2], [2, 20.5, 2], [17, 20.5, 2], [24, 20.5, 2]].map(p => new T.Vector3(...p as V))); const gl = new T.Mesh(new T.TubeGeometry(pipe, 160, 1.15, 24), new T.MeshPhysicalMaterial({color: '#cfe9f4', transparent: true, opacity: .26, roughness: .35, depthWrite: false})); s.add(gl);
    for (let q = 0; q <= 15; q++) {const p = pipe.getPointAt(q / 15), m = new T.Mesh(new T.TorusGeometry(1.2, .13, 10, 36), mat('#dfe9ee')); m.position.copy(p); m.lookAt(p.clone().add(pipe.getTangentAt(q / 15))); s.add(m);}
    const ball = (t: number) => {const p = pipe.getPointAt(t); put(new T.Mesh(new T.SphereGeometry(.98, 40, 28), mat('#f0a83a', .15, .5)), p.x, p.y, p.z); text('?', 1.5, '#33210a', p.x, p.y, p.z).userData.face = 1.3;};
    [[28, GREEN, 'REAL?'], [34.6, GOLD, 'ALLOWED?']].forEach(([x, c, t]) => {const X = x as number; box(4.8, 3.6, 2.6, mat('#d5dde1'), X, 18.2, 1); put(new T.Mesh(new T.SphereGeometry(.85, 32, 24), mat(c as string, .35)), X, 20.8, 1); text(t as string, 1.15, '#14283a', X, 18.4, 2.36);});
    if (i === 3) {ball(.3); return {scene: s, cam: [-9, 17, 84], at: [1.5, 15.6, 0], fov: 32, focus: [0, 16, 5], ap: 3};}
    if (i === 4) {ball(.68); return {scene: s, cam: [-7, 24, 34], at: [3, 22.6, 0], fov: 42, focus: [2, 21, 2], ap: 6};}
    ball(.985); return {scene: s, cam: [22, 16.5, 45], at: [28.5, 15.6, 0], fov: 41, focus: [29, 17, 2], ap: 6};
  }
  // C: things you know open up and show what is really inside
  const w = world(r, '#0d1c2b', 70, 210), {s, box, text, lamp, put, cyl, ask} = w;
  if (i === 6) {box(300, 2, 200, mat('#15293c'), 0, -1, 0); const g = new T.Group(); s.add(g); g.position.set(0, 5.5, 0); g.rotation.x = -.5; const wall = mat('#1b4a78'), inn = mat('#0c2036');
    box(34, 21, 1, inn, 0, 0, -3, g); box(34, 1, 6, wall, 0, 10.5, 0, g); box(34, 1, 6, wall, 0, -10.5, 0, g); box(1, 21, 6, wall, -17, 0, 0, g); box(1, 21, 6, wall, 17, 0, 0, g);
    const t = canvas(2048, 1290, cardArt); t.repeat.set(1 / 34, 1 / 21.4); t.offset.set(.5, .5); const hinge = new T.Group(); hinge.position.set(-37, 0, 4.2); g.add(hinge); const lid = slab(34, 21.4, .8, 1.2, .12, [new T.MeshStandardMaterial({map: t, roughness: .62}), wall]); put(lid, 17, 0, 0, hinge);
    text('EMPTY', 3.6, '#d6e6ef', 7, 0, -2.3, g); lamp('#ffd9a0', 700, 6, 17, 9, 40); return {scene: s, cam: [2, 27, 50], at: [-9, 6, 0], fov: 46, focus: [0, 7, 2], ap: 6};}
  if (i === 7) {const st = mat('#1a3550'); box(60, 60, 70, st, -52, -30, -6); box(70, 60, 70, st, 58, -30, -6); const t = canvas(2048, 1290, cardArt); t.repeat.set(1 / 40, 1 / 13); t.offset.set(.5, .5);
    // The Visa card itself is the bridge.
    const br = slab(50, 14, .9, 1.2, .12, [new T.MeshStandardMaterial({map: (() => {const m = canvas(2048, 580, g => {const q = g.createLinearGradient(0, 0, 2048, 0); q.addColorStop(0, '#1c5c83'); q.addColorStop(1, '#0d3058'); g.fillStyle = q; g.fillRect(0, 0, 2048, 580); g.fillStyle = '#eef5f9'; g.font = `italic 850 380px ${F}`; g.textAlign = 'center'; g.fillText('VISA', 1024, 430);}); m.repeat.set(1 / 50, 1 / 14); m.offset.set(.5, .5); return m;})(), roughness: .62}), mat('#2a6a98')]); put(br, 0, .2, 4); br.rotation.x = -Math.PI / 2;
    bank(w, 44, -4, 1); lamp('#ffcf7d', 460, 44, 8, 4, 32); box(6, 7, 5, mat('#18242e'), -33, 3.5, 2); const sc = box(4.8, 3.2, .3, mat('#7fe0a8', .5), -33, 4.7, 4.6); void sc; ask(-15, 2.4, 5, 1.25); for (let q = 0; q < 6; q++) cyl(.5, .5, .15, mat('#dbe8ee', .1), -30 + q * 2.3, .8, 5); cyl(1.6, 1.2, 3, mat('#d9d4c8'), -40, 1.5, 7);
    return {scene: s, cam: [-22, 23, 50], at: [5, 3, -1], fov: 43, focus: [0, 2, 4], ap: 6};}
  box(300, 2, 200, mat('#15293c'), 0, -1, 0); const half = (top: boolean) => {const t = 'APPROVED', W = 60, H = 12, m = canvas(2400, 480, g => {g.clearRect(0, 0, 2400, 480); g.font = `850 440px ${F}`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillStyle = '#fff'; g.fillText(t, 1200, 262);}); void H;
    for (let d = 0; d < 26; d++) {const q = new T.PlaneGeometry(W, 6), uv = q.attributes.uv; for (let n = 0; n < uv.count; n++) uv.setY(n, uv.getY(n) * .5 + (top ? .5 : 0)); const p = new T.Mesh(q, new T.MeshStandardMaterial({map: m, alphaTest: .5, color: d === 25 ? '#4cc78f' : '#1f6e4c', roughness: .7})); put(p, 0, top ? 21.4 : 3, -2.6 + d * .1);}};
  half(true); half(false); box(58, 9.6, .8, mat('#0f2a3c'), 0, 12.2, -5);
  [[-14, 'REAL?', GREEN], [14, 'ALLOWED?', GOLD]].forEach(([x, t, c]) => {const X = x as number; box(25, 9.4, .5, mat(c === GREEN ? '#1f5f48' : '#6b4c17'), X, 12.2, -4.4); text(t as string, 4.4, '#f4f8fa', X, 12.2, -3.9); lamp(c as string, 260, X, 12.2, 3, 22);}); lamp('#ffe6c2', 300, 0, 26, 16, 50); void RED; void NAVY; void STONE;
  return {scene: s, cam: [-15, 17, 57], at: [0, 12, 0], fov: 41, focus: [0, 12, 0], ap: 5};
};
