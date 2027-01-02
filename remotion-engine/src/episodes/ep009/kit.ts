/** EP009 drawing kit: one canvas world, approved 02.01.2027. Red = attack, lime = your record, cyan = normal request, amber = control. */
export const W = 1920, H = 1080;
export type G = CanvasRenderingContext2D;
export type P = [number, number];
export const AM = '#FFC24B';
export const K = {bg0: '#0A1030', bg1: '#05071A', bg2: '#02030C', cy: '#35E8FF', vi: '#8E6BFF', red: '#FF3B6B', lime: '#B9FF45', wh: '#F4F8FF', mu: '#9FB2DA', line: '#22306A'};
export const cl = (x: number, a = 0, b = 1) => Math.max(a, Math.min(b, x));
export const ss = (f: number, a: number, b: number) => {const t = cl((f - a) / (b - a)); return t * t * (3 - 2 * t);};
export const io = (f: number, a: number, b: number) => {const t = cl((f - a) / (b - a)); return t < .5 ? 16 * t ** 5 : 1 - (-2 * t + 2) ** 5 / 2;};
export const pop = (f: number, a: number) => {const t = (f - a) / 30; return t <= 0 ? 0 : 1 - Math.exp(-7 * t) * Math.cos(11 * t);};
export const mix = (a: number, b: number, t: number) => a + (b - a) * t;
export const rnd = (i: number) => {const s = Math.sin(i * 127.1 + 311.7) * 43758.5453; return s - Math.floor(s);};
export const rgba = (h: string, a: number) => {const n = parseInt(h.slice(1), 16); return `rgba(${n >> 16},${n >> 8 & 255},${n & 255},${cl(a)})`;};
export const font = (g: G, s: number, w = 700) => {g.font = `${w} ${s}px "Manrope Variable"`;};

export function backdrop(g: G, f: number, ox = 0, oy = 0) {
  g.setTransform(1, 0, 0, 1, 0, 0); g.globalAlpha = 1; g.globalCompositeOperation = 'source-over';
  const r = g.createRadialGradient(W * .5, H * .42, 60, W * .5, H * .5, W * .72);
  r.addColorStop(0, K.bg0); r.addColorStop(.5, K.bg1); r.addColorStop(1, K.bg2); g.fillStyle = r; g.fillRect(0, 0, W, H);
  const s = 72; g.lineWidth = 1; g.strokeStyle = rgba(K.line, .26); g.beginPath();
  for (let x = ((ox % s) + s) % s; x < W; x += s) {g.moveTo(x, 0); g.lineTo(x, H);}
  for (let y = ((oy % s) + s) % s; y < H; y += s) {g.moveTo(0, y); g.lineTo(W, y);}
  g.stroke();
  for (let i = 0; i < 110; i++) {const d = .3 + rnd(i) * .9, x = ((rnd(i + 9) * W + ox * d * .5 + f * d * .5) % W + W) % W, y = ((rnd(i + 40) * H + oy * d * .5 - f * d * .35) % H + H) % H; g.fillStyle = rgba(i % 3 ? K.cy : K.vi, .1 + .22 * d * (.6 + .4 * Math.sin(f * .07 + i))); g.fillRect(x, y, 1.4 + d * 1.6, 1.4 + d * 1.6);}
}
export function rr(g: G, x: number, y: number, w: number, h: number, r: number) {g.beginPath(); g.roundRect(x, y, w, h, r);}
export function glass(g: G, x: number, y: number, w: number, h: number, r: number, c: string, a = 1, fill = .72) {
  rr(g, x, y, w, h, r); const q = g.createLinearGradient(x, y, x, y + h); q.addColorStop(0, `rgba(24,34,84,${fill * a})`); q.addColorStop(1, `rgba(8,11,36,${fill * a})`); g.fillStyle = q; g.fill();
  g.strokeStyle = rgba(c, .9 * a); g.lineWidth = 2.5; g.stroke();
}
export function text(g: G, t: string, x: number, y: number, s: number, c: string, a = 1, w = 700, al: CanvasTextAlign = 'center') {if (a <= 0) return; font(g, s, w); g.textAlign = al; g.textBaseline = 'middle'; g.fillStyle = rgba(c, a); g.fillText(t, x, y);}
const len = (p: P[]) => p.slice(1).reduce((s, q, i) => s + Math.hypot(q[0] - p[i][0], q[1] - p[i][1]), 0);
export function along(p: P[], u: number): P {let d = cl(u) * len(p); for (let i = 1; i < p.length; i++) {const l = Math.hypot(p[i][0] - p[i - 1][0], p[i][1] - p[i - 1][1]); if (d <= l || i === p.length - 1) {const t = l ? Math.min(1, d / l) : 0; return [mix(p[i - 1][0], p[i][0], t), mix(p[i - 1][1], p[i][1], t)];} d -= l;} return p[0];}
/** Bezier from a to b, leaving and arriving horizontally (or vertically). */
export function curve(a: P, b: P, v = false, k = .5): P[] {const o: P[] = [], c1: P = v ? [a[0], mix(a[1], b[1], k)] : [mix(a[0], b[0], k), a[1]], c2: P = v ? [b[0], mix(a[1], b[1], k)] : [mix(a[0], b[0], k), b[1]]; for (let i = 0; i <= 40; i++) {const t = i / 40, s = 1 - t; o.push([s ** 3 * a[0] + 3 * s * s * t * c1[0] + 3 * s * t * t * c2[0] + t ** 3 * b[0], s ** 3 * a[1] + 3 * s * s * t * c1[1] + 3 * s * t * t * c2[1] + t ** 3 * b[1]]);} return o;}
export function path(g: G, p: P[], u0: number, u1: number, c: string, w: number, a = 1) {if (u1 <= u0) return; g.lineCap = 'round'; g.lineJoin = 'round'; const n = 44; for (const [k, al] of [[3.6, .07], [2, .16], [1, 1]] as const) {g.beginPath(); for (let i = 0; i <= n; i++) {const q = along(p, mix(u0, u1, i / n)); i ? g.lineTo(q[0], q[1]) : g.moveTo(q[0], q[1]);} g.strokeStyle = rgba(c, al * a); g.lineWidth = w * k; g.stroke();}}
export function dot(g: G, x: number, y: number, r: number, c: string, a = 1) {const q = g.createRadialGradient(x, y, 0, x, y, r * 5); q.addColorStop(0, rgba(c, .75 * a)); q.addColorStop(.25, rgba(c, .25 * a)); q.addColorStop(1, rgba(c, 0)); g.fillStyle = q; g.beginPath(); g.arc(x, y, r * 5, 0, 7); g.fill(); g.fillStyle = rgba('#ffffff', a); g.beginPath(); g.arc(x, y, r * .62, 0, 7); g.fill();}
export function comet(g: G, p: P[], u: number, c: string, r = 9, tail = .16) {if (u <= 0 || u >= 1) return; for (let i = 0; i < 16; i++) {const a = along(p, u - tail * i / 16), b = along(p, u - tail * (i + 1) / 16); g.strokeStyle = rgba(c, .8 * (1 - i / 16) ** 2); g.lineWidth = r * (1.1 - i / 16); g.lineCap = 'round'; g.beginPath(); g.moveTo(a[0], a[1]); g.lineTo(b[0], b[1]); g.stroke();} const q = along(p, u); dot(g, q[0], q[1], r, c);}
export function ring(g: G, x: number, y: number, t: number, c: string, R = 120) {if (t <= 0 || t >= 1) return; g.strokeStyle = rgba(c, (1 - t) * .9); g.lineWidth = 6 * (1 - t) + 1; g.beginPath(); g.arc(x, y, R * (1 - (1 - t) ** 3), 0, 7); g.stroke();}
export function bloom(g: G, tmp: HTMLCanvasElement, k = .5) {const t = tmp.getContext('2d')!; tmp.width = W / 4; tmp.height = H / 4; t.filter = 'contrast(1.9) brightness(.8) blur(4px)'; t.drawImage(g.canvas, 0, 0, W / 4, H / 4); g.setTransform(1, 0, 0, 1, 0, 0); g.globalAlpha = k; g.globalCompositeOperation = 'lighter'; g.imageSmoothingQuality = 'high'; g.drawImage(tmp, 0, 0, W, H); g.globalAlpha = 1; g.globalCompositeOperation = 'source-over';
  const v = g.createRadialGradient(W / 2, H / 2, H * .5, W / 2, H / 2, W * .64); v.addColorStop(0, 'rgba(0,0,0,0)'); v.addColorStop(1, 'rgba(0,0,8,.55)'); g.fillStyle = v; g.fillRect(0, 0, W, H);}
/** Large kinetic caption: words arrive one after another. */
export function kinetic(g: G, words: string, x: number, y: number, s: number, f: number, a: number, z: number, hot: Record<number, string> = {}, al: 'center' | 'left' = 'center') {
  if (f < a || f > z) return; font(g, s, 800); g.textAlign = 'left'; g.textBaseline = 'middle'; const w = words.split(' '), sp = s * .27, ws = w.map(q => g.measureText(q).width), tot = ws.reduce((p, q) => p + q, 0) + sp * (w.length - 1); let cx = al === 'center' ? x - tot / 2 : x; const out = 1 - ss(f, z - 8, z);
  w.forEach((q, i) => {const t = pop(f, a + i * 3), o = ss(f, a + i * 3, a + i * 3 + 5) * out; g.fillStyle = rgba(hot[i] ?? K.wh, o); g.shadowColor = rgba(hot[i] ?? '#000010', .8 * o); g.shadowBlur = hot[i] ? 10 : 14; g.fillText(q, cx, y + (1 - t) * 34); cx += ws[i] + sp;}); g.shadowBlur = 0;
}
/** An invented news-video page, 390 x 800, centred on 0,0. */
export function page(g: G, f: number, load = 1, a = 1) {
  g.save(); rr(g, -195, -400, 390, 800, 54); g.clip(); g.globalAlpha = a; g.fillStyle = '#121A36'; g.fillRect(-195, -400, 390, 800);
  text(g, '9:41', -140, -374, 20, '#E9EFFF', 1, 800); rr(g, -48, -390, 96, 28, 14); g.fillStyle = '#05060E'; g.fill();
  rr(g, -170, -345, 340, 44, 22); g.fillStyle = '#232E58'; g.fill(); text(g, 'daily-clips.example', 0, -322, 19, '#C9D6F8', 1, 650);
  if (load < 1) {g.fillStyle = '#2F7BFF'; g.fillRect(-195, -292, 390 * load, 5);}
  const v = ss(load, .35, .7); g.globalAlpha = a * v; const q = g.createLinearGradient(0, -280, 0, -60); q.addColorStop(0, '#27317F'); q.addColorStop(.55, '#E0588C'); q.addColorStop(1, '#FFB36B'); g.fillStyle = q; g.fillRect(-195, -280, 390, 225);
  g.fillStyle = '#FFE7B0'; g.beginPath(); g.arc(40, -140 - f * .09, 32, 0, 7); g.fill();
  for (let k = 0; k < 3; k++) {g.fillStyle = ['#7A3B86', '#4A2A72', '#231a4d'][k]; g.beginPath(); g.moveTo(-195, -55); for (let x = -195; x <= 195; x += 15) g.lineTo(x, -112 + k * 20 - 20 * Math.sin((x + f * (1 + k) * 1.3) * .017 + k * 2)); g.lineTo(195, -55); g.fill();}
  g.fillStyle = 'rgba(255,255,255,.35)'; g.fillRect(-180, -68, 360, 5); g.fillStyle = '#FF3B6B'; g.fillRect(-180, -68, cl(f / 420) * 360, 5);
  g.globalAlpha = a * ss(load, .6, .9); text(g, 'Sunset over the coast', -175, -22, 27, '#F4F8FF', 1, 800, 'left');
  g.fillStyle = '#33406F'; [330, 300, 335, 210].forEach((w, i) => {rr(g, -175, 12 + i * 26, w, 12, 6); g.fill();});
  for (let k = 0; k < 4; k++) {const x = k % 2 ? 6 : -175, y = 135 + (k >> 1) * 130; rr(g, x, y, 169, 112, 14); g.fillStyle = ['#3F66B8', '#B87743', '#3F927A', '#7C57B4'][k]; g.fill();}
  g.restore();
}
export function shell(g: G, c: string, a = 1, w = 5) {rr(g, -206, -411, 412, 822, 64); g.strokeStyle = rgba(c, a); g.lineWidth = w; g.stroke();}
export function cookie(g: G, x: number, y: number, s: number, c: string, a = 1, name = true) {
  if (a <= 0) return; g.save(); g.translate(x, y); g.scale(s, s); g.globalAlpha *= a; g.shadowColor = c; g.shadowBlur = 12; glass(g, -150, -40, 300, 80, 40, c, 1, .95); g.shadowBlur = 0; g.fillStyle = c; g.beginPath(); g.arc(-108, 0, 21, 0, 7); g.fill(); g.fillStyle = '#0A1030'; [[-115, -7], [-102, -3], [-111, 8], [-99, 9]].forEach(([p, q]) => {g.beginPath(); g.arc(p, q, 3.6, 0, 7); g.fill();}); text(g, name ? 'logged in' : '', -72, 1, 34, K.wh, 1, 800, 'left'); g.restore();
}

/* ---- Camera. `outer` belongs to the cut between two views, `cam` to the view itself. ---- */
let O = {x: 0, y: 0, s: 1}, B = {x: 0, y: 0, s: 1};
const apply = (g: G, a = 1, b = 0, c = 0, d = 1, e = 0, f = 0) => g.setTransform(B.s * a, B.s * b, B.s * c, B.s * d, B.s * e + B.x, B.s * f + B.y);
/** Back to plain view coordinates. */
export const flat = (g: G) => {apply(g); g.globalAlpha = 1;};
/** Point (x, y) of the world goes to the middle of the picture at scale s. */
export function cam(g: G, x = 960, y = 540, s = 1) {const q = {x: 960 - x * s, y: 540 - y * s}; B = {x: q.x * O.s + O.x, y: q.y * O.s + O.y, s: s * O.s}; flat(g);}
export function outer(g: G, x: number, y: number, s: number) {O = {x: x * (1 - s), y: y * (1 - s), s}; cam(g);}
/** Camera path through [frame, x, y, scale, moveFrames] stops; each move ends `moveFrames` after its stop. */
export type Stop = [number, number, number, number, number?];
export function camera(g: G, f: number, stops: Stop[]) {
  let [, x, y, s] = stops[0];
  for (const [at, a, b, c, d = 34] of stops.slice(1)) {const t = io(f, at, at + d); x = mix(x, a, t); y = mix(y, b, t); s = Math.exp(mix(Math.log(s), Math.log(c), t));}
  const b = f * .021; cam(g, x + 5 * Math.sin(b), y + 4 * Math.cos(b * .8), s * (1 + .006 * Math.sin(b * .6)));
}
/** Isometric stack of plates. */
export function mk(cx: number, cy: number, z: number, gap: number, th = -.5, ph = 1.14) {
  const ct = Math.cos(th), st = Math.sin(th), cp = Math.cos(ph), sp = Math.sin(ph);
  const at = (x: number, y: number, k: number): P => [cx + z * (ct * x - st * y), cy + z * (st * cp * x + ct * cp * y + sp * gap * k)];
  return {at, on: (g: G, k: number) => apply(g, z * ct, z * st * cp, -z * st, z * ct * cp, cx, cy + z * sp * gap * k)};
}
export type Iso = ReturnType<typeof mk>;
export function server(g: G, x: number, y: number, c: string, f: number, s: number) {g.save(); g.translate(x, y); g.scale(s, s); for (let k = 0; k < 3; k++) {glass(g, -130, -112 + k * 78, 260, 66, 14, c, 1, .9); for (let n = 0; n < 4; n++) {g.fillStyle = rgba(c, Math.sin(f * .3 + n * 2 + k * 4) > 0 ? 1 : .25); g.beginPath(); g.arc(-98 + n * 24, -79 + k * 78, 6, 0, 7); g.fill();} g.fillStyle = rgba(c, .35); rr(g, 20, -85 + k * 78, 84, 11, 5); g.fill();} g.restore();}
export function gate(g: G, x: number, y: number, c: string, shut: number, a: number) {g.save(); g.translate(x, y); g.globalAlpha = a; glass(g, -26, -150, 52, 300, 20, c, 1, .95); const h = 118 * (1 - shut); g.fillStyle = '#05071A'; rr(g, -28, -h / 2, 56, h, 12); if (h > 2) {g.fill(); g.strokeStyle = rgba(c, .9); g.stroke();} g.restore();}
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
export function lock(g: G, x: number, y: number, s: number, c: string, open = 0) {g.save(); g.translate(x, y); g.scale(s, s); g.strokeStyle = c; g.lineWidth = 9; g.beginPath(); g.arc(0, -24 - 14 * open, 20, Math.PI, 0); g.moveTo(-20, -24 - 14 * open); g.lineTo(-20, -4 - 14 * open); g.moveTo(20, -24 - 14 * open); g.lineTo(20, -4 - 16 * Math.min(1, open * 3)); g.stroke(); rr(g, -34, -8, 68, 54, 12); g.fillStyle = '#0E1638'; g.fill(); g.strokeStyle = c; g.lineWidth = 5; g.stroke(); g.fillStyle = c; g.beginPath(); g.arc(0, 19, 7, 0, 7); g.fill(); g.restore();}
export function tick(g: G, x: number, y: number, s: number, c: string, t: number) {if (t <= 0) return; const p: P[] = [[x - 18 * s, y], [x - 5 * s, y + 14 * s], [x + 20 * s, y - 16 * s]]; path(g, p, 0, t, c, 7 * s);}
export function cross(g: G, x: number, y: number, s: number, c: string, t: number) {if (t <= 0) return; const r = 16 * s; path(g, [[x - r, y - r], [x + r, y + r]], 0, cl(t * 2), c, 7 * s); path(g, [[x + r, y - r], [x - r, y + r]], 0, cl(t * 2 - 1), c, 7 * s);}
/** A steady stream of packets along a route. */
export function flow(g: G, p: P[], f: number, a: number, c: string, n = 4, sp = .022, r = 9, z = 9999) {if (f < a || f > z) return; for (let i = 0; i < n; i++) {const q = (f - a) * sp - i / n; if (q > 0) comet(g, p, q % 1, c, r, .1);}}
export function lab(g: G, t: string, from: P, x: number, f: number, a: number, c: string, lit = true) {const q = ss(f, a, a + 12); if (!q) return; path(g, [from, [x - 24, from[1]]], 0, q, c, lit ? 4 : 2, lit ? 1 : .5); text(g, t, x + (1 - q) * 30, from[1], 46, lit ? K.wh : K.mu, q, 800, 'left');}

/* ---- EP009 objects added for the film. ---- */
/** Pill with its own width. */
export function chip(g: G, t: string, x: number, y: number, c: string, a = 1, s = 36, al: 'center' | 'left' = 'center') {
  if (a <= .01) return; g.save(); g.globalAlpha *= cl(a); font(g, s, 800); const w = g.measureText(t).width + s * 1.5, h = s * 1.75, k = .8 + .2 * Math.min(1.1, a);
  g.translate(al === 'left' ? x + w / 2 : x, y); g.scale(k, k); glass(g, -w / 2, -h / 2, w, h, h / 2, c, 1, .95); text(g, t, 0, 1, s, K.wh, 1, 800); g.restore();
}
/** Finger tap: the touch lands at frame `a`. */
export function tap(g: G, x: number, y: number, f: number, a: number, c = K.cy) {
  const inn = ss(f, a - 14, a), out = ss(f, a + 6, a + 20); if (inn > 0 && out < 1) {g.fillStyle = rgba('#FFFFFF', .28 * inn * (1 - out)); g.beginPath(); g.arc(x, y + (1 - inn) * 90, mix(46, 30, inn), 0, 7); g.fill(); dot(g, x, y + (1 - inn) * 90, 13, c, inn * (1 - out));}
  ring(g, x, y, (f - a) / 24, c, 170); ring(g, x, y, (f - a - 6) / 22, K.wh, 110);
}
/** Window with code. `seed` changes the code, `hot` paints one row, `grow` types it. */
export function code(g: G, x: number, y: number, w: number, h: number, c: string, o: {seed?: number; rows?: number; grow?: number; title?: string; hot?: Record<number, string>; gaps?: number[]; a?: number} = {}) {
  const {seed = 1, rows = 9, grow = 1, title = '', hot = {}, gaps = [], a = 1} = o; if (a <= 0) return;
  g.save(); g.globalAlpha *= a; glass(g, x - w / 2, y - h / 2, w, h, 26, c, 1, .95); const L = x - w / 2, Tp = y - h / 2;
  for (let i = 0; i < 3; i++) {g.fillStyle = rgba(K.mu, .45); g.beginPath(); g.arc(L + 34 + i * 26, Tp + 32, 7, 0, 7); g.fill();} if (title) text(g, title, x, Tp + 33, 28, K.mu, 1, 700);
  g.strokeStyle = rgba(c, .3); g.lineWidth = 2; g.beginPath(); g.moveTo(L, Tp + 64); g.lineTo(L + w, Tp + 64); g.stroke();
  const st = (h - 84) / rows, th = Math.min(20, st * .42);
  for (let r = 0; r < rows; r++) {
    const yy = Tp + 64 + st * (r + .62), q = cl(grow * rows - r), pad = [0, 1, 1, 2, 2, 1, 2, 1, 0][(r + seed) % 9] * 34; if (!q) continue;
    if (hot[r]) {rr(g, L + 18, yy - st * .44, w - 36, st * .88, 10); g.fillStyle = rgba(hot[r], .2); g.fill();}
    text(g, String(r + 1), L + 48, yy, Math.min(22, st * .45), K.mu, .45, 600);
    if (gaps.includes(r)) {g.setLineDash([12, 12]); rr(g, L + 86, yy - th / 2, w * .55, th, 6); g.strokeStyle = rgba(AM, .7); g.lineWidth = 2; g.stroke(); g.setLineDash([]); continue;}
    let cx = L + 86 + pad; const end = L + 86 + pad + (w - 150 - pad) * q;
    for (let k = 0; k < 5; k++) {const ww = (.07 + .17 * rnd(seed * 31 + r * 7 + k)) * w; if (cx > end || cx + ww > L + w - 40 || rnd(seed * 17 + r * 3 + k * 5) < .1 * k) break; rr(g, cx, yy - th / 2, Math.min(ww, end - cx), th, th / 2); g.fillStyle = rgba(hot[r] ?? [K.cy, K.vi, K.mu, K.lime][Math.floor(rnd(seed + r * 11 + k * 3) * 3.6)], hot[r] ? .95 : .5); g.fill(); cx += ww + 14;}
  }
  g.restore();
}
/** The wristband of the concert: a closed band with a clasp. */
export function band(g: G, x: number, y: number, s: number, c: string, a = 1, rot = 0) {
  if (a <= 0) return; g.save(); g.translate(x, y); g.rotate(rot); g.scale(s, s); g.globalAlpha *= a; g.lineCap = 'butt';
  for (const [w, k] of [[40, .3], [30, 1]] as const) {g.strokeStyle = rgba(c, k); g.lineWidth = w; g.beginPath(); g.ellipse(0, 0, 92, 54, 0, 0, 7); g.stroke();}
  g.strokeStyle = 'rgba(5,8,26,.55)'; g.lineWidth = 3; g.beginPath(); g.ellipse(0, 0, 81, 43, 0, 0, 7); g.stroke();
  rr(g, -34, 28, 68, 50, 12); g.fillStyle = '#0E1638'; g.fill(); g.strokeStyle = c; g.lineWidth = 5; g.stroke(); tick(g, 0, 53, .75, c, 1); g.restore();
}
/** Slow web of routes behind the map views. */
export function mesh(g: G, f: number, a = 1, c = K.line) {
  const N = Array.from({length: 26}, (_, i): P => [rnd(i) * 2100 - 90 + 16 * Math.sin(f * .012 + i), rnd(i + 60) * 1180 - 50 + 14 * Math.cos(f * .014 + i * 2)]);
  for (let i = 0; i < 26; i++) for (let j = i + 1; j < 26; j++) {const d = Math.hypot(N[i][0] - N[j][0], N[i][1] - N[j][1]); if (d > 360) continue; g.strokeStyle = rgba(c, a * .9 * (1 - d / 360)); g.lineWidth = 2; g.beginPath(); g.moveTo(...N[i]); g.lineTo(...N[j]); g.stroke(); if ((i + j) % 4 === 0) {const u = (f * .006 + rnd(i * j)) % 1; g.fillStyle = rgba(K.cy, a * .5); g.beginPath(); g.arc(mix(N[i][0], N[j][0], u), mix(N[i][1], N[j][1], u), 3, 0, 7); g.fill();}}
  N.forEach(([x, y]) => {g.fillStyle = rgba(c, a); g.beginPath(); g.arc(x, y, 5, 0, 7); g.fill();});
}
/** What the four layers of the phone are called everywhere in the film. */
export type Stack = {f: number; open: number; eng?: number; hits?: [number, number, number, string?][]; hole?: number; healed?: number; page?: number; names?: number; load?: number; files?: number};
export const HOLE: P = [40, 60];
export function stack(g: G, S: Iso, o: Stack) {
  const {f, open, eng = 0, hits = [], hole = 0, healed = 0, page: pa = 1, load = 1, files = 1} = o;
  if (open > 0) {
    S.on(g, 3); plate(g, 412, 822, K.lime, open, 64); g.globalAlpha = open * files; ['Messages', 'Photos', 'Mail', 'Notes'].forEach((n, i) => {const x = i % 2 ? 98 : -98, y = -285 + (i >> 1) * 150; glass(g, x - 84, y - 56, 168, 112, 20, K.mu, .6, .6); text(g, n, x, y, 30, K.wh, .9);}); cookie(g, 0, 160, 1.15, K.lime, 1);
    S.on(g, 2); g.globalAlpha = 1; plate(g, 412, 822, healed > .5 ? K.lime : K.cy, open, 64); g.globalAlpha = open; hex(g, 412, 822, healed > .5 ? K.lime : K.cy, f, hits, hole > 0 ? [HOLE[0], HOLE[1], hole] : undefined);
    S.on(g, 1); g.globalAlpha = 1; plate(g, 412, 822, eng > .6 ? K.red : K.vi, open, 64); g.globalAlpha = open;
    for (let i = 0; i < 8; i++) for (let j = 0; j < 16; j++) {const x = -172 + i * 44, y = -372 + j * 46, d = Math.hypot(x + 20, y + 60), on = ss(eng * 620, d, d + 60), live = .12 + .24 * (rnd(i * 31 + j * 7 + Math.floor(f / 9)) > .72 ? 1 : 0); rr(g, x, y, 36, 36, 7); g.fillStyle = rgba(on > .1 ? K.red : K.vi, Math.max(live, on * (.45 + .4 * rnd(i + j * 9 + (f >> 2))))); g.fill();}
  }
  S.on(g, 0); g.globalAlpha = 1; if (pa > 0) {page(g, f, load, pa); shell(g, K.cy, pa, 6);} flat(g);
}
export const NAMES: [string, string][] = [['Web page', K.cy], ['Browser engine', K.vi], ['Sandbox wall', K.cy], ['Your files', K.lime]];

/* ---- Dotted world. Coastlines are simplified by hand; no country or border is meant. ---- */
const LAND: number[][][] = [
  [[-168, 66], [-156, 71], [-128, 70], [-95, 72], [-82, 67], [-94, 59], [-82, 52], [-78, 62], [-64, 59], [-56, 52], [-66, 45], [-74, 40], [-81, 31], [-80, 25], [-84, 30], [-97, 27], [-97, 20], [-87, 21], [-83, 10], [-77, 8], [-92, 14], [-105, 20], [-112, 30], [-122, 37], [-124, 48], [-135, 58], [-152, 59], [-165, 54], [-158, 60]],
  [[-77, 8], [-62, 10], [-50, 1], [-35, -6], [-39, -15], [-48, -27], [-58, -37], [-66, -45], [-69, -54], [-75, -50], [-72, -32], [-71, -18], [-81, -5]],
  [[-54, 60], [-42, 60], [-22, 70], [-20, 81], [-58, 82], [-68, 76], [-54, 70]],
  [[-10, 37], [-9, 43], [-1, 44], [-4, 48], [4, 52], [9, 57], [5, 61], [14, 68], [26, 71], [42, 67], [60, 69], [75, 72], [104, 78], [140, 73], [178, 68], [170, 60], [162, 53], [156, 60], [140, 54], [135, 44], [127, 38], [121, 38], [122, 30], [110, 20], [106, 10], [103, 2], [99, 10], [94, 17], [88, 21], [80, 13], [77, 8], [72, 20], [66, 25], [57, 26], [59, 22], [45, 12], [39, 21], [34, 29], [36, 36], [27, 37], [23, 37], [19, 42], [13, 45], [18, 40], [15, 38], [8, 44], [0, 39], [-5, 36]],
  [[-6, 35], [10, 37], [20, 32], [33, 31], [43, 12], [51, 12], [40, -4], [40, -16], [33, -27], [20, -35], [13, -18], [9, 2], [4, 6], [-8, 4], [-17, 15], [-13, 27]],
  [[114, -22], [122, -17], [131, -12], [137, -15], [142, -11], [153, -27], [149, -38], [138, -34], [130, -32], [115, -34]],
  [[-5, 50], [1, 52], [-3, 58], [-6, 55]], [[130, 31], [136, 34], [141, 37], [142, 45], [138, 37]], [[44, -25], [50, -15], [47, -25]], [[96, 5], [106, -6], [102, -3]], [[109, 1], [118, 6], [117, -3], [111, -3]], [[131, -1], [146, -6], [150, -10], [138, -8]], [[166, -46], [178, -38], [173, -42]], [[-24, 65], [-14, 65], [-18, 63]]];
const inside = (p: number[][], x: number, y: number) => {let c = false; for (let i = 0, j = p.length - 1; i < p.length; j = i++) if ((p[i][1] > y) !== (p[j][1] > y) && x < (p[j][0] - p[i][0]) * (y - p[i][1]) / (p[j][1] - p[i][1]) + p[i][0]) c = !c; return c;};
/** World position on a 1800 x 830 map centred on (960, 480). */
export const geo = (lon: number, lat: number): P => [960 + lon * 5, 480 - (lat - 18) * 6.2];
const DOTS: P[] = []; for (let la = 80; la > -56; la -= 2.9) for (let lo = -170, k = 0; lo < 180; lo += 3.6, k++) {const x = lo + (Math.round((80 - la) / 2.9) % 2) * 1.8; if (LAND.some(p => inside(p, x, la))) DOTS.push(geo(x, la));}
/** Waves are [x, y, startFrame, colour]: a light ring that runs over the dots. */
export function world(g: G, f: number, a = 1, waves: [number, number, number, string][] = []) {
  DOTS.forEach(([x, y], i) => {let e = .3 + .12 * Math.sin(f * .05 + x * .01 + y * .013), c = K.vi; for (const [wx, wy, wf, wc] of waves) {const t = (f - wf) / 70; if (t > 0 && t < 1) {const v = Math.exp(-(((Math.hypot(x - wx, y - wy) - t * 900) / 60) ** 2)) * (1 - t); if (v > .12) {e += v; c = wc;}}} g.fillStyle = rgba(c, a * e); g.beginPath(); g.arc(x, y, 5.2, 0, 7); g.fill(); void i;});
}
/** Small captured copy of a code window. */
export function snap(g: G, x: number, y: number, w: number, h: number, c: string, seed: number, a = 1) {
  if (a <= 0) return; g.save(); g.globalAlpha *= a; glass(g, x - w / 2, y - h / 2, w, h, 16, c, 1, .95); g.fillStyle = rgba(c, .25); rr(g, x - w / 2 + 8, y - h / 2 + 8, w - 16, 16, 6); g.fill();
  for (let r = 0; r < 5; r++) {let cx = x - w / 2 + 18 + [0, 14, 14, 28, 0][(r + seed) % 5]; for (let k = 0; k < 3; k++) {const ww = w * (.12 + .2 * rnd(seed * 13 + r * 5 + k)); if (cx + ww > x + w / 2 - 14) break; rr(g, cx, y - h / 2 + 38 + r * 19, ww, 9, 4.5); g.fillStyle = rgba(r === seed % 5 ? c : [K.cy, K.vi, K.mu][(seed + r + k) % 3], r === seed % 5 ? .95 : .55); g.fill(); cx += ww + 8;}} g.restore();
}
/** The record a website gives your browser. `who`: 0..1 shows that it names nobody, `door`: 0..1 stamps the check. */
export function record(g: G, x: number, y: number, s: number, c: string, f: number, o: {who?: number; door?: number; a?: number} = {}) {
  const {who = 0, door = 0, a = 1} = o; if (a <= 0) return; g.save(); g.translate(x, y); g.scale(s, s); g.globalAlpha *= a; glass(g, -400, -230, 800, 460, 48, c, 1, .95);
  cookie(g, -215, -150, .95, c); text(g, 'session cookie', -40, -150, 46, K.wh, 1, 800, 'left'); g.strokeStyle = rgba(c, .3); g.lineWidth = 2; g.beginPath(); g.moveTo(-360, -90); g.lineTo(360, -90); g.stroke();
  for (let i = 0; i < 22; i++) {const v = rnd(i + 5) * 6 + Math.floor(f / 40 + rnd(i) * 9); g.fillStyle = rgba(c, .25 + .5 * rnd(i + v)); rr(g, -360 + i * 33, -66, 24, 26 + 12 * rnd(i), 5); g.fill();}
  const q = ss(who, 0, 1); ([['Name', -355], ['Face', -95]] as const).forEach(([n, X]) => {text(g, n, X, 30, 34, K.mu, q, 700, 'left'); g.setLineDash([12, 10]); rr(g, X, 60, 220, 110, 18); g.strokeStyle = rgba(K.mu, .7 * q); g.lineWidth = 3; g.stroke(); g.setLineDash([]); text(g, '?', X + 110, 118, 62, K.mu, q, 800);});
  if (door > 0) {const k = Math.min(1.15, door); g.save(); g.translate(262, 88); g.rotate(-.12); g.scale(2.2 - 1.2 * Math.min(1, k), 2.2 - 1.2 * Math.min(1, k)); g.globalAlpha *= cl(door); g.strokeStyle = AM; g.lineWidth = 7; g.beginPath(); g.arc(0, 0, 82, 0, 7); g.stroke(); tick(g, 0, -12, 1.6, AM, 1); text(g, 'checked', 0, 42, 30, AM, 1, 800); g.restore();}
  g.restore();
}
