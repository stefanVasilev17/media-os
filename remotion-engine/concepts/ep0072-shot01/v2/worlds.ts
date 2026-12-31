import * as T from 'three';
import {random} from 'remotion';
import {LAND} from '../land';
import {canvas, clamp, keys, shatter, softDot, ss, studio} from './kit';
const FONT = '"Manrope Variable"';
/** World 2: the die inside the chip. Its blocks rise into the letters RSA, then a check sweeps across. */
export const makeCity = (r: T.WebGLRenderer) => {
  const s = new T.Scene(); s.background = new T.Color('#01060b'); s.fog = new T.Fog('#01060b', 40, 125); s.environment = studio(r, .5); s.environmentIntensity = .55;
  const NX = 150, NZ = 92, n = NX * NZ, bits = (() => {const c = document.createElement('canvas'); c.width = NX; c.height = NZ; const g = c.getContext('2d')!; g.fillStyle = '#fff'; g.font = `800 47px ${FONT}`; g.textAlign = 'center'; g.fillText('RSA', NX / 2, 63); const d = g.getImageData(0, 0, NX, NZ).data; return (x: number, z: number) => d[(z * NX + x) * 4 + 3] > 120;})();
  const geo = new T.BoxGeometry(.84, 1, .84); geo.translate(0, .5, 0); const glow = new T.InstancedBufferAttribute(new Float32Array(n * 3), 3); glow.setUsage(T.DynamicDrawUsage); geo.setAttribute('aGlow', glow);
  const mat = new T.MeshStandardMaterial({color: '#13283a', metalness: .85, roughness: .32});
  mat.onBeforeCompile = q => {q.vertexShader = q.vertexShader.replace('#include <common>', '#include <common>\nattribute vec3 aGlow;varying vec3 vG;').replace('#include <begin_vertex>', '#include <begin_vertex>\nvG=aGlow*(normal.y>.5?1.:.28*pow(position.y,3.));'); q.fragmentShader = q.fragmentShader.replace('#include <common>', '#include <common>\nvarying vec3 vG;').replace('#include <emissivemap_fragment>', '#include <emissivemap_fragment>\ntotalEmissiveRadiance+=vG;');};
  const mesh = new T.InstancedMesh(geo, mat, n); mesh.frustumCulled = false; s.add(mesh);
  const l = new T.DirectionalLight('#bfe9ff', 2.2); l.position.set(-30, 40, 20); s.add(l); const w = new T.DirectionalLight('#ffa34d', 1.4); w.position.set(40, 14, -20); s.add(w);
  const cells = Array.from({length: n}, (_, i) => {const x = i % NX, z = Math.floor(i / NX), lane = z % 8 === 0 || x % 12 === 0, bx = Math.floor(x / 12), bz = Math.floor(z / 8); return {x, z, lane, on: bits(x, z), h: lane ? .12 : .5 + random(`b${bx}-${bz}`) * 2.6 * (.55 + .45 * random('h' + i)), r: random('r' + i), along: z % 8 === 0 ? x : z, id: z % 8 === 0 ? z : x + 200};});
  const m4 = new T.Matrix4(), CY = [.16, 1.5, 1.9], GO = [1.9, 1.05, .28], GR = [.25, 1.9, .85];
  const update = (f: number) => {
    const arr = glow.array as Float32Array;
    cells.forEach((c, i) => {
      const d = Math.hypot(c.x - NX / 2, (c.z - NZ / 2) * 1.3), up = c.on ? ss(f, 303 + d * .22 + c.r * 5, 322 + d * .22 + c.r * 7) : 0, h = c.h * (1 - up) + up * (7.4 + c.r * .5) + (c.on ? 0 : -c.h * .55 * ss(f, 305, 330) * (c.lane ? 0 : 1)); m4.makeScale(1, h, 1); m4.setPosition(c.x - NX / 2 + .5, 0, c.z - NZ / 2 + .5); mesh.setMatrixAt(i, m4);
      let g0 = 0, g1 = 0, g2 = 0;
      if (c.lane && !c.on) {const sp = .7 + random('sp' + c.id) * 1.1, dir = random('dr' + c.id) > .5 ? 1 : -1, p = (((c.along * dir - f * sp * 1.5 + random('ph' + c.id) * 60) % 34) + 34) % 34, q = Math.pow(clamp(1 - p / 9), 2) * 4.2 + .1, k = random('co' + c.id) > .8 ? GO : CY; g0 = k[0] * q; g1 = k[1] * q; g2 = k[2] * q;}
      else if (c.on) {const scan = c.x - NX / 2 - (-62 + (f - 352) * 2.25), ok = ss(-scan, 0, 5), hit = f > 350 ? Math.exp(-Math.pow(scan / 3, 2)) * 5 : 0, b = up * (.1 + .75 * Math.pow(c.r, 5) + .16 * Math.max(0, Math.sin(f / 8 + c.x * .3 + c.z * .2))); g0 = (CY[0] * (1 - ok) + GR[0] * ok) * b + hit; g1 = (CY[1] * (1 - ok) + GR[1] * ok) * b + hit; g2 = (CY[2] * (1 - ok) + GR[2] * ok) * b + hit * .8;}
      else {const b = c.r > .93 ? 1.5 * (.5 + .5 * Math.sin(f / 7 + i)) : 0; g0 = CY[0] * b; g1 = CY[1] * b; g2 = CY[2] * b;}
      arr[i * 3] = g0; arr[i * 3 + 1] = g1; arr[i * 3 + 2] = g2;});
    mesh.instanceMatrix.needsUpdate = true; glow.needsUpdate = true;
  };
  const cam = (f: number) => keys(f, [[286, -34, 3.4, 40, -14, 3, 6, 58], [304, -22, 7, 33, -5, 2, 2, 54], [326, -20, 30, 50, -3, 1, 2, 46], [354, -7, 53, 67, 0, 0, 3, 43], [400, 8, 60, 62, 0, 0, 2, 42], [424, 10, 84, 60, 0, 0, 1, 44]]);
  return {scene: s, update, cam};
};
/** World 3: Earth at payment scale. Arcs are illustrative traffic, not real routes. */
export const makeGlobe = (r: T.WebGLRenderer) => {
  const s = new T.Scene(); s.background = new T.Color('#01040a'); const R = 10, world = new T.Group(); s.add(world); void r;
  world.add(new T.Mesh(new T.SphereGeometry(R * .985, 96, 64), new T.ShaderMaterial({vertexShader: 'varying vec3 n,p;void main(){n=normalize(normalMatrix*normal);vec4 q=modelViewMatrix*vec4(position,1.);p=q.xyz;gl_Position=projectionMatrix*q;}', fragmentShader: 'varying vec3 n,p;void main(){float f=1.-max(0.,dot(normalize(n),normalize(-p)));vec3 c=vec3(.004,.014,.03)+vec3(.02,.24,.42)*pow(f,2.6)+vec3(.12,.75,1.)*pow(f,7.);c+=vec3(.05,.03,.01)*max(0.,dot(normalize(n),normalize(vec3(.8,.4,.2))));gl_FragColor=vec4(c,1.);}'})));
  const halo = new T.Mesh(new T.SphereGeometry(R * 1.16, 64, 48), new T.ShaderMaterial({side: T.BackSide, transparent: true, depthWrite: false, blending: T.AdditiveBlending, vertexShader: 'varying vec3 n,p;void main(){n=normalize(normalMatrix*normal);vec4 q=modelViewMatrix*vec4(position,1.);p=q.xyz;gl_Position=projectionMatrix*q;}', fragmentShader: 'varying vec3 n,p;void main(){float f=max(0.,dot(normalize(n),normalize(p)));gl_FragColor=vec4(vec3(.1,.55,1.)*pow(f,3.4)*1.5,1.);}'})); s.add(halo);
  const at = (lon: number, lat: number, k = R) => {const a = lon * Math.PI / 180, b = lat * Math.PI / 180; return new T.Vector3(Math.cos(b) * Math.sin(a), Math.sin(b), Math.cos(b) * Math.cos(a)).multiplyScalar(k);};
  const N = LAND.length / 2, pos = new Float32Array(N * 3), sd = new Float32Array(N); for (let i = 0; i < N; i++) {at(LAND[i * 2] / 10, LAND[i * 2 + 1] / 10).toArray(pos, i * 3); sd[i] = random('l' + i);}
  const lg = new T.BufferGeometry(); lg.setAttribute('position', new T.BufferAttribute(pos, 3)); lg.setAttribute('sd', new T.BufferAttribute(sd, 1));
  const land = new T.ShaderMaterial({transparent: true, depthWrite: false, blending: T.AdditiveBlending, uniforms: {f: {value: 0}, px: {value: 1080}}, vertexShader: 'attribute float sd;uniform float f,px;varying vec3 c;void main(){vec4 q=modelViewMatrix*vec4(position,1.);float face=dot(normalize(normalMatrix*normalize(position)),normalize(-q.xyz));float t=fract(f/46.+sd*7.);float b=step(.55,sd)*pow(max(0.,1.-t*2.6),2.);c=(mix(vec3(.05,.42,.6),vec3(1.,.62,.2),step(.93,sd))*.75+vec3(1.3,1.1,.8)*b*2.6)*smoothstep(-.05,.3,face);gl_PointSize=(.105+b*.2)*px/-q.z*1.6;gl_Position=projectionMatrix*q;}', fragmentShader: 'varying vec3 c;void main(){float d=length(gl_PointCoord-.5);if(d>.5)discard;gl_FragColor=vec4(c*smoothstep(.5,.2,d),1.);}'});
  world.add(new T.Points(lg, land));
  const HUB = [[-74, 40.7], [-118, 34], [-46.6, -23.5], [0, 51.5], [2.3, 48.8], [13.4, 52.5], [23.3, 42.7], [28.9, 41], [55.3, 25.2], [72.8, 19], [77.2, 28.6], [103.8, 1.3], [114.1, 22.3], [121.5, 31.2], [139.7, 35.7], [151.2, -33.9], [28, -26.2], [3.4, 6.5], [-99.1, 19.4], [-58.4, -34.6], [-87.6, 41.9], [37.6, 55.7], [31.2, 30], [100.5, 13.7]];
  const pp: number[] = [], tt: number[] = [], ph: number[] = [], ix: number[] = [];
  for (let k = 0; k < 150; k++) {const a = HUB[Math.floor(random('ha' + k) * HUB.length)], b = HUB[Math.floor(random('hb' + k) * HUB.length)]; if (a === b) continue; const A = at(a[0] + random('ja' + k) * 7, a[1] + random('jb' + k) * 7), B = at(b[0] + random('jc' + k) * 7, b[1] + random('jd' + k) * 7), ang = A.angleTo(B); if (ang > 2.5) continue;
    const curve = new T.CatmullRomCurve3(Array.from({length: 25}, (_, j) => {const t = j / 24, w0 = Math.sin((1 - t) * ang) / Math.sin(ang), w1 = Math.sin(t * ang) / Math.sin(ang); return A.clone().multiplyScalar(w0).addScaledVector(B, w1).multiplyScalar(1 + Math.sin(t * Math.PI) * ang * .2);})), g = new T.TubeGeometry(curve, 48, .034, 5), base = pp.length / 3, u = g.attributes.uv; pp.push(...(g.attributes.position.array as Float32Array)); for (let j = 0; j < u.count; j++) {tt.push(u.getX(j)); ph.push(k);} for (const q of Array.from(g.index!.array)) ix.push(q + base);}
  const ag = new T.BufferGeometry(); ag.setAttribute('position', new T.Float32BufferAttribute(pp, 3)); ag.setAttribute('t', new T.Float32BufferAttribute(tt, 1)); ag.setAttribute('k', new T.Float32BufferAttribute(ph, 1)); ag.setIndex(ix);
  const arcs = new T.ShaderMaterial({transparent: true, depthWrite: false, blending: T.AdditiveBlending, uniforms: {f: {value: 0}}, vertexShader: 'attribute float t,k;varying float a,q;void main(){a=t;q=k;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}', fragmentShader: 'varying float a,q;uniform float f;void main(){float s=fract(sin(q*12.98)*43758.5),h=fract(f/(34.+s*40.)+s*5.)*1.5,d=h-a;float b=d>0.?exp(-d*5.5):0.;vec3 c=mix(vec3(.12,.85,1.),vec3(1.,.55,.14),step(.68,s));gl_FragColor=vec4(c*(b*2.3+.035)+vec3(1.)*exp(-d*d*2600.)*3.,1.);}'});
  world.add(new T.Mesh(ag, arcs));
  const sg = new T.BufferGeometry(); sg.setAttribute('position', new T.Float32BufferAttribute(Array.from({length: 1500}, (_, i) => {const a = random('sa' + i) * 6.283, z = random('sz' + i) * 2 - 1, q = Math.sqrt(1 - z * z); return [Math.cos(a) * q * 180, z * 180, Math.sin(a) * q * 180];}).flat(), 3)); s.add(new T.Points(sg, new T.PointsMaterial({size: .55, color: '#7fb4d6', transparent: true, opacity: .55, depthWrite: false})));
  const update = (f: number) => {land.uniforms.f.value = f; arcs.uniforms.f.value = f; world.rotation.y = -.85 + (f - 420) * .0052; world.rotation.x = .12;};
  const cam = (f: number) => keys(f, [[420, 1.5, 9.4, 8.6, -2.5, 9.2, -1, 52], [446, 3, 9.8, 13.5, -1, 5, 0, 46], [482, 3.4, 6.4, 25, .2, -.5, 0, 40], [545, -2.6, 3.6, 31.5, 0, -1.9, 0, 38], [556, -4, 3, 35, 0, -1.9, 0, 38]]);
  return {scene: s, update, cam};
};
/** World 4: the public key hangs in front of dark glass. The glass breaks and the private key is right behind it. */
export const makeKeys = (r: T.WebGLRenderer) => {
  const s = new T.Scene(); s.background = new T.Color('#010509'); s.fog = new T.Fog('#010509', 40, 90); s.environment = studio(r, .8);
  const key = (m: T.Material) => {const g = new T.Group(), ring = new T.Shape(); ring.absarc(0, 0, 2.15, 0, Math.PI * 2, false); const hole = new T.Path(); hole.absarc(0, 0, 1.2, 0, Math.PI * 2, true); ring.holes.push(hole);
    const blade = new T.Shape([[1.9, -.3], [9.3, -.3], [9.55, -.08], [9.55, .12], [9.3, .3], [1.9, .3]].map(p => new T.Vector2(...p as [number, number]))), teeth = [[8.35, 1.3], [7.45, .85], [6.55, 1.15]].map(([x, d]) => new T.Shape([[x, -.2], [x + .46, -.2], [x + .46, -d], [x + .36, -d - .1], [x + .1, -d - .1], [x, -d]].map(p => new T.Vector2(...p as [number, number]))));
    [ring, blade, ...teeth].forEach(q => {const e = new T.ExtrudeGeometry(q, {depth: .5, bevelEnabled: true, bevelSize: .13, bevelThickness: .13, bevelSegments: 4, curveSegments: 40}); e.translate(-3.7, 0, -.25); g.add(new T.Mesh(e, m));}); [2.55, 3.05].forEach((x, i) => {const c = new T.Mesh(new T.CylinderGeometry(.68 - i * .12, .68 - i * .12, .3, 40), m); c.rotation.z = Math.PI / 2; c.position.x = x - 3.7; g.add(c);}); const ridge = new T.Mesh(new T.BoxGeometry(5.4, .16, .92), m); ridge.position.set(2.4, 0, 0); g.add(ridge); return g;};
  const cy = new T.MeshPhysicalMaterial({color: '#4fdcff', metalness: 1, roughness: .16, clearcoat: 1, emissive: '#0b7898', emissiveIntensity: .5}), go = new T.MeshPhysicalMaterial({color: '#ffc04a', metalness: 1, roughness: .2, clearcoat: 1, emissive: '#5a2c00', emissiveIntensity: .45});
  const pub = key(cy), prv = key(go); s.add(pub, prv);
  const etched = canvas(1600, 960, g => {g.fillStyle = '#06141f'; g.fillRect(0, 0, 1600, 960); g.font = `600 27px ${FONT}`; for (let y = 0; y < 30; y++) for (let x = 0; x < 62; x++) {g.fillStyle = `rgba(110,215,245,${.08 + random(`o${x}-${y}`) * .3})`; g.fillText(String(Math.floor(random(`d${x}-${y}`) * 10)), 12 + x * 26, 34 + y * 32);}}); etched.repeat.set(1 / 46, 1 / 27.6); etched.offset.set(.5, .5);
  const glass = new T.MeshPhysicalMaterial({map: etched, emissiveMap: etched, emissive: '#5fd6f5', emissiveIntensity: .35, metalness: .65, roughness: .5}), edge = new T.MeshStandardMaterial({color: '#123', emissive: '#ffb03a', emissiveIntensity: 0});
  const seeds: [number, number][] = []; for (let i = 0; seeds.length < 120 && i < 9000; i++) {const near = random('kn' + i) < .6, a = random('ka' + i) * 6.283, d = random('kd' + i) ** .8 * 8, p: [number, number] = near ? [Math.cos(a) * d, Math.sin(a) * d * .8] : [(random('kx' + i) - .5) * 46, (random('ky' + i) - .5) * 27]; if (seeds.every(o => Math.hypot(o[0] - p[0], o[1] - p[1]) > (near ? .75 : 2.3))) seeds.push(p);}
  const wall = shatter(46, 27.6, .2, .35, seeds, glass, edge, [0, 0]); wall.forEach(q => s.add(q.mesh));
  const back = new T.PointLight('#ffae3d', 0, 90, 1.25); back.position.set(0, 1, -5.5); s.add(back); const gold = new T.PointLight('#ffe1a8', 0, 50, 1.4); gold.position.set(-5, 6, -3); s.add(gold);
  const kl = new T.PointLight('#8fe8ff', 380, 60, 1.6); kl.position.set(-8, 9, 14); s.add(kl);
  const dot = softDot(), burst = new T.Sprite(new T.SpriteMaterial({map: dot, color: new T.Color('#ffb548').multiplyScalar(1.1), transparent: true, depthWrite: false, blending: T.AdditiveBlending, fog: false})); burst.position.set(0, 0, -15); s.add(burst);
  const v = new T.Vector3(), HIT = 622;
  const update = (f: number) => {
    const t = f - HIT, open = ss(f, HIT, HIT + 14), lunge = f < HIT ? -1.2 * ss(f, 596, 612) + 5.6 * Math.pow(clamp((f - 611) / 11), 2) : 4.4;
    pub.position.set(-t * .0 + 0, .3 + Math.sin(f / 19) * .18, 5 - lunge - open * 0); pub.rotation.set(.12 + Math.sin(f / 31) * .05, -.5 + (f - 550) * .0062, .1); if (t > 0) {pub.position.x -= (1 - Math.exp(-t / 22)) * 8.5; pub.position.y -= (1 - Math.exp(-t / 24)) * 3.6; pub.position.z += t * .05; pub.rotation.z += t * .006;}
    prv.position.set(0, .5 + Math.sin(f / 21) * .15, -6.5 + ss(f, 628, 684) * 3); prv.rotation.set(.1, .42 - Math.max(0, t) * .0105, .06); prv.visible = t > -14;
    wall.forEach(({mesh, c, dist, k}) => {const d = t - dist * .35, g = d > 0 ? (1 - Math.exp(-d / 13)) * (1 + 5.5 / (dist * .45 + 1)) + d * .014 : 0; v.set(c.x, c.y, 0).normalize(); mesh.position.set(c.x + v.x * g * 2.1 + k[0] * g * .5, c.y + v.y * g * 1.7 + k[1] * g * .5 - (d > 0 ? d * d * .0016 : 0), (1.6 + k[2]) * g * 1.5); mesh.rotation.set(k[3] * g * .5, k[4] * g * .5, k[5] * g * .3);});
    edge.emissiveIntensity = t > 0 ? 1.4 + 6 * Math.exp(-t / 12) : 0; back.intensity = t > -3 ? open * 480 + 1500 * Math.exp(-Math.max(0, t) / 9) * open : 0; gold.intensity = open * 620; burst.scale.setScalar(12 + open * 17); burst.material.opacity = open * (.3 + .7 * Math.exp(-Math.max(0, t) / 14)); glass.emissiveIntensity = .35 + .25 * Math.sin(f / 9) * .4;
    return {pub: pub.position, prv: prv.position};
  };
  const cam = (f: number) => keys(f, [[548, 9.5, 3.4, 14, 1, .4, 4, 38], [585, 3, 1.4, 17.4, .4, -.2, 3, 35], [618, -3, .7, 18.6, .2, 0, 2, 35], [632, -4.2, .7, 19.4, 0, .4, -1, 38], [660, -1.6, 1.5, 14, .1, .5, -4, 38], [690, 2.6, 2.1, 9.8, .3, .5, -4, 38]]);
  return {scene: s, update, cam, pub, prv};
};
/** World 5: inside the line, chasing the payment. */
export const makeTunnel = () => {
  const s = new T.Scene(); s.background = new T.Color('#01050a');
  const at = (z: number) => new T.Vector3(Math.sin(z / 37) * 9 + Math.sin(z / 83) * 14, Math.cos(z / 45) * 6 + Math.sin(z / 71) * 7, -z);
  const N = 1700, g = new T.CylinderGeometry(.045, .045, 1, 5); g.rotateX(Math.PI / 2); const mesh = new T.InstancedMesh(g, new T.MeshBasicMaterial({color: '#fff'}), N); mesh.frustumCulled = false; s.add(mesh);
  const rings = Array.from({length: 46}, (_, i) => {const m = new T.Mesh(new T.TorusGeometry(5.6, .05, 8, 72), new T.MeshBasicMaterial({color: new T.Color(i % 6 ? '#0c4f6b' : '#28d4ff').multiplyScalar(i % 6 ? .8 : 2.2)})), z = i * 11; m.position.copy(at(z)); m.lookAt(at(z + 1)); s.add(m); return m;}); void rings;
  const dot = softDot(), pulse = [[1.6, 3.2, '#ffffff'], [6.4, 1.2, '#3fdcff']].map(([z, i, c]) => {const m = new T.Sprite(new T.SpriteMaterial({map: dot, color: new T.Color(c as string).multiplyScalar(i as number), transparent: true, depthWrite: false, blending: T.AdditiveBlending})); m.scale.setScalar(z as number); s.add(m); return m;});
  const m4 = new T.Matrix4(), q = new T.Quaternion(), up = new T.Vector3(0, 1, 0), col = new T.Color();
  for (let i = 0; i < N; i++) {const z = random('tz' + i) * 500, a = random('ta' + i) * 6.283, rr = 3.6 + random('tr' + i) * 2.6, c = at(z), d = at(z + 1).sub(c).normalize(), x = new T.Vector3().crossVectors(d, up).normalize(), y = new T.Vector3().crossVectors(x, d); c.addScaledVector(x, Math.cos(a) * rr).addScaledVector(y, Math.sin(a) * rr); q.setFromUnitVectors(new T.Vector3(0, 0, -1), d); m4.compose(c, q, new T.Vector3(1, 1, 3 + random('tl' + i) * 14)); mesh.setMatrixAt(i, m4); mesh.setColorAt(i, col.set(['#19b8e6', '#1a6bff', '#ff9a3c', '#7af0ff'][random('tc' + i) > .9 ? 2 : Math.floor(random('td' + i) * 2) * 3 % 4]).multiplyScalar(.4 + random('ti' + i) * 2.4));}
  const zAt = (f: number) => {const t = Math.max(0, f - 768); return 6 + t * 1.15 + t * t * .012;};
  const update = (f: number) => pulse.forEach((p, i) => {p.position.copy(at(zAt(f) + 17 + 5 * Math.sin(f / 15))); p.scale.setScalar((i ? 6.4 : 1.6) * (1 + .12 * Math.sin(f * .9)));});
  const cam = (f: number) => {const z = zAt(f), a = at(z), b = at(z + 14); return [a.x, a.y + .5, a.z, b.x, b.y, b.z, 62 + ss(f, 780, 890) * 16];};
  return {scene: s, update, cam};
};
