import * as T from 'three';
import {slab, ss} from './shot01Kit';
import {mat} from './shot04Kit';
import {AMB, BAD, face, glowTo, metal, NAVY, OK, Row, SOFT, TXT} from './shot09Kit';
import {room} from './shot11Kit';
export type World = {scene: T.Scene; ap: number; cam: (f: number) => number[]; update: (f: number) => void};
export type Face = T.Mesh<T.PlaneGeometry, T.MeshBasicMaterial>;
export const OLD = '#5d4a33', NEW = '#2d5d78';
const crack = (g: CanvasRenderingContext2D) => {g.strokeStyle = '#1c0b08'; g.lineWidth = 16; g.lineJoin = 'round'; ['M90 120L330 330L250 520L520 640L470 900L640 1060', 'M330 330L620 250L760 60', 'M520 640L850 560L1010 760L1290 700', 'M850 560L960 330L1260 260'].forEach(d => g.stroke(new Path2D(d)));};
/** A part that holds one algorithm. Handles mean that it can be taken out; bolts mean that it cannot. */
export const part = (w: ReturnType<typeof room>, c: string, fronts: [number, Row[], string?][], bolts = false) => {
  const g = new T.Group(); w.s.add(g); w.put(slab(15.2, 12.4, 12, .7, .12, metal(c, .65)), 0, 0, 0, g); const list = fronts.map(([a, rows, bg]): [number, Face] => {const m = face(13.6, 10.8, rows, bg ?? c, bg === BAD ? crack : undefined); m.position.z = 6.25; g.add(m); return [a, m];}), grip = metal('#aab3b8', .5);
  if (bolts) [[-6, -4.6], [6, -4.6], [-6, 4.6], [6, 4.6]].forEach(([x, y]) => {w.cyl(.65, .65, .7, grip, x, y, 6.5, g).rotation.x = Math.PI / 2;}); else [-5.6, 5.6].forEach(x => w.box(.9, 6, .9, grip, x, 0, 6.9, g)); return {g, list};
};
export const old = (at = 9999): [number, Row[], string?][] => [[0, [['RSA', TXT, 380, 540]]], [at, [['RSA', '#1c0b08', 330, 440], ['BROKEN', '#1c0b08', 190, 760]], BAD]];
/** The payment machine: a status screen on top, two bays for algorithms below. */
export const rig = (w: ReturnType<typeof room>, status: [number, string, string][]) => {
  const g = new T.Group(); w.s.add(g); const {box} = w, shell = metal('#3b4a54', .62), dark = mat('#0a1015', 0, .95); box(44, 30, 1.4, dark, 0, 15, -7.4, g); box(44, 13.6, 14, shell, 0, 23.2, 0, g); box(44, 3, 14, shell, 0, 1.5, 0, g); [-20, 0, 20].forEach(x => box(4, 13.4, 14, shell, x, 9.7, 0, g));
  const list = status.map(([a, t, c]): [number, Face] => {const m = face(39, 10.4, [[t, c, 290, 400]], NAVY, q => {q.fillStyle = '#16394c'; q.fillRect(300, 700, 3300, 90);}); m.position.set(0, 23.2, 7.1); g.add(m); return [a, m];}), dots = Array.from({length: 9}, () => {const m = new T.Mesh(new T.PlaneGeometry(2.6, .9), new T.MeshBasicMaterial({color: OK})); g.add(m); return m;});
  const led = [-10, 10].map(x => {const m = mat('#54656f', .3); box(12, .7, .4, m, x, 1.6, 7.1, g); return m;});
  return {g, list, run: (f: number, on: boolean) => dots.forEach((m, i) => {m.visible = on; m.position.set(-16.4 + ((i / 9 + f * .0055) % 1) * 32.8, 20.7, 7.16);}), lamps: (c: [string, string]) => led.forEach((m, i) => glowTo(m, c[i], c[i] ? 1 : 0))};
};
export const pull = (g: T.Group, x: number, f: number, a: number, side: number) => {const k = ss(f, a, a + 16), d = ss(f, a + 14, a + 36); g.position.set(x + side * d * 40, 9.7 - d * 2.2, .9 + k * 17 + d * 4); g.rotation.y = side * d * .5; g.visible = d < 1;};
export const push = (g: T.Group, x: number, f: number, a: number, side: number) => {const d = 1 - ss(f, a, a + 20), k = 1 - ss(f, a + 16, a + 32); g.position.set(x + side * d * 40, 9.7, .9 + k * 17); g.rotation.y = side * d * .5; g.visible = f > a;};
export {AMB, BAD, OK, SOFT, TXT};
