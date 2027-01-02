import {AM, band, camera, card, chip, cl, comet, cookie, cross, curve, dot, flow, G, gate, glass, io, K, lock, mesh, mix, P, path, pop, record, rgba, ring, rnd, rr, server, ss, text, tick} from './kit';
import {scene} from './Stage';
const R = K.red, L = K.lime, C = K.cy, V = K.vi, X0 = 960, Y0 = 470, N = 36;
const on = (u: number, r: number): P => [X0 + r * Math.cos(-Math.PI / 2 + u * 2 * Math.PI), Y0 + r * Math.sin(-Math.PI / 2 + u * 2 * Math.PI)];
/** The stage of a concert: beams that sweep over a crowd. */
function stage(g: G, f: number, a: number) {
  g.save(); g.globalAlpha = a; g.beginPath(); g.arc(X0, Y0, 190, 0, 7); g.clip(); for (let i = 0; i < 5; i++) {const t = Math.sin(f * .05 + i * 1.3) * .5; const q = g.createLinearGradient(0, Y0 - 190, 0, Y0 + 130); q.addColorStop(0, rgba(i % 2 ? V : C, .75)); q.addColorStop(1, rgba(i % 2 ? V : C, 0)); g.fillStyle = q; g.beginPath(); const x = X0 - 130 + i * 65; g.moveTo(x - 6, Y0 - 190); g.lineTo(x + 6, Y0 - 190); g.lineTo(x + 50 + t * 190, Y0 + 130); g.lineTo(x - 50 + t * 190, Y0 + 130); g.fill();}
  for (let i = 0; i < 46; i++) {const r = Math.floor(i / 12), x = X0 - 185 + (i % 12) * 33 + (r % 2) * 16, y = Y0 + 78 + r * 30 - 9 * Math.abs(Math.sin(f * .16 + rnd(i) * 6)); g.fillStyle = ['#2A3A86', '#22306F', '#1A2558', '#131C46'][r]; g.beginPath(); g.arc(x, y, 14, 0, 7); g.fill(); g.fillRect(x - 17, y + 12, 34, 60);} g.restore();
}

/** SHOT02. One real check, then a record that is only shown. */
export const Shot02GeneratedScene = scene('SHOT02', ({say, total}) => {
  const not = say('Not your password'), con = say('Think of a concert'), chk = say('checks your ticket'), iden = say('your identity'), get = say('you get a wristband'), ask = say('nobody asks'), wrist = say('only look at your wrist');
  const same = say('Websites work the same way'), pass = say('You enter your password'), cd = say('a code from your phone'), gives = say('the website gives'), sc = say('session cookie'), every = say('Your browser shows it'), req = say('with every request'), tom = say('still logged in tomorrow');
  const but = say('But notice'), who = say('It does not prove who you are'), door = say('somebody was checked at the door');
  return {
    enter: [930, 850],
    views: [
      {from: 0, draw: (g, f) => {
        camera(g, f, [[0, 960, 490, 1], [not - 4, 960, 480, 1.12, 30]]); mesh(g, f, .8); const p = pop(f, 16), dead = ss(f, not + 14, not + 30), c = dead > .5 ? '#56659B' : AM;
        if (p > 0) {g.save(); g.translate(960, 440); g.scale(p, p); glass(g, -430, -130, 860, 260, 50, c, 1, .92); lock(g, -310, 0, 2, c); text(g, 'Password', -200, -48, 42, K.mu, 1, 700, 'left'); for (let i = 0; i < 9; i++) {g.fillStyle = dead > .5 ? '#56659B' : K.wh; g.beginPath(); g.arc(-186 + i * 58, 32, 13 * Math.min(1, pop(f, 24 + i * 3)), 0, 7); g.fill();} g.restore();}
        const k = ss(f, not - 10, not + 4), x = mix(960 + 420 * Math.sin(f * .07), 960, k), y = mix(440 + 160 * Math.cos(f * .1), 440, k), r = mix(150, 250, k), a = ss(f, 14, 26) * (1 - dead); g.strokeStyle = rgba(R, a); g.lineWidth = 6; for (let i = 0; i < 4; i++) {g.beginPath(); g.arc(x, y, r, i * Math.PI / 2 + .25 + f * .02, i * Math.PI / 2 + 1.3 + f * .02); g.stroke();} g.beginPath(); g.moveTo(x - 26, y); g.lineTo(x + 26, y); g.moveTo(x, y - 26); g.lineTo(x, y + 26); g.stroke();
        cross(g, 1310, 440, 3.2, R, ss(f, not + 4, not + 20)); ring(g, 960, 440, (f - not - 4) / 26, R, 420);
      }},
      {from: con, draw: (g, f) => {
        camera(g, f, [[con, 960, 490, 1.05], [chk - 6, 960, 475, 1.04, 26], [ask, 960, 490, 1, 30]]); const turn = ss(f, same - 4, same + 14), ring0 = io(f, con, con + 40), go = io(f, ask, same + 20) * .66, here = on(go, 350);
        g.strokeStyle = K.line; g.lineWidth = 7; g.beginPath(); g.arc(X0, Y0, 350, -Math.PI / 2, -Math.PI / 2 + ring0 * 6.283); g.stroke(); stage(g, f, pop(f, con + 2) * (1 - turn)); if (turn) server(g, X0, Y0, C, f, pop(f, same) * 1.05); text(g, 'the entrance', 960, 72, 34, AM, ss(f, chk - 4, chk + 6) * (1 - ss(f, get - 8, get)), 800);
        for (let i = 1; i < N * .66; i++) if (go * N > i) {const q = on(i / N, 350), t = cl((go * N - i) / 2); dot(g, q[0], q[1], 8, L, t); if (i % 2) tick(g, on(i / N, 300)[0], on(i / N, 300)[1], .55, L, t);}
        const top = on(0, 350), am = pop(f, chk - 2); if (am > 0) {dot(g, top[0], top[1], 20 * Math.min(1.1, am), AM); ring(g, top[0], top[1], (f - chk) / 24, AM, 170);}
        const q = 1 - ss(f, get - 6, get + 10); ([['your ticket', 620, chk], ['your identity', 1300, iden]] as const).forEach(([t, x, h], i) => {const k = pop(f, h); if (k <= 0 || q <= 0) return; const xx = mix(960, x, q), yy = 132; g.globalAlpha = q; path(g, [[xx, yy], [960 + (i ? 30 : -30), yy]], 0, 1, AM, 4, .8); g.globalAlpha = 1; chip(g, t, xx, yy, AM, k * q, 38); tick(g, xx + (i ? 165 : -165), yy, 1, AM, ss(f, h + 8, h + 18) * q);});
        const w = pop(f, get); if (w > 0) {const big = 1 - io(f, ask - 2, ask + 24), x = mix(here[0], 960, big), y = mix(here[1] - 8, 145, big); band(g, x, y, w * mix(.66, 1.35, big), L, 1, .1 * Math.sin(f * .07)); ring(g, 960, 130, (f - get) / 26, L, 260); for (let i = 0; i < 3; i++) ring(g, here[0], here[1], f > wrist ? ((f - wrist + i * 9) % 27) / 27 : 0, L, 80);}
      }},
      {from: pass, draw: (g, f) => {
        camera(g, f, [[pass, 880, 490, 1.06], [gives - 10, 940, 490, 1, 30], [sc - 6, 960, 470, 1.06, 30]]); mesh(g, f, .7);
        const back = ss(f, gives, gives + 20), sv: P = [1560, 440]; glass(g, 130, 160, 600, 580, 40, C, 1, .92); text(g, 'Your browser', 430, 215, 40, K.mu, 1, 700); server(g, sv[0], sv[1], C, f, 1.25); text(g, 'The website', sv[0], 640, 42, K.wh);
        ([['Password', 300], ['Code', 480]] as const).forEach(([t, y], i) => {const h = i ? cd : pass, k = ss(f, h - 2, h + 8), fade = 1 - .65 * back; text(g, t, 190, y - 38, 34, K.mu, k * fade, 700, 'left'); rr(g, 185, y, 490, 78, 18); g.fillStyle = rgba(AM, .1 * k); g.fill(); g.strokeStyle = rgba(AM, k * fade); g.lineWidth = 3; g.stroke(); const n = Math.floor(cl((f - h - 6) / 20) * (i ? 6 : 9)); if (i) text(g, '482 913'.slice(0, n + (n > 2 ? 1 : 0)), 215, y + 40, 46, K.wh, fade, 800, 'left'); else for (let j = 0; j < n; j++) {g.fillStyle = rgba(K.wh, fade); g.beginPath(); g.arc(225 + j * 44, y + 39, 11, 0, 7); g.fill();}
          const p = curve([680, y + 39], [945, 440]); path(g, p, 0, ss(f, h + 22, h + 36), AM, 5, .8 * fade); if (!back) flow(g, p, f, h + 28, AM, 3, .035, 9);});
        const ok = ss(f, cd + 30, cd + 44); gate(g, 980, 440, AM, 1 - ok, 1); text(g, 'checked once', 980, 245, 40, AM, ss(f, cd + 20, cd + 32), 800); path(g, [[1010, 440], [1390, 440]], 0, ok, AM, 5, 1 - .7 * back); if (!back) flow(g, [[1010, 440], [1390, 440]], f, cd + 40, AM, 3, .04, 9);
        const t = io(f, gives + 4, gives + 44), nm = ss(f, sc, sc + 14); if (f > gives) {const x = mix(1390, 430, t), y = mix(540, 650, t) + 60 * Math.sin(Math.PI * t); path(g, curve([1390, 560], [735, 650]), 0, ss(f, gives, gives + 26), L, 6); cookie(g, x, y, mix(.8, 1.35, t) * (1 + .07 * nm * Math.sin(f * .2)), L); text(g, 'session cookie', 430, 795, 46, L, nm, 800); ring(g, 430, 650, (f - gives - 42) / 24, L, 280);}
      }},
      {from: every, draw: (g, f) => {
        camera(g, f, [[every, 960, 490, 1.05], [req, 960, 490, 1, 30]]); const u = io(f, every - 4, tom + 6), lap = io(f, tom, but - 6) * .5, a = u < 1 ? u : lap; g.strokeStyle = K.line; g.lineWidth = 7; g.beginPath(); g.arc(X0, Y0, 350, 0, 7); g.stroke(); server(g, X0, Y0, f > tom ? L : C, f, 1.05); void total;
        for (let i = 0; i < N; i++) {const q = on(i / N, 350), m = on(i / N, 185), k = i ? cl(u * N - i) : 1, c = i ? L : AM; if (k <= 0) continue; path(g, [q, m], 0, k, c, i ? 2 : 5, i ? .35 : .9); dot(g, q[0], q[1], i ? 8 : 19, c, k); comet(g, [q, m], cl((u * N - i) / 3), c, 9, .3); if (u >= 1) comet(g, [q, m], ((f * .03 + rnd(i) * 3) % 3), L, 7, .3);}
        lock(g, 960, 62, .95, AM); text(g, 'once', 1020, 62, 38, AM, 1, 800, 'left'); const h = on(a, 350), o = -Math.PI / 2 + a * 6.283; cookie(g, h[0] + 60 * Math.cos(o), h[1], .72, L); void o;
        chip(g, 'every page you open', 300, 330, L, pop(f, req + 6), 34); chip(g, 'tomorrow', 1640, 330, V, pop(f, tom + 8), 40); text(g, 'still logged in', 1640, 405, 38, L, ss(f, tom + 16, tom + 28), 800);
      }},
      {from: but, draw: (g, f) => {camera(g, f, [[but, 960, 500, .96], [door - 4, 960, 510, 1.1, 50]]); mesh(g, f, .6); record(g, 960, 470, 1.25, L, f, {who: ss(f, who, who + 20), door: pop(f, door)}); cross(g, 1020, 522 + 145, 0, R, 0); ring(g, 1288, 580, (f - door) / 26, AM, 300); void card;}},
    ],
    caps: [
      ['What are they after?', 24, not - 6, {3: R}], ['Not your password', not, con - 8, {0: R}], ['Like one day at a concert', con + 2, chk - 6, {}], ['You are checked once', chk, get - 6, {3: AM}], ['You get a wristband', get, ask - 4, {3: L}], ['After that, it is only shown', ask + 2, same - 6, {5: L}],
      ['Websites work the same way', same, pass - 8, {0: C}], ['Password and code: one check', pass + 4, gives - 6, {0: AM, 2: AM}], ['The website gives you a record', gives + 2, every - 8, {5: L}], ['Shown with every request', every + 4, tom - 6, {2: L, 3: L}], ['No new login', tom + 4, but - 8, {1: L, 2: L}],
      ['It does not say who you are', who, door - 8, {2: R}], ['Only that someone was checked', door, 9999, {4: AM}],
    ],
  };
});
