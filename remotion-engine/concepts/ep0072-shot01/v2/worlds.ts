import * as T from 'three';
import {random} from 'remotion';
import {LAND} from '../land';
import {canvas, clamp, keys, shatter, softDot, ss, studio} from './kit';
const FONT = '"Manrope Variable"';
/** The die inside the chip, used as the living floor under the algorithm. */
const makeCity = (r: T.WebGLRenderer) => {
  const s = new T.Scene(); s.background = new T.Color('#01060b'); s.fog = new T.Fog('#01060b', 40, 125); s.environment = studio(r, .5); s.environmentIntensity = .55;
  const NX = 150, NZ = 92, n = NX * NZ, bits = (() => {const c = document.createElement('canvas'); c.width = NX; c.height = NZ; const g = c.getContext('2d')!; const d = g.getImageData(0, 0, NX, NZ).data; return (x: number, z: number) => d[(z * NX + x) * 4 + 3] > 120;})();
  const geo = new T.BoxGeometry(.84, 1, .84); geo.translate(0, .5, 0); const glow = new T.InstancedBufferAttribute(new Float32Array(n * 3), 3); glow.setUsage(T.DynamicDrawUsage); geo.setAttribute('aGlow', glow);
  const mat = new T.MeshStandardMaterial({color: '#13283a', metalness: .85, roughness: .32});
  mat.onBeforeCompile = q => {q.vertexShader = q.vertexShader.replace('#include <common>', '#include <common>\nattribute vec3 aGlow;varying vec3 vG;').replace('#include <begin_vertex>', '#include <begin_vertex>\nvG=aGlow*(normal.y>.5?1.:.28*pow(position.y,3.));'); q.fragmentShader = q.fragmentShader.replace('#include <common>', '#include <common>\nvarying vec3 vG;').replace('#include <emissivemap_fragment>', '#include <emissivemap_fragment>\ntotalEmissiveRadiance+=vG;');};
  const mesh = new T.InstancedMesh(geo, mat, n); mesh.frustumCulled = false; s.add(mesh);
  const l = new T.DirectionalLight('#bfe9ff', 2.2); l.position.set(-30, 40, 20); s.add(l); const w = new T.DirectionalLight('#ffa34d', 1.4); w.position.set(40, 14, -20); s.add(w);
  const cells = Array.from({length: n}, (_, i) => {const x = i % NX, z = Math.floor(i / NX), lane = z % 8 === 0 || x % 12 === 0, bx = Math.floor(x / 12), bz = Math.floor(z / 8); return {x, z, lane, on: bits(x, z), h: lane ? .12 : .5 + random(`b${bx}-${bz}`) * 2.6 * (.55 + .45 * random('h' + i)), r: random('r' + i), along: z % 8 === 0 ? x : z, id: z % 8 === 0 ? z : x + 200};});
  const m4 = new T.Matrix4(), CY = [.16, 1.5, 1.9], GO = [1.9, 1.05, .28], GR = [.25, 1.9, .85];
  const update = (f: number, waves: number[][] = []) => {
    const arr = glow.array as Float32Array;
    cells.forEach((c, i) => {
      const d = Math.hypot(c.x - NX / 2, (c.z - NZ / 2) * 1.3), up = c.on ? ss(f, 303 + d * .22 + c.r * 5, 322 + d * .22 + c.r * 7) : 0, h = c.h * (1 - up) + up * (7.4 + c.r * .5) + (c.on ? 0 : -c.h * .55 * ss(f, 305, 330) * (c.lane ? 0 : 1)); m4.makeScale(1, h, 1); m4.setPosition(c.x - NX / 2 + .5, 0, c.z - NZ / 2 + .5); mesh.setMatrixAt(i, m4);
      let g0 = 0, g1 = 0, g2 = 0;
      if (c.lane && !c.on) {const sp = .7 + random('sp' + c.id) * 1.1, dir = random('dr' + c.id) > .5 ? 1 : -1, p = (((c.along * dir - f * sp * 1.5 + random('ph' + c.id) * 60) % 34) + 34) % 34, q = Math.pow(clamp(1 - p / 9), 2) * 4.2 + .1, k = random('co' + c.id) > .8 ? GO : CY; g0 = k[0] * q; g1 = k[1] * q; g2 = k[2] * q;}
      else if (c.on) {const scan = c.x - NX / 2 - (-62 + (f - 352) * 2.25), ok = ss(-scan, 0, 5), hit = f > 350 ? Math.exp(-Math.pow(scan / 3, 2)) * 5 : 0, b = up * (.1 + .75 * Math.pow(c.r, 5) + .16 * Math.max(0, Math.sin(f / 8 + c.x * .3 + c.z * .2))); g0 = (CY[0] * (1 - ok) + GR[0] * ok) * b + hit; g1 = (CY[1] * (1 - ok) + GR[1] * ok) * b + hit; g2 = (CY[2] * (1 - ok) + GR[2] * ok) * b + hit * .8;}
      else {const b = c.r > .95 ? .7 * (.5 + .5 * Math.sin(f / 7 + i)) : 0; g0 = CY[0] * b; g1 = CY[1] * b; g2 = CY[2] * b;}
      waves.forEach(([x, t, a, b, q]) => {if (t <= 0 || t > 46) return; const e = Math.exp(-Math.pow((Math.hypot(c.x - NX / 2 - x, c.z - NZ / 2) - t * 1.5) / 1.5, 2)) * (1 - t / 46) * .45; g0 += a * e; g1 += b * e; g2 += q * e;});
      arr[i * 3] = g0; arr[i * 3 + 1] = g1; arr[i * 3 + 2] = g2;});
    mesh.instanceMatrix.needsUpdate = true; glow.needsUpdate = true;
  };
  return {scene: s, update};
};
/** World 3: Earth at payment scale. Arcs are illustrative traffic, not real routes. */
export const makeGlobe = (r: T.WebGLRenderer) => {
  const s = new T.Scene(); s.background = new T.Color('#01040a'); const R = 10, world = new T.Group(); s.add(world); void r;
  world.add(new T.Mesh(new T.SphereGeometry(R * .985, 96, 64), new T.ShaderMaterial({vertexShader: 'varying vec3 n,p;void main(){n=normalize(normalMatrix*normal);vec4 q=modelViewMatrix*vec4(position,1.);p=q.xyz;gl_Position=projectionMatrix*q;}', fragmentShader: 'varying vec3 n,p;void main(){float f=1.-max(0.,dot(normalize(n),normalize(-p)));vec3 c=vec3(.004,.014,.03)+vec3(.02,.13,.22)*pow(f,2.6)+vec3(.05,.3,.42)*pow(f,7.);c+=vec3(.05,.03,.01)*max(0.,dot(normalize(n),normalize(vec3(.8,.4,.2))));gl_FragColor=vec4(c,1.);}'})));
  const halo = new T.Mesh(new T.SphereGeometry(R * 1.16, 64, 48), new T.ShaderMaterial({side: T.BackSide, transparent: true, depthWrite: false, blending: T.AdditiveBlending, vertexShader: 'varying vec3 n,p;void main(){n=normalize(normalMatrix*normal);vec4 q=modelViewMatrix*vec4(position,1.);p=q.xyz;gl_Position=projectionMatrix*q;}', fragmentShader: 'varying vec3 n,p;void main(){float f=max(0.,dot(normalize(n),normalize(p)));gl_FragColor=vec4(vec3(.1,.55,1.)*pow(f,3.4)*.5,1.);}'})); s.add(halo);
  const at = (lon: number, lat: number, k = R) => {const a = lon * Math.PI / 180, b = lat * Math.PI / 180; return new T.Vector3(Math.cos(b) * Math.sin(a), Math.sin(b), Math.cos(b) * Math.cos(a)).multiplyScalar(k);};
  const N = LAND.length / 2, pos = new Float32Array(N * 3), sd = new Float32Array(N); for (let i = 0; i < N; i++) {at(LAND[i * 2] / 10, LAND[i * 2 + 1] / 10).toArray(pos, i * 3); sd[i] = random('l' + i);}
  const lg = new T.BufferGeometry(); lg.setAttribute('position', new T.BufferAttribute(pos, 3)); lg.setAttribute('sd', new T.BufferAttribute(sd, 1));
  const land = new T.ShaderMaterial({transparent: true, depthWrite: false, blending: T.AdditiveBlending, uniforms: {f: {value: 0}, px: {value: 1080}}, vertexShader: 'attribute float sd;uniform float f,px;varying vec3 c;void main(){vec4 q=modelViewMatrix*vec4(position,1.);float face=dot(normalize(normalMatrix*normalize(position)),normalize(-q.xyz));float t=fract(f/46.+sd*7.);float b=step(.55,sd)*pow(max(0.,1.-t*2.6),2.);c=(mix(vec3(.05,.42,.6),vec3(1.,.62,.2),step(.93,sd))*.75+vec3(1.,.85,.6)*b*.9)*smoothstep(-.05,.3,face);gl_PointSize=(.15+b*.2)*px/-q.z*1.6;gl_Position=projectionMatrix*q;}', fragmentShader: 'varying vec3 c;void main(){float d=length(gl_PointCoord-.5);if(d>.5)discard;gl_FragColor=vec4(c*smoothstep(.5,.2,d),1.);}'});
  world.add(new T.Points(lg, land));
  const HUB = [[-74, 40.7], [-118, 34], [-46.6, -23.5], [0, 51.5], [2.3, 48.8], [13.4, 52.5], [23.3, 42.7], [28.9, 41], [55.3, 25.2], [72.8, 19], [77.2, 28.6], [103.8, 1.3], [114.1, 22.3], [121.5, 31.2], [139.7, 35.7], [151.2, -33.9], [28, -26.2], [3.4, 6.5], [-99.1, 19.4], [-58.4, -34.6], [-87.6, 41.9], [37.6, 55.7], [31.2, 30], [100.5, 13.7]];
  const pp: number[] = [], tt: number[] = [], ph: number[] = [], ix: number[] = [];
  for (let k = 0; k < 74; k++) {const a = HUB[Math.floor(random('ha' + k) * HUB.length)], b = HUB[Math.floor(random('hb' + k) * HUB.length)]; if (a === b) continue; const A = at(a[0] + random('ja' + k) * 7, a[1] + random('jb' + k) * 7), B = at(b[0] + random('jc' + k) * 7, b[1] + random('jd' + k) * 7), ang = A.angleTo(B); if (ang > 1.75) continue;
    const curve = new T.CatmullRomCurve3(Array.from({length: 25}, (_, j) => {const t = j / 24, w0 = Math.sin((1 - t) * ang) / Math.sin(ang), w1 = Math.sin(t * ang) / Math.sin(ang); return A.clone().multiplyScalar(w0).addScaledVector(B, w1).multiplyScalar(1 + Math.sin(t * Math.PI) * ang * .13);})), g = new T.TubeGeometry(curve, 48, .034, 5), base = pp.length / 3, u = g.attributes.uv; pp.push(...(g.attributes.position.array as Float32Array)); for (let j = 0; j < u.count; j++) {tt.push(u.getX(j)); ph.push(k);} for (const q of Array.from(g.index!.array)) ix.push(q + base);}
  const ag = new T.BufferGeometry(); ag.setAttribute('position', new T.Float32BufferAttribute(pp, 3)); ag.setAttribute('t', new T.Float32BufferAttribute(tt, 1)); ag.setAttribute('k', new T.Float32BufferAttribute(ph, 1)); ag.setIndex(ix);
  const arcs = new T.ShaderMaterial({transparent: true, depthWrite: false, blending: T.AdditiveBlending, uniforms: {f: {value: 0}}, vertexShader: 'attribute float t,k;varying float a,q;void main(){a=t;q=k;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}', fragmentShader: 'varying float a,q;uniform float f;void main(){float s=fract(sin(q*12.98)*43758.5),h=fract(f/(34.+s*40.)+s*5.)*1.5,d=h-a;float b=d>0.?exp(-d*5.5):0.;vec3 c=mix(vec3(.12,.85,1.),vec3(1.,.55,.14),step(.68,s));gl_FragColor=vec4(c*(b*.85+.02)+vec3(1.)*exp(-d*d*2600.)*1.,1.);}'});
  world.add(new T.Mesh(ag, arcs));
  const sg = new T.BufferGeometry(); sg.setAttribute('position', new T.Float32BufferAttribute(Array.from({length: 1500}, (_, i) => {const a = random('sa' + i) * 6.283, z = random('sz' + i) * 2 - 1, q = Math.sqrt(1 - z * z); return [Math.cos(a) * q * 180, z * 180, Math.sin(a) * q * 180];}).flat(), 3)); s.add(new T.Points(sg, new T.PointsMaterial({size: .55, color: '#7fb4d6', transparent: true, opacity: .55, depthWrite: false})));
  const update = (f: number) => {land.uniforms.f.value = f; arcs.uniforms.f.value = f; world.rotation.y = -.85 + (f - 420) * .0052; world.rotation.x = .12;};
  const cam = (f: number) => keys(f, [[420, 1.5, 9.4, 8.6, -2.5, 9.2, -1, 52], [446, 3, 9.8, 13.5, -1, 5, 0, 46], [482, 3.4, 7, 33, .2, -2.4, 0, 40], [545, -2.6, 4.6, 41, 0, -2.7, 0, 38], [556, -4, 4, 44.5, 0, -2.7, 0, 38]]);
  return {scene: s, update, cam};
};
/** World 4: RSA itself, with real toy numbers: n = 17 x 23 = 391, e = 3, d = 235, 42^235 mod 391 = 342, 342^3 mod 391 = 42. */
export const makeRsa = (r: T.WebGLRenderer) => {
  const {scene: s, update: floor} = makeCity(r), GOLD = '#f2b544', CYAN = '#4cc3e6', GREEN = '#4fd69a';
  const text = (t: string, h: number, col: string, k = 1.3, weight = 800) => {
    const c = document.createElement('canvas').getContext('2d')!; c.font = `${weight} 220px ${FONT}`; const w = Math.ceil(c.measureText(t).width) + 60;
    const map = canvas(w, 300, g => {g.font = `${weight} 220px ${FONT}`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillStyle = '#fff'; g.fillText(t, w / 2, 158);});
    const m = new T.Mesh(new T.PlaneGeometry(h * w / 300, h), new T.MeshBasicMaterial({map, color: new T.Color(col).multiplyScalar(k), alphaTest: .35, alphaToCoverage: true, transparent: false, side: T.DoubleSide, fog: false})); s.add(m); return m;};
  const R = 5.6, gate = (col: string) => {const g = new T.Group(), metal = new T.MeshStandardMaterial({color: new T.Color(col).multiplyScalar(.55), metalness: .15, roughness: .62, emissive: col, emissiveIntensity: .05}), light = new T.MeshBasicMaterial({color: col});
    g.add(new T.Mesh(new T.TorusGeometry(R, .62, 24, 110), metal)); [-.5, .5].forEach(z => {const t = new T.Mesh(new T.TorusGeometry(R - .5, .1, 10, 110), light); t.position.z = z; g.add(t);});
    for (let i = 0; i < 24; i++) {const a = i / 24 * Math.PI * 2, b = new T.Mesh(new T.BoxGeometry(.34, .9, 1.7), metal); b.position.set(Math.cos(a) * (R + .55), Math.sin(a) * (R + .55), 0); b.rotation.z = a - Math.PI / 2; g.add(b);}
    s.add(g); return {g, light, metal};};
  s.background = new T.Color('#0a1524'); s.fog = new T.Fog('#0a1524', 40, 120); s.add(new T.HemisphereLight('#bcd8f5', '#0c1828', 1.5)); const key = new T.DirectionalLight('#fff1dc', 1.9); key.position.set(-14, 30, 34); s.add(key);
  const dot = softDot(), glowAt = (col: string, k: number) => {const m = new T.Sprite(new T.SpriteMaterial({map: dot, color: new T.Color(col).multiplyScalar(k), transparent: true, depthWrite: false, blending: T.AdditiveBlending, fog: false})); s.add(m); return m;};
  // Beat 1: the number is locked with the private key and opened with the public key.
  const prv = gate(GOLD), pub = gate(CYAN), Y = 9.5, XA = -11, XB = 13;
  prv.g.position.set(XA, Y, 0); pub.g.position.set(XB, Y, 0); prv.g.rotation.y = pub.g.rotation.y = Math.PI / 2 - .62;
  const la = text('PRIVATE KEY', 2.5, GOLD, .95), lb = text('PUBLIC KEY', 2.5, CYAN, .95); la.position.set(XA, Y + 8.3, 0); lb.position.set(XB, Y + 8.3, 0);
  const plain = text('42', 5.4, '#ffffff', .95), sig = text('342', 5.4, GOLD, .95), good = text('42', 5.4, GREEN, .95), noise = Array.from({length: 12}, (_, i) => text(String(100 + Math.floor(random('nz' + i) * 899)), 5.4, '#ffe2a0', .9)), halo = glowAt('#9fe8ff', .5);
  const trail = Array.from({length: 26}, () => glowAt('#ffffff', .5)), tick = new T.Group(), real = text('GENUINE', 2.3, GREEN, .95); s.add(tick);
  const tk = new T.MeshBasicMaterial({color: new T.Color(GREEN).multiplyScalar(.95)}); [[-1.05, -.35, 2.1, -.78], [.75, .3, 3.9, .86]].forEach(([x, y, l, a]) => {const m = new T.Mesh(new T.CapsuleGeometry(.34, l, 6, 14), tk); m.position.set(x, y, 0); m.rotation.z = a === -.78 ? .78 : -.72; tick.add(m);});
  const la1 = new T.PointLight(GOLD, 0, 40, 1.4), lb1 = new T.PointLight(CYAN, 0, 40, 1.4); la1.position.set(XA, Y, 4); lb1.position.set(XB, Y, 4); s.add(la1, lb1);
  const tokenX = (f: number) => keys(f, [[296, -34], [322, -20], [338, XA], [360, 1], [386, XB], [402, 24], [424, 26]])[0];
  // Beat 2: 391 is public. If it splits into 17 and 23, the private key behind it lights up.
  const P2 = new T.Vector3(0, 10, 6), pub2 = gate(CYAN), prv2 = gate(GOLD);
  const art = canvas(1160, 1160, g => {g.fillStyle = '#062231'; g.fillRect(0, 0, 1160, 1160); g.font = `600 34px ${FONT}`; for (let y = 0; y < 30; y++) for (let x = 0; x < 36; x++) {g.fillStyle = `rgba(110,225,250,${.04 + random(`o${x}-${y}`) * .16})`; g.fillText(String(Math.floor(random(`d${x}-${y}`) * 10)), 10 + x * 33, 40 + y * 39);} g.font = `850 430px ${FONT}`; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillStyle = '#e9fcff'; g.fillText('391', 575, 540); g.font = `800 104px ${FONT}`; g.fillStyle = '#7feaff'; g.fillText('PUBLIC KEY', 580, 800);}); art.repeat.set(1 / 10.8, 1 / 10.8); art.offset.set(.5, .5);
  const face = new T.MeshStandardMaterial({map: art, emissiveMap: art, emissive: '#7feaff', emissiveIntensity: .85, metalness: .3, roughness: .4}), edge = new T.MeshStandardMaterial({color: '#210', emissive: '#ffb03a', emissiveIntensity: 0}), seeds: [number, number][] = [];
  for (let i = 0; seeds.length < 80 && i < 9000; i++) {const a = random('ka' + i) * 6.283, d = Math.sqrt(random('kd' + i)) * 5.3, q: [number, number] = [Math.cos(a) * d, Math.sin(a) * d]; if (seeds.every(o => Math.hypot(o[0] - q[0], o[1] - q[1]) > .34 + d * .15)) seeds.push(q);}
  const disc = new T.Group(); disc.position.copy(P2); s.add(disc); const wall = shatter(10.8, 10.8, 5.39, .3, seeds, face, edge, [0, 0]); wall.forEach(q => disc.add(q.mesh));
  const n17 = text('17', 3.9, '#fff0c4', .95), n23 = text('23', 3.9, '#fff0c4', .95), times = text('×', 2.4, '#ffffff', .95), lock = text('PRIVATE KEY', 1.4, '#fff0c4', .95, 850), back = new T.PointLight('#ffb547', 0, 70, 1.2), burst = glowAt('#ffae42', .75); back.position.set(0, 10, -1); s.add(back); burst.position.set(0, 10, -14);
  const v = new T.Vector3(), HIT = 618, one = [prv.g, pub.g, la, lb, plain, sig, good, ...noise, halo, ...trail, tick, real, la1, lb1], two = [pub2.g, prv2.g, disc, n17, n23, times, lock, back, burst];
  const lit = (g: ReturnType<typeof gate>, col: string, k: number) => {g.light.color.set(col).multiplyScalar(.45 + k * .5); g.metal.emissiveIntensity = .04 + k * .12;};
  const update = (f: number, cam: T.PerspectiveCamera) => {
    const first = f < 500; one.forEach(o => {o.visible = first;}); two.forEach(o => {o.visible = !first;});
    if (first) {
      const x = tokenX(f), a = f - 338, b = f - 386, k1 = a > 0 ? Math.exp(-a / 12) : ss(f, 322, 338) * .5, k2 = b > 0 ? Math.exp(-b / 12) : ss(f, 370, 386) * .5, bob = Math.sin(f / 9) * .15;
      floor(f, [[XA, a, 2, 1.2, .3], [XB, b, .3, 1.8, 1.1]]); lit(prv, GOLD, .25 + k1); lit(pub, CYAN, .25 + k2); la1.intensity = 30 + k1 * 160; lb1.intensity = 30 + k2 * 160;
      const mix = (a > -3 && a < 11) || (b > -3 && b < 9), ni = Math.floor(f / 2) % 12; plain.visible = !mix && a <= -3; sig.visible = !mix && a >= 11 && b <= -3; good.visible = !mix && b >= 9; noise.forEach((m, i) => {m.visible = mix && i === ni;});
      [plain, sig, good, ...noise].forEach(m => {m.position.set(x, Y + bob, 0); m.quaternion.copy(cam.quaternion); m.scale.setScalar(mix ? 1.1 : 1);}); [la, lb].forEach(m => m.quaternion.copy(cam.quaternion));
      const tc = b > 0 ? GREEN : a > 0 ? GOLD : '#8fe4ff'; halo.position.set(x, Y, -.8); halo.scale.setScalar(12); (halo.material as T.SpriteMaterial).color.set(tc).multiplyScalar(.05);
      trail.forEach((m, i) => {const g = f - 3 - i * .8, tx = tokenX(g); m.position.set(tx - 1.5, Y + Math.sin(g / 5 + i * 2) * .9, -.6 + Math.cos(i * 2.4) * .9); m.scale.setScalar(.5 + .7 * (1 - i / 26)); m.material.color.set(g > 386 ? GREEN : g > 338 ? GOLD : '#8fe4ff').multiplyScalar(.6 * (1 - i / 26));});
      const ok = ss(f, 398, 406); tick.visible = ok > 0; tick.position.set(x + .4, Y + 5.6, 0); tick.quaternion.copy(cam.quaternion); real.visible = ok > 0; real.position.set(x, Y - 4.4, 0); real.quaternion.copy(cam.quaternion); real.scale.setScalar(.7 + ok * .3); tick.scale.setScalar(ok * (1 + .25 * Math.sin(ok * Math.PI)));
      return new T.Vector3(x, Y, 0);
    }
    const t = f - HIT, open = ss(f, HIT, HIT + 10), join = ss(f, 641, 653), done = ss(f, 650, 658), pulse = Math.exp(-Math.max(0, f - 652) / 12) * (f > 650 ? 1 : 0);
    floor(f, [[0, t, 2, 1.1, .3], [0, f - 652, 2.2, 1.3, .3]]); pub2.g.position.copy(P2); pub2.g.scale.setScalar(1 + open * 1.6 + Math.max(0, t) * .03); pub2.g.position.z += Math.max(0, t) * .28; lit(pub2, CYAN, .35 + .15 * Math.sin(f / 7) + ss(f, 600, 618) * .4);
    disc.scale.setScalar(1 + (t < 0 ? .02 * Math.sin(f * 1.7) * ss(f, 596, 618) : 0));
    wall.forEach(({mesh, c, dist, k}) => {const crack = clamp((f - 594 - dist * 2.6) / 8) * .02, d = t - dist * .4, g = d > 0 ? (1 - Math.exp(-d / 12)) * (1.4 + 3.4 / (dist * .5 + 1)) + d * .03 : 0; v.set(c.x, c.y, 0).normalize(); mesh.position.set(c.x + v.x * (g * 2.3 + crack) + k[0] * g * .5, c.y + v.y * (g * 1.8 + crack) + k[1] * g * .5 - (d > 0 ? d * d * .002 : 0), (1.5 + k[2]) * g * 1.7); mesh.rotation.set(k[3] * (g * .6 + crack * 2), k[4] * (g * .6 + crack * 2), k[5] * g * .3); mesh.scale.setScalar(1 - ss(f, 640, 664));});
    edge.emissiveIntensity = t > 0 ? 1 + 1.2 * Math.exp(-t / 12) : 1.3 * ss(f, 594, 618); face.emissiveIntensity = .85 - open * .5;
    prv2.g.position.set(0, 10, -6); prv2.g.visible = t > -2; lit(prv2, GOLD, done * .6 + pulse); back.intensity = open * 30 + done * 60 + pulse * 130; burst.scale.setScalar(16 + done * 10); burst.material.opacity = open * .05 + done * .06 + pulse * .1;
    const sp = (2.5 + .5 * ss(f, 620, 632)) * (1 - join), z = -4.4 + open * 1.2, vis = t > 0 && join < .97; [n17, n23, times].forEach(m => {m.visible = vis; m.quaternion.copy(cam.quaternion); m.scale.setScalar(ss(f, 618, 626) * (1 - join * .6));}); n17.position.set(-sp, 10, z); n23.position.set(sp, 10, z); times.position.set(0, 10, z);
    lock.visible = done > 0; lock.position.set(0, 10, -3.4); lock.quaternion.copy(cam.quaternion); lock.scale.setScalar(.6 + .4 * done);
    return new T.Vector3(0, 10, f < HIT ? 6 : -4);
  };
  const cam = (f: number) => f < 500 ? keys(f, [[286, -44, 5, 26, -26, 8, 0, 50], [306, -38, 8, 29, -19, 11.2, 0, 47], [338, -15, 11, 36, -5, 12.6, 0, 44], [362, -4, 12.4, 38, 2, 12.6, 0, 44], [388, 7, 13, 40, 9, 12.6, 0, 44], [404, 16, 12.6, 33, 18.5, 11.6, 0, 44], [424, 21, 12, 27.5, 22.5, 11.2, 0, 44]])
    : keys(f, [[548, -13, 7, 30, 0, 11.4, 5, 42], [586, -5.4, 9.4, 32.6, 0, 11.4, 5, 40], [618, 1.4, 11, 32, 0, 11.4, 4, 40], [650, 3.6, 12, 24, 0, 11.2, -4, 40], [690, .6, 11.6, 17.6, 0, 11.1, -5, 40]]);
  return {scene: s, update, cam};
};
/** World 5: inside the line, chasing the payment. */
export const makeTunnel = () => {
  const s = new T.Scene(); s.background = new T.Color('#07111e');
  const at = (z: number) => new T.Vector3(Math.sin(z / 37) * 9 + Math.sin(z / 83) * 14, Math.cos(z / 45) * 6 + Math.sin(z / 71) * 7, -z);
  const N = 1700, g = new T.CylinderGeometry(.045, .045, 1, 5); g.rotateX(Math.PI / 2); const mesh = new T.InstancedMesh(g, new T.MeshBasicMaterial({color: '#fff'}), N); mesh.frustumCulled = false; s.add(mesh);
  const rings = Array.from({length: 31}, (_, i) => {const m = new T.Mesh(new T.TorusGeometry(5.6, .05, 8, 72), new T.MeshBasicMaterial({color: new T.Color(i % 6 ? '#0c4f6b' : '#28d4ff').multiplyScalar(i % 6 ? .6 : .8)})), z = i * 11; m.position.copy(at(z)); m.lookAt(at(z + 1)); s.add(m); return m;}); void rings;
  const dot = softDot(), pulse = [[1.6, 1.3, '#ffffff'], [5, .35, '#3fdcff']].map(([z, i, c]) => {const m = new T.Sprite(new T.SpriteMaterial({map: dot, color: new T.Color(c as string).multiplyScalar(i as number), transparent: true, depthWrite: false, blending: T.AdditiveBlending})); m.scale.setScalar(z as number); s.add(m); return m;});
  const m4 = new T.Matrix4(), q = new T.Quaternion(), up = new T.Vector3(0, 1, 0), col = new T.Color();
  for (let i = 0; i < N; i++) {const z = random('tz' + i) * 330, a = random('ta' + i) * 6.283, rr = 3.6 + random('tr' + i) * 2.6, c = at(z), d = at(z + 1).sub(c).normalize(), x = new T.Vector3().crossVectors(d, up).normalize(), y = new T.Vector3().crossVectors(x, d); c.addScaledVector(x, Math.cos(a) * rr).addScaledVector(y, Math.sin(a) * rr); q.setFromUnitVectors(new T.Vector3(0, 0, -1), d); m4.compose(c, q, new T.Vector3(1, 1, 3 + random('tl' + i) * 14)); mesh.setMatrixAt(i, m4); mesh.setColorAt(i, col.set(['#19b8e6', '#1a6bff', '#ff9a3c', '#7af0ff'][random('tc' + i) > .9 ? 2 : Math.floor(random('td' + i) * 2) * 3 % 4]).multiplyScalar((.4 + random('ti' + i) * 2.4) * .42));}
  // Arrival: the payment network opens up as one lit structure at the end of the line.
  const hubAt = at(405), H = 2600, hub = new T.InstancedMesh(new T.BoxGeometry(1, 1, 1), new T.MeshBasicMaterial({color: '#fff'}), H); hub.frustumCulled = false; s.add(hub);
  s.add(new T.Mesh(new T.CylinderGeometry(22.6, 22.6, 120, 72).translate(hubAt.x, hubAt.y, hubAt.z), new T.MeshBasicMaterial({color: '#01060d'})));
  for (let i = 0; i < H; i++) {const c = i % 72, row = Math.floor(i / 72), a = c / 72 * Math.PI * 2, k = random('uk' + i), rack = random('ur' + Math.floor(c / 6) + '-' + Math.floor(row / 3)), rr = 23 + (rack > .6 ? 1.6 : 0) + (c % 6 === 0 ? .8 : 0); m4.compose(new T.Vector3(hubAt.x + Math.cos(a) * rr, hubAt.y + (row - 17.5) * 2, hubAt.z + Math.sin(a) * rr), q.setFromEuler(new T.Euler(0, -a, 0)), new T.Vector3(.6, c % 6 === 0 ? 1.9 : 1.1, c % 6 === 0 ? .35 : 1.65)); hub.setMatrixAt(i, m4); hub.setColorAt(i, c % 6 === 0 ? col.set('#2fd0ff').multiplyScalar(1.1) : col.set(k > .93 ? '#ff9a3c' : k > .7 ? '#1fb9ea' : '#0a3f66').multiplyScalar(k > .7 ? 1.3 : .25 + rack * .5));}
  const core = new T.Sprite(new T.SpriteMaterial({map: dot, color: new T.Color('#5fe6ff').multiplyScalar(.3), transparent: true, depthWrite: false, depthTest: false, blending: T.AdditiveBlending})); core.position.copy(hubAt); s.add(core);
  const zAt = (f: number) => {const t = Math.max(0, f - 768); return 6 + t * 1.15 + t * t * .012;};
  const update = (f: number) => pulse.forEach((p, i) => {p.position.copy(at(zAt(f) + 17 + 5 * Math.sin(f / 15))); p.scale.setScalar((i ? 6.4 : 1.6) * (1 + .12 * Math.sin(f * .9)));  core.scale.setScalar(9 + 14 * ss(f, 868, 899));});
  const cam = (f: number) => {const z = zAt(f), a = at(z), b = at(z + 14); return [a.x, a.y + .5, a.z, b.x, b.y, b.z, 62 + ss(f, 780, 890) * 16];};
  return {scene: s, update, cam};
};
