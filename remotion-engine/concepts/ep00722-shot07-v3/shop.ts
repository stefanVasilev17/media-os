import * as T from 'three';
import {makeCafe} from '../../src/episodes/ep00722/shot01Cafe';
import {canvas, clamp, keys, ss} from '../../src/episodes/ep00722/shot01Kit';
import {F, v, world} from '../../src/episodes/ep00722/shot04Kit';
const ICE = '#a9d3e2', OK = '#6fd3a4', BAD = '#ee8570', AMB = '#f0b95c', TXT = '#e8f2f6';
type Row = [string, string, number, number];
const bars = (g: CanvasRenderingContext2D, n: number, c: string) => {for (let i = 0; i < 4; i++) {g.fillStyle = i < n ? c : '#24404f'; const h = 60 + i * 52; g.beginPath(); g.roundRect(352 + i * 86, 420 - h, 58, h, 12); g.fill();} if (!n) {g.strokeStyle = BAD; g.lineWidth = 26; g.lineCap = 'round'; g.stroke(new Path2D('M330 170L700 440'));}};
/** The cafe of SHOT01, once with a connection and once without. Same card, same coffee, same terminal. */
export const makeShop = (r: T.WebGLRenderer, online: boolean) => {
  const cafe = makeCafe(r), s = cafe.scene, w = world(r, '#02060b', 60, 130), [old, term, cup] = s.children.filter((o): o is T.Group => o instanceof T.Group); if (!old || !term || !cup) throw Error('CAFE_CHANGED');
  const lamp = (c: string, i: number, x: number, y: number, z: number, d: number) => {const l = new T.PointLight(c, i, d, 1.5); l.position.set(x, y, z); s.add(l); return l;}; lamp('#ffe3bd', 420, -16, 40, 24, 70); lamp('#9fd8f0', 300, 22, 34, 24, 70); lamp('#ffe9cf', 200, -4, 22, 20, 50);
  const glow = term.children.find((o): o is T.PointLight => o instanceof T.PointLight)!, planes = term.children.filter((o): o is T.Mesh => o instanceof T.Mesh && o.geometry instanceof T.PlaneGeometry), sprites = s.children.filter((o): o is T.Sprite => o instanceof T.Sprite), bokeh = sprites.filter(o => o.material.blending === T.AdditiveBlending), steam = sprites.filter(o => o.material.blending !== T.AdditiveBlending);
  const A = 142, list: [number, Row[], number, string][] = [[0, [['COFFEE', '#cfe3ec', 118, 300], ['$4.50', TXT, 250, 530], ['TAP CARD', '#5bbcd6', 118, 830]], -1, ''], [48, [['CHECK HERE', '#cfe3ec', 124, 330], ['NOT', BAD, 200, 590], ['TRUSTED', BAD, 200, 810]], -1, ''], [96, [['ASKING', TXT, 170, 640], ['THE BANK', TXT, 170, 840]], online ? 4 : 0, ICE], [A, online ? [['APPROVED', OK, 176, 850]] : [['NO', BAD, 176, 640], ['CONNECTION', BAD, 146, 840]], online ? 9 : 0, OK]];
  const screens = list.map(([a, rows, n, c], i) => {const m = new T.Mesh(new T.PlaneGeometry(7.3, 7.7), new T.MeshBasicMaterial({map: canvas(1024, 1080, g => {g.fillStyle = '#0b2233'; g.beginPath(); g.roundRect(16, 16, 992, 1048, 60); g.fill(); g.textAlign = 'center'; g.textBaseline = 'middle'; rows.forEach(([t, k, h, y]) => {g.fillStyle = k; g.font = `800 ${h}px ${F}`; g.fillText(t, 512, y);}); if (n === 9) {g.strokeStyle = OK; g.lineWidth = 78; g.lineCap = g.lineJoin = 'round'; g.stroke(new Path2D('M300 400L450 550L740 230'));} else if (n >= 0) bars(g, n, c);}), transparent: true})); m.position.set(0, 3.7, .97); term.add(m); return {m, a, z: list[i + 1]?.[0] ?? 9999};});
  const card = w.card('#1c5c83', .25); s.add(card); void AMB;
  const cam = (f: number) => online
    ? keys(f, [[0, 9, 14, 27, -3, 6.4, 1, 38], [34, 5, 15, 28, -2.6, 6.2, 1, 37], [70, -1, 16, 30, -3.7, 5.6, 1, 43], [130, -3, 16.4, 28, -3.7, 5.6, 1, 43], [170, -4, 16, 30, -3.7, 4.8, 2, 44], [240, -4.4, 15, 31, -3.7, 4.6, 2, 44]])
    : keys(f, [[0, -1, 16, 30, -3.7, 5.6, 1, 43], [70, -1, 16, 30, -3.7, 5.6, 1, 43], [130, -3, 16.4, 28, -3.7, 5.6, 1, 43], [170, -4, 16, 30, -3.7, 4.8, 2, 44], [240, -4.4, 15, 31, -3.7, 4.6, 2, 44]]);
  const update = (f: number) => {
    cafe.update(20 + f * .24); s.children.forEach(o => {if (o instanceof T.PointLight && o.color.getHexString() === '38b8ff') o.intensity = 70;}); old.visible = false; planes.forEach(p => {p.visible = false;}); term.children.forEach(o => {if (o instanceof T.Mesh && o.geometry instanceof T.TorusGeometry) o.visible = false;}); screens.forEach(({m, a, z}) => {m.visible = f >= a && f < z; m.material.color.setScalar(.95 + (a ? .5 * Math.exp(-(f - a) / 7) : 0));}); bokeh.forEach((b, i) => {b.visible = online ? i % 4 === 0 : i % 11 === 0; b.material.opacity = online ? .15 : .1;});
    glow.intensity = f < 48 ? 0 : f < 96 ? 24 : f < A ? 12 : 46; glow.color.set(f < 96 ? BAD : f < A ? ICE : online ? OK : BAD);
    const land = ss(f, 16, 40), out = ss(f, A + (online ? 26 : 16), A + (online ? 56 : 44)); card.position.set(20, 15, 17).lerp(v(.15, 5, 5.6), land).add(v(out * 16, out * 5 + Math.sin(land * Math.PI) * 2, out * 12)); card.rotation.set(-.8 * land * (1 - out), -.6 * (1 - land) - out * .5, .25 * (1 - land)); card.visible = out < 1;
    // The coffee is the answer: handed over, or taken back.
    const go = ss(f, A + 14, A + 48), dx = online ? go * 4.2 : -go * 15, dz = online ? go * 6 : -go * 7; cup.position.set(-10.5 + dx, 0, -2.5 + dz); steam.forEach(m => {m.position.x += dx; m.position.z += dz; m.material.opacity *= online ? 1 : 1 - go;}); void clamp;
  };
  return {scene: s, cam, update};
};
