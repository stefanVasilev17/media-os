import * as T from 'three';
import {random} from 'remotion';
import {canvas, clamp, keys, roundRect, shatter, slab, softDot, ss, studio} from './kit';
/** World 1: a real card, a real terminal, one cafe counter at night. VISA is plain typography. */
const F = '"Manrope Variable"', W = 8.6, H = 5.4, PX = 2048, PY = 1286;
const cardArt = (g: CanvasRenderingContext2D, bump: boolean) => {
  const q = g.createLinearGradient(0, 0, PX, PY); q.addColorStop(0, '#1c5c83'); q.addColorStop(.45, '#0c2c4c'); q.addColorStop(1, '#071a33'); g.fillStyle = bump ? '#777' : q; g.fillRect(0, 0, PX, PY);
  g.lineWidth = bump ? 3 : 2; g.strokeStyle = bump ? '#8c8c8c' : 'rgba(130,215,240,.2)';
  for (let i = 0; i < 46; i++) {g.beginPath(); for (let x = 0; x <= PX; x += 16) {const y = 240 + i * 26 + Math.sin(x / 260 + i * .13) * (70 + i * 3) + Math.sin(x / 97 - i * .3) * 14; if (x) g.lineTo(x, y); else g.moveTo(x, y);} g.stroke();}
  g.fillStyle = bump ? '#fff' : '#eef8ff'; g.font = `italic 850 268px ${F}`; g.textAlign = 'right'; g.fillText('VISA', 1890, 1160);
  g.textAlign = 'left'; g.font = `700 96px ${F}`; g.fillStyle = bump ? '#f4f4f4' : '#c5dbe8'; g.fillText('••••  ••••  ••••  8241', 170, 850);
  g.lineCap = 'round'; g.lineWidth = 20; g.strokeStyle = bump ? '#eee' : '#dff2fb'; [0, 1, 2].forEach(i => {g.beginPath(); g.arc(560 + i * 8, 530, 46 + i * 44, -.72, .72); g.stroke();});
};
const chipArt = (g: CanvasRenderingContext2D, bump: boolean) => {
  g.fillStyle = bump ? '#fff' : '#f0c266'; g.fillRect(0, 0, 512, 400); g.strokeStyle = bump ? '#000' : '#5a3a0c'; g.lineWidth = 11; g.lineJoin = 'round';
  g.stroke(new Path2D('M0 128H150V272H0M512 128H362V272H512M150 0V400M362 0V400M150 200H362')); g.beginPath(); g.ellipse(256, 200, 66, 84, 0, 0, 7); g.fillStyle = bump ? '#fff' : '#f7d182'; g.fill(); g.stroke();
};
export const CHIP: [number, number] = [-2.72, .62];
const IMPACT: [number, number] = [.55, .35];
export const makeCafe = (r: T.WebGLRenderer) => {
  const s = new T.Scene(); s.background = new T.Color('#02060b'); s.environment = studio(r); s.fog = new T.Fog('#02060b', 60, 130);
  const art = (b: boolean) => {const t = canvas(PX, PY, g => cardArt(g, b), !b); t.repeat.set(1 / W, 1 / H); t.offset.set(.5, .5); return t;};
  const face = new T.MeshPhysicalMaterial({map: art(false), bumpMap: art(true), bumpScale: 3, metalness: .72, roughness: .3, clearcoat: 1, clearcoatRoughness: .2, envMapIntensity: 1.35});
  const rim = new T.MeshStandardMaterial({color: '#8fe9f7', metalness: 1, roughness: .2, emissive: '#1d8fae', emissiveIntensity: .7});
  const hot = new T.MeshStandardMaterial({color: '#2a0705', emissive: '#ff3a16', emissiveIntensity: 0, roughness: .6});
  const card = new T.Group(), whole = new T.Group(), broken = new T.Group(); s.add(card); card.add(whole, broken);
  whole.add(slab(W, H, .13, .36, .025, [face, rim]));
  const chipMat = new T.MeshPhysicalMaterial({map: (() => {const t = canvas(512, 400, g => chipArt(g, false)); t.repeat.set(1 / 1.5, 1 / 1.18); t.offset.set(.5, .5); return t;})(), bumpMap: (() => {const t = canvas(512, 400, g => chipArt(g, true), false); t.repeat.set(1 / 1.5, 1 / 1.18); t.offset.set(.5, .5); return t;})(), bumpScale: 4, metalness: 1, roughness: .22, clearcoat: .5});
  const chipPart = () => slab(1.5, 1.18, .06, .2, .012, chipMat);
  const c0 = chipPart(); c0.position.set(...CHIP, .075); whole.add(c0);
  const seeds: [number, number][] = [CHIP]; let i = 0;
  while (seeds.length < 46) {const near = random('n' + i) < .55, a = random('a' + i) * 6.283, d = random('d' + i) ** .8 * 2.3, p: [number, number] = near ? [IMPACT[0] + Math.cos(a) * d, IMPACT[1] + Math.sin(a) * d] : [(random('x' + i) - .5) * W, (random('y' + i) - .5) * H]; i++;
    if (Math.abs(p[0]) < W / 2 && Math.abs(p[1]) < H / 2 && Math.hypot((p[0] - CHIP[0]) / 1.95, (p[1] - CHIP[1]) / 1.6) > 1 && seeds.every(o => Math.hypot(o[0] - p[0], o[1] - p[1]) > (near ? .3 : .75))) seeds.push(p); if (i > 9000) break;}
  const shards = shatter(W, H, .36, .13, seeds, face, hot, IMPACT);
  shards.forEach((q, j) => {broken.add(q.mesh); if (j === 0) {const c1 = chipPart(); c1.position.set(CHIP[0] - q.c.x, CHIP[1] - q.c.y, .075); q.mesh.add(c1);}});
  const dust = new T.InstancedMesh(new T.TetrahedronGeometry(.07), new T.MeshStandardMaterial({color: '#6fd8ee', metalness: .9, roughness: .25, emissive: '#ff4a1c', emissiveIntensity: .35}), 420); dust.frustumCulled = false; card.add(dust);
  const heart = new T.PointLight('#ff4a1e', 0, 26, 1.6); heart.position.set(IMPACT[0], IMPACT[1], -.9); card.add(heart);
  const front = new T.PointLight('#ff6a35', 0, 18, 1.8); front.position.set(IMPACT[0], IMPACT[1], 1.6); card.add(front);

  // Counter, terminal, coffee.
  const grain = canvas(1024, 1024, g => {g.fillStyle = '#777'; g.fillRect(0, 0, 1024, 1024); for (let k = 0; k < 2600; k++) {g.fillStyle = `rgba(${random('g' + k) > .5 ? 255 : 0},${random('g' + k) > .5 ? 255 : 0},${random('g' + k) > .5 ? 255 : 0},.05)`; g.fillRect(random('gx' + k) * 1024, random('gy' + k) * 1024, 40 + random('gw' + k) * 420, 1 + random('gh' + k) * 3);}}, false); grain.wrapS = grain.wrapT = T.RepeatWrapping; grain.repeat.set(5, 3);
  const top = new T.Mesh(new T.BoxGeometry(150, 2, 46), new T.MeshPhysicalMaterial({color: '#160d08', metalness: .1, roughness: .34, roughnessMap: grain, bumpMap: grain, bumpScale: 1.4, clearcoat: .75, clearcoatRoughness: .22})); top.position.set(0, -1, -4); top.receiveShadow = true; s.add(top);
  const term = new T.Group(); s.add(term); term.position.set(0, 4.7, 0); term.rotation.x = -.82;
  const shell = new T.MeshPhysicalMaterial({color: '#141d26', metalness: .35, roughness: .38, clearcoat: .6, clearcoatRoughness: .25}), dark = new T.MeshPhysicalMaterial({color: '#04080c', metalness: .3, roughness: .12, clearcoat: 1});
  const add = (m: T.Mesh, x: number, y: number, z: number, p: T.Object3D = term) => {m.position.set(x, y, z); m.castShadow = true; m.receiveShadow = true; p.add(m); return m;};
  add(slab(8.7, 17, 1.7, 1.1, .28, shell), 0, 0, 0); add(slab(7.7, 8.1, .12, .5, .05, dark), 0, 3.7, .86);
  const foot = add(new T.Mesh(new T.BoxGeometry(6.6, 9, 3.4), shell), 0, -1.6, -2); foot.castShadow = true;
  const keyMat = new T.MeshPhysicalMaterial({color: '#2b3a47', metalness: .2, roughness: .45, clearcoat: .4});
  for (let y = 0; y < 4; y++) for (let x = 0; x < 3; x++) add(slab(1.95, 1.12, .34, .34, .1, y === 3 && x !== 1 ? new T.MeshPhysicalMaterial({color: x ? '#168a52' : '#a5302a', roughness: .4, clearcoat: .5}) : keyMat), (x - 1) * 2.45, -1.75 - y * 1.55, .98);
  const scr = (draw: (g: CanvasRenderingContext2D) => void) => new T.MeshBasicMaterial({map: canvas(1024, 1080, draw), transparent: true, depthWrite: false});
  const idle = scr(g => {g.clearRect(0, 0, 1024, 1080); g.strokeStyle = '#7fe9ff'; g.lineWidth = 40; g.lineCap = 'round'; [0, 1, 2, 3].forEach(k => {g.beginPath(); g.arc(330 + k * 10, 470, 70 + k * 92, -.7, .7); g.stroke();}); g.fillStyle = '#dff8ff'; g.font = `700 96px ${F}`; g.textAlign = 'center'; g.fillText('$4.50', 512, 960);});
  const yes = scr(g => {g.clearRect(0, 0, 1024, 1080); const q = g.createRadialGradient(512, 440, 40, 512, 480, 760); q.addColorStop(0, '#1fbf6f'); q.addColorStop(1, '#04331c'); g.fillStyle = q; g.beginPath(); g.roundRect(16, 16, 992, 1048, 60); g.fill(); g.strokeStyle = '#eafff3'; g.lineWidth = 62; g.lineCap = g.lineJoin = 'round'; g.stroke(new Path2D('M330 430L470 570L720 270')); g.fillStyle = '#fff'; g.font = `800 158px ${F}`; g.textAlign = 'center'; g.fillText('APPROVED', 512, 880);});
  const sg = new T.PlaneGeometry(7.3, 7.7), sIdle = new T.Mesh(sg, idle), sYes = new T.Mesh(sg, yes); sIdle.position.set(0, 3.7, .94); sYes.position.set(0, 3.7, .95); term.add(sIdle, sYes);
  const green = new T.PointLight('#38ff9a', 0, 17, 1.2); green.position.set(0, 3.6, 4.2); term.add(green);
  const waves = [0, 1, 2].map(() => {const m = new T.Mesh(new T.TorusGeometry(1, .02, 8, 72), new T.MeshBasicMaterial({color: '#7deaff', transparent: true, depthWrite: false, blending: T.AdditiveBlending})); term.add(m); return m;});
  const cup = new T.Group(); cup.position.set(-10.5, 0, -2.5); s.add(cup);
  const china = new T.MeshPhysicalMaterial({color: '#7d8488', roughness: .32, clearcoat: .7, side: T.DoubleSide});
  add(new T.Mesh(new T.LatheGeometry([[0, .5], [2.1, .5], [2.5, .9], [3.1, 2.8], [3.5, 5.4], [3.62, 5.6], [3.42, 5.6], [3.2, 5], [2.9, 3]].map(p => new T.Vector2(...p as [number, number])), 56), china), 0, 0, 0, cup);
  add(new T.Mesh(new T.LatheGeometry([[0, .1], [3, .1], [5.4, .75], [5.5, .9], [3, .45], [0, .45]].map(p => new T.Vector2(...p as [number, number])), 56), china), 0, 0, 0, cup);
  add(new T.Mesh(new T.CircleGeometry(3.28, 48), new T.MeshPhysicalMaterial({color: '#3a1a08', roughness: .12, clearcoat: 1})), 0, 5.1, 0, cup).rotation.x = -Math.PI / 2;
  const handle = add(new T.Mesh(new T.TorusGeometry(1.35, .32, 14, 36, Math.PI * 1.25), china), -3.3, 3.4, 0, cup); handle.rotation.z = Math.PI * .4;
  const dot = softDot(), steam = Array.from({length: 26}, () => {const m = new T.Sprite(new T.SpriteMaterial({map: dot, color: '#cfe3ee', transparent: true, depthWrite: false})); s.add(m); return m;});
  // Out-of-focus street and cafe lights: real discs, like a fast lens.
  const disc = canvas(128, 128, g => {const q = g.createRadialGradient(64, 64, 0, 64, 64, 62); q.addColorStop(0, 'rgba(255,255,255,.6)'); q.addColorStop(.86, 'rgba(255,255,255,.75)'); q.addColorStop(.93, 'rgba(255,255,255,1)'); q.addColorStop(1, 'rgba(255,255,255,0)'); g.fillStyle = q; g.fillRect(0, 0, 128, 128);});
  Array.from({length: 88}, (_, k) => {const col = ['#ff9a3d', '#ffbe6b', '#ff7a2a', '#46cfff', '#ffd9a0', '#3f7dff'][Math.floor(random('bc' + k) * 6)], m = new T.Sprite(new T.SpriteMaterial({map: disc, color: new T.Color(col).multiplyScalar(.35 + random('bi' + k) * .8), transparent: true, opacity: .5, depthWrite: false, blending: T.AdditiveBlending, fog: false})), z = 2 + random('bs' + k) * 5.5; m.scale.set(z, z, 1); m.position.set((random('bx' + k) - .5) * 130, 1 + random('by' + k) ** 1.6 * 46, -38 - random('bz' + k) * 34); s.add(m);});
  const key = new T.SpotLight('#dff2ff', 1500, 90, .55, .7, 1.7); key.position.set(-14, 34, 26); key.target.position.set(0, 6, 2); key.castShadow = true; key.shadow.mapSize.set(1024, 1024); key.shadow.bias = -.0006; key.shadow.normalBias = .05; key.shadow.camera.near = 10; s.add(key, key.target);
  const warm = new T.PointLight('#ff9440', 420, 70, 1.6); warm.position.set(24, 14, -8); s.add(warm);
  const cool = new T.PointLight('#38b8ff', 300, 60, 1.6); cool.position.set(-22, 12, -10); s.add(cool);

  const m4 = new T.Matrix4(), q4 = new T.Quaternion(), e = new T.Euler(), v = new T.Vector3(), one = new T.Vector3();
  const B = 118, OK = 245;
  const cam = (f: number) => f < 300
    ? keys(f, [[0, 5.6, 11.4, 18.2, 2.3, 12.6, 12, 32], [44, .6, 12.4, 19.6, .7, 13.3, 12, 33], [100, -4.6, 15.2, 25, .1, 14, 12, 33], [124, -3.4, 15.6, 27.8, 0, 14, 12, 33], [150, -5.5, 15.2, 28.2, -.4, 11.8, 10, 35], [186, -9.6, 15.2, 25.2, -.6, 7.4, 2, 37], [222, -6.4, 14.8, 23, -.2, 6, 2.4, 37], [250, -2.6, 14.6, 21.4, .2, 5.6, 2.6, 36], [290, 0, 12.6, 16, .2, 5.6, 2.6, 36]])
    : keys(f, [[686, 6.4, 11.6, 20.6, 1.5, 12.9, 12, 34], [728, 3.2, 12.6, 25.2, .3, 12.9, 12, 33], [764, -.6, 13.4, 27.6, 0, 12.8, 12, 33]]);
  const update = (f: number) => {
    const still = f > 600, land = still ? 0 : ss(f, 138, 186), t = f - B, tap = f - 196;
    const boom = still ? .075 + .05 * ss(f, 686, 764) : t <= 0 ? 0 : (1 - Math.exp(-t / 5)) * (.5 + .0035 * Math.min(t, 40)) * (1 - ss(f, 142, 184) * .9);
    card.position.set(land * .15, 14 - land * 9.3, 12 - land * 6.5 + (tap > 0 ? -Math.exp(-tap / 7) * Math.sin(tap * .5) * .5 : 0));
    card.rotation.set(-.06 + land * -.74, still ? .1 + (f - 686) * .0016 : -.12 + ss(f, 0, 110) * .16, still ? -.05 : .07 - land * .1); card.scale.setScalar(1 - land * .12);
    const cracking = f >= 78 || still; whole.visible = !cracking; broken.visible = cracking;
    let total = 0;
    shards.forEach(({mesh, c, dist, k}) => {
      const creep = clamp((f - 78 - dist * 9) / 9) * .014, go = Math.max(creep, boom * (.55 + 1 / (dist + .8))), spin = Math.max(0, boom) * 1.25, w = still ? Math.sin(f / 26 + k[0] * 4) * .03 : 0; total += go;
      v.set(c.x - IMPACT[0], c.y - IMPACT[1], 0).normalize(); mesh.position.set(c.x + v.x * go * 1.25 + k[1] * go * .4, c.y + v.y * go * 1.05 + k[2] * go * .4 + w, (k[3] * 1.4 + .75) * go * 1.5);
      mesh.rotation.set(k[4] * spin + (go < .02 ? k[4] * go * .7 : 0), k[5] * spin + w, k[0] * spin * .7);});
    const shock = t > 0 && !still ? Math.exp(-t / 16) : 0, beat = still ? .5 + .5 * Math.pow(Math.max(0, Math.sin((f - 686) / 30 * 3.6)), 6) : 0;
    hot.emissiveIntensity = f < 78 ? 0 : still ? 1.5 + beat * 4 : 2.4 * ss(f, 78, 112) + shock * 9 + ss(f, 142, 180) * .8; heart.intensity = still ? 60 + beat * 260 : 30 * ss(f, 80, 112) + shock * 1500 + (t > 0 ? 55 : 0); front.intensity = shock * 420;
    dust.visible = t > 0 && f < 200; if (dust.visible) for (let k = 0; k < 420; k++) {const a = random('da' + k) * 6.283, sp = random('dv' + k), g = (1 - Math.exp(-t / 9)) * (2 + sp * 9) + t * .012; v.set(IMPACT[0] + Math.cos(a) * g, IMPACT[1] + Math.sin(a) * g * .8 - t * t * .0011, (random('dz' + k) - .28) * g * 1.5); e.set(t * .06 * sp + k, k, t * .05); one.setScalar((.4 + random('ds' + k) * 1.7) * (1 - ss(f, 160, 198))); dust.setMatrixAt(k, m4.compose(v, q4.setFromEuler(e), one));} dust.instanceMatrix.needsUpdate = true;
    const ok = still ? 0 : ss(f, OK, OK + 5); idle.opacity = still ? 0 : (1 - ok) * (.75 + .25 * Math.sin(f / 6)); yes.opacity = ok; yes.color.setScalar(1 + 1.6 * Math.exp(-Math.max(0, f - OK) / 9) * ok); green.intensity = ok * (150 + 420 * Math.exp(-Math.max(0, f - OK) / 10));
    waves.forEach((m, k) => {const p = clamp((tap - k * 9) / 30); m.position.set(0, 1.2, 2 + p); m.scale.setScalar(.5 + p * 6.5); (m.material as T.MeshBasicMaterial).opacity = p > 0 && p < 1 ? (1 - p) * .9 : 0;});
    steam.forEach((m, k) => {const p = ((f / 110 + k / 26) % 1), x = Math.sin(p * 5 + k) * p * 1.5; m.position.set(-10.5 + x, 5.6 + p * 9, -2.5 + Math.cos(k) * .8); const z = 1.4 + p * 4.4; m.scale.set(z, z * 1.25, 1); m.material.opacity = .045 * Math.sin(p * Math.PI);});
    key.intensity = still ? 620 : 1500 - 520 * ok; warm.intensity = still ? 60 : 420; cool.intensity = still ? 130 : 300; s.environmentIntensity = still ? .6 : 1 - .3 * ok;
    return {total};
  };
  /** World position just above the chip, for the camera to fly into. */
  const chip = (out: number) => {const m = shards[0].mesh; m.updateWorldMatrix(true, false); return m.localToWorld(new T.Vector3(CHIP[0] - shards[0].c.x, CHIP[1] - shards[0].c.y, out));};
  return {scene: s, update, cam, chip};
};
