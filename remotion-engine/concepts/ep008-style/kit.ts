export const W = 1920, H = 1080;
export type G = CanvasRenderingContext2D;
export type P = [number, number];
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
