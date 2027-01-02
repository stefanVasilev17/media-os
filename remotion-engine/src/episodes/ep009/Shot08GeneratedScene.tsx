import {along, AM, camera, chip, cl, code, comet, cross, curve, flow, G, gate, glass, io, K, mesh, mini, mix, P, page, path, phone, pop, rgba, ring, rnd, rr, shell, ss, text, tick} from './kit';
import {scene} from './Stage';
const R = K.red, L = K.lime, C = K.cy, DAY = (d: number) => 520 + (d - 14) * 80;
/** SHOT08. Two downloads race to one phone. */
export const Shot08GeneratedScene = scene('SHOT08', ({say}) => {
  const fix = say('the fix already existed'), d14 = say('On December fourteenth'), ios = say('in iOS twenty seven point three'), d17 = say('Three days later'), pub = say('became public'), d27 = say('December twenty seventh'), work = say('published a working exploit'), h14 = say('about fourteen hours'), live = say('running on live websites'), lab = say('Not in a laboratory'), vis = say('pages with real visitors');
  const never = say('So this was never'), known = say('The flaw was known'), ready = say('the repair was ready'), race = say('between two downloads'), att = say('The attackers were downloading'), your = say('And your phone still');
  const a = curve([470, 380], [1430, 430]), b1 = curve([470, 740], [930, 740]), b2 = curve([990, 740], [1430, 560]);
  const ruler = (g: G, f: number, back: boolean) => {const p = ss(f, d14 - 10, d14 + 20); path(g, [[DAY(13.4), 120], [DAY(28.6), 120]], 0, back ? 1 : p, K.line, 6); for (let d = 14; d <= 28; d++) {g.fillStyle = rgba(K.mu, .5 * (back ? 1 : ss(p, (d - 14) / 15, (d - 13) / 15))); g.fillRect(DAY(d) - 2, 106, 4, 28);} ([[14, 'Dec 14', L, d14], [17, 'Dec 17', C, d17], [27, 'Dec 27', R, d27]] as const).forEach(([d, t, c, h]) => {const q = pop(f, h); if (q <= 0) return; g.fillStyle = c; g.beginPath(); g.arc(DAY(d), 120, 15 * q, 0, 7); g.fill(); ring(g, DAY(d), 120, (f - h) / 24, c, 130); text(g, t, DAY(d), 62, 46, c, cl(q), 800);}); if (f > d14) {const now = f < d17 ? 14 : f < d27 ? mix(14, 17, io(f, d17 - 20, d17)) : mix(17, 27, io(f, d27 - 30, d27)) + .58 * ss(f, h14, h14 + 40); g.fillStyle = rgba(K.wh, .9); g.beginPath(); g.moveTo(DAY(now), 142); g.lineTo(DAY(now) - 14, 166); g.lineTo(DAY(now) + 14, 166); g.fill();}};
  const map = (g: G, f: number, back: boolean) => {
    const u = back ? 1 : io(f, h14, live + 6), red = back ? 1 : pop(f, d27 + 2);
    path(g, a, 0, red > 0 ? 1 : 0, K.line, 8); path(g, b1, 0, ss(f, fix, fix + 20), K.line, 8); path(g, b2, 0, ss(f, fix + 10, fix + 30), K.line, 8, .7); path(g, b1, 0, back ? 1 : io(f, ios, ios + 40), L, 9); flow(g, b1, f, back ? 0 : ios + 30, L, 3, .025);
    path(g, a, 0, u, R, 9); if (u > 0 && u < 1) comet(g, a, u, R, 20); if (u >= 1) flow(g, a, f, 0, R, 4, .03, 11);
    const box = (x: number, y: number, c: string, t: string, s: string, k: number) => {if (k <= 0) return; g.save(); g.translate(x, y); g.scale(k, k); glass(g, -185, -90, 370, 180, 36, c, 1, .95); text(g, t, 0, -22, 54, K.wh, 1, 800); text(g, s, 0, 38, 38, c, 1, 800); g.restore();};
    box(285, 740, L, 'The fix', f > ios || back ? 'iOS 27.3' : 'ready', back ? 1 : pop(f, fix - 2)); if (!back) code(g, 285, 370, 420, 270, R, {seed: 4 + Math.floor(f / 14), rows: 5, title: 'the attack', hot: {[Math.floor(f / 14) % 5]: R}, a: 1 - ss(f, d14 - 14, d14)}); box(285, 380, R, 'Exploit', 'public', red); const wait = back ? 1 : ss(f, ios + 34, ios + 48); gate(g, 960, 740, AM, 1, back ? 1 : ss(f, fix + 6, fix + 20)); text(g, 'waiting for you', 1005, 850, 42, AM, wait, 800, 'left'); ring(g, 930, 740, back ? ((f - ready) % 32) / 32 : 0, L, f > ready ? 120 : 1);
    phone(g, 1620, 535, .84, f, u >= 1 ? R : C);
  };
  return {
    enter: [1120, 480],
    views: [
      {from: 0, draw: (g, f) => {
        camera(g, f, [[0, 285, 400, 1.7], [fix - 14, 480, 560, 1.25, 34], [d14 - 10, 930, 495, 1, 40], [ios, 940, 520, 1.04, 40], [d17 - 10, 950, 495, 1.02, 30], [d27 - 14, 960, 495, 1, 40], [h14, 960, 505, 1.02, 60]]); mesh(g, f, .7); ruler(g, f, false); map(g, f, false);
        const q = pop(f, d17) * (1 - ss(f, d27 - 14, d27 - 2)); if (q > 0) {code(g, 880, 405, 540, 330, C, {seed: 21, rows: 6, title: 'WebKit, public code', a: cl(q), hot: {3: L}}); for (let i = 0; i < 7; i++) {const t = pop(f, pub + i * 4), x = 880 + 330 * Math.cos(i * .9 + f * .012), y = 405 + 215 * Math.sin(i * .9 + f * .012); if (t <= 0) continue; g.globalAlpha = cl(t) * cl(q); g.fillStyle = [C, K.vi, AM][i % 3]; g.beginPath(); g.moveTo(x, y); g.lineTo(x + 26, y + 11); g.lineTo(x + 13, y + 15); g.lineTo(x + 8, y + 28); g.closePath(); g.fill(); g.globalAlpha = 1;}}
        ring(g, 285, 740, (f - fix) / 26, L, 320); ring(g, 285, 380, (f - work) / 26, R, 320); const c = ss(f, h14 - 4, h14 + 8); if (c) {text(g, String(Math.round(io(f, h14, live + 6) * 14)), 940, 270, 190, K.wh, c, 800, 'right'); text(g, 'hours', 970, 300, 64, R, c, 800, 'left');}
      }},
      {from: lab - 8, at: [1620, 535], draw: (g, f) => {
        camera(g, f, [[lab - 8, 960, 500, 1.08], [lab, 960, 490, 1, 60]]); mesh(g, f, .7);
        [[420, 270], [960, 270], [1500, 270]].forEach(([x, y], i) => {const h = lab + i * 7, q = Math.min(1.05, pop(f, h)), on = f > h + 22, c = on ? R : C; if (q <= 0) return; g.save(); g.translate(x, y); g.scale(q, q); glass(g, -210, -150, 420, 300, 30, c, 1, .95); g.save(); rr(g, -195, -100, 390, 200, 12); g.clip(); g.translate(0, 165); page(g, f + i * 90, 1); g.restore(); g.fillStyle = rgba(K.mu, .4); for (let k = 0; k < 3; k++) {g.beginPath(); g.arc(-180 + k * 22, -126, 6, 0, 7); g.fill();} text(g, 'live website', 30, -125, 28, K.wh, 1, 700); g.restore(); if (on) ring(g, x, y, (f - h - 22) / 24, R, 260);
          for (let k = 0; k < 5; k++) {const vx = x - 180 + k * 90, vy = 720 + (k % 2) * 60, t = pop(f, lab + 26 + k * 4 + i * 5), p = curve([x, y + 155], [vx, vy - 75], true); if (t <= 0) continue; path(g, p, 0, ss(f, lab + 32 + k * 4, lab + 50 + k * 4), c, 3, .6); comet(g, p, ((f * .03 + rnd(i * 5 + k)) % 1), on ? R : C, 7); mini(g, vx, vy, 130, C, cl(t));}}); for (let i = 0; i < 2; i++) path(g, [[630 + i * 540, 270], [750 + i * 540, 270]], 0, ss(f, lab + 20 + i * 8, lab + 34 + i * 8), R, 5);
        void shell; void cross; void along; void tick;
      }},
      {from: never, draw: (g, f) => {
        camera(g, f, [[never, 960, 505, 1.1], [never + 4, 960, 495, 1, 40], [ready - 10, 930, 510, 1.03, 34], [race - 10, 960, 500, 1.01, 36]]); mesh(g, f, .7); ruler(g, f, true); map(g, f, true); chip(g, 'known since Dec 17', 850, 300, C, pop(f, known) * (1 - ss(f, race - 14, race - 4)), 38);
      }},
      {from: race - 4, at: [1620, 535], draw: (g, f) => {
        // The race itself: two tracks, one file arrives, the other one waits for a tap
        camera(g, f, [[race - 4, 960, 490, 1.1], [race + 6, 960, 490, 1, 40], [att, 985, 480, 1.03, 50], [your, 965, 505, 1.02, 50]]); mesh(g, f, .6); const go = io(f, att - 2, att + 44), won = go >= 1, X0 = 160, X1 = 1390;
        ([[290, R, 'The attackers', 'exploit', go], [660, L, 'You', 'iOS 27.3', .035 + .012 * Math.sin(f * .16)]] as const).forEach(([y, c, who, file, v], i) => {const k = Math.min(1, pop(f, race - 2 + i * 8)), hot = i ? f > your : f > att - 2, sp = i ? 0 : ss(go, .02, .2) * (1 - ss(go, .85, 1)); if (k <= 0) return; g.save(); g.translate(0, y); g.scale(1, k);
          rr(g, X0, -62, X1 - X0, 124, 30); g.fillStyle = '#0B1234'; g.fill(); g.strokeStyle = rgba(c, hot ? .9 : .4); g.lineWidth = 4; g.stroke(); g.save(); rr(g, X0, -62, X1 - X0, 124, 30); g.clip(); const hx = X0 + 130 + (X1 - X0 - 260) * v, q = g.createLinearGradient(X0, 0, hx, 0); q.addColorStop(0, rgba(c, .1)); q.addColorStop(1, rgba(c, .5)); g.fillStyle = q; g.fillRect(X0, -62, hx - X0, 124);
          for (let n = 0; n < 22; n++) {const x = X0 + ((n * 61 + f * (i ? 1.2 : 2 + 16 * sp)) % (X1 - X0)); g.fillStyle = rgba(c, i ? .14 : .16 + .4 * sp); g.fillRect(x, -50 + (n * 37) % 100, 24 + 110 * sp, 3);} g.restore();
          glass(g, hx - 118, -48, 236, 96, 24, c, 1, .98); text(g, file, hx, 2, 42, K.wh, 1, 800); text(g, who, X0 + 6, -104, 50, c, 1, 800, 'left'); text(g, i ? (hot ? 'waiting for your tap' : 'ready') : Math.round(v * 100) + '%', X1 - 6, -104, i ? 42 : 58, i ? AM : K.wh, i || hot ? 1 : .4, 800, 'right'); g.restore();
          if (i && hot) ring(g, hx, y, ((f - your) % 34) / 34, L, 190); const r = curve([X1 + 6, y], [1478, mix(y, 475, .45)]); path(g, r, 0, 1, K.line, 6); if (!i && won) {path(g, r, 0, 1, R, 7); flow(g, r, f, 0, R, 2, .05, 9);}});
        phone(g, 1660, 475, .9, f, won ? R : C); ring(g, 1660, 475, (f - att - 46) / 28, R, 460); for (let i = 0; i < 2; i++) ring(g, 1660, 475, won ? ((f - att + i * 24) % 48) / 48 : 0, R, 320); void chip;
      }},
    ],
    caps: [
      ['The fix already existed', fix, d14 - 6, {1: L}], ['Released first', d14 + 6, d17 - 8, {0: L}], ['Then the code change became public', pub - 30, d27 - 14, {5: C}], ['Then a working exploit', work - 6, h14 - 6, {3: R}], ['About 14 hours later: live', h14 + 4, lab - 10, {1: R, 2: R}], ['On pages with real visitors', vis - 14, never - 8, {3: R, 4: R}],
      ['Not an unknown flaw', never + 4, ready - 8, {2: AM}], ['The repair was ready', ready, race - 10, {1: L}], ['A race between two downloads', race, att - 6, {3: C, 4: C}], ['The attackers downloaded first', att, your - 6, {1: R}], ['Your phone still had to', your, 9999, {0: L, 1: L}],
    ],
  };
});
