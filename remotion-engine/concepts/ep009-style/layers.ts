import {backdrop, bloom, cl, comet, cookie, curve, dot, G, glass, H, io, K, kinetic, mix, P, page, path, pop, rgba, ring, rnd, rr, shell, ss, text, W} from './kit';
/** A. The phone opens into its real layers; one red thread goes down through them. */
export function layers(g: G, f: number, tmp: HTMLCanvasElement) {
  const o = io(f, 42, 92), th = -(.62 + Math.sin(f * .012) * .05) * o, ph = 1.27 * o, z = mix(1.08, .88, o) * (1 + .03 * ss(f, 205, 300)), gap = 212 * o;
  const ct = Math.cos(th), st = Math.sin(th), cp = Math.cos(ph), sp = Math.sin(ph), cx = mix(W / 2, W / 2 - 20, o), cy = mix(H / 2 - 30, 238, o);
  const at = (x: number, y: number, k: number): P => [cx + z * (ct * x - st * y), cy + z * (st * cp * x + ct * cp * y + sp * gap * k)];
  const plane = (k: number) => g.setTransform(z * ct, z * st * cp, -z * st, z * ct * cp, cx, cy + z * sp * gap * k);
  const flat = () => g.setTransform(1, 0, 0, 1, 0, 0);
  backdrop(g, f, -f * 1.2, -f * .6);
  const A = [1, ss(f, 48, 70), ss(f, 54, 78), ss(f, 60, 86)], col = [K.cy, K.vi, K.cy, K.lime];
  const hole: P = [60, 90], enter: P = [-40, -150], hit = [128, 146, 164];
  const body = (k: number) => {plane(k); g.globalAlpha = A[k]; rr(g, -206, -411, 412, 822, 64); const q = g.createLinearGradient(-206, -411, 206, 411); q.addColorStop(0, 'rgba(26,38,100,.86)'); q.addColorStop(1, 'rgba(9,13,42,.9)'); g.fillStyle = q; g.fill(); shell(g, col[k], .95, 4);};
  if (o > 0) {
    // Files
    body(3); const names = ['Messages', 'Photos', 'Mail', 'Notes']; names.forEach((n, i) => {const x = i % 2 ? 98 : -98, y = -270 + (i >> 1) * 170; glass(g, x - 82, y - 62, 164, 124, 22, K.mu, .6, .6); text(g, n, x, y, 29, K.wh, .85);});
    const got = ss(f, 192, 206); cookie(g, 0, 150 + 4 * Math.sin(f * .1), 1.15 + .12 * Math.sin(f * .25) * got, K.lime, 1); text(g, 'Safari', 0, 255, 32, K.mu, .9);
    // Sandbox wall
    body(2); for (let i = 0; i < 9; i++) for (let j = 0; j < 17; j++) {const x = -176 + i * 44 + (j % 2 ? 22 : 0), y = -376 + j * 47; if (x > 190) continue; const d = Math.hypot(x - hole[0], y - hole[1]); let e = .22; hit.forEach(h => {const t = (f - h) / 22; if (t > 0 && t < 1) e += .9 * Math.exp(-(((d - t * 330) / 42) ** 2)) * (1 - t);}); const br = ss(f, 164, 176) * ss(75 - d, 0, 40); g.beginPath(); for (let n = 0; n < 6; n++) {const a = n * Math.PI / 3 + Math.PI / 6, r = 23 * (1 - br); n ? g.lineTo(x + r * Math.cos(a), y + r * Math.sin(a)) : g.moveTo(x + r * Math.cos(a), y + r * Math.sin(a));} g.closePath(); g.strokeStyle = rgba(br > .05 ? K.red : K.cy, cl(e + br)); g.lineWidth = 2.5; g.stroke();}
    // Engine memory
    body(1); for (let i = 0; i < 8; i++) for (let j = 0; j < 16; j++) {const x = -172 + i * 44, y = -372 + j * 46, d = Math.hypot(x - enter[0], y - enter[1]), on = ss(f, 104 + d * .09, 112 + d * .09) * (d < 130 ? 1 : 0), live = .1 + .22 * (rnd(i * 31 + j * 7 + Math.floor(f / 9)) > .72 ? 1 : 0); rr(g, x, y, 36, 36, 7); g.fillStyle = rgba(on > .1 ? K.red : K.vi, Math.max(live, on * (.5 + .4 * rnd(i + j * 9 + (f >> 2))))); g.fill();}
    flat(); g.globalAlpha = 1;
    // Thread below the page
    const a1 = at(enter[0], enter[1], 1), a0 = at(-20, -170, 0), h2 = at(hole[0], hole[1], 2), c3 = at(0, 150, 3), t1 = curve(a0, a1, true), t2 = curve(a1, h2, true), t3 = curve(h2, c3, true);
    path(g, t1, 0, ss(f, 94, 106), K.red, 5); path(g, t2, 0, ss(f, 114, 128), K.red, 5, .9); hit.slice(0, 2).forEach(h => comet(g, t2, cl((f - h + 9) / 9), K.red, 12)); hit.forEach(h => ring(g, h2[0], h2[1], (f - h) / 20, K.red, 130)); path(g, t3, 0, ss(f, 172, 192), K.red, 5); for (let n = 0; n < 5; n++) {const u = ((f * .022 + n / 5) % 1); if (f > 106) comet(g, t1, u, K.red, 6); if (f > 176) comet(g, t2, u, K.red, 6); if (f > 194) comet(g, t3, u, K.red, 6);}
  }
  plane(0); g.globalAlpha = 1; if (o > 0) {g.shadowColor = 'rgba(0,0,0,.5)'; g.shadowBlur = 40;} page(g, f, cl((f - 14) / 26), mix(1, .9, o)); g.shadowBlur = 0; shell(g, K.cy, .95, 5);
  if (f > 78) {const b = ss(f, 78, 90); rr(g, -186, -272, 372 * b, 208, 10); g.strokeStyle = rgba(K.red, .6 + .4 * Math.sin(f * .4)); g.lineWidth = 6; g.stroke();}
  flat(); const tp: P = [W / 2 + 20, H / 2 + 80]; ring(g, tp[0], tp[1], (f - 8) / 22, K.cy, 170); ring(g, tp[0], tp[1], (f - 13) / 22, K.wh, 110); if (f < 26) dot(g, tp[0], tp[1] + (1 - ss(f, 0, 8)) * 60, 15, K.cy, ss(f, 0, 5) * (1 - ss(f, 16, 26)));
  [['Web page', K.cy], ['Browser engine', K.vi], ['Sandbox wall', K.cy], ['Your files', K.lime]].forEach(([n, c], k) => {const a = ss(f, 76 + k * 7, 90 + k * 7), q = at(206, 345, k), x = 1480; if (!a) return; const act = k === 0 ? f < 104 : k === 1 ? f < 128 : k === 2 ? f < 176 : true, lit = act && f > [78, 104, 126, 176][k]; path(g, [q, [x - 30, q[1]]], 0, a, c, lit ? 4 : 2, lit ? 1 : .5); text(g, n, x - 10 + (1 - a) * 40, q[1], lit ? 46 : 38, lit ? K.wh : K.mu, a, 800, 'left');});
  // The copy
  if (f > 206) {const s = at(0, 150, 3), t = io(f, 208, 246), e: P = [330, 430], x = mix(s[0], e[0], t), y = mix(s[1], e[1], t) - 130 * Math.sin(Math.PI * t); path(g, curve(s, [e[0] + 200, e[1]]), 0, Math.max(0, t * 1.1 - .1), K.red, 3, .7); cookie(g, x, y, mix(.8, 1.25, t), K.red, .5 + .14 * Math.sin(f * .5)); text(g, 'trying to copy it', x, y + 84, 36, K.red, ss(f, 240, 250), 800);}
  bloom(g, tmp, .3);
  kinetic(g, 'You only opened a page', W / 2, 1000, 64, f, 50, 100, {4: K.cy}); kinetic(g, 'Hidden code goes deeper', W / 2, 1000, 64, f, 106, 196, {0: K.red, 1: K.red}); kinetic(g, 'Would your phone stop it?', W / 2, 1000, 70, f, 244, 999, {3: K.lime});
}
void pop;
