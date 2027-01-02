import {AM, camera, card, chip, cl, comet, curve, dot, flat, flow, G, gate, geo, io, K, lab, mesh, mini, mix, mk, P, path, plate, pop, rgba, ring, rnd, rr, ss, text, world} from './kit';
import {scene} from './Stage';
const R = K.red, L = K.lime, C = K.cy, V = K.vi;
/** 178 organisations on an even disc, and websites on the map. */
const SITES = Array.from({length: 178}, (_, i) => {const r = Math.sqrt((i + 9) / 187), a = i * 2.39996; return [r * 820 * Math.cos(a), r * 395 * Math.sin(a), r] as const;});
const WEB = ([[-118, 38], [-100, 42], [-88, 33], [-75, 42], [-99, 21], [-58, -18], [-47, -15], [-64, -34], [-3, 41], [2, 49], [11, 51], [19, 50], [25, 44], [32, 58], [15, 62], [5, 32], [30, 28], [8, 9], [37, -1], [25, -28], [45, 25], [55, 55], [73, 62], [77, 20], [80, 28], [102, 16], [105, 35], [115, 30], [121, 45], [138, 37], [135, -25], [147, -33], [90, 60], [120, 62], [-110, 55], [-80, 50]] as P[]).map(([a, b]) => geo(a, b));
const BAD = [9, 3, 25];

/** SHOT11. Few websites today; one shared supplier reaches many at once. */
export const Shot11GeneratedScene = scene('SHOT11', ({say}) => {
  const far = say('So far, the kit'), small = say('a small number of websites'), dan = say('The bigger danger is delivery'), mod = say('A modern web page'), rare = say('rarely one program'), oth = say('scripts from other companies'), st = say('for statistics'), ad = say('for advertising'), ex = say('for experiments'), same = say('the same trust as the page');
  const nov = say('In November'), comp = say('compromised one supplier'), day = say('In a single day'), org = say('one hundred and seventy eight organizations'), old = say('older iPhone attack kits'), mon = say('In the same month'), est = say('one in three iPhones'), upd = say('Many have been updated since'), put = say('But put those two facts'), sup = say('One trusted supplier'), mil = say('millions of phones'), why = say('That is why'), raised = say('raised the alarm'), before = say('before the attack was finished');
  return {
    enter: [960, 470],
    views: [
      {from: 0, draw: (g, f) => {
        camera(g, f, [[0, 960, 490, 1.12], [far, 960, 490, 1, 50], [dan - 6, 1040, 440, 1.16, 60]]); world(g, f, .9, [[WEB[9][0], WEB[9][1], small, R], [960, 300, 10, C]]);
        WEB.forEach(([x, y], i) => {const k = pop(f, 10 + i * 1.6), bad = BAD.indexOf(i), on = bad >= 0 && f > small + bad * 9, c = on ? R : C; if (k <= 0) return; const j = (i * 7 + 5) % WEB.length, p = curve([x, y], WEB[j]); if (i % 3 === 0) {path(g, p, 0, ss(f, 30 + i, 60 + i), C, 2, .25); comet(g, p, (f * .012 + rnd(i)) % 1, C, 6);} rr(g, x - 19, y - 14, 38, 28, 6); g.fillStyle = '#0E1638'; g.fill(); g.strokeStyle = c; g.lineWidth = on ? 5 : 3; g.stroke(); if (on) {g.fillStyle = rgba(R, .5); g.fill(); ring(g, x, y, ((f - small - bad * 9) % 40) / 40, R, 90);}});
      }},
      {from: mod, at: [1005, 290], draw: (g, f) => {
        const o = io(f, rare - 4, rare + 36), S = mk(mix(960, 600, o), mix(470, 185, o), mix(1.08, .9, o), 182 * o, -.42 * Math.min(1, o * 2 + .0), mix(.0, 1.14, o)), h = [0, st, ad, ex], tr = f > same - 6; camera(g, f, [[mod, 960, 490, 1], [oth - 10, 1000, 495, 1.04, 50], [nov - 30, 960, 510, 1.05, 30]]); mesh(g, f, .6);
        const N = [['The page', C], ['Statistics', V], ['Advertising', V], ['Experiments', tr ? AM : V]] as const;
        for (let k = 3; k >= 0; k--) {if (k && o <= 0) continue; S.on(g, k); plate(g, 780, 480, N[k][1], k ? o : 1); if (!k) {const q = g.createLinearGradient(-350, 0, 350, 0); q.addColorStop(0, '#4338A0'); q.addColorStop(1, '#E0588C'); rr(g, -350, -200, 430, 230, 20); g.fillStyle = q; g.fill(); for (let i = 0; i < 4; i++) {rr(g, 110, -195 + i * 58, 240 - i % 2 * 70, 28, 14); g.fillStyle = rgba(C, .35); g.fill(); rr(g, -350 + i * 180, 70, 160, 120, 16); g.fillStyle = rgba([C, V, L, AM][i], .35); g.fill();}} else for (let i = 0; i < 5; i++) {const live = .3 + .3 * Math.max(0, Math.sin(f * .15 - i - k)); rr(g, -330, -180 + i * 78, [460, 360, 520, 300, 420][(i + k) % 5], 32, 16); g.fillStyle = rgba(N[k][1], live * o); g.fill();}}
        flat(g); if (o > .5) N.forEach(([n, c], k) => {const q = S.at(380, 150, k); lab(g, n, q, 1120, f, k ? h[k] - 4 : rare + 20, c, k === 0 || (k === 3 && tr) || f < same); if (k) chip(g, 'another company', 1480, q[1], V, pop(f, Math.max(h[k] + 6, oth + k * 6)), 30, 'left');});
        if (tr) {const p = [3, 2, 1, 0].map(k => S.at(-20, 0, k)) as P[]; path(g, p, 0, ss(f, same - 6, same + 30), AM, 8); flow(g, p, f, same + 26, AM, 4, .03, 11); ring(g, p[3][0], p[3][1], (f - same - 30) / 24, AM, 260); chip(g, 'same access as the page', 1420, 815, AM, pop(f, same + 10), 36);}
      }},
      {from: nov, draw: (g, f) => {
        const go = comp + 14, reach = io(f, day - 10, org + 30) * 1.05; camera(g, f, [[nov, 960, 470, 1.9], [comp + 26, 960, 490, 1, 60]]); const cx = 960, cy = 470; let n = 0;
        SITES.forEach(([x, y, r], i) => {const a = ss(f, nov + r * 50, nov + 14 + r * 50), red = f > go && r < reach, p: P[] = [[cx, cy], [cx + x, cy + y]]; if (red) n++; if (!a) return; g.strokeStyle = rgba(red ? R : C, .3 * a); g.lineWidth = 2; g.beginPath(); g.moveTo(cx, cy); g.lineTo(cx + x, cy + y); g.stroke(); if (i % 7 === 0) comet(g, p, (f * .03 + rnd(i)) % 1, red ? R : C, 6); const z = 34 + 10 * rnd(i); rr(g, cx + x - z * .65, cy + y - z / 2, z * 1.3, z, 7); g.fillStyle = '#0E1638'; g.fill(); g.strokeStyle = rgba(red ? R : C, a); g.lineWidth = 4; g.stroke(); if (red) {g.fillStyle = rgba(R, .5); g.fill();}});
        for (const d of [0, 14, 28]) ring(g, cx, cy, (f - go - d) / 44, R, 820); card(g, cx, cy, 350, 150, 'One supplier', f > comp + 6 ? R : C, 1 + .05 * Math.sin(Math.PI * cl((f - comp) / 20)), '', 50); ring(g, cx, cy, (f - comp - 4) / 26, R, 300);
        const t = ss(f, day, day + 14); if (t > 0) {g.globalAlpha = t; rr(g, 1380, 660, 440, 240, 40); g.fillStyle = 'rgba(5,7,26,.95)'; g.fill(); g.strokeStyle = R; g.lineWidth = 5; g.stroke(); text(g, String(n), 1600, 750, 140, K.wh, 1, 800); text(g, 'organisations', 1600, 850, 42, R, 1, 800); g.globalAlpha = 1;} chip(g, 'older iPhone attack kits', 400, 850, AM, pop(f, old), 40); void V;
      }},
      {from: mon, draw: (g, f) => {
        const wide = io(f, est + 60, est + 100), gr = f > upd; camera(g, f, [[mon, 960, 490, 1.08], [mon + 4, 960, 490, 1, 50]]); mesh(g, f, .6); const u = ss(f, est, est + 14);
        for (let r = 0; r < 4; r++) for (let c = 0; c < 12; c++) {const big = r === 1 && c >= 4 && c < 7, bi = c - 4, tx = 180 + c * 142, ty = 170 + r * 205, hot = (c + r) % 3 === 2, fixed = hot && gr && rnd(c * 5 + r * 17) > .42 && f > upd + 6 + ((c * 3 + r * 5) % 9) * 5; const col = fixed ? L : hot && u > .5 ? R : C; if (big) {const X = mix(520 + bi * 440, tx, wide), Y = mix(450, ty, wide), h = mix(600, 165, wide); mini(g, X, Y, h, col, Math.min(1, pop(f, mon + 4 + bi * 7))); if (hot && u > 0 && wide < .2) {ring(g, X, Y, (f - est) / 26, R, 380); text(g, '27.0 to 27.2.1', X, Y + 50, 38, K.wh, u * (1 - wide * 5), 800);}} else if (wide > 0) mini(g, tx, ty, 165, col, wide * (hot || !gr ? 1 : .5)); if (fixed) ring(g, tx, ty, (f - upd - 6 - ((c * 3 + r * 5) % 9) * 5) / 20, L, 120);}
      }},
      {from: put, draw: (g, f) => {
        const ice = ss(f, raised, raised + 16); camera(g, f, [[put, 960, 490, 1.1], [put + 4, 960, 490, 1, 40], [raised - 6, 1000, 485, 1.03, 40]]); mesh(g, f, .6, ice > .5 ? '#3A3560' : K.line); const s: P = [290, 470], run = ss(f, sup, sup + 30), sl = f < raised ? f : raised + (f - raised) * .12;
        for (let b = 0; b < 4; b++) {const m: P = [830, 155 + b * 210], p = curve([465, 470], [m[0] - 120, m[1]]); path(g, p, 0, ss(f, put + 2, put + 18), run > .5 ? R : C, 6); flow(g, p, sl, sup, R, 3, .03); card(g, m[0], m[1], 240, 110, 'Website', run > .9 ? R : C, pop(f, put - 2 + b * 3), '', 42);
          const gx = 1085, w: P[] = [[m[0] + 122, m[1]], [gx - 20, m[1]]]; path(g, w, 0, ss(f, mil - 10, mil + 6), R, 5); flow(g, w, sl, mil, R, 2, .05, 8); for (let i = 0; i < 6; i++) {const x = 1230 + i * 118, k = pop(f, mil - 8 + i * 3 + b * 2); path(g, [[gx + 20, m[1]], [x - 38, m[1]]], 0, ss(f, mil, mil + 20), K.mu, 2, .3); mini(g, x, m[1], 155, (i + b) % 3 === 0 ? V : C, cl(k));}}
        gate(g, 1085, 260, AM, 1, ice); gate(g, 1085, 680, AM, 1, ice); if (ice > 0) {g.save(); g.translate(1085, 470); const k = pop(f, raised) * (1 + .05 * Math.sin(f * .3)); g.scale(k, k); g.beginPath(); g.moveTo(0, -80); g.lineTo(88, 72); g.lineTo(-88, 72); g.closePath(); g.lineJoin = 'round'; g.fillStyle = '#1A1230'; g.fill(); g.strokeStyle = AM; g.lineWidth = 11; g.stroke(); text(g, '!', 0, 22, 92, AM, 1, 800); g.restore(); for (let i = 0; i < 2; i++) ring(g, 1085, 470, ((f - raised + i * 20) % 40) / 40, AM, 300);} card(g, s[0], s[1], 350, 190, 'Supplier', run > .2 ? R : C, 1, 'one script', 54); ring(g, s[0], s[1], (f - sup) / 26, R, 320); void dot; void before; void why;
      }},
    ],
    caps: [
      ['Today: a small number of websites', 54, dan - 8, {2: R, 3: R}], ['The bigger danger is delivery', dan, mod - 8, {4: AM}], ['One page, many parts', rare - 20, oth - 6, {2: C, 3: C}], ['Scripts from other companies', oth, same - 10, {2: V, 3: V}], ['The same trust for all of them', same, nov - 8, {1: AM, 2: AM}],
      ['November: one supplier is hit', comp + 34, day - 6, {2: R, 3: R}], ['One day, 178 organisations', day, mon - 8, {2: R, 3: R}], ['About one in three iPhones', est - 30, upd - 8, {1: R, 2: R, 3: R}], ['Many have been updated since', upd, put - 8, {3: L}], ['Now put both facts together', put, sup - 6, {}], ['One supplier, millions of phones', sup, raised - 24, {2: R, 3: R, 4: R}], ['The alarm came before the attack', raised - 18, 9999, {1: AM, 3: L}],
    ],
  };
});
