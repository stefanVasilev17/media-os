import * as T from 'three';
import {keys, slab, ss} from './shot01Kit';
import {mat} from './shot04Kit';
import {BAD, glowTo, metal, OK, TXT} from './shot09Kit';
import {desk, HIT, JOINED, room, SWAP, WIPED, World} from './shot11Kit';
/** A new plug and an old socket: changing one side connects nothing until the other side changes too. */
export const makePlug = (r: T.WebGLRenderer): World => {
  const w = room(r), {s, put, box, cyl, text} = w; desk(w); const g = new T.Group(); g.position.set(10, 12, -2); g.rotation.y = .5; s.add(g); const shell = metal('#4d5b64', .6), dark = mat('#0c1216', 0, .95), brass = metal('#b8975a', .5), pale = mat('#b9bdb8', 0, .75);
  // Shop side: a wall unit whose face looks at the plug (towards -x).
  box(14, 24, 26, shell, 9, 0, 0, g); text('SHOP', 3.4, TXT, 9, 6, 13.1, g, '800'); const plate = (slots: [number, number, number, number][], round: boolean) => {const p = new T.Group(); g.add(p); const b = put(slab(18, 18, 1.2, 1.4, .1, pale), 0, 0, 0, p); b.rotation.y = -Math.PI / 2; slots.forEach(([z, y, a, h]) => {const q = round ? cyl(a, a, .5, dark, -.72, y, z, p) : box(.5, h, a, dark, -.72, y, z, p); if (round) q.rotation.z = Math.PI / 2;}); return p;}, oldP = plate([[-3, 0, 1.15, 0], [3, 0, 1.15, 0]], true), newP = plate([[-3.4, -1.6, 1.3, 4.4], [3.4, -1.6, 1.3, 4.4], [0, 3.6, 3, 1.3]], false);
  const lampM = mat('#54656f', .3), gl = new T.PointLight(OK, 0, 34, 1.6); box(1, 1.4, 12, lampM, 1.6, 10.2, 0, g); gl.position.set(-4, 12, 0); g.add(gl);
  const plug = (c: string, pins: (p: T.Group) => void, label: string, lc: string) => {const p = new T.Group(); g.add(p); const body = put(slab(13, 13, 11, 2.4, .5, metal(c, .65)), -7.6, 0, 0, p); body.rotation.y = -Math.PI / 2; pins(p); const cab = new T.CatmullRomCurve3([[-13, 0, 0], [-22, -1, 0], [-34, -7, 2], [-50, -11, 8], [-80, -11.3, 12]].map(q => new T.Vector3(...q as [number, number, number]))); put(new T.Mesh(new T.TubeGeometry(cab, 80, 1.5, 16), mat('#20292f', 0, .8)), 0, 0, 0, p); text(label, 3.4, lc, -7.6, 0, 6.7, p, '800'); return p;};
  const fresh = plug('#2d5d78', p => {box(4.4, 3.8, .9, brass, .2, -1.6, -3.4, p); box(4.4, 3.8, .9, brass, .2, -1.6, 3.4, p); box(4.4, .9, 2.6, brass, .2, 3.6, 0, p);}, 'NEW', TXT);
  return {scene: s, cam: f => keys(f, [[0, -4, 22, 74, 0, 13.4, 0, 42], [56, 3, 21, 63, 0, 13.6, 0, 42], [HIT + 6, 9, 19.6, 47, 4, 13.4, 0, 41], [SWAP - 8, 11, 19, 44, 5, 13.4, 0, 41], [JOINED - 20, 5, 20, 52, 3, 13.8, 0, 42], [JOINED + 14, 9, 20, 49, 4, 13.6, 0, 42], [WIPED, 2, 22, 64, 0, 13, 0, 42]]), update: f => {
    const go = ss(f, 30, HIT), t = f - HIT, bump = t > 0 && f < SWAP - 10 ? -2.6 * Math.abs(Math.sin(t * .15)) * Math.exp(-t / 46) : 0, back = ss(f, SWAP - 10, SWAP + 12), inn = ss(f, JOINED - 26, JOINED), a = ss(f, SWAP + 6, SWAP + 24), b = ss(f, SWAP + 22, SWAP + 44); fresh.position.x = -40 + go * 37.2 + bump - back * 15 + inn * 18.2;
    oldP.position.set(-a * 5, -a * 26, a * 6); oldP.rotation.z = -a * .6; oldP.visible = a < 1; newP.position.set(-(1 - b) * 5, 0, -(1 - b) * 46); newP.visible = b > 0; const red = f > HIT && f < SWAP, green = f >= JOINED - 2; glowTo(lampM, red ? BAD : OK, red || green ? 1 : 0); gl.color.set(red ? BAD : OK); gl.intensity = red || green ? 110 : 0;}};
};
