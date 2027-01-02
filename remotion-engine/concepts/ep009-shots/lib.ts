import {along, cl, comet, cookie, curve, dot, G, glass, io, K, mix, P, page, path, pop, rgba, ring, rnd, rr, shell, ss, text} from '../ep009-style/kit';
export * from '../ep009-style/kit';
export {gate, server} from '../ep009-style/map';
export const AM = '#FFC24B';
export type Cap = [string, number, number, Record<number, string>?];
export type Concept = {cap: Cap[]; draw: (g: G, f: number) => void};
/** Isometric stack of plates. */
export function mk(cx: number, cy: number, z: number, gap: number, th = -.5, ph = 1.14) {
  const ct = Math.cos(th), st = Math.sin(th), cp = Math.cos(ph), sp = Math.sin(ph);
  const at = (x: number, y: number, k: number): P => [cx + z * (ct * x - st * y), cy + z * (st * cp * x + ct * cp * y + sp * gap * k)];
  return {at, on: (g: G, k: number) => g.setTransform(z * ct, z * st * cp, -z * st, z * ct * cp, cx, cy + z * sp * gap * k)};
}
export const flat = (g: G) => {g.setTransform(1, 0, 0, 1, 0, 0); g.globalAlpha = 1;};
export const cam = (g: G, x: number, y: number, s: number) => g.setTransform(s, 0, 0, s, 960 - x * s, 540 - y * s);
export function plate(g: G, w: number, h: number, c: string, a = 1, r = 46) {if (a <= 0) return; rr(g, -w / 2, -h / 2, w, h, r); const q = g.createLinearGradient(-w / 2, -h / 2, w / 2, h / 2); q.addColorStop(0, `rgba(28,40,106,${.9 * a})`); q.addColorStop(1, `rgba(9,13,42,${.93 * a})`); g.fillStyle = q; g.fill(); g.strokeStyle = rgba(c, .95 * a); g.lineWidth = 4; g.stroke();}
export function hex(g: G, w: number, h: number, c: string, f: number, hits: [number, number, number, string?][] = [], hole?: [number, number, number]) {
  for (let y = -h / 2 + 30, j = 0; y < h / 2 - 15; y += 47, j++) for (let x = -w / 2 + 28 + (j % 2) * 27; x < w / 2 - 20; x += 54) {
    let e = .24, col = c; hits.forEach(([hx, hy, hf, hc]) => {const t = (f - hf) / 26; if (t > 0 && t < 1) {const v = Math.exp(-(((Math.hypot(x - hx, y - hy) - t * 300) / 46) ** 2)) * (1 - t); e += v; if (v > .2 && hc) col = hc;}});
    const b = hole ? ss(hole[2] - Math.hypot(x - hole[0], y - hole[1]), 0, 30) : 0; if (b > .95) continue; if (b > .05) col = K.red;
    g.beginPath(); for (let n = 0; n < 6; n++) {const a = n * Math.PI / 3 + Math.PI / 6, r = 26 * (1 - b); g[n ? 'lineTo' : 'moveTo'](x + r * Math.cos(a), y + r * Math.sin(a));} g.closePath(); g.strokeStyle = rgba(col, cl(e + b)); g.lineWidth = 3; g.stroke();}
}
export function phone(g: G, x: number, y: number, s: number, f: number, c: string, a = 1) {if (a <= 0) return; g.save(); g.translate(x, y); g.scale(s, s); page(g, f, 1, a); shell(g, c, a, 6); g.restore();}
export function mini(g: G, x: number, y: number, h: number, c: string, a = 1, mark = '') {const w = h * .5; g.save(); g.globalAlpha *= a; rr(g, x - w / 2, y - h / 2, w, h, w * .2); g.fillStyle = '#0E1638'; g.fill(); g.fillStyle = rgba(c, .28); rr(g, x - w * .38, y - h * .36, w * .76, h * .3, w * .08); g.fill(); g.fillStyle = rgba(c, .16); for (let i = 0; i < 3; i++) g.fillRect(x - w * .38, y + h * (.04 + i * .12), w * (i === 2 ? .45 : .76), h * .05); rr(g, x - w / 2, y - h / 2, w, h, w * .2); g.strokeStyle = c; g.lineWidth = Math.max(3, h * .025); g.stroke(); if (mark) text(g, mark, x, y, h * .34, K.wh, 1, 800); g.restore();}
export function card(g: G, x: number, y: number, w: number, h: number, t: string, c: string, a = 1, sub = '', s = 44, sc = K.mu) {if (a <= 0) return; g.save(); g.translate(x, y); g.scale(a, a); glass(g, -w / 2, -h / 2, w, h, Math.min(30, h * .25), c, 1, .95); text(g, t, 0, sub ? -s * .5 : 0, s, K.wh, 1, 800); if (sub) text(g, sub, 0, s * .62, s * .8, sc, 1, 700); g.restore();}
export function lock(g: G, x: number, y: number, s: number, c: string, open = 0) {g.save(); g.translate(x, y); g.scale(s, s); g.strokeStyle = c; g.lineWidth = 9; g.beginPath(); g.arc(0, -24 - 14 * open, 20, Math.PI, 0); g.moveTo(-20, -24 - 14 * open); g.lineTo(-20, -4 - 14 * open); g.moveTo(20, -24 - 14 * open); g.lineTo(20, -4 + (open ? -16 : 0)); g.stroke(); rr(g, -34, -8, 68, 54, 12); g.fillStyle = '#0E1638'; g.fill(); g.strokeStyle = c; g.lineWidth = 5; g.stroke(); g.fillStyle = c; g.beginPath(); g.arc(0, 19, 7, 0, 7); g.fill(); g.restore();}
export function tick(g: G, x: number, y: number, s: number, c: string, t: number) {if (t <= 0) return; const p: P[] = [[x - 18 * s, y], [x - 5 * s, y + 14 * s], [x + 20 * s, y - 16 * s]]; path(g, p, 0, t, c, 7 * s);}
export function cross(g: G, x: number, y: number, s: number, c: string, t: number) {if (t <= 0) return; const r = 16 * s; path(g, [[x - r, y - r], [x + r, y + r]], 0, cl(t * 2), c, 7 * s); path(g, [[x + r, y - r], [x - r, y + r]], 0, cl(t * 2 - 1), c, 7 * s);}
/** A steady stream of packets along a route. */
export function flow(g: G, p: P[], f: number, a: number, c: string, n = 4, sp = .022, r = 9, z = 9999) {if (f < a || f > z) return; for (let i = 0; i < n; i++) {const q = (f - a) * sp - i / n; if (q > 0) comet(g, p, q % 1, c, r, .1);}}
export function lab(g: G, t: string, from: P, x: number, f: number, a: number, c: string, lit = true) {const q = ss(f, a, a + 12); if (!q) return; path(g, [from, [x - 24, from[1]]], 0, q, c, lit ? 4 : 2, lit ? 1 : .5); text(g, t, x + (1 - q) * 30, from[1], 46, lit ? K.wh : K.mu, q, 800, 'left');}
void [along, cookie, curve, dot, io, mix, pop, ring, rnd];
