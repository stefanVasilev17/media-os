import {backdrop, bloom, cl, dot, G, H, io, K, kinetic, mix, page, pop, rgba, ring, rnd, shell, ss, text, W} from './kit';
const N = 7200, COOKIE = Array.from({length: 7200}, (_, i) => {for (let k = 0; k < 40; k++) {const r = 225 * Math.sqrt(rnd(i * 3.7 + k * 91 + 11)), a = 6.2832 * rnd(i * 5.3 + k * 57 + 23), x = r * Math.cos(a), y = r * Math.sin(a); if ([[190, -150, 92], [-85, -75, 30], [40, -50, 26], [-40, 60, 32], [85, 75, 30], [-125, 45, 20], [10, 150, 22]].every(([p, q, R]) => Math.hypot(x - p, y - q) > R)) return [x, y];} return [0, 0];}), GL = '01{}<>/=;()[]$#x7f'.split('');
let src: Uint8ClampedArray | null = null;
const sample = (x: number, y: number) => {if (!src) {const c = document.createElement('canvas'); c.width = 390; c.height = 800; const g = c.getContext('2d', {willReadFrequently: true})!; g.translate(195, 400); page(g, 60); src = g.getImageData(0, 0, 390, 800).data;} const i = (Math.floor(y) * 390 + Math.floor(x)) * 4; return [src[i], src[i + 1], src[i + 2]];};
/** C. The page is made of code: the camera flies into it and sees what the red lines are looking for. */
export function storm(g: G, f: number, tmp: HTMLCanvasElement) {
  backdrop(g, f, Math.sin(f * .01) * 120, -f * 2); const F = 1150, yaw = .16 * Math.sin(f * .016) * ss(f, 40, 90), cyaw = Math.cos(yaw), syaw = Math.sin(yaw);
  const pr = (x: number, y: number, z: number) => {const X = x * cyaw - z * syaw, Z = x * syaw + z * cyaw + 1150; return Z < 60 ? null : [W / 2 + X * F / Z, H / 2 - 50 + y * F / Z, F / Z];};
  const show = 1 - ss(f, 46, 62); if (show > 0) {g.setTransform(1.04, 0, 0, 1.04, W / 2, H / 2 - 50); g.globalAlpha = show; page(g, f, cl((f - 12) / 24)); g.setTransform(1.04, 0, 0, 1.04, W / 2, H / 2 - 50); g.globalAlpha = show; shell(g, K.cy, 1, 5); g.setTransform(1, 0, 0, 1, 0, 0); g.globalAlpha = 1;}
  ring(g, W / 2 + 30, 640, (f - 8) / 22, K.cy, 190); ring(g, W / 2 + 30, 640, (f - 13) / 22, K.wh, 120); if (f < 24) dot(g, W / 2 + 30, 640, 15, K.cy, 1 - ss(f, 14, 24));
  const goal = ss(f, 96, 180) * (1 - ss(f, 178, 196)); if (goal > 0) dot(g, W / 2, H / 2 - 50, 8 + 26 * goal * goal, K.lime, goal);
  g.globalCompositeOperation = 'lighter'; g.textAlign = 'center'; g.textBaseline = 'middle'; const sp = f * .035, px = W / 2, buckets: [number, number, number, string, string][] = [];
  for (let i = 0; i < N; i++) {
    const u = rnd(i), v = rnd(i + 7e3), w = rnd(i + 2e4), red = i % 3 === 0, hunt = i % 9 === 0, X = u * 390, Y = v * 800, c = sample(X, Y);
    const t1 = io(f, 46 + v * 26, 92 + v * 26), t2 = io(f, 168 + w * 24, 208 + w * 24), t3 = red ? io(f, 222 + w * 14, 262 + w * 14) : 0;
    const a = (X - 195) * 1.04, b = (Y - 400) * 1.04, col = Math.floor(u * 46), an = col / 46 * Math.PI * 2 + sp * .25, R = 330 + 260 * rnd(col + 3) , tz = ((v * 3000 - (hunt ? -1.5 : 1) * (f - 46) * (15 + 9 * rnd(col)) * ss(f, 46, 100)) % 3000 + 3000) % 3000 - 1050;
    let x = mix(a, Math.cos(an) * R, t1), y = mix(b, Math.sin(an) * R * .72, t1), z = mix(0, tz, t1);
    // A cookie: a disc with a bite and chips.
    const [tx, ty] = COOKIE[i], ro = .42 * Math.sin(f * .045), Xc = tx * Math.cos(ro), Zc = tx * Math.sin(ro) + 24 * (rnd(i + 5e4) - .5);
    x = mix(x, Xc + (red ? 420 * t3 : -260 * io(f, 222, 262)), t2); y = mix(y, ty * .95 - 20, t2); z = mix(z, Zc - 120, t2); const p = pr(x, y, z); if (!p || (t2 < .6 && t1 > .3 && p[1] > 930)) continue;
    const s = p[2], al = mix(.95 * ss(f, 44, 60), cl(1.25 - (z + 900) / 2600) * .9, t1) * mix(1, .9, t2) * (red ? mix(1, .62, t3) : 1); if (al < .03) continue;
    const late = mix(t1, 1, t2), rc = (hunt && t2 < .55) || (red && t3 > .05) ? K.red : t2 > .55 ? K.lime : col % 4 === 0 ? K.vi : K.cy, cc = late < .5 ? `rgba(${c[0]},${c[1]},${c[2]},${al})` : rgba(rc, al * (red ? 1 : .8)); buckets.push([p[0], p[1], s, cc, late > .3 && t2 < .6 ? GL[(i + (f >> 3)) % GL.length] : '']);
  }
  for (const [x, y, s, c, t] of buckets) {g.fillStyle = c; if (t) {const z = Math.round(cl(22 * s, 9, 70)); g.font = `700 ${z}px "Manrope Variable"`; g.fillText(t, x, y);} else {const z = cl(6.2 * s, 2, 9); g.fillRect(x - z / 2, y - z / 2, z, z);}}
  g.globalCompositeOperation = 'source-over'; bloom(g, tmp, .28);
  const la = ss(f, 206, 216) * (1 - ss(f, 222, 228)); text(g, 'your session cookie', px, H / 2 + 320, 44, K.lime, la, 800); const lb = ss(f, 254, 266); text(g, 'yours', px - 262, H / 2 + 270, 48, K.lime, lb, 800); text(g, 'trying to copy it', px + 420, H / 2 + 270, 48, K.red, lb, 800);
  kinetic(g, 'Nothing looks wrong', px, 1000, 66, f, 18, 52, {}); kinetic(g, 'Behind the page', px, 1000, 66, f, 78, 124, {2: K.cy}); kinetic(g, 'Hidden code is searching', px, 1000, 66, f, 126, 186, {0: K.red, 1: K.red}); kinetic(g, 'Would your phone stop it?', px, 1000, 70, f, 256, 999, {3: K.lime}); void pop;
}
