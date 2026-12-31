import * as T from 'three';
import {random} from 'remotion';
export const clamp = (x: number) => Math.max(0, Math.min(1, x));
export const ss = (f: number, a: number, b: number) => {const t = clamp((f - a) / (b - a)); return t * t * (3 - 2 * t);};
/** Smooth keyframes: each row is [frame, ...channels], Catmull-Rom tangents so the camera never stops at a key. */
export const keys = (f: number, rows: number[][]) => {
  const n = rows.length; if (f <= rows[0][0]) return rows[0].slice(1); if (f >= rows[n - 1][0]) return rows[n - 1].slice(1);
  let i = 0; while (f > rows[i + 1][0]) i++;
  const a = rows[i], b = rows[i + 1], h = b[0] - a[0], t = (f - a[0]) / h, p = rows[i - 1], q = rows[i + 2];
  return a.slice(1).map((_, c) => {const j = c + 1, m0 = p ? (b[j] - p[j]) / (b[0] - p[0]) : 0, m1 = q ? (q[j] - a[j]) / (q[0] - a[0]) : 0, t2 = t * t, t3 = t2 * t;
    return (2 * t3 - 3 * t2 + 1) * a[j] + (t3 - 2 * t2 + t) * h * m0 + (-2 * t3 + 3 * t2) * b[j] + (t3 - t2) * h * m1;});
};
export const canvas = (w: number, h: number, draw: (g: CanvasRenderingContext2D) => void, srgb = true) => {
  const c = new OffscreenCanvas(w, h); draw(c.getContext('2d')! as unknown as CanvasRenderingContext2D);
  const t = new T.CanvasTexture(c as unknown as HTMLCanvasElement); t.colorSpace = srgb ? T.SRGBColorSpace : T.NoColorSpace; t.anisotropy = 8; return t;
};
export const roundRect = (w: number, h: number, r: number) => {const s = new T.Shape(), x = -w / 2, y = -h / 2;
  s.moveTo(x + r, y); s.lineTo(x + w - r, y); s.absarc(x + w - r, y + r, r, -Math.PI / 2, 0, false); s.lineTo(x + w, y + h - r); s.absarc(x + w - r, y + h - r, r, 0, Math.PI / 2, false); s.lineTo(x + r, y + h); s.absarc(x + r, y + h - r, r, Math.PI / 2, Math.PI, false); s.lineTo(x, y + r); s.absarc(x + r, y + r, r, Math.PI, Math.PI * 1.5, false); return s;};
export const slab = (w: number, h: number, d: number, r: number, bevel = .05, mats: T.Material | T.Material[]) => {
  const g = new T.ExtrudeGeometry(roundRect(w - bevel * 2, h - bevel * 2, Math.max(.01, r - bevel)), {depth: d - bevel * 2, bevelEnabled: true, bevelSize: bevel, bevelThickness: bevel, bevelSegments: 3, curveSegments: 10}); g.translate(0, 0, -d / 2 + bevel);
  return new T.Mesh(g, mats);};
type P = [number, number];
/** Convex cells of a rounded plate around seeds, extruded into real shards. */
export const shatter = (w: number, h: number, r: number, d: number, seeds: P[], front: T.Material, edge: T.Material, impact: P) => {
  const plate = roundRect(w, h, r).getPoints(6).map(p => [p.x, p.y] as P), out: {mesh: T.Mesh; c: T.Vector3; dist: number; k: number[]}[] = [];
  seeds.forEach((s, i) => {
    let poly = plate;
    seeds.forEach((o, j) => {if (i === j || !poly.length) return; const nx = o[0] - s[0], ny = o[1] - s[1], m = (o[0] ** 2 + o[1] ** 2 - s[0] ** 2 - s[1] ** 2) / 2, side = (p: P) => p[0] * nx + p[1] * ny - m, next: P[] = [];
      poly.forEach((a, k) => {const b = poly[(k + 1) % poly.length], da = side(a), db = side(b); if (da <= 0) next.push(a); if (da * db < 0) {const t = da / (da - db); next.push([a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t]);}}); poly = next;});
    poly = poly.filter((p, k) => {const q = poly[(k + 1) % poly.length]; return Math.hypot(p[0] - q[0], p[1] - q[1]) > .004;}); if (poly.length < 3) return;
    const cx = poly.reduce((a, p) => a + p[0], 0) / poly.length, cy = poly.reduce((a, p) => a + p[1], 0) / poly.length;
    const g = new T.ExtrudeGeometry(new T.Shape(poly.map(p => new T.Vector2(...p))), {depth: d, bevelEnabled: false}); g.translate(-cx, -cy, -d / 2);
    const mesh = new T.Mesh(g, [front, edge]); mesh.castShadow = true;
    out.push({mesh, c: new T.Vector3(cx, cy, 0), dist: Math.hypot(cx - impact[0], cy - impact[1]), k: [0, 1, 2, 3, 4, 5].map(q => random(`sh${i}-${q}`) * 2 - 1)});});
  return out;
};
export const softDot = () => canvas(128, 128, g => {const q = g.createRadialGradient(64, 64, 0, 64, 64, 64); q.addColorStop(0, '#fff'); q.addColorStop(.25, 'rgba(255,255,255,.55)'); q.addColorStop(1, 'rgba(255,255,255,0)'); g.fillStyle = q; g.fillRect(0, 0, 128, 128);});
export const studio = (r: T.WebGLRenderer, warm = 1) => {
  const s = new T.Scene(), strip = (c: string, i: number, x: number, y: number, z: number, w: number, h: number) => {const m = new T.Mesh(new T.PlaneGeometry(w, h), new T.MeshBasicMaterial({color: new T.Color(c).multiplyScalar(i), side: T.DoubleSide})); m.position.set(x, y, z); m.lookAt(0, 0, 0); s.add(m);};
  s.add(new T.Mesh(new T.SphereGeometry(50, 24, 16), new T.MeshBasicMaterial({color: '#03080f', side: T.BackSide})));
  strip('#cfefff', 9, 0, 26, 8, 34, 4); strip('#59d8ff', 7, -30, 6, 10, 3, 34); strip('#ffb469', 7 * warm, 30, 4, 2, 4, 26); strip('#e8f6ff', 5, 12, 10, 30, 14, 2); strip('#2c6cff', 3, -10, -16, -26, 30, 5); strip('#ff9a4a', 4 * warm, 16, 14, -28, 10, 3);
  const p = new T.PMREMGenerator(r), t = p.fromScene(s, .02).texture; p.dispose(); return t;
};
