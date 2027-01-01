import * as T from 'three';
import {random} from 'remotion';
import {canvas, keys, slab, ss} from './shot01Kit';
import {cover, F, lens, mat, world} from './shot04Kit';
import {AMB, BACK, BAD, DESK, face, GLASS, LOST, metal, NAVY, OK, REFUSE, SOFT, swap, TXT} from './shot09Kit';
type Mesh = T.Mesh<T.PlaneGeometry, T.MeshBasicMaterial>;
/** A desk in the bank. The check works; during one call the bank loses the ability to tell who is calling. */
export const makeCall = (r: T.WebGLRenderer) => {
  const w = world(r, '#0d1319', 80, 190), {s, put, box, sun, hemi, lamp, cyl} = w; sun.intensity = 1.9; sun.position.set(-26, 44, 30); hemi.intensity = 1; s.environmentIntensity = .45; lamp('#ffd2a0', 700, -30, 26, 12, 80); lamp('#8fc9e2', 520, 34, 26, 20, 80);
  const wood = canvas(1024, 1024, g => {g.fillStyle = '#4a3323'; g.fillRect(0, 0, 1024, 1024); for (let k = 0; k < 1400; k++) {g.fillStyle = `rgba(${random('w' + k) > .5 ? '110,76,50' : '28,18,10'},.12)`; g.fillRect(0, random('y' + k) * 1024, 1024, 1 + random('h' + k) * 4);}}); put(new T.Mesh(new T.BoxGeometry(150, 2, 70), new T.MeshStandardMaterial({map: wood, roughness: .85})), 0, -1, 0); box(260, 100, 1, mat('#1a252e', 0, .95), 0, 44, -34);
  // Desk things: a cup, a closed notebook and a pen.
  cyl(2.6, 2.1, 5.4, mat('#c9c6bd', 0, .7), 41, 2.7, 6); put(slab(15, 11, 1, .5, .08, mat('#23493d', 0, .9)), 1, .6, 15).rotation.x = -Math.PI / 2; const pen = cyl(.28, .28, 11, metal('#8496a0'), 2, 1.5, 15); pen.rotation.set(Math.PI / 2, 0, 1.1);
  const mon = new T.Group(); mon.position.set(17, 15, -8); mon.rotation.y = -.22; s.add(mon); put(slab(36, 22, 1.4, .8, .1, metal('#26323b')), 0, 0, 0, mon); cyl(1.4, 1.8, 8, metal('#26323b'), 0, -12, -.6, mon); box(14, .6, 8, metal('#26323b'), 0, -14.6, 0, mon);
  const check = (low: string, c: string) => face(34, 20, [['YOUR BANK', SOFT, 130, 200], ['CODE CHECK', TXT, 220, 560], ['WORKING', OK, 340, 980], [low, c, 160, 1480]], NAVY, undefined, 90), ms: [number, Mesh][] = [[0, check('Waiting for code', SOFT)], [REFUSE + 10, check('No code received', AMB)]]; ms.forEach(([, m]) => {m.position.z = .9; mon.add(m);});
  const ph = new T.Group(); s.add(ph); put(slab(13, 26, 1.3, 2, .2, metal('#1b232a', .5)), 0, 0, 0, ph); const call = (st: string, c: string, yes: string) => face(12, 25, [['INCOMING CALL', SOFT, 92, 240], ['SHOP', TXT, 160, 440], ['TERMINAL', TXT, 160, 610], [st, c, 112, 850], ['WANTS TO SEND', SOFT, 84, 1120], ['4917', TXT, 290, 1330]], GLASS, g => [['REFUSE', BAD], ['ANSWER', yes]].forEach(([t, k], i) => {const x = 330 + i * 540; g.fillStyle = k; g.beginPath(); g.arc(x, 1930, 175, 0, 7); g.fill(); g.fillStyle = '#0b1218'; g.textAlign = 'center'; g.textBaseline = 'middle'; g.font = `800 76px ${F}`; g.fillText(t, x, 1934);}));
  const ps: [number, Mesh][] = [[0, call('Verified caller', OK, OK)], [LOST, call('Caller not verified', AMB, '#4b5a63')], [REFUSE, face(12, 25, [['CALL', TXT, 230, 900], ['REFUSED', BAD, 236, 1170], ['Identity not trusted', SOFT, 104, 1440]], GLASS)]]; ps.forEach(([, m]) => {m.position.z = .86; ph.add(m);}); box(8, .8, 9, metal('#33424d'), -17, .4, 2);
  const glow = new T.PointLight(OK, 0, 40, 1.6), sheet = cover(s, 3, 2, null, NAVY), press = new T.Mesh(new T.RingGeometry(1.8, 2.1, 48), new T.MeshBasicMaterial({color: TXT, transparent: true})); glow.position.set(-15, 14, 12); s.add(glow); press.position.set(-2.7, -6.8, .9); ph.add(press);
  const cam = (f: number) => keys(f, [[DESK, 14.9, 15, 1.4, 17, 15, -8, 42], [526, 2, 17, 48, 2, 14.6, 0, 46], [552, -4, 17, 46, -2, 14.6, 0, 46], [584, -12, 17, 42, -9.6, 15.8, 0, 45], [676, -10, 16.6, 42, -8, 15.8, 0, 45], [706, -8, 17, 43, -5, 14.5, 0, 45], [732, -3, 17, 47, 0, 14.6, 0, 46], [BACK, -15.7, 15, 8.4, -17, 14, 2, 42]]);
  const update = (f: number, c: T.PerspectiveCamera) => {
    const ring = f > 508 && f < REFUSE && (f - 508) % 32 < 19 ? Math.sin(f * 2.6) : 0; ph.position.set(-17 + ring * .14, 14, 2); ph.rotation.set(-.14, .2, ring * .012); swap(ps, f); swap(ms, f); glow.color.set(f < LOST ? OK : f < REFUSE ? AMB : BAD); glow.intensity = f < 508 ? 20 : ring ? 95 : 42;
    const p = ss(f, REFUSE - 12, REFUSE); press.visible = p > 0 && p < 1; press.scale.setScalar(1.5 - .5 * p); press.material.opacity = Math.min(1, p * 2);
    const n = Math.max(1 - ss(f, DESK, DESK + 14), ss(f, BACK - 12, BACK - 1)); sheet.visible = n > 0; sheet.material.color.set(f < 600 ? NAVY : GLASS); sheet.material.opacity = n; sheet.position.copy(lens(c, 0, 0, -1)); sheet.quaternion.copy(c.quaternion);
  };
  return {scene: s, cam, update};
};
