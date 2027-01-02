import {AM, along, band, card, chip, cl, code, comet, cookie, cross, curve, camera, dot, flat, flow, G, io, K, lab, mesh, mix, mk, NAMES, P, page, path, phone, pop, rgba, ring, rr, server, shell, snap, ss, stack, tap, text, tick, HOLE} from './kit';
import {scene} from './Stage';
const R = K.red, L = K.lime, C = K.cy; void band;

/** The phone stack every open-phone view of the film uses. */
export const PHONE = (o: number) => mk(mix(960, 900, o), mix(470, 215, o), mix(1, .9, o), 208 * o, -.5 * o, 1.2 * o);

/** SHOT01. One tap, two senders: follow the request, find the second sender, open the phone. */
export const Shot01GeneratedScene = scene('SHOT01', ({say, end}) => {
  const open = say('open a website') + 6, loads = say('page loads'), plays = say('video plays'), fine = say('Nothing looks wrong'), behind = say('behind the page'), hidden = say('hidden code'), copy = say('trying to copy'), one = say('the one thing');
  const noDl = say('You did not download'), dl = say('download anything'), noOk = say('You did not approve'), ok = say('approve anything'), only = say('You only opened a page');
  const dec = say('In the last days'), hour = say('almost hour by hour'), unf = say('It is unfinished'), real = say('they have not seen', 22), but = say('But it targets'), miss = say('missing one update'), so = say('So how does'), reach = say('reach through the glass'), stop = say('would your phone');
  const PH: P = [1250, 470], W1: P = [380, 250], X1: P = [380, 690], IN: P = [1070, 420], req = curve([1070, 360], [520, 230]), res = curve([520, 280], IN), bad = curve([520, 690], [1070, 560]), ck: P = [1655, 440];
  return {
    views: [
      {from: 0, draw: (g, f) => {
        camera(g, f, [[0, 1250, 560, 1.5], [open + 4, 900, 480, 1, 40], [plays - 6, 1160, 515, 1.1, 30], [behind - 14, 960, 500, 1, 30], [copy - 4, 1330, 515, 1.1, 34]]);
        mesh(g, f, ss(f, open, open + 40)); const load = cl((f - open - 8) / (loads + 22 - open)) , red = ss(f, hidden - 4, hidden + 14);
        path(g, req, 0, ss(f, open + 2, open + 26), C, 4, .6); path(g, res, 0, ss(f, open + 24, open + 44), C, 5, .8); comet(g, req, cl((f - open - 4) / 26), C, 13);
        for (let n = 0; n < 6; n++) comet(g, res, cl((f - open - 30 - n * 6) / 24), C, 11); flow(g, res, f, loads + 20, C, 3, .02, 8);
        server(g, W1[0], W1[1], C, f, pop(f, open + 10)); text(g, 'The website', W1[0], W1[1] + 155, 40, K.wh, ss(f, open + 18, open + 28) * (1 - ss(f, plays - 6, plays + 8) * (1 - ss(f, behind - 6, behind + 12))) * (1 - ss(f, copy - 4, copy + 12)));
        if (f > behind - 6) {path(g, bad, 0, ss(f, behind + 4, behind + 30), R, 6); flow(g, bad, f, behind + 22, R, 5, .03, 10); server(g, X1[0], X1[1], R, f, pop(f, behind - 4)); text(g, 'Someone else', X1[0], X1[1] + 155, 40, R, ss(f, behind + 4, behind + 14) * (1 - ss(f, copy - 4, copy + 12))); const e = along(bad, .46); chip(g, 'hidden code', e[0], e[1] - 66, R, pop(f, hidden), 38);}
        g.save(); g.translate(PH[0], PH[1]); g.scale(.96, .96); page(g, f < plays ? 0 : f - plays, load); shell(g, red > .5 ? R : C, 1, 6);
        if (load < .4) {const a = 1 - ss(load, .2, .4); g.globalAlpha = a; rr(g, -165, -250, 330, 190, 18); g.fillStyle = '#26336B'; g.fill(); text(g, 'Sunset over the coast', 0, -85, 27, K.wh, 1, 750); g.fillStyle = '#4B5FB0'; g.beginPath(); g.moveTo(-26, -198); g.lineTo(34, -165); g.lineTo(-26, -132); g.fill(); for (let i = 0; i < 4; i++) {rr(g, -165, -30 + i * 84, 330, 66, 14); g.fillStyle = '#1B2550'; g.fill();} g.globalAlpha = 1;}
        else if (f < plays + 12) {const a = ss(load, .7, .95) * (1 - ss(f, plays, plays + 10)); g.fillStyle = rgba('#05071A', .6 * a); g.beginPath(); g.arc(0, -165, 52, 0, 7); g.fill(); g.fillStyle = rgba(K.wh, a); g.beginPath(); g.moveTo(-15, -192); g.lineTo(31, -165); g.lineTo(-15, -138); g.fill();}
        if (red > 0) {rr(g, -186, -272, 372, 208, 10); g.strokeStyle = rgba(R, red * (.6 + .4 * Math.sin(f * .4))); g.lineWidth = 7; g.stroke();} g.restore();
        tap(g, 1250, 318, f, open); ring(g, PH[0], PH[1] - 158, (f - plays) / 26, K.wh, 190); if (f > fine - 2 && f < behind + 20) {g.globalAlpha = 1 - ss(f, behind, behind + 16); dot(g, PH[0] + 275, 470, 4, L, 0); g.strokeStyle = L; g.lineWidth = 6; g.beginPath(); g.arc(PH[0] + 285, 470, 46, -1.57, -1.57 + 6.283 * ss(f, fine, fine + 12)); g.stroke(); tick(g, PH[0] + 285, 470, 1.15, L, ss(f, fine + 8, fine + 18)); g.globalAlpha = 1;}
        const cp = pop(f, copy); if (cp > 0) {path(g, [[1450, 440], [1510, 440]], 0, ss(f, copy, copy + 8), L, 4); cookie(g, ck[0], ck[1], cp * .95, L); const t = ss(f, one, one + 30), w = Math.sin((f - one) * .09) * 16; if (t > 0) {cookie(g, ck[0] + 6 + w * .5, ck[1] + 150 * t, .95, R, .55 + .15 * Math.sin(f * .5)); text(g, 'trying to copy it', ck[0], ck[1] + 232, 36, R, ss(f, one + 12, one + 26), 800);}}
      }},
      {from: noDl, at: [1250, 470], draw: (g, f) => {
        camera(g, f, [[noDl, 960, 515, 1.05], [only - 8, 960, 505, .97, 26]]); mesh(g, f); const off = io(f, only - 6, only + 18), two = ss(f, only + 4, only + 34), a = curve([380, 300], [770, 360]), b = curve([1540, 660], [1150, 560]);
        if (two > 0) {path(g, a, 0, two, C, 6); path(g, b, 0, two, R, 6); flow(g, a, f, only + 22, C, 4, .03, 11); flow(g, b, f, only + 22, R, 4, .03, 11); server(g, 290, 300, C, f, pop(f, only + 2)); server(g, 1630, 660, R, f, pop(f, only + 8)); text(g, 'what you asked for', 310, 460, 38, C, ss(f, only + 16, only + 28), 800); text(g, 'what came with it', 1630, 820, 38, R, ss(f, only + 22, only + 34), 800);}
        phone(g, 960, 470, 1, f, two > .6 ? R : C);
        ([['Download', 'a file', 440, noDl, dl], ['Allow', 'access', 1480, noOk, ok]] as const).forEach(([t, s, x, h, k], i) => {const q = pop(f, h); if (q > 0 && off < 1) {const X = x + (i ? 1 : -1) * 700 * off; card(g, X, 440, 420, 230, t, f > k + 8 ? '#56659B' : AM, q, s, 58); cross(g, X + 205, 325, 1.9, R, ss(f, k + 6, k + 18)); ring(g, X, 440, (f - k - 6) / 22, R, 240);}});
        tap(g, 960, 318, f, only + 10);
      }},
      {from: dec, draw: (g, f) => {
        camera(g, f, [[dec, 960, 470, 1.12], [dec + 6, 960, 490, 1, 40], [real - 20, 1330, 500, 1.04, 34]]); mesh(g, f, .8);
        const step = f < hour ? 27 : 13, n = Math.floor((Math.min(f, hour) - dec) / 27) + Math.max(0, Math.floor((f - hour) / 13)), since = f < hour ? (f - dec) % 27 : (f - hour) % 13; void step; const g0 = ss(f, unf, unf + 12);
        for (let i = 7; i >= 0; i--) {const id = n - i, u = i + cl(since / 9) - 1; if (id < 0 || u < 0) continue; const X = 1560 - u * 235; snap(g, X, 815, 205, 140, R, id + 3, ss(u, 0, .4) * ss(X, 120, 300));}
        code(g, 960, 400, 900, 560, R, {seed: n + 4, rows: 10, title: 'the kit', hot: {[(n * 3) % 10]: R}, gaps: g0 > .5 ? [2, 5, 8] : [], a: 1});
        const fl = cl(1 - since / 9); g.strokeStyle = rgba(K.wh, .35 + .65 * fl); g.lineWidth = 6; const d = 26 - 14 * fl; for (const [sx, sy] of [[-1, -1], [1, -1], [1, 1], [-1, 1]]) {const x = 960 + sx * (450 + d), y = 400 + sy * (280 + d); g.beginPath(); g.moveTo(x - sx * 60, y); g.lineTo(x, y); g.lineTo(x, y - sy * 60); g.stroke();}
        chip(g, 'late December', 300, 130, K.vi, pop(f, dec + 8) * (1 - ss(f, real - 20, real - 8)), 36); chip(g, 'unfinished', 960, 400, AM, pop(f, unf + 4), 54);
        if (f > real - 24) {const p = curve([1420, 470], [1790, 470]), u = .62 * ss(f, real - 10, real + 20); path(g, p, 0, u, R, 6, 1 - .6 * ss(f, real + 20, real + 40)); card(g, 1990, 470, 380, 230, 'A real account', L, pop(f, real - 18), 'not seen stolen', 48, L); ring(g, 1800, 470, (f - real - 16) / 26, L, 220);}
      }},
      {from: but, draw: (g, f) => {
        camera(g, f, [[but, 960, 470, 1.1], [but + 4, 960, 490, 1, 34], [miss + 4, 960, 560, 1.1, 36]]); mesh(g, f, .8);
        ([[560, L, 'iOS 27.3.1', 'updated'], [1360, R, 'iOS 27.2.1', 'not yet']] as const).forEach(([x, c, v, s], i) => {void s; const q = pop(f, but + 2 + i * 5), on = f > miss + i * 6, a = curve([960, 110], [x, 110 + 60]); phone(g, x, 420 + 300 * (1 - q), .74, f, on ? c : C, Math.min(1, q)); if (f > but + 20) {const p: P[] = [[960, 90], [960, 420], [x + (i ? -165 : 165), 420]]; path(g, p, 0, ss(f, but + 20, but + 44), R, 4, .7); flow(g, p, f, but + 34, R, 3, .025, 9); ring(g, x + (i ? -158 : 158), 420, ((f - but - 50) % 26) / 26, i ? R : L, f > but + 50 ? 90 : 1);} void a; card(g, x, 812, 400, 120, v, c, pop(f, miss + i * 6), '', 58);});
      }},
      {from: so, draw: (g, f) => {
        const o = io(f, so + 6, so + 48), S = PHONE(o); camera(g, f, [[so, 960, 490, 1.05], [so + 10, 1010, 500, 1, 40], [stop - 4, 1030, 520, 1.09, 60]]); mesh(g, f, .6);
        const hit0 = reach + 8, hits: [number, number, number, string?][] = Array.from({length: 9}, (_, i) => [HOLE[0] + 30 * Math.sin(i * 2.1), HOLE[1] + 40 * Math.cos(i * 1.7), hit0 + i * 17, R]); stack(g, S, {f, open: o, eng: .2 * ss(f, so + 40, so + 60), hits});
        if (o > .6) {const a = S.at(-60, -60, 0), e = S.at(-20, -60, 1), h = S.at(HOLE[0], HOLE[1], 2), up: P = [h[0], h[1] - 34], p = curve(e, up, true); path(g, [a, e], 0, ss(f, so + 34, so + 50), R, 6); path(g, p, 0, ss(f, so + 48, hit0), R, 6); flow(g, [a, e], f, so + 46, R, 3, .04, 8); hits.forEach(([x, y, h0]) => {const q = S.at(x, y, 2); comet(g, curve(e, q, true), cl((f - h0 + 10) / 10), R, 11); ring(g, q[0], q[1], (f - h0) / 20, C, 130);});
          NAMES.forEach(([n, c], k) => lab(g, n, S.at(206, 345, k), 1420, f, so + 34 + k * 6, c, k === (f < reach ? 1 : 2) || k === 0)); ring(g, a[0], a[1], (f - so - 34) / 24, R, 150);}
      }},
    ],
    caps: [
      ['One tap', 6, loads - 4, {1: C}], ['Everything looks normal', plays + 4, behind - 10, {2: C}], ['Two senders. You asked for one.', hidden - 4, copy - 4, {0: R, 1: R}], ['It wants what keeps you logged in', copy + 2, noDl - 6, {4: L, 5: L, 6: L}],
      ['No download', noDl + 2, noOk - 4, {0: R}], ['No approval', noOk + 2, only - 6, {0: R}], ['One action. Two routes.', only + 4, dec - 6, {2: R, 3: R}],
      ['Watched almost hour by hour', dec + 14, unf - 6, {2: AM, 3: AM, 4: AM}], ['Unfinished, but still moving', unf + 2, real - 8, {0: AM}], ['No stolen account seen so far', real - 2, but - 6, {0: L}],
      ['Same page. Same phone.', but + 6, miss - 6, {}], ['The only difference: one update', miss + 2, so - 6, {3: L, 4: L}], ['How does a page get through?', so + 4, stop - 6, {5: R}], ['Would your phone stop it?', stop, end('stop it') + 999, {3: L}],
    ],
  };
});
