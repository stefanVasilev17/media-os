import {along, backdrop, bloom, cl, comet, cookie, curve, dot, G, glass, H, io, K, kinetic, mix, P, page, path, pop, rgba, ring, rr, shell, ss, text, W} from './kit';
const CAM: [number, number, number, number][] = [[0, 0, 40, 1.05], [22, 0, 40, 1.05], [52, 720, 20, .86], [100, 680, 40, .88], [122, 60, -70, 2.1], [123, 2050, 0, 1.25], [160, 2560, 40, .9], [225, 2600, 50, .86], [300, 2590, 50, .84]];
const cam = (f: number) => {let i = 0; while (i < CAM.length - 2 && f > CAM[i + 1][0]) i++; const a = CAM[i], b = CAM[i + 1], t = io(f, a[0], b[0]); return [1, 2, 3].map(k => mix(a[k], b[k], t));};
export function server(g: G, x: number, y: number, c: string, f: number, s: number) {g.save(); g.translate(x, y); g.scale(s, s); for (let k = 0; k < 3; k++) {glass(g, -130, -112 + k * 78, 260, 66, 14, c, 1, .9); for (let n = 0; n < 4; n++) {g.fillStyle = rgba(c, Math.sin(f * .3 + n * 2 + k * 4) > 0 ? 1 : .25); g.beginPath(); g.arc(-98 + n * 24, -79 + k * 78, 6, 0, 7); g.fill();} g.fillStyle = rgba(c, .35); rr(g, 20, -85 + k * 78, 84, 11, 5); g.fill();} g.restore();}
export function gate(g: G, x: number, y: number, c: string, shut: number, a: number) {g.save(); g.translate(x, y); g.globalAlpha = a; glass(g, -26, -150, 52, 300, 20, c, 1, .95); const h = 118 * (1 - shut); g.fillStyle = '#05071A'; rr(g, -28, -h / 2, 56, h, 12); if (h > 2) {g.fill(); g.strokeStyle = rgba(c, .9); g.stroke();} g.restore();}
/** B. A living map: every request, script and version is a route the camera follows. */
export function map(g: G, f: number, tmp: HTMLCanvasElement) {
  const [x, y, s] = cam(f), dive = ss(f, 108, 122) * (1 - ss(f, 122, 136));
  backdrop(g, f, -x * s * .6, -y * s * .6); g.setTransform(s, 0, 0, s, W / 2 - x * s, H / 2 - y * s);
  if (f < 123) {
    const A: P = [215, -60], S: P = [1330, -260], X: P = [1330, 300], r1 = curve(A, [S[0] - 150, S[1]]), r2 = curve([S[0] - 150, S[1] + 60], [215, 0]), r3 = curve([X[0] - 150, X[1]], [215, 110]);
    path(g, r1, 0, ss(f, 22, 42), K.cy, 4, .7); comet(g, r1, cl((f - 22) / 24), K.cy, 13); const a = pop(f, 38), b = pop(f, 66);
    if (a > 0) {server(g, S[0], S[1], K.cy, f, a); text(g, 'The website', S[0], S[1] + 168, 42, K.wh, ss(f, 44, 54)); path(g, r2, 0, ss(f, 48, 62), K.cy, 3, .5); for (let n = 0; n < 5; n++) comet(g, r2, cl((f - 50 - n * 6) / 26), K.cy, 10);}
    if (b > 0) {path(g, r3, 0, ss(f, 74, 92), K.red, 5); server(g, X[0], X[1], K.red, f, b); text(g, 'Someone else', X[0], X[1] + 168, 42, K.red, ss(f, 72, 82)); for (let n = 0; n < 6; n++) comet(g, r3, cl((f - 80 - n * 5) / 24), K.red, 11); ring(g, 215, 110, (f - 102) / 20, K.red, 150);}
    page(g, f, cl((f - 12) / 64)); shell(g, f > 100 ? K.red : K.cy, 1, 6); ring(g, 20, 130, (f - 6) / 22, K.cy, 150); ring(g, 20, 130, (f - 11) / 20, K.wh, 90); if (f < 24) dot(g, 20, 130, 13, K.cy, 1 - ss(f, 14, 24)); if (f > 100) {rr(g, -186, -272, 372, 208, 10); g.strokeStyle = rgba(K.red, .5 + .5 * Math.sin(f * .6)); g.lineWidth = 7; g.stroke();}
  } else {
    // The same code meets two versions.
    const src: P = [1830, 0], in0: P = [1980, 0], lanes = [{y: -265, c: K.lime, v: 'iOS 27.3.1', ok: true}, {y: 265, c: K.red, v: 'iOS 27.2.1', ok: false}];
    const q = pop(f, 112); g.save(); g.translate(src[0], src[1]); g.scale(q, q); glass(g, -160, -78, 320, 156, 30, K.red, 1, .95); text(g, '</>', 0, -14, 62, K.red, 1, 800); text(g, 'hidden code', 0, 44, 32, K.wh); g.restore();
    lanes.forEach((l, k) => {
      const E: P = [2510, l.y], GT: P = [2860, l.y], D: P = [3330, l.y], a = pop(f, 126 + k * 5), r1 = curve(in0, [E[0] - 180, l.y]), r2: P[] = [[E[0] + 180, l.y], [GT[0] - 30, l.y]], r3: P[] = [[GT[0] + 30, l.y], [D[0] - 170, l.y]]; if (a <= 0) return;
      path(g, r1, 0, ss(f, 130, 146), K.red, 4, .8); path(g, r2, 0, ss(f, 140, 150), l.ok ? K.mu : K.red, 4, .6); path(g, r3, 0, ss(f, 146, 156), K.mu, 3, .35);
      g.save(); g.translate(E[0], l.y); g.scale(a, a); glass(g, -180, -100, 360, 200, 34, l.ok ? K.cy : K.vi, 1, .95); text(g, 'Safari', 0, -30, 46, K.wh, 1, 800); text(g, l.v, 0, 34, 40, l.c, 1, 800); g.restore();
      const open = l.ok ? 0 : ss(f, 196, 206); gate(g, GT[0], l.y, l.ok ? K.lime : open > .2 ? K.red : K.cy, 1 - open, ss(f, 138, 150)); text(g, l.ok ? 'fixed' : open > .5 ? 'open' : 'weak', GT[0], l.y - 190, 40, l.ok ? K.lime : K.red, ss(f, 148, 158), 800);
      cookie(g, D[0], l.y, pop(f, 142 + k * 4) * 1.1, K.lime); if (!l.ok) {const t = io(f, 228, 272), back: P[] = [[D[0], l.y + 48], [D[0], 420], [src[0], 420], [src[0], 205]], e = along(back, t); path(g, back, 0, t, K.red, 4, .8); cookie(g, e[0], e[1], 1.05, K.red, ss(f, 224, 230) * (.5 + .14 * Math.sin(f * .5))); text(g, 'trying to copy it', 2560, 472, 38, K.red, ss(f, 250, 262), 800);}
      const shots = l.ok ? [156, 168, 180, 192, 204, 216, 228, 240, 252, 264, 276, 288] : [156, 168, 180]; shots.forEach(h => {const u = (f - h) / 14; comet(g, r1, cl(u), K.red, 11); comet(g, r2, cl(u - 1), K.red, 11); ring(g, GT[0] - 34, l.y, (f - h - 28) / 16, l.ok ? K.lime : K.red, 110);});
      if (!l.ok && f > 200) for (let n = 0; n < 6; n++) {const u = ((f - 200) * .03 + n / 6) % 1; comet(g, r2, u, K.red, 9); if (f > 206) comet(g, r3, cl((f - 206) * .04) < 1 && n ? 0 : u, K.red, 9);} if (!l.ok) ring(g, D[0], l.y, (f - 226) / 24, K.red, 230);
    });
  }
  bloom(g, tmp, .3); if (dive > 0) {g.fillStyle = rgba(K.red, dive * .12); g.fillRect(0, 0, W, H); g.fillStyle = `rgba(4,5,18,${ss(f, 116, 123) * (1 - ss(f, 124, 134))})`; g.fillRect(0, 0, W, H);}
  kinetic(g, 'One tap', W / 2, 1000, 70, f, 6, 40, {1: K.cy}); kinetic(g, 'Two senders. You asked for one.', W / 2, 1000, 64, f, 66, 106, {0: K.red, 1: K.red}); kinetic(g, 'Same code. Different version.', W / 2, 1000, 64, f, 150, 218, {3: K.lime}); kinetic(g, 'Would your phone stop it?', W / 2, 1000, 70, f, 236, 999, {3: K.lime});
}
void H;
